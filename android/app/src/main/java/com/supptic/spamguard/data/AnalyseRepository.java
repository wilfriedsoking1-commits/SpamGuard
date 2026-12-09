package com.supptic.spamguard.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.supptic.spamguard.model.Analyse;
import com.supptic.spamguard.model.EtatServeur;
import com.supptic.spamguard.model.InfosModele;
import com.supptic.spamguard.model.RequeteAnalyse;
import com.supptic.spamguard.model.ReponseAnalyse;
import com.supptic.spamguard.network.ApiService;
import com.supptic.spamguard.network.RetrofitClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Source unique des données (patron « Repository »).
 *
 * <p>Elle est la seule classe à connaître Retrofit : l'écran et le ViewModel
 * ne voient que des {@link Rappel} et des {@link LiveData}. Elle conserve
 * l'historique des analyses, persisté localement via SQLite.</p>
 *
 * <p>Les écritures SQLite sont sérialisées sur un exécuteur dédié. Une réponse
 * API réussie reste un succès même si l'écriture locale échoue ; dans ce cas
 * l'analyse est seulement conservée en mémoire et l'échec est journalisé.</p>
 */
public class AnalyseRepository {

    private static final String TAG = "AnalyseRepository";

    private static volatile AnalyseRepository instance = null;

    private volatile ApiService api;
    private final MutableLiveData<List<Analyse>> historique =
            new MutableLiveData<>(new ArrayList<Analyse>());

    private final Handler principal = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "spamguard-historique-db");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * Verrou d'analyse : une seule requête réseau à la fois. Il n'est libéré
     * qu'après la tentative de persistance, pas à la réception de la réponse.
     */
    private final AtomicBoolean analyseEnCours = new AtomicBoolean(false);

    private volatile Context appContext;
    private volatile HistoriqueDbHelper dbHelper;

    private AnalyseRepository(Context contexte) {
        this(RetrofitClient.getApiService(), contexte);
    }

    /** Constructeur interne, utilisé notamment par les tests instrumentés. */
    AnalyseRepository(ApiService api, Context contexte) {
        this.api = api;
        if (contexte != null) {
            this.appContext = contexte.getApplicationContext();
            this.dbHelper = new HistoriqueDbHelper(this.appContext);
            chargerDepuisBase();
        }
    }

    /**
     * Initialise le dépôt avec un contexte (idempotent). À appeler une fois,
     * typiquement depuis {@code SpamGuardApplication.onCreate()}.
     */
    public static synchronized void init(Context contexte) {
        if (contexte == null) {
            return;
        }
        Context contexteApplication = contexte.getApplicationContext();
        if (instance == null) {
            instance = new AnalyseRepository(contexteApplication);
        } else {
            instance.initialiserBase(contexteApplication);
        }
    }

    public static AnalyseRepository getInstance() {
        if (instance == null) {
            synchronized (AnalyseRepository.class) {
                if (instance == null) {
                    instance = new AnalyseRepository(null);
                }
            }
        }
        return instance;
    }

    /** Attache la base si le singleton a été créé avant {@link #init(Context)}. */
    private synchronized void initialiserBase(Context contexte) {
        if (dbHelper != null) {
            return;
        }
        appContext = contexte;
        dbHelper = new HistoriqueDbHelper(contexte);
        chargerDepuisBase();
    }

    /** Historique des analyses, de la plus récente à la plus ancienne. */
    public LiveData<List<Analyse>> getHistorique() {
        return historique;
    }

    /**
     * Envoie un SMS à analyser.
     *
     * <p>En cas de succès, l'analyse est d'abord écrite en base (ou conservée
     * en mémoire si l'écriture échoue), puis le {@code rappel} est exécuté sur
     * le thread principal. Le verdict de l'API n'est pas transformé en erreur
     * par un incident de persistance locale.</p>
     */
    public void analyser(final String texte, final Rappel<ReponseAnalyse> rappel) {
        if (rappel == null) {
            return;
        }
        if (!analyseEnCours.compareAndSet(false, true)) {
            notifierErreur(rappel, "Une analyse est déjà en cours.");
            return;
        }

        try {
            api.analyser(new RequeteAnalyse(texte)).enqueue(new Callback<ReponseAnalyse>() {
                @Override
                public void onResponse(Call<ReponseAnalyse> call, Response<ReponseAnalyse> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        persisterPuisNotifier(texte, response.body(), rappel);
                    } else {
                        analyseEnCours.set(false);
                        notifierErreur(rappel, messageDErreur(response));
                    }
                }

                @Override
                public void onFailure(Call<ReponseAnalyse> call, Throwable t) {
                    analyseEnCours.set(false);
                    notifierErreur(rappel, messageEchecReseau(t));
                }
            });
        } catch (RuntimeException e) {
            // enqueue() peut lever de façon synchrone : on libère le verrou
            // pour ne pas bloquer définitivement les analyses suivantes.
            analyseEnCours.set(false);
            Log.e(TAG, "Échec du lancement de l'analyse", e);
            notifierErreur(rappel, "Erreur lors du lancement de l'analyse.");
        }
    }

    /** Charge les métadonnées du modèle ({@code GET /api/modele}). */
    public void chargerModele(final Rappel<InfosModele> rappel) {
        if (rappel == null) {
            return;
        }
        api.getModele().enqueue(new Callback<InfosModele>() {
            @Override
            public void onResponse(Call<InfosModele> call, Response<InfosModele> response) {
                if (response.isSuccessful() && response.body() != null) {
                    executerSurPrincipal(() -> rappel.onSucces(response.body()));
                } else {
                    notifierErreur(rappel, messageDErreur(response));
                }
            }

            @Override
            public void onFailure(Call<InfosModele> call, Throwable t) {
                notifierErreur(rappel, messageEchecReseau(t));
            }
        });
    }

    /** Vérifie la santé de l'API ({@code GET /api/sante}) — pastille d'état (Partie C). */
    public void verifierServeur(final Rappel<EtatServeur> rappel) {
        if (rappel == null) {
            return;
        }
        executer(api.verifierSante(), rappel);
    }

    /** Reconstruit le client après une bascule hébergé/local (Bonus 2). */
    public synchronized void rafraichirApi() {
        this.api = RetrofitClient.getApiService();
    }

    /** Enchaîne un appel asynchrone et notifie le rappel sur le thread principal. */
    private <T> void executer(Call<T> appel, final Rappel<T> rappel) {
        try {
            appel.enqueue(new Callback<T>() {
                @Override
                public void onResponse(Call<T> call, Response<T> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        executerSurPrincipal(() -> rappel.onSucces(response.body()));
                    } else {
                        notifierErreur(rappel, messageDErreur(response));
                    }
                }

                @Override
                public void onFailure(Call<T> call, Throwable t) {
                    notifierErreur(rappel, messageEchecReseau(t));
                }
            });
        } catch (RuntimeException e) {
            Log.e(TAG, "Échec du lancement de l'appel réseau", e);
            notifierErreur(rappel, "Erreur lors du lancement de l'appel.");
        }
    }

    /**
     * Traduit un échec réseau en message lisible (Partie D) : nom de
     * l'exception et message, journalisés dans Logcat.
     */
    private String messageEchecReseau(Throwable t) {
        String detail = t.getClass().getSimpleName()
                + " : " + (t.getMessage() == null ? "sans message" : t.getMessage());
        Log.e("SpamGuardNetwork", detail, t);
        return "Impossible de joindre le serveur (" + detail + ").\n"
                + "Serveur ciblé : " + RetrofitClient.getBaseUrl();
    }

    /**
     * Vide durablement l'historique.
     *
     * <p>L'historique en mémoire n'est vidé qu'après le succès de la
     * suppression SQLite. Si la suppression échoue, l'écran conserve donc les
     * analyses existantes au lieu d'afficher faussement un historique vide.</p>
     */
    public void viderHistorique() {
        final HistoriqueDbHelper helper = dbHelper;
        if (helper == null) {
            // Aucune base attachée : seul l'historique mémoire peut être vidé.
            executerSurPrincipal(() -> historique.setValue(new ArrayList<Analyse>()));
            return;
        }
        executor.execute(() -> {
            try {
                helper.toutSupprimer();
            } catch (RuntimeException e) {
                Log.e(TAG, "Échec de la suppression de l'historique", e);
                return;
            }
            executerSurPrincipal(() -> historique.setValue(new ArrayList<Analyse>()));
        });
    }

    private void chargerDepuisBase() {
        final HistoriqueDbHelper helper = dbHelper;
        if (helper == null) {
            return;
        }
        executor.execute(() -> {
            try {
                List<Analyse> lues = helper.toutLire();
                executerSurPrincipal(() -> historique.setValue(lues));
            } catch (RuntimeException e) {
                Log.e(TAG, "Échec du chargement de l'historique", e);
            }
        });
    }

    /**
     * Tente la persistance, puis publie l'historique et notifie le rappel sur
     * le thread principal. Le verrou d'analyse reste actif pendant l'écriture.
     */
    private void persisterPuisNotifier(
            final String texte,
            final ReponseAnalyse reponse,
            final Rappel<ReponseAnalyse> rappel
    ) {
        final Analyse analyse = new Analyse(
                texte,
                reponse.isSpam(),
                reponse.getLabel(),
                reponse.getProbabiliteSpam(),
                System.currentTimeMillis()
        );

        final HistoriqueDbHelper helper = dbHelper;
        if (helper == null) {
            // Pas de persistance disponible : l'analyse reste en mémoire.
            executerSurPrincipal(() -> {
                publierAvecAjoutMemoire(analyse);
                analyseEnCours.set(false);
                rappel.onSucces(reponse);
            });
            return;
        }

        executor.execute(() -> {
            List<Analyse> lues = null;
            boolean ecritureReussie = false;
            try {
                helper.inserer(analyse);
                ecritureReussie = true;
            } catch (RuntimeException e) {
                Log.e(TAG, "Échec de la persistance d'une analyse", e);
            }

            if (ecritureReussie) {
                try {
                    lues = helper.toutLire();
                } catch (RuntimeException e) {
                    Log.e(TAG, "Échec de la relecture de l'historique", e);
                }
            }

            final List<Analyse> resultat = lues;
            final boolean persiste = ecritureReussie;
            executerSurPrincipal(() -> {
                if (persiste && resultat != null) {
                    historique.setValue(resultat);
                } else {
                    // L'API a répondu : on conserve le résultat en mémoire, sans
                    // prétendre qu'il a été durablement enregistré.
                    publierAvecAjoutMemoire(analyse);
                }
                analyseEnCours.set(false);
                rappel.onSucces(reponse);
            });
        });
    }

    /** Ajoute une analyse en tête de la liste mémoire courante (thread principal). */
    private void publierAvecAjoutMemoire(Analyse analyse) {
        List<Analyse> actuelles = historique.getValue();
        List<Analyse> copie = actuelles == null
                ? new ArrayList<Analyse>()
                : new ArrayList<>(actuelles);
        copie.add(0, analyse);
        historique.setValue(copie);
    }

    private void notifierErreur(Rappel<?> rappel, String message) {
        executerSurPrincipal(() -> rappel.onErreur(message));
    }

    private void executerSurPrincipal(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            principal.post(action);
        }
    }

    /**
     * Traduit une réponse HTTP en erreur, en extrayant le champ {@code message}
     * du JSON renvoyé par l'API (notamment pour l'erreur 422).
     */
    private String messageDErreur(Response<?> response) {
        String corps = null;
        if (response.errorBody() != null) {
            try {
                corps = response.errorBody().string();
            } catch (IOException e) {
                corps = null;
            }
        }

        String message = extraireMessage(corps);
        if (message != null && !message.isEmpty()) {
            return message;
        }

        if (response.code() == 422) {
            return "Le texte doit contenir entre 1 et 1000 caractères.";
        }
        return "Erreur du serveur (code " + response.code() + ").";
    }

    private String extraireMessage(String corpsJson) {
        if (corpsJson == null || corpsJson.isEmpty()) {
            return null;
        }
        try {
            JsonObject objet = JsonParser.parseString(corpsJson).getAsJsonObject();
            if (objet.has("message") && !objet.get("message").isJsonNull()) {
                return objet.get("message").getAsString();
            }
        } catch (RuntimeException e) {
            // Corps non JSON : on retombe sur le message générique.
        }
        return null;
    }

    /** Libère les ressources (tests instrumentés uniquement). */
    synchronized void fermerPourTests() {
        HistoriqueDbHelper helper = dbHelper;
        if (helper != null) {
            helper.close();
            dbHelper = null;
        }
        executor.shutdownNow();
    }
}

package com.supptic.spamguard.data;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.supptic.spamguard.model.Analyse;
import com.supptic.spamguard.model.InfosModele;
import com.supptic.spamguard.model.RequeteAnalyse;
import com.supptic.spamguard.model.ReponseAnalyse;
import com.supptic.spamguard.network.ApiService;
import com.supptic.spamguard.network.RetrofitClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Source unique des données (patron « Repository »).
 *
 * <p>Elle est la seule classe à connaître Retrofit : l'écran et le ViewModel
 * ne voient que des {@link Rappel} et des {@link LiveData}. Elle garde aussi
 * l'historique des analyses en mémoire.</p>
 */
public class AnalyseRepository {

    private static volatile AnalyseRepository instance = null;

    private final ApiService api;
    private final MutableLiveData<List<Analyse>> historique =
            new MutableLiveData<>(new ArrayList<Analyse>());

    private AnalyseRepository() {
        this.api = RetrofitClient.getApiService();
    }

    public static AnalyseRepository getInstance() {
        if (instance == null) {
            synchronized (AnalyseRepository.class) {
                if (instance == null) {
                    instance = new AnalyseRepository();
                }
            }
        }
        return instance;
    }

    /** Historique des analyses, de la plus récente à la plus ancienne. */
    public LiveData<List<Analyse>> getHistorique() {
        return historique;
    }

    /**
     * Envoie un SMS à analyser.
     *
     * <p>En cas de succès, le résultat est ajouté à l'historique avant d'être
     * transmis au {@code rappel}.</p>
     */
    public void analyser(final String texte, final Rappel<ReponseAnalyse> rappel) {
        api.analyser(new RequeteAnalyse(texte)).enqueue(new Callback<ReponseAnalyse>() {
            @Override
            public void onResponse(Call<ReponseAnalyse> call, Response<ReponseAnalyse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    ReponseAnalyse reponse = response.body();
                    ajouterALHistorique(texte, reponse);
                    rappel.onSucces(reponse);
                } else {
                    rappel.onErreur(messageDErreur(response));
                }
            }

            @Override
            public void onFailure(Call<ReponseAnalyse> call, Throwable t) {
                rappel.onErreur("Impossible de joindre le serveur. "
                        + "Vérifiez que l'API est démarrée sur " + RetrofitClient.BASE_URL);
            }
        });
    }

    /** Charge les métadonnées du modèle ({@code GET /api/modele}). */
    public void chargerModele(final Rappel<InfosModele> rappel) {
        api.getModele().enqueue(new Callback<InfosModele>() {
            @Override
            public void onResponse(Call<InfosModele> call, Response<InfosModele> response) {
                if (response.isSuccessful() && response.body() != null) {
                    rappel.onSucces(response.body());
                } else {
                    rappel.onErreur(messageDErreur(response));
                }
            }

            @Override
            public void onFailure(Call<InfosModele> call, Throwable t) {
                rappel.onErreur("Impossible de joindre le serveur. "
                        + "Vérifiez que l'API est démarrée sur " + RetrofitClient.BASE_URL);
            }
        });
    }

    /** Vide l'historique en mémoire. */
    public void viderHistorique() {
        historique.setValue(new ArrayList<Analyse>());
    }

    private void ajouterALHistorique(String texte, ReponseAnalyse reponse) {
        List<Analyse> actuelles = historique.getValue();
        List<Analyse> copie = actuelles == null
                ? new ArrayList<Analyse>()
                : new ArrayList<>(actuelles);

        Analyse analyse = new Analyse(
                texte,
                reponse.isSpam(),
                reponse.getLabel(),
                reponse.getProbabiliteSpam(),
                System.currentTimeMillis()
        );
        copie.add(0, analyse); // la plus récente en tête

        // Les callbacks Retrofit arrivent sur le thread principal ; postValue
        // reste sûr même si ce n'était pas le cas.
        historique.postValue(copie);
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
}

package com.supptic.spamguard.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.supptic.spamguard.data.AnalyseRepository;
import com.supptic.spamguard.data.Rappel;
import com.supptic.spamguard.data.Resultat;
import com.supptic.spamguard.model.Analyse;
import com.supptic.spamguard.model.EtatServeur;
import com.supptic.spamguard.model.InfosModele;
import com.supptic.spamguard.model.ReponseAnalyse;

import java.util.List;

/**
 * ViewModel de l'écran principal (MVVM).
 *
 * <p>Il survit aux rotations d'écran, conserve l'état de l'écran dans des
 * {@link LiveData}, et délègue tous les appels réseau au
 * {@link AnalyseRepository}.</p>
 */
public class AnalyseViewModel extends ViewModel {

    /** Longueur maximale acceptée par l'API pour le texte d'un SMS. */
    public static final int LONGUEUR_MAX_TEXTE = 1000;

    private final AnalyseRepository repository = AnalyseRepository.getInstance();

    private final MutableLiveData<Resultat<ReponseAnalyse>> resultat = new MutableLiveData<>();
    private final MutableLiveData<Resultat<InfosModele>> modele = new MutableLiveData<>();
    private final MutableLiveData<Resultat<EtatServeur>> etatServeur = new MutableLiveData<>();

    /** Résultat de la dernière analyse (chargement, succès ou erreur). */
    public LiveData<Resultat<ReponseAnalyse>> getResultat() {
        return resultat;
    }

    /** Métadonnées du modèle, chargées à la demande. */
    public LiveData<Resultat<InfosModele>> getModele() {
        return modele;
    }

    /** État du serveur (pastille : vérification, en ligne, hors ligne). */
    public LiveData<Resultat<EtatServeur>> getEtatServeur() {
        return etatServeur;
    }

    /** Historique des analyses, partagé par tous les écrans. */
    public LiveData<List<Analyse>> getHistorique() {
        return repository.getHistorique();
    }

    /**
     * Vide durablement l'historique (mémoire + SQLite).
     * Appelé par le menu « Vider » de l'écran Historique (Étape 5).
     */
    public void viderHistorique() {
        repository.viderHistorique();
    }

    /**
     * Analyse un SMS.
     *
     * <p>Le texte est vérifié d'abord sur le téléphone (1 à 1000 caractères)
     * pour éviter un aller-retour réseau inutile ; l'API fait la même
     * vérification de son côté.</p>
     */
    public void analyser(String texte) {
        String texteNettoye = texte == null ? "" : texte.trim();

        if (texteNettoye.isEmpty() || texteNettoye.length() > LONGUEUR_MAX_TEXTE) {
            resultat.setValue(Resultat.<ReponseAnalyse>erreur(
                    "Le texte doit contenir entre 1 et 1000 caractères."));
            return;
        }

        resultat.setValue(Resultat.<ReponseAnalyse>chargement());

        repository.analyser(texteNettoye, new Rappel<ReponseAnalyse>() {
            @Override
            public void onSucces(ReponseAnalyse reponse) {
                resultat.setValue(Resultat.succes(reponse));
            }

            @Override
            public void onErreur(String message) {
                resultat.setValue(Resultat.<ReponseAnalyse>erreur(message));
            }
        });
    }

    /** Charge les informations du modèle (GET /api/modele). */
    public void chargerModele() {
        modele.setValue(Resultat.<InfosModele>chargement());

        repository.chargerModele(new Rappel<InfosModele>() {
            @Override
            public void onSucces(InfosModele infos) {
                modele.setValue(Resultat.succes(infos));
            }

            @Override
            public void onErreur(String message) {
                modele.setValue(Resultat.<InfosModele>erreur(message));
            }
        });
    }

    /** Interroge {@code GET /api/sante} et publie l'état du serveur (Partie C). */
    public void verifierServeur() {
        etatServeur.setValue(Resultat.<EtatServeur>chargement());

        repository.verifierServeur(new Rappel<EtatServeur>() {
            @Override
            public void onSucces(EtatServeur etat) {
                etatServeur.setValue(Resultat.succes(etat));
            }

            @Override
            public void onErreur(String message) {
                etatServeur.setValue(Resultat.<EtatServeur>erreur(message));
            }
        });
    }

    /** Remet l'écran à zéro (utile après avoir affiché un résultat). */
    public void reinitialiserResultat() {
        resultat.setValue(null);
    }
}

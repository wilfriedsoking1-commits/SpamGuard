package com.supptic.spamguard.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.supptic.spamguard.data.AnalyseRepository;
import com.supptic.spamguard.data.Rappel;
import com.supptic.spamguard.data.Resultat;
import com.supptic.spamguard.model.InfosModele;

/**
 * ViewModel de l'écran « Modèle » (Étape 6).
 *
 * <p>La source principale est {@code GET /api/modele}, appelée via le
 * {@link AnalyseRepository} existant (le contrat d'API n'est pas modifié).
 * Si l'appel échoue, le ViewModel bascule sur les métriques embarquées
 * ({@code assets/metrics.json}) et prévient l'écran qu'il s'agit d'un cache.</p>
 */
public class ModeleViewModel extends ViewModel {

    private final AnalyseRepository repository = AnalyseRepository.getInstance();

    private final MutableLiveData<Resultat<InfosModele>> modele = new MutableLiveData<>();
    private final MutableLiveData<Boolean> depuisCache = new MutableLiveData<>(false);
    private final MutableLiveData<String> messageReseau = new MutableLiveData<>(null);

    /** Métriques à afficher (chargement, succès ou erreur). */
    public LiveData<Resultat<InfosModele>> getModele() {
        return modele;
    }

    /** {@code true} quand les métriques affichées viennent du cache local. */
    public LiveData<Boolean> getDepuisCache() {
        return depuisCache;
    }

    /** Message d'erreur réseau d'origine quand le cache a pris le relais. */
    public LiveData<String> getMessageReseau() {
        return messageReseau;
    }

    /**
     * Charge les métriques du modèle.
     *
     * @param secours métriques embarquées à utiliser si l'API ne répond pas
     *                (peut être {@code null})
     */
    public void chargerModele(final InfosModele secours) {
        modele.setValue(Resultat.<InfosModele>chargement());
        depuisCache.setValue(false);
        messageReseau.setValue(null);

        repository.chargerModele(new Rappel<InfosModele>() {
            @Override
            public void onSucces(InfosModele infos) {
                modele.setValue(Resultat.succes(infos));
            }

            @Override
            public void onErreur(String message) {
                if (secours != null) {
                    // L'ordre importe : l'écran doit d'abord savoir qu'il affiche
                    // le cache, puis recevoir la cause réseau à afficher dessous.
                    depuisCache.setValue(true);
                    messageReseau.setValue(message);
                    modele.setValue(Resultat.succes(secours));
                } else {
                    modele.setValue(Resultat.<InfosModele>erreur(message));
                }
            }
        });
    }
}

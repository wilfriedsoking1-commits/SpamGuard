package com.supptic.spamguard.network;

import com.supptic.spamguard.model.EtatServeur;
import com.supptic.spamguard.model.InfosModele;
import com.supptic.spamguard.model.RequeteAnalyse;
import com.supptic.spamguard.model.ReponseAnalyse;
import com.supptic.spamguard.model.SanteResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

/**
 * Description des routes de l'API FastAPI.
 *
 * <p>Retrofit génère l'implémentation à partir de cette interface.</p>
 */
public interface ApiService {

    /**
     * Vérifie que l'API est joignable.
     *
     * <p>Réponse : {@code {"statut": "ok"}} (et éventuellement
     * {@code "version"}). Utilisé comme sonde de santé pour distinguer un
     * serveur arrêté d'un appel métier en erreur.</p>
     */
    @GET("api/sante")
    Call<SanteResponse> getSante();

    /** Sonde de santé dédiée à la pastille d'état (Partie C). */
    @GET("api/sante")
    Call<EtatServeur> verifierSante();

    /**
     * Analyse un SMS.
     *
     * <ul>
     *   <li>200 : {@code {"spam": true, "label": "spam", "probabilite_spam": 0.9927}}</li>
     *   <li>422 : {@code {"status": 422, "message": "..."}}</li>
     * </ul>
     */
    @POST("api/analyser")
    Call<ReponseAnalyse> analyser(@Body RequeteAnalyse requete);

    /** Métadonnées du modèle entraîné. */
    @GET("api/modele")
    Call<InfosModele> getModele();
}

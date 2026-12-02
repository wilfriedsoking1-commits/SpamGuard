package com.wilfried.spamguard.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.wilfried.spamguard.network.SmsResponse;

/**
 * ViewModel principal — Étape 3 (à compléter sur la branche feature/android).
 *
 * Responsabilités prévues :
 *  - Exposer LiveData&lt;SmsResponse&gt; pour les résultats d'analyse.
 *  - Appeler l'API FastAPI via Retrofit (RetrofitService — Étape 4).
 *  - Gérer les états de chargement et d'erreur.
 *
 * Squelette compilable pour l'instant : expose une LiveData statique
 * qui sera remplacée par le vrai appel réseau à l'Étape 4.
 */
public class MainViewModel extends ViewModel {

    /**
     * Méthode placeholder — sera remplacée par l'appel Retrofit à l'Étape 4.
     *
     * @param sms texte du SMS à analyser
     * @return LiveData contenant la réponse de l'API
     */
    public LiveData<SmsResponse> analyzeSms(String sms) {
        // En attente de l'implémentation RetrofitService
        return null;
    }
}

package com.supptic.spamguard.data;

import android.content.Context;

import com.google.gson.Gson;
import com.supptic.spamguard.model.InfosModele;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Copie embarquée des métriques du modèle (Étape 6).
 *
 * <p>Ce fichier n'est <strong>pas</strong> un secours pour classifier : le
 * modèle entraîné est un {@code .joblib} (pickle Python) qui ne peut pas être
 * chargé par une application Java. Il sert uniquement à afficher l'écran
 * « Modèle » quand l'API est injoignable, pour que la démonstration reste
 * présentable hors-ligne.</p>
 *
 * <p>La source de vérité reste {@code GET /api/modele} : ce cache est une
 * copie statique de {@code ml/modele/metrics.json} au moment du développement
 * et peut donc être périmé si le modèle est ré-entraîné.</p>
 */
public final class ModeleLocal {

    /** Nom du fichier placé dans {@code app/src/main/assets/}. */
    public static final String FICHIER = "metrics.json";

    private ModeleLocal() {
        // Classe d'utilitaires : pas d'instanciation.
    }

    /**
     * Lit les métriques embarquées.
     *
     * @param contexte contexte permettant d'ouvrir les assets
     * @return les métriques du cache, ou {@code null} si le fichier est absent
     *         ou illisible
     */
    public static InfosModele lire(Context contexte) {
        if (contexte == null) {
            return null;
        }

        try (InputStream flux = contexte.getAssets().open(FICHIER);
             InputStreamReader lecteur = new InputStreamReader(flux, StandardCharsets.UTF_8);
             BufferedReader tampon = new BufferedReader(lecteur)) {

            InfosModele infos = new Gson().fromJson(tampon, InfosModele.class);
            return infos != null && infos.getAlgorithme() != null ? infos : null;
        } catch (IOException | RuntimeException e) {
            // Fichier absent ou JSON invalide : l'écran affichera l'erreur réseau.
            return null;
        }
    }
}

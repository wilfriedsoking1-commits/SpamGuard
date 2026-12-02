package com.supptic.spamguard.model;

/**
 * Corps JSON envoyé à {@code POST /api/analyser}.
 *
 * <p>Exemple : {@code {"texte": "Félicitations, vous avez gagné 1000 euros !"}}</p>
 */
public class RequeteAnalyse {

    private final String texte;

    public RequeteAnalyse(String texte) {
        this.texte = texte;
    }

    public String getTexte() {
        return texte;
    }
}

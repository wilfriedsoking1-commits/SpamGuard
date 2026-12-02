package com.supptic.spamguard.model;

import com.google.gson.annotations.SerializedName;

/**
 * Réponse 200 de {@code POST /api/analyser}.
 *
 * <pre>
 * {"spam": true, "label": "spam", "probabilite_spam": 0.9927}
 * </pre>
 */
public class ReponseAnalyse {

    private boolean spam;
    private String label;

    @SerializedName("probabilite_spam")
    private double probabiliteSpam;

    public boolean isSpam() {
        return spam;
    }

    public void setSpam(boolean spam) {
        this.spam = spam;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public double getProbabiliteSpam() {
        return probabiliteSpam;
    }

    public void setProbabiliteSpam(double probabiliteSpam) {
        this.probabiliteSpam = probabiliteSpam;
    }

    /**
     * Confiance du résultat, exprimée en pourcentage arrondi (0 à 100).
     *
     * <p>C'est la probabilité de spam renvoyée par le modèle, convertie pour
     * l'affichage : 0.9927 devient 99.</p>
     */
    public int getConfiance() {
        int pourcentage = (int) Math.round(probabiliteSpam * 100);
        if (pourcentage < 0) {
            return 0;
        }
        return Math.min(pourcentage, 100);
    }
}

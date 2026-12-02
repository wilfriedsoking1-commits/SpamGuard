package com.supptic.spamguard.model;

import com.google.gson.annotations.SerializedName;

/**
 * Réponse 200 de {@code GET /api/modele} : métadonnées du modèle entraîné.
 *
 * <pre>
 * {"algorithme": "Régression logistique", "exactitude": 0.9878,
 *  "precision_spam": 0.9751, "rappel_spam": 0.9412, "f1_spam": 0.9579,
 *  "nb_entrainement": 4457, "nb_test": 1114, "date_entrainement": "2026-12-02"}
 * </pre>
 */
public class InfosModele {

    private String algorithme;
    private double exactitude;

    @SerializedName("precision_spam")
    private double precisionSpam;

    @SerializedName("rappel_spam")
    private double rappelSpam;

    // Attention : c'est le chiffre 1 (f1_spam), pas la lettre « l ».
    @SerializedName("f1_spam")
    private double f1Spam;

    @SerializedName("nb_entrainement")
    private int nbEntrainement;

    @SerializedName("nb_test")
    private int nbTest;

    @SerializedName("date_entrainement")
    private String dateEntrainement;

    public String getAlgorithme() {
        return algorithme;
    }

    public void setAlgorithme(String algorithme) {
        this.algorithme = algorithme;
    }

    public double getExactitude() {
        return exactitude;
    }

    public void setExactitude(double exactitude) {
        this.exactitude = exactitude;
    }

    public double getPrecisionSpam() {
        return precisionSpam;
    }

    public void setPrecisionSpam(double precisionSpam) {
        this.precisionSpam = precisionSpam;
    }

    public double getRappelSpam() {
        return rappelSpam;
    }

    public void setRappelSpam(double rappelSpam) {
        this.rappelSpam = rappelSpam;
    }

    public double getF1Spam() {
        return f1Spam;
    }

    public void setF1Spam(double f1Spam) {
        this.f1Spam = f1Spam;
    }

    public int getNbEntrainement() {
        return nbEntrainement;
    }

    public void setNbEntrainement(int nbEntrainement) {
        this.nbEntrainement = nbEntrainement;
    }

    public int getNbTest() {
        return nbTest;
    }

    public void setNbTest(int nbTest) {
        this.nbTest = nbTest;
    }

    public String getDateEntrainement() {
        return dateEntrainement;
    }

    public void setDateEntrainement(String dateEntrainement) {
        this.dateEntrainement = dateEntrainement;
    }
}

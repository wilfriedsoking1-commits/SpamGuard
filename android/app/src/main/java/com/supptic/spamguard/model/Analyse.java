package com.supptic.spamguard.model;

import java.util.Date;

/**
 * Une analyse terminée, telle qu'elle est conservée dans l'historique.
 *
 * <p>Ce n'est pas un objet de l'API : il garde le SMS saisi en plus du
 * résultat renvoyé par le serveur, pour pouvoir afficher la liste.</p>
 */
public class Analyse {

    private final String texte;
    private final boolean spam;
    private final String label;
    private final double probabiliteSpam;
    private final long horodatage;

    public Analyse(String texte, boolean spam, String label, double probabiliteSpam, long horodatage) {
        this.texte = texte;
        this.spam = spam;
        this.label = label;
        this.probabiliteSpam = probabiliteSpam;
        this.horodatage = horodatage;
    }

    public String getTexte() {
        return texte;
    }

    public boolean isSpam() {
        return spam;
    }

    public String getLabel() {
        return label;
    }

    public double getProbabiliteSpam() {
        return probabiliteSpam;
    }

    public long getHorodatage() {
        return horodatage;
    }

    /** Confiance en pourcentage arrondi (0 à 100), comme {@link ReponseAnalyse#getConfiance()}. */
    public int getConfiance() {
        int pourcentage = (int) Math.round(probabiliteSpam * 100);
        if (pourcentage < 0) {
            return 0;
        }
        return Math.min(pourcentage, 100);
    }

    public Date getDate() {
        return new Date(horodatage);
    }
}

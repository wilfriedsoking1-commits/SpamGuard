package com.supptic.spamguard.data;

/**
 * Résultat d'un appel réseau, dans l'un des trois états possibles :
 * {@link Etat#CHARGEMENT}, {@link Etat#SUCCES} ou {@link Etat#ERREUR}.
 *
 * <p>L'écran n'a ainsi qu'une seule LiveData à observer, et il sait toujours
 * s'il doit afficher une barre de progression, un résultat ou un message
 * d'erreur.</p>
 *
 * @param <T> type des données en cas de succès
 */
public class Resultat<T> {

    public enum Etat {
        CHARGEMENT,
        SUCCES,
        ERREUR
    }

    private final Etat etat;
    private final T donnees;
    private final String message;

    private Resultat(Etat etat, T donnees, String message) {
        this.etat = etat;
        this.donnees = donnees;
        this.message = message;
    }

    public static <T> Resultat<T> chargement() {
        return new Resultat<>(Etat.CHARGEMENT, null, null);
    }

    public static <T> Resultat<T> succes(T donnees) {
        return new Resultat<>(Etat.SUCCES, donnees, null);
    }

    public static <T> Resultat<T> erreur(String message) {
        return new Resultat<>(Etat.ERREUR, null, message);
    }

    public Etat getEtat() {
        return etat;
    }

    public T getDonnees() {
        return donnees;
    }

    public String getMessage() {
        return message;
    }

    public boolean isChargement() {
        return etat == Etat.CHARGEMENT;
    }

    public boolean isSucces() {
        return etat == Etat.SUCCES;
    }

    public boolean isErreur() {
        return etat == Etat.ERREUR;
    }
}

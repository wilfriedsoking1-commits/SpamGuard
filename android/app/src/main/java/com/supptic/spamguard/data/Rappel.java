package com.supptic.spamguard.data;

/**
 * Retour d'appel (« callback ») d'une opération réseau asynchrone.
 *
 * @param <T> type du résultat attendu
 */
public interface Rappel<T> {

    /** L'appel a réussi : on reçoit les données. */
    void onSucces(T resultat);

    /** L'appel a échoué : on reçoit un message déjà lisible par l'utilisateur. */
    void onErreur(String message);
}

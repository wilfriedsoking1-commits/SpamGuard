package com.supptic.spamguard.model;

/**
 * Réponse 200 de {@code GET /api/sante} utilisée par la pastille d'état.
 *
 * <pre>
 * { "statut": "ok" }
 * </pre>
 */
public class EtatServeur {

    private String statut;

    public String getStatut() {
        return statut;
    }
}

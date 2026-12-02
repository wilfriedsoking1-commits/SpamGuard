package com.supptic.spamguard.model;

import com.google.gson.annotations.SerializedName;

/**
 * Réponse 200 de {@code GET /api/sante}.
 *
 * <pre>
 * { "statut": "ok", "version": "1.0.0" }
 * </pre>
 *
 * <p>Seul {@code statut} est garanti par le contrat minimal ; {@code version}
 * est optionnel et peut être {@code null} selon la version de l'API.</p>
 */
public class SanteResponse {

    private String statut;

    @SerializedName("version")
    private String version;

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public boolean isOk() {
        return "ok".equalsIgnoreCase(statut);
    }
}

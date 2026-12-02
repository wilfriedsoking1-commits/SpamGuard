package com.wilfried.spamguard.network;

import com.google.gson.annotations.SerializedName;

/**
 * DTO de réponse de l'API FastAPI — Étape 2.
 *
 * Le champ {@code spamProbability} est fourni par le endpoint
 * {@code POST /api/v1/sms/analyse} de l'API backend.
 */
public class SmsResponse {

    @SerializedName("label")
    private String label;              // "spam" ou "ham"

    @SerializedName("spam_probability")
    private float spamProbability;    // 0.0f … 1.0f

    @SerializedName("confidence")
    private float confidence;

    public String getLabel() {
        return label;
    }

    public float getSpamProbability() {
        return spamProbability;
    }

    public float getConfidence() {
        return confidence;
    }
}

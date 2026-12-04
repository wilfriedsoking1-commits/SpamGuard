package com.supptic.spamguard.network;

import android.os.Build;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Point d'accès unique à Retrofit (singleton).
 *
 * <p>Adapte l'URL de l'API selon l'environnement :</p>
 * <ul>
 *   <li><b>Émulateur</b> : {@code http://10.0.2.2:8000/} (adresse hôte vue depuis l'AVD)</li>
 *   <li><b>Téléphone réel</b> : {@code http://127.0.0.1:8000/} (avec {@code adb reverse tcp:8000 tcp:8000})</li>
 * </ul>
 * <p>Timeout : 10 s (conforme au TD Partie 3).</p>
 */
public final class RetrofitClient {

    private static final String TAG = "RetrofitClient";

    /** Timeout exigé par le TD : 10 s. */
    private static final int TIMEOUT_SECONDS = 10;

    /** URL pour l'émulateur (10.0.2.2 = l'IP du PC vue par l'AVD). */
    private static final String URL_EMULATEUR = "http://10.0.2.2:8000/";

    /** URL pour un téléphone réel (nécessite `adb reverse tcp:8000 tcp:8000`). */
    private static final String URL_TELEPHONE = "http://127.0.0.1:8000/";

    /** URL courante (résolue une fois par {@link #getBaseUrl()}). Exposé pour les messages d'erreur. */
    public static final String BASE_URL = URL_EMULATEUR; // valeur par défaut (l'URL effective est dans getBaseUrl())

    private static volatile Retrofit retrofit = null;
    private static volatile ApiService apiService = null;

    private RetrofitClient() {
        // Classe utilitaire : pas d'instanciation.
    }

    /**
     * Détermine l'URL à utiliser selon qu'on tourne sur émulateur ou téléphone réel.
     * L'émulateur a le property {@code ro.kernel.qemu} == "1".
     */
    static String getBaseUrl() {
        if (Build.FINGERPRINT.contains("generic")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("SDK")
                || Build.MANUFACTURER.contains("Genymotion")
                || Build.PRODUCT.contains("generic")
                || Build.PRODUCT.contains("emulator")) {
            Log.d(TAG, "Emulateur détecté → " + URL_EMULATEUR);
            return URL_EMULATEUR;
        }
        Log.d(TAG, "Téléphone réel détecté → " + URL_TELEPHONE);
        return URL_TELEPHONE;
    }

    public static Retrofit getRetrofit() {
        if (retrofit == null) {
            synchronized (RetrofitClient.class) {
                if (retrofit == null) {
                    String baseUrl = getBaseUrl();
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .build();

                    retrofit = new Retrofit.Builder()
                            .baseUrl(baseUrl)
                            .client(client)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
                    Log.d(TAG, "Retrofit initialisé → " + baseUrl);
                }
            }
        }
        return retrofit;
    }

    public static ApiService getApiService() {
        if (apiService == null) {
            synchronized (RetrofitClient.class) {
                if (apiService == null) {
                    apiService = getRetrofit().create(ApiService.class);
                }
            }
        }
        return apiService;
    }
}

package com.supptic.spamguard.network;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Point d'accès unique à Retrofit (singleton).
 *
 * <p>Deux serveurs sont disponibles :</p>
 * <ul>
 *   <li><b>Hébergé</b> (défaut) : {@code https://spamguard.sikapal.org/} ;</li>
 *   <li><b>Local</b> : {@code http://10.0.2.2:8000/} (API FastAPI lancée sur le PC,
 *       vue depuis l'émulateur).</li>
 * </ul>
 *
 * <p>Le choix est mémorisé dans les {@link SharedPreferences} et basculable à
 * chaud (Bonus 2) via {@link #setModeLocal(Context, boolean)} : l'instance
 * Retrofit est alors reconstruite. Timeout : 10 s (conforme au TD Partie 3).</p>
 */
public final class RetrofitClient {

    private static final String TAG = "RetrofitClient";

    /** Timeout exigé par le TD : 10 s. */
    private static final int TIMEOUT_SECONDS = 10;

    /** Serveur de production (HTTPS). Le « / » final est OBLIGATOIRE. */
    public static final String URL_HEBERGEE = "https://spamguard.sikapal.org/";

    /** Serveur local sur le PC, vu depuis l'émulateur. */
    public static final String URL_LOCALE = "http://10.0.2.2:8000/";

    private static final String PREFS = "spamguard_preferences";
    private static final String CLE_MODE_LOCAL = "mode_serveur_local";

    private static volatile String baseUrl = URL_HEBERGEE;
    private static volatile Retrofit retrofit = null;
    private static volatile ApiService apiService = null;

    private RetrofitClient() {
        // Classe utilitaire : pas d'instanciation.
    }

    /** Vrai si l'application pointe vers le serveur local (défaut : hébergé). */
    public static boolean isModeLocal(Context contexte) {
        return prefs(contexte).getBoolean(CLE_MODE_LOCAL, false);
    }

    /**
     * Bascule entre serveur hébergé et serveur local (Bonus 2), mémorise le
     * choix dans les {@link SharedPreferences} et reconstruit l'instance
     * Retrofit (donc le {@link ApiService}).
     */
    public static synchronized void setModeLocal(Context contexte, boolean modeLocal) {
        prefs(contexte).edit().putBoolean(CLE_MODE_LOCAL, modeLocal).apply();
        baseUrl = modeLocal ? URL_LOCALE : URL_HEBERGEE;
        reconstruire();
        Log.d(TAG, "Mode serveur local=" + modeLocal + " → " + baseUrl);
    }

    /** Réapplique le mode mémorisé au démarrage (appelé par l'Application). */
    public static synchronized void appliquerModeEnregistre(Context contexte) {
        baseUrl = isModeLocal(contexte) ? URL_LOCALE : URL_HEBERGEE;
        reconstruire();
        Log.d(TAG, "Serveur au démarrage → " + baseUrl);
    }

    /** URL effective (exposée pour les messages d'erreur). */
    public static String getBaseUrl() {
        return baseUrl;
    }

    private static SharedPreferences prefs(Context contexte) {
        return contexte.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void reconstruire() {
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
        apiService = retrofit.create(ApiService.class);
    }

    public static Retrofit getRetrofit() {
        if (retrofit == null) {
            synchronized (RetrofitClient.class) {
                if (retrofit == null) {
                    reconstruire();
                }
            }
        }
        return retrofit;
    }

    public static ApiService getApiService() {
        if (apiService == null) {
            synchronized (RetrofitClient.class) {
                if (apiService == null) {
                    getRetrofit();
                }
            }
        }
        return apiService;
    }
}

package com.supptic.spamguard.network;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Point d'accès unique à Retrofit (singleton).
 *
 * <p>Créer un objet Retrofit est coûteux : on en garde donc un seul pour toute
 * l'application.</p>
 *
 * <p>{@code 10.0.2.2} est l'adresse de l'ordinateur hôte vue depuis
 * l'émulateur Android : c'est là que tourne l'API FastAPI (port 8000).
 * Sur un téléphone réel, il faudrait l'adresse IP du poste sur le réseau local.</p>
 */
public final class RetrofitClient {

    public static final String BASE_URL = "http://10.0.2.2:8000/";

    private static volatile Retrofit retrofit = null;
    private static volatile ApiService apiService = null;

    private RetrofitClient() {
        // Classe utilitaire : pas d'instanciation.
    }

    public static Retrofit getRetrofit() {
        if (retrofit == null) {
            synchronized (RetrofitClient.class) {
                if (retrofit == null) {
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(15, TimeUnit.SECONDS)
                            .writeTimeout(15, TimeUnit.SECONDS)
                            .build();

                    retrofit = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(client)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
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

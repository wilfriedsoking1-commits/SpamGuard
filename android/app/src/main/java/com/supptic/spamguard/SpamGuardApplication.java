package com.supptic.spamguard;

import android.app.Application;

import com.supptic.spamguard.data.AnalyseRepository;
import com.supptic.spamguard.network.RetrofitClient;

/**
 * Application SpamGuard.
 *
 * <p>Restaure le serveur mémorisé (hébergé ou local), puis initialise le dépôt
 * de données (et donc la persistance locale de l'historique) avec le contexte
 * Application, avant la création des écrans.</p>
 */
public class SpamGuardApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        RetrofitClient.appliquerModeEnregistre(this);
        AnalyseRepository.init(this);
    }
}

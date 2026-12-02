package com.supptic.spamguard;

import android.app.Application;

import com.supptic.spamguard.data.AnalyseRepository;

/**
 * Application SpamGuard.
 *
 * <p>Initialise le dépôt de données (et donc la persistance locale de
 * l'historique) avec le contexte Application, avant la création des écrans.</p>
 */
public class SpamGuardApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AnalyseRepository.init(this);
    }
}

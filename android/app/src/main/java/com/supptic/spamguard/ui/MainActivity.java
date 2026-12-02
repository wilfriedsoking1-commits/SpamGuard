package com.supptic.spamguard.ui;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.supptic.spamguard.R;

/**
 * MainActivity — Écran principal de SpamGuard (squelette Étape 0).
 *
 * Cette activité ne contient aucune logique métier : elle charge le layout
 * et expose le point d'entrée pour les étapes suivantes.
 *
 *   Étape 4 : ajout du ViewModel + appel Retrofit vers l'API
 *   Étape 5 : ajout de l'écran Historique
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
    }
}

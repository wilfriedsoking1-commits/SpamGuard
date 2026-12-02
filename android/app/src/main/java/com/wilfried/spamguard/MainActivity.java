package com.wilfried.spamguard;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.wilfried.spamguard.network.SmsResponse;
import com.wilfried.spamguard.viewmodel.MainViewModel;

/**
 * MainActivity — Écran principal de SpamGuard.
 *
 * Architecture MVVM :
 *   - MainViewModel gère la logique métier et l'appel Retrofit (Étape 4).
 *   - Cette activité se contente d'afficher les LiveData exposés par le ViewModel.
 *
 * En attente de l'implémentation de MainViewModel (Étape 3+).
 */
public class MainActivity extends AppCompatActivity {

    private EditText edSms;
    private Button btnAnalyser;
    private Button btnDemo;
    private TextView txtResult;
    private TextView txtScore;
    private ProgressBar progressBar;

    private MainViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Bind des vues
        edSms       = findViewById(R.id.edtSms);
        btnAnalyser = findViewById(R.id.btnAnalyser);
        btnDemo     = findViewById(R.id.btnDemo);
        txtResult   = findViewById(R.id.txtResult);
        txtScore    = findViewById(R.id.txtScore);
        progressBar = findViewById(R.id.progressBar);

        // ViewModel partagé (scoped au lifecycle de l'activité)
        viewModel = new MainViewModel();

        // Bouton Analyser : lance l'appel API
        btnAnalyser.setOnClickListener(v -> {
            String sms = edSms.getText().toString().trim();
            if (sms.isEmpty()) {
                edSms.setError(getString(R.string.hint_sms));
                return;
            }
            progressBar.setVisibility(android.view.View.VISIBLE);
            // En attendant l'implémentation du vrai Retrofit (Étape 4),
            // on affiche un résultat de démonstration local.
            SmsResponse demo = new SmsResponse();
            progressBar.setVisibility(android.view.View.GONE);
            displayResult(demo);
        });

        // Bouton Démo : pré-remplit le champ
        btnDemo.setOnClickListener(v -> {
            edSms.setText("Gagner 500 € maintenant ! Cliquez ici pour recevoir votre prime mensuelle. Offert.");
        });
    }

    private void displayResult(SmsResponse result) {
        txtResult.setVisibility(android.view.View.VISIBLE);
        txtScore.setVisibility(android.view.View.VISIBLE);

        if (result.getSpamProbability() > 0.5f) {
            txtResult.setText(R.string.res_spam);
            txtResult.setTextColor(0xFFD32F2F);
        } else {
            txtResult.setText(R.string.res_ham);
            txtResult.setTextColor(0xFF2E7D32);
        }

        txtScore.setText(getString(R.string.res_score)
                + " : " + String.format("%.1f%%", result.getSpamProbability() * 100));
    }
}

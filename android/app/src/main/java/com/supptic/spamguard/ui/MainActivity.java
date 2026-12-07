package com.supptic.spamguard.ui;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.supptic.spamguard.R;
import com.supptic.spamguard.data.Resultat;
import com.supptic.spamguard.model.ReponseAnalyse;
import com.supptic.spamguard.viewmodel.AnalyseViewModel;

/**
 * Écran d'analyse (Étape 4).
 *
 * <p>L'activité ne fait que de l'affichage : elle observe les
 * {@link Resultat} exposés par le {@link AnalyseViewModel} et délègue tout le
 * reste (validation, réseau, historique) au ViewModel existant.</p>
 */
public class MainActivity extends AppCompatActivity {

    /** SMS d'exemple, inséré par le bouton « SMS de démonstration ». */
    private static final String SMS_DEMO =
            "Félicitations ! Vous avez gagné 500 000 FCFA. Cliquez vite sur "
                    + "http://bit.ly/gain-rapide pour réclamer votre prix.";

    private AnalyseViewModel viewModel;

    private EditText edtSms;
    private Button btnAnalyser;
    private ProgressBar progressBar;
    private TextView txtChargement;
    private LinearLayout carteResultat;
    private TextView txtPastille;
    private TextView txtResult;
    private TextView txtScore;
    private TextView txtErreur;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analyse);

        edtSms = findViewById(R.id.edtSms);
        btnAnalyser = findViewById(R.id.btnAnalyser);
        Button btnDemo = findViewById(R.id.btnDemo);
        Button btnHistorique = findViewById(R.id.btnHistorique);
        progressBar = findViewById(R.id.progressBar);
        txtChargement = findViewById(R.id.txtChargement);
        carteResultat = findViewById(R.id.carteResultat);
        txtPastille = findViewById(R.id.txtPastille);
        txtResult = findViewById(R.id.txtResult);
        txtScore = findViewById(R.id.txtScore);
        txtErreur = findViewById(R.id.txtErreur);

        viewModel = new ViewModelProvider(this).get(AnalyseViewModel.class);
        observerResultat();

        btnAnalyser.setOnClickListener(v ->
                viewModel.analyser(edtSms.getText().toString()));

        btnDemo.setOnClickListener(v -> {
            edtSms.setText(SMS_DEMO);
            edtSms.setSelection(edtSms.getText().length());
        });

        btnHistorique.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, HistoriqueActivity.class)));

        Button btnModele = findViewById(R.id.btnModele);
        btnModele.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ModeleActivity.class)));
    }

    /**
     * Menu de la barre d'action (Étape 6.5) : accès rapide à Historique et Modèle.
     * Le menu est défini dans res/menu/menu_main.xml et géré ici (point de fusion 6.5-3).
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_historique) {
            startActivity(new Intent(this, HistoriqueActivity.class));
            return true;
        }
        if (id == R.id.action_modele) {
            startActivity(new Intent(this, ModeleActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** Affiche l'état courant : chargement, résultat ou erreur. */
    private void observerResultat() {
        viewModel.getResultat().observe(this, resultat -> {
            if (resultat == null) {
                afficherVide();
                return;
            }

            switch (resultat.getEtat()) {
                case CHARGEMENT:
                    afficherChargement();
                    break;
                case SUCCES:
                    afficherSucces(resultat.getDonnees());
                    break;
                case ERREUR:
                default:
                    afficherErreur(resultat.getMessage());
                    break;
            }
        });
    }

    private void afficherChargement() {
        progressBar.setVisibility(View.VISIBLE);
        txtChargement.setVisibility(View.VISIBLE);
        carteResultat.setVisibility(View.GONE);
        txtErreur.setVisibility(View.GONE);
        btnAnalyser.setEnabled(false);
    }

    private void afficherSucces(ReponseAnalyse reponse) {
        progressBar.setVisibility(View.GONE);
        txtChargement.setVisibility(View.GONE);
        btnAnalyser.setEnabled(true);

        if (reponse == null) {
            afficherVide();
            return;
        }

        txtErreur.setVisibility(View.GONE);
        carteResultat.setVisibility(View.VISIBLE);

        boolean spam = reponse.isSpam();
        int couleur = ContextCompat.getColor(this,
                spam ? R.color.spam_red : R.color.ham_green);

        txtResult.setText(spam ? R.string.res_spam : R.string.res_ham);
        txtResult.setTextColor(couleur);

        // La pastille ronde affiche la confiance dans la classe prédite :
        // probabilité de spam pour un spam, 1 - probabilité de spam pour un ham.
        // (Afficher brutement la probabilité de spam donnerait « 3 % » sur un ham,
        // ce qui laissait croire à une détection peu sûre.)
        int probabiliteSpam = reponse.getConfiance();
        int confiance = spam ? probabiliteSpam : 100 - probabiliteSpam;
        txtPastille.setText(getString(R.string.res_pourcentage_format, confiance));
        Drawable fond = txtPastille.getBackground();
        if (fond != null) {
            // mutate() : sinon la teinte s'appliquerait à toutes les vues
            // qui partagent ce drawable.
            fond.mutate().setTint(couleur);
        }

        String label = reponse.getLabel() == null ? "—" : reponse.getLabel();
        // Le pourcentage n'apparaît qu'une fois : dans la pastille (confiance de
        // la classe prédite). Ici on explicite la probabilité de spam renvoyée brute.
        txtScore.setText(getString(R.string.res_score_format, probabiliteSpam, label));
    }

    private void afficherErreur(String message) {
        progressBar.setVisibility(View.GONE);
        txtChargement.setVisibility(View.GONE);
        carteResultat.setVisibility(View.GONE);
        btnAnalyser.setEnabled(true);

        txtErreur.setText(message == null || message.isEmpty()
                ? getString(R.string.erreur_generique)
                : message);
        txtErreur.setVisibility(View.VISIBLE);
    }

    private void afficherVide() {
        progressBar.setVisibility(View.GONE);
        txtChargement.setVisibility(View.GONE);
        carteResultat.setVisibility(View.GONE);
        txtErreur.setVisibility(View.GONE);
        btnAnalyser.setEnabled(true);
    }
}

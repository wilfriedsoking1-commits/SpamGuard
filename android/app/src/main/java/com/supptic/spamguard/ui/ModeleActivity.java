package com.supptic.spamguard.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.supptic.spamguard.R;
import com.supptic.spamguard.data.ModeleLocal;
import com.supptic.spamguard.model.InfosModele;
import com.supptic.spamguard.viewmodel.ModeleViewModel;

import java.util.Locale;

/**
 * Écran « Modèle » (Étape 6).
 *
 * <p>Il affiche les métriques du modèle entraîné ({@code GET /api/modele}).
 * Si l'API est injoignable, il bascule sur la copie embarquée
 * {@code assets/metrics.json} et l'indique clairement à l'utilisateur : la
 * démonstration reste présentable même serveur coupé.</p>
 */
public class ModeleActivity extends AppCompatActivity {

    private ModeleViewModel viewModel;

    private ProgressBar progressModele;
    private TextView txtBanniere;
    private TextView txtErreurModele;
    private LinearLayout carteMetriques;

    private TextView txtAlgorithme;
    private TextView txtExactitude;
    private TextView txtPrecision;
    private TextView txtRappel;
    private TextView txtF1;
    private TextView txtDonnees;
    private TextView txtDate;

    /** Métriques du cache embarqué, lues une fois au démarrage de l'écran. */
    private InfosModele modeleDeSecours;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_modele);

        progressModele = findViewById(R.id.progressModele);
        txtBanniere = findViewById(R.id.txtBanniereCache);
        txtErreurModele = findViewById(R.id.txtErreurModele);
        carteMetriques = findViewById(R.id.carteMetriques);

        txtAlgorithme = findViewById(R.id.txtAlgorithme);
        txtExactitude = findViewById(R.id.txtExactitude);
        txtPrecision = findViewById(R.id.txtPrecision);
        txtRappel = findViewById(R.id.txtRappel);
        txtF1 = findViewById(R.id.txtF1);
        txtDonnees = findViewById(R.id.txtDonnees);
        txtDate = findViewById(R.id.txtDate);

        modeleDeSecours = ModeleLocal.lire(getApplicationContext());

        viewModel = new ViewModelProvider(this).get(ModeleViewModel.class);
        observerModele();

        findViewById(R.id.btnRetour).setOnClickListener(v -> finish());
        findViewById(R.id.btnReessayer).setOnClickListener(v -> viewModel.chargerModele(modeleDeSecours));

        viewModel.chargerModele(modeleDeSecours);
    }

    private void observerModele() {
        viewModel.getModele().observe(this, resultat -> {
            if (resultat == null) {
                return;
            }

            switch (resultat.getEtat()) {
                case CHARGEMENT:
                    afficherChargement();
                    break;
                case SUCCES:
                    afficherMetriques(resultat.getDonnees());
                    break;
                case ERREUR:
                default:
                    afficherErreur(resultat.getMessage());
                    break;
            }
        });

        viewModel.getDepuisCache().observe(this, depuisCache -> {
            boolean cache = Boolean.TRUE.equals(depuisCache);
            txtBanniere.setVisibility(cache ? View.VISIBLE : View.GONE);
            if (cache) {
                txtBanniere.setText(getString(R.string.modele_cache_banniere));
            }
        });

        viewModel.getMessageReseau().observe(this, message -> {
            if (message == null || txtBanniere.getVisibility() != View.VISIBLE) {
                return;
            }
            // On garde la cause réseau sous la bannière, pour que le correcteur
            // sache pourquoi les métriques viennent du cache.
            txtBanniere.setText(getString(R.string.modele_cache_banniere_detail_format,
                    getString(R.string.modele_cache_banniere), message));
        });
    }

    private void afficherChargement() {
        progressModele.setVisibility(View.VISIBLE);
        carteMetriques.setVisibility(View.GONE);
        txtErreurModele.setVisibility(View.GONE);
    }

    private void afficherMetriques(InfosModele infos) {
        progressModele.setVisibility(View.GONE);
        txtErreurModele.setVisibility(View.GONE);

        if (infos == null) {
            return;
        }

        carteMetriques.setVisibility(View.VISIBLE);

        txtAlgorithme.setText(getString(R.string.modele_algorithme_format,
                infos.getAlgorithme() == null ? "—" : infos.getAlgorithme()));
        txtExactitude.setText(getString(R.string.modele_exactitude_format,
                pourcentage(infos.getExactitude())));
        txtPrecision.setText(getString(R.string.modele_precision_format,
                pourcentage(infos.getPrecisionSpam())));
        txtRappel.setText(getString(R.string.modele_rappel_format,
                pourcentage(infos.getRappelSpam())));
        txtF1.setText(getString(R.string.modele_f1_format,
                pourcentage(infos.getF1Spam())));
        txtDonnees.setText(getString(R.string.modele_donnees_format,
                infos.getNbEntrainement(), infos.getNbTest()));
        txtDate.setText(getString(R.string.modele_date_format,
                infos.getDateEntrainement() == null ? "—" : infos.getDateEntrainement()));
    }

    private void afficherErreur(String message) {
        progressModele.setVisibility(View.GONE);
        carteMetriques.setVisibility(View.GONE);
        txtBanniere.setVisibility(View.GONE);

        txtErreurModele.setText(getString(R.string.modele_erreur_format,
                message == null || message.isEmpty()
                        ? getString(R.string.erreur_generique)
                        : message));
        txtErreurModele.setVisibility(View.VISIBLE);
    }

    /** Formate une proportion (0,9874) en pourcentage français (« 98,74 % »). */
    private String pourcentage(double valeur) {
        return String.format(Locale.FRANCE, "%.2f %%", valeur * 100);
    }
}

package com.supptic.spamguard.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.supptic.spamguard.R;
import com.supptic.spamguard.data.ModeleLocal;
import com.supptic.spamguard.model.InfosModele;
import com.supptic.spamguard.viewmodel.ModeleViewModel;

import java.util.Locale;

/**
 * Écran « Modèle » (Étape 6, §6.1).
 *
 * <p>Affiche les métriques du modèle entraîné ({@code GET /api/modele}) dans une
 * grille 2×2 de tuiles ({@code tuile_metrique.xml} × 4 : Exactitude, Précision,
 * Rappel, F1), chacune avec sa valeur, son libellé, son aide et une
 * {@link LinearProgressIndicator}. Si l'API est injoignable, l'écran bascule sur
 * la copie embarquée {@code assets/metrics.json} et l'indique.</p>
 */
public class ModeleActivity extends AppCompatActivity {

    private ModeleViewModel viewModel;

    private LinearProgressIndicator progressModele;
    private TextView txtBanniere;
    private TextView txtErreurModele;
    private Button btnReessayer;

    // En-tête : algorithme + date
    private TextView txtAlgorithme;
    private TextView txtDate;
    private TextView txtDonnees;

    // Grille 2×2 : les 4 tuiles (chaque <include> expose ses vues internes)
    private View tuileExactitude;
    private View tuilePrecision;
    private View tuileRappel;
    private View tuileF1;

    /** Métriques du cache embarqué, lues une fois au démarrage de l'écran. */
    private InfosModele modeleDeSecours;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_modele);

        progressModele = findViewById(R.id.progressModele);
        txtBanniere    = findViewById(R.id.txtBanniereCache);
        txtErreurModele = findViewById(R.id.txtErreurModele);
        btnReessayer    = findViewById(R.id.btnReessayer);

        txtAlgorithme = findViewById(R.id.txtAlgorithme);
        txtDate       = findViewById(R.id.txtDate);
        txtDonnees    = findViewById(R.id.txtDonnees);

        tuileExactitude = findViewById(R.id.tuileExactitude);
        tuilePrecision  = findViewById(R.id.tuilePrecision);
        tuileRappel     = findViewById(R.id.tuileRappel);
        tuileF1         = findViewById(R.id.tuileF1);

        modeleDeSecours = ModeleLocal.lire(getApplicationContext());

        viewModel = new ViewModelProvider(this).get(ModeleViewModel.class);
        observerModele();

        findViewById(R.id.btnRetour).setOnClickListener(v -> finish());
        btnReessayer.setOnClickListener(v -> viewModel.chargerModele(modeleDeSecours));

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
            txtBanniere.setText(getString(R.string.modele_cache_banniere_detail_format,
                    getString(R.string.modele_cache_banniere), message));
        });
    }

    private void afficherChargement() {
        progressModele.setVisibility(View.VISIBLE);
        masquerContenu();
        txtErreurModele.setVisibility(View.GONE);
        btnReessayer.setVisibility(View.GONE);
    }

    private void afficherMetriques(InfosModele infos) {
        progressModele.setVisibility(View.GONE);
        txtErreurModele.setVisibility(View.GONE);
        btnReessayer.setVisibility(View.GONE);

        if (infos == null) {
            return;
        }

        // En-tête : algorithme retenu + date d'entraînement.
        txtAlgorithme.setText(getString(R.string.modele_algorithme_format,
                infos.getAlgorithme() == null ? "—" : infos.getAlgorithme()));
        txtDate.setText(getString(R.string.modele_date_format,
                infos.getDateEntrainement() == null ? "—" : infos.getDateEntrainement()));
        txtDonnees.setVisibility(View.VISIBLE);
        txtDonnees.setText(getString(R.string.modele_donnees_format,
                infos.getNbEntrainement(), infos.getNbTest()));

        // Les tuiles ont été masquées par masquerContenu() pendant le chargement :
        // il faut les réafficher, sinon la grille 2x2 reste invisible (GONE).
        for (View t : new View[]{tuileExactitude, tuilePrecision, tuileRappel, tuileF1}) {
            if (t != null) {
                t.setVisibility(View.VISIBLE);
            }
        }

        // Grille 2×2 : remplir chaque tuile (valeur + libellé + aide + barre).
        remplirTuile(tuileExactitude, getString(R.string.modele_exactitude_format,
                pourcentage(infos.getExactitude())), getString(R.string.modele_libelle_exactitude),
                getString(R.string.modele_aide_exactitude),
                infos.getExactitude());
        remplirTuile(tuilePrecision, getString(R.string.modele_precision_format,
                pourcentage(infos.getPrecisionSpam())), getString(R.string.modele_libelle_precision),
                getString(R.string.modele_aide_precision),
                infos.getPrecisionSpam());
        remplirTuile(tuileRappel, getString(R.string.modele_rappel_format,
                pourcentage(infos.getRappelSpam())), getString(R.string.modele_libelle_rappel),
                getString(R.string.modele_aide_rappel),
                infos.getRappelSpam());
        remplirTuile(tuileF1, getString(R.string.modele_f1_format,
                pourcentage(infos.getF1Spam())), getString(R.string.modele_libelle_f1),
                getString(R.string.modele_aide_f1),
                infos.getF1Spam());
    }

    /**
     * Remplit une tuile de métrique : valeur en grand, libellé, aide et niveau
     * de la {@link LinearProgressIndicator} (valeur proportionnelle en 0-100).
     */
    private void remplirTuile(View tuile, String valeur, String libelle, String aide, double proportion) {
        TextView tvValeur   = tuile.findViewById(R.id.tvValeur);
        TextView tvLibelle  = tuile.findViewById(R.id.tvLibelle);
        TextView tvAide     = tuile.findViewById(R.id.tvAide);
        LinearProgressIndicator barre = tuile.findViewById(R.id.barre);

        tvValeur.setText(valeur);
        tvLibelle.setText(libelle);
        tvAide.setText(aide);

        int niveau = (int) Math.round(Math.max(0.0, Math.min(1.0, proportion)) * 100);
        barre.setProgress(niveau, true);
    }

    private void afficherErreur(String message) {
        progressModele.setVisibility(View.GONE);
        masquerContenu();
        txtBanniere.setVisibility(View.GONE);

        txtErreurModele.setText(getString(R.string.modele_erreur_format,
                message == null || message.isEmpty()
                        ? getString(R.string.erreur_generique)
                        : message));
        txtErreurModele.setVisibility(View.VISIBLE);
        btnReessayer.setVisibility(View.VISIBLE);
    }

    /** Masque l'en-tête de métriques et les 4 tuiles (états chargement / erreur). */
    private void masquerContenu() {
        txtDonnees.setVisibility(View.GONE);
        txtAlgorithme.setText("");
        txtDate.setText("");
        for (View t : new View[]{tuileExactitude, tuilePrecision, tuileRappel, tuileF1}) {
            if (t != null) {
                t.setVisibility(View.GONE);
            }
        }
    }

    /** Formate une proportion (0,9874) en pourcentage français (« 98,74 % »). */
    private String pourcentage(double valeur) {
        return String.format(Locale.FRANCE, "%.2f %%", valeur * 100);
    }
}

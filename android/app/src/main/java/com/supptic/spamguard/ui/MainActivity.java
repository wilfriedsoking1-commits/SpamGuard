package com.supptic.spamguard.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.supptic.spamguard.R;
import com.supptic.spamguard.data.AnalyseRepository;
import com.supptic.spamguard.data.Resultat;
import com.supptic.spamguard.model.EtatServeur;
import com.supptic.spamguard.model.ReponseAnalyse;
import com.supptic.spamguard.network.RetrofitClient;
import com.supptic.spamguard.viewmodel.AnalyseViewModel;

/**
 * Écran d'analyse (Étape 4, conforme Partie 3).
 *
 * <p>L'activité fait l'affichage : elle observe les {@link Resultat} exposés par
 * le {@link AnalyseViewModel}. Elle ajoute :
 * <ul>
 *   <li>un {@link MaterialToolbar} avec le menu d'action (Historique / Modèle) ;</li>
 *   <li>un bouton <b>Coller</b> via {@link ClipboardManager} ;</li>
 *   <li>deux <b>chips-exemples</b> (arnaqué / légitime) ;</li>
 *   <li>une {@link Snackbar} avec l'action « Réessayer » en cas d'erreur réseau ;</li>
 *   <li>l'animation d'apparition de la carte de résultat (alpha + translationY
 *       + défilement fluide).</li>
 * </ul>
 * Le compteur « n/1000 » est assuré côté XML par {@code app:counterEnabled}.
 */
public class MainActivity extends AppCompatActivity {

    /** SMS d'exemple « arnaque » (chip chipArnaque). */
    private static final String SMS_ARNAGUE =
            "Félicitations ! Vous avez gagné 500 000 FCFA. Cliquez vite sur "
                    + "http://bit.ly/gain-rapide pour réclamer votre prix.";

    /** SMS d'exemple légitime (chip chipNormal). */
    private static final String SMS_NORMAL =
            "Salut ! As-tu 5 minutes pour qu'on déjeune ensemble vers midi ?";

    private AnalyseViewModel viewModel;

    private TextInputEditText edtSms;
    private Button btnAnalyser;
    private ProgressBar progressBar;
    private TextView txtChargement;
    private LinearLayout carteResultat;
    private TextView txtPastille;
    private TextView txtResult;
    private TextView txtScore;
    private TextView txtErreur;
    private TextView tvTempsReponse;
    private Chip chipServeur;
    private ScrollView scrollAnalyse;

    /** Début (elapsedRealtime) de la dernière analyse — chronométrage Bonus 1. */
    private long debutAnalyseMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analyse);

        edtSms       = findViewById(R.id.edtSms);
        btnAnalyser  = findViewById(R.id.btnAnalyser);
        progressBar  = findViewById(R.id.progressBar);
        txtChargement = findViewById(R.id.txtChargement);
        carteResultat = findViewById(R.id.carteResultat);
        txtPastille  = findViewById(R.id.txtPastille);
        txtResult    = findViewById(R.id.txtResult);
        txtScore     = findViewById(R.id.txtScore);
        txtErreur    = findViewById(R.id.txtErreur);
        tvTempsReponse = findViewById(R.id.tvTempsReponse);
        chipServeur  = findViewById(R.id.chipServeur);
        scrollAnalyse = findViewById(R.id.scrollAnalyse);

        viewModel = new ViewModelProvider(this).get(AnalyseViewModel.class);
        observerResultat();

        // Barre d'action (Étape 4) : menu Historique / Modèle (Étape 6.5, point 3).
        // Pas de setSupportActionBar() : le thème est NoActionBar et le menu est
        // porté directement par la MaterialToolbar (app:menu) ; déléguer à
        // AppCompat viderait ce menu XML.
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setOnMenuItemClickListener(this::onToolbarMenuItemSelected);
        majTitreActionServeur();

        // Bouton Analyser.
        btnAnalyser.setOnClickListener(v ->
                lancerAnalyse(edtSms.getText().toString()));

        // Pastille d'état du serveur (Partie C) : clic = nouvelle vérification.
        chipServeur.setOnClickListener(v -> viewModel.verifierServeur());
        observerEtatServeur();

        // Bouton Coller (ClipboardManager) : insère le contenu du presse-papiers.
        Chip btnColler = findViewById(R.id.btnColler);
        btnColler.setOnClickListener(v -> collerDepuisPressePapiers());

        // 2 chips-exemples (Partie 3 §4).
        Chip chipArnaque = findViewById(R.id.chipArnaque);
        Chip chipNormal = findViewById(R.id.chipNormal);
        chipArnaque.setOnClickListener(v -> chargerExemple(SMS_ARNAGUE));
        chipNormal.setOnClickListener(v -> chargerExemple(SMS_NORMAL));

        // Boutons d'accès Historique / Modèle (complément du menu d'action).
        Button btnHistorique = findViewById(R.id.btnHistorique);
        Button btnModele = findViewById(R.id.btnModele);
        btnHistorique.setOnClickListener(v ->
                startActivity(new Intent(this, HistoriqueActivity.class)));
        btnModele.setOnClickListener(v ->
                startActivity(new Intent(this, ModeleActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        majTitreActionServeur();
        viewModel.verifierServeur();
    }

    /** Lance une analyse en démarrant le chronomètre (Bonus 1). */
    private void lancerAnalyse(String texte) {
        debutAnalyseMs = SystemClock.elapsedRealtime();
        viewModel.analyser(texte);
    }

    /** Affiche l'état du serveur dans la pastille (Partie C). */
    private void observerEtatServeur() {
        viewModel.getEtatServeur().observe(this, etat -> {
            if (etat == null) {
                return;
            }
            switch (etat.getEtat()) {
                case CHARGEMENT:
                    afficherChipServeur(R.string.chip_verification,
                            R.color.on_primary_20, R.color.primary);
                    break;
                case SUCCES:
                    EtatServeur donnees = etat.getDonnees();
                    if (donnees != null && "ok".equalsIgnoreCase(donnees.getStatut())) {
                        afficherChipServeur(R.string.chip_serveur_en_ligne,
                                R.color.safe, R.color.text_on_primary);
                    } else {
                        afficherChipServeur(R.string.chip_serveur_hors_ligne,
                                R.color.danger, R.color.text_on_primary);
                    }
                    break;
                case ERREUR:
                default:
                    afficherChipServeur(R.string.chip_serveur_hors_ligne,
                            R.color.danger, R.color.text_on_primary);
                    break;
            }
        });
    }

    private void afficherChipServeur(int texte, int couleurFond, int couleurTexte) {
        chipServeur.setText(texte);
        chipServeur.setChipBackgroundColorResource(couleurFond);
        chipServeur.setTextColor(ContextCompat.getColor(this, couleurTexte));
    }

    /**
     * Bascule serveur hébergé ↔ local (Bonus 2) : mémorise le choix,
     * reconstruit Retrofit, confirme visuellement et relance la vérification.
     */
    private void basculerServeur() {
        boolean modeLocal = !RetrofitClient.isModeLocal(this);
        RetrofitClient.setModeLocal(this, modeLocal);
        AnalyseRepository.getInstance().rafraichirApi();

        Snackbar.make(findViewById(R.id.toolbar),
                modeLocal ? R.string.snack_mode_local : R.string.snack_mode_heberge,
                Snackbar.LENGTH_LONG).show();

        majTitreActionServeur();
        viewModel.verifierServeur();
    }

    /** Le libellé du menu indique le serveur vers lequel on bascule. */
    private void majTitreActionServeur() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        MenuItem action = toolbar.getMenu().findItem(R.id.action_serveur);
        if (action != null) {
            action.setTitle(RetrofitClient.isModeLocal(this)
                    ? R.string.menu_serveur_local : R.string.menu_serveur_heberge);
        }
    }

    /** Charge un exemple dans la zone de saisie (chips / bouton démo). */
    private void chargerExemple(String sms) {
        edtSms.setText(sms);
        edtSms.setSelection(edtSms.getText().length());
    }

    /** Insère le contenu du presse-papiers système dans la zone de saisie. */
    private void collerDepuisPressePapiers() {
        ClipboardManager cm =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) {
            return;
        }
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            return;
        }
        CharSequence texte = clip.getItemAt(0).getText();
        if (texte != null) {
            edtSms.setText(texte);
            edtSms.setSelection(edtSms.getText() == null ? 0 : edtSms.getText().length());
        }
    }

    /**
     * Gestion du menu d'action de la {@link MaterialToolbar} (point de fusion 6.5-3) :
     * {@code action_historique} puis {@code action_modele}.
     */
    private boolean onToolbarMenuItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_historique) {
            startActivity(new Intent(this, HistoriqueActivity.class));
            return true;
        }
        if (id == R.id.action_modele) {
            startActivity(new Intent(this, ModeleActivity.class));
            return true;
        }
        if (id == R.id.action_serveur) {
            basculerServeur();
            return true;
        }
        return false;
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
        tvTempsReponse.setVisibility(View.GONE);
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

        boolean spam = reponse.isSpam();
        int couleur = ContextCompat.getColor(this,
                spam ? R.color.spam_red : R.color.ham_green);

        txtResult.setText(spam ? R.string.res_spam : R.string.res_ham);
        txtResult.setTextColor(couleur);

        int probabiliteSpam = reponse.getConfiance();
        int confiance = spam ? probabiliteSpam : 100 - probabiliteSpam;
        txtPastille.setText(getString(R.string.res_pourcentage_format, confiance));
        Drawable fond = txtPastille.getBackground();
        if (fond != null) {
            fond.mutate().setTint(couleur);
        }

        String label = reponse.getLabel() == null ? "—" : reponse.getLabel();
        txtScore.setText(getString(R.string.res_score_format, probabiliteSpam, label));

        // Chronométrage de l'appel /api/analyser (Bonus 1).
        if (debutAnalyseMs > 0) {
            long dureeMs = SystemClock.elapsedRealtime() - debutAnalyseMs;
            debutAnalyseMs = 0;
            tvTempsReponse.setText(getString(R.string.temps_reponse_format, dureeMs));
            tvTempsReponse.setVisibility(View.VISIBLE);
        }

        // Animation d'apparition de la carte : alpha 0→1, translationY 48→0 (350 ms),
        // puis défilement fluide vers la carte (Partie 3 §4).
        animerCarteResultat();
    }

    /**
     * Anime l'apparition de la carte de résultat puis fait défiler l'écran
     * pour la rendre visible (comportement « reveal » de la Partie 3).
     */
    private void animerCarteResultat() {
        carteResultat.setVisibility(View.VISIBLE);

        carteResultat.setAlpha(0f);
        carteResultat.setTranslationY(48f);
        carteResultat.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(350L)
                .setListener(null)
                .start();

        // Défilement fluide vers la carte.
        if (scrollAnalyse != null) {
            int offset = carteResultat.getTop() - scrollAnalyse.getPaddingTop();
            scrollAnalyse.smoothScrollBy(0, Math.max(0, offset));
        }
    }

    private void afficherErreur(String message) {
        progressBar.setVisibility(View.GONE);
        txtChargement.setVisibility(View.GONE);
        carteResultat.setVisibility(View.GONE);
        tvTempsReponse.setVisibility(View.GONE);
        debutAnalyseMs = 0;
        btnAnalyser.setEnabled(true);

        String texteErreur = message == null || message.isEmpty()
                ? getString(R.string.erreur_generique)
                : message;
        txtErreur.setText(texteErreur);
        txtErreur.setVisibility(View.VISIBLE);

        // Snackbar avec l'action « Réessayer » (relance la dernière analyse).
        // Ancré sur la vue racine (la carte de résultat est masquée en erreur).
        Snackbar snackbar = Snackbar.make(
                findViewById(R.id.toolbar),
                texteErreur,
                Snackbar.LENGTH_LONG);
        snackbar.setAction(R.string.action_reessayer, v -> {
            String sms = edtSms.getText().toString();
            if (!sms.isEmpty()) {
                lancerAnalyse(sms);
            }
        });
        snackbar.show();
    }

    private void afficherVide() {
        progressBar.setVisibility(View.GONE);
        txtChargement.setVisibility(View.GONE);
        carteResultat.setVisibility(View.GONE);
        txtErreur.setVisibility(View.GONE);
        tvTempsReponse.setVisibility(View.GONE);
        btnAnalyser.setEnabled(true);
    }
}

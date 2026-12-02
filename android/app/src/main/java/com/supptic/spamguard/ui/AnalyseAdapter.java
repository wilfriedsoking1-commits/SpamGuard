package com.supptic.spamguard.ui;

import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.supptic.spamguard.R;
import com.supptic.spamguard.model.Analyse;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Adaptateur de l'écran Historique (Étape 5).
 *
 * <p>Il reçoit la liste des {@link Analyse} conservée par le dépôt et crée une
 * ligne {@code item_analyse.xml} par analyse, la plus récente en premier.</p>
 */
public class AnalyseAdapter extends RecyclerView.Adapter<AnalyseAdapter.AnalyseViewHolder> {

    private static final String FORMAT_DATE = "dd/MM/yyyy HH:mm";

    private final List<Analyse> analyses = new ArrayList<>();
    private final SimpleDateFormat formatDate =
            new SimpleDateFormat(FORMAT_DATE, Locale.FRANCE);

    /** Remplace le contenu de la liste affichée. */
    public void setAnalyses(List<Analyse> nouvelles) {
        analyses.clear();
        if (nouvelles != null) {
            analyses.addAll(nouvelles);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AnalyseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vue = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_analyse, parent, false);
        return new AnalyseViewHolder(vue);
    }

    @Override
    public void onBindViewHolder(@NonNull AnalyseViewHolder holder, int position) {
        Analyse analyse = analyses.get(position);
        holder.bind(analyse, formatDate);
    }

    @Override
    public int getItemCount() {
        return analyses.size();
    }

    /** Une ligne de l'historique. */
    static class AnalyseViewHolder extends RecyclerView.ViewHolder {

        private final TextView txtTexte;
        private final TextView txtBadge;
        private final TextView txtScore;
        private final TextView txtDate;

        AnalyseViewHolder(@NonNull View itemView) {
            super(itemView);
            txtTexte = itemView.findViewById(R.id.txtTexte);
            txtBadge = itemView.findViewById(R.id.txtBadge);
            txtScore = itemView.findViewById(R.id.txtScore);
            txtDate = itemView.findViewById(R.id.txtDate);
        }

        void bind(Analyse analyse, SimpleDateFormat formatDate) {
            txtTexte.setText(analyse.getTexte());

            boolean spam = analyse.isSpam();
            String label = analyse.getLabel();
            txtBadge.setText(label == null || label.isEmpty()
                    ? (spam ? "spam" : "ham")
                    : label.toUpperCase(Locale.FRANCE));

            int couleur = ContextCompat.getColor(itemView.getContext(),
                    spam ? R.color.spam_red : R.color.ham_green);

            Drawable fond = txtBadge.getBackground();
            if (fond != null) {
                fond.mutate().setTint(couleur);
            }

            // Même convention que l'écran Analyse : la pastille indique la
            // confiance de la classe prédite. Afficher la probabilité de spam
            // brute donnerait « 1 % » sur un ham, alors que la décision est sûre.
            int probabiliteSpam = analyse.getConfiance();
            int confiance = spam ? probabiliteSpam : 100 - probabiliteSpam;
            txtScore.setText(itemView.getContext()
                    .getString(R.string.res_pourcentage_format, confiance));

            Date date = analyse.getDate();
            txtDate.setText(date == null ? "" : formatDate.format(date));
        }
    }
}

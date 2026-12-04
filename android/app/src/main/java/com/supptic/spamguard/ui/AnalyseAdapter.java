package com.supptic.spamguard.ui;

import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.supptic.spamguard.R;
import com.supptic.spamguard.model.Analyse;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Adaptateur de l'écran Historique (Étape 5 — Développeur A).
 *
 * <p>Utilise {@link ListAdapter} + {@link DiffUtil} pour un diff incrémental
 * efficace (pas de {@code notifyDataSetChanged} global). Le format d'heure
 * est {@code HH:mm} conforme à la Partie 3 du TD.</p>
 */
public class AnalyseAdapter extends ListAdapter<Analyse, AnalyseAdapter.AnalyseViewHolder> {

    /** Format d'heure exigé par la Partie 3 du TD : HH:mm. */
    private static final String FORMAT_HEURE = "HH:mm";

    private final SimpleDateFormat formatHeure =
            new SimpleDateFormat(FORMAT_HEURE, Locale.FRANCE);

    public AnalyseAdapter() {
        super(DIFF_CALLBACK);
    }

    /** Comparaison déterministe pour DiffUtil (identité par horodatage + texte). */
    private static final DiffUtil.ItemCallback<Analyse> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Analyse>() {
                @Override
                public boolean areItemsTheSame(@NonNull Analyse oldItem,
                                                @NonNull Analyse newItem) {
                    return oldItem.getHorodatage() == newItem.getHorodatage()
                            && oldItem.getTexte().equals(newItem.getTexte());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Analyse oldItem,
                                                   @NonNull Analyse newItem) {
                    return oldItem.isSpam() == newItem.isSpam()
                            && oldItem.getProbabiliteSpam() == newItem.getProbabiliteSpam()
                            && oldItem.getLabel().equals(newItem.getLabel());
                }
            };

    @NonNull
    @Override
    public AnalyseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vue = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_analyse, parent, false);
        return new AnalyseViewHolder(vue);
    }

    @Override
    public void onBindViewHolder(@NonNull AnalyseViewHolder holder, int position) {
        holder.bind(getItem(position));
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
            txtDate  = itemView.findViewById(R.id.txtDate);
        }

        void bind(Analyse analyse) {
            txtTexte.setText(analyse.getTexte());

            boolean spam = analyse.isSpam();
            String label = analyse.getLabel();
            txtBadge.setText(label == null || label.isEmpty()
                    ? (spam ? "SPAM" : "HAM")
                    : label.toUpperCase(Locale.FRANCE));

            int couleur = ContextCompat.getColor(itemView.getContext(),
                    spam ? R.color.spam_red : R.color.ham_green);
            Drawable fond = txtBadge.getBackground();
            if (fond != null) {
                fond.mutate().setTint(couleur);
            }

            int probabiliteSpam = analyse.getConfiance();
            int confiance = spam ? probabiliteSpam : 100 - probabiliteSpam;
            txtScore.setText(itemView.getContext()
                    .getString(R.string.res_pourcentage_format, confiance));

            Date date = analyse.getDate();
            txtDate.setText(date == null ? "" : new SimpleDateFormat(FORMAT_HEURE, Locale.FRANCE).format(date));
        }
    }
}

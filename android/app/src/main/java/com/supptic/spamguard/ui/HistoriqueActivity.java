package com.supptic.spamguard.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.supptic.spamguard.R;
import com.supptic.spamguard.model.Analyse;
import com.supptic.spamguard.viewmodel.AnalyseViewModel;

import java.util.List;

/**
 * Écran Historique (Étape 5).
 *
 * <p>Il réutilise le {@link AnalyseViewModel} existant : l'historique est
 * conservé par le dépôt (singleton), donc il est déjà rempli par les analyses
 * faites sur l'écran principal.</p>
 */
public class HistoriqueActivity extends AppCompatActivity {

    private AnalyseAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historique);

        RecyclerView recyclerView = findViewById(R.id.recyclerHistorique);
        TextView txtVide = findViewById(R.id.txtHistoriqueVide);

        adapter = new AnalyseAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        AnalyseViewModel viewModel = new ViewModelProvider(this).get(AnalyseViewModel.class);
        viewModel.getHistorique().observe(this, analyses -> {
            adapter.setAnalyses(analyses);

            boolean vide = analyses == null || analyses.isEmpty();
            txtVide.setVisibility(vide ? View.VISIBLE : View.GONE);
            recyclerView.setVisibility(vide ? View.GONE : View.VISIBLE);

            if (!vide) {
                recyclerView.scrollToPosition(0);
            }
        });

        findViewById(R.id.btnRetour).setOnClickListener(v -> finish());

        // Résumé dans le journal, utile pendant la mise au point.
        List<Analyse> dejaConnues = viewModel.getHistorique().getValue();
        if (dejaConnues != null) {
            adapter.setAnalyses(dejaConnues);
        }
    }
}

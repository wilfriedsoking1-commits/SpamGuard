package com.supptic.spamguard.ui;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.supptic.spamguard.R;
import com.supptic.spamguard.model.Analyse;
import com.supptic.spamguard.viewmodel.AnalyseViewModel;

import java.util.Collections;
import java.util.List;

/**
 * Écran Historique (Étape 5 — Développeur A).
 *
 * <p>Consulte l'historique des analyses SMS, alimenté par le {@link AnalyseViewModel}
 * partagé avec l'écran Analyse (repository singleton + persistance SQLite).
 * Menu : bouton « Vider » (action_vider) pour supprimer l'historique durablement.</p>
 */
public class HistoriqueActivity extends AppCompatActivity {

    private AnalyseAdapter adapter;
    private AnalyseViewModel viewModel;
    private TextView txtVide;
    private RecyclerView recycler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historique);

        txtVide   = findViewById(R.id.txtHistoriqueVide);
        recycler  = findViewById(R.id.recyclerHistorique);

        adapter = new AnalyseAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(AnalyseViewModel.class);
        viewModel.getHistorique().observe(this, this::afficher);

        findViewById(R.id.btnRetour).setOnClickListener(v -> finish());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_historique, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_vider) {
            viewModel.viderHistorique();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void afficher(List<Analyse> analyses) {
        List<Analyse> liste = (analyses != null) ? analyses : Collections.emptyList();
        adapter.submitList(liste);

        boolean vide = liste.isEmpty();
        txtVide.setVisibility(vide ? View.VISIBLE : View.GONE);
        recycler.setVisibility(vide ? View.GONE : View.VISIBLE);
        if (!vide) {
            recycler.scrollToPosition(0);
        }
    }
}

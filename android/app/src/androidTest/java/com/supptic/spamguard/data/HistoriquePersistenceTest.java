package com.supptic.spamguard.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.supptic.spamguard.model.Analyse;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Tests instrumentés de la persistance SQLite de l'historique.
 *
 * <p>Chaque test utilise une base fichier isolée, supprimée au nettoyage :
 * c'est le seul moyen fiable de tester {@link HistoriqueDbHelper} avec le
 * cycle de vie réel de {@code SQLiteOpenHelper}. Le nom spécial
 * {@code ":memory:"} ne crée pas une base mémoire avec SQLiteOpenHelper sur
 * Android.</p>
 */
@RunWith(AndroidJUnit4.class)
public class HistoriquePersistenceTest {

    private Context context;
    private String nomBase;
    private HistoriqueDbHelper helper;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        nomBase = "spamguard_test_" + System.nanoTime() + ".db";
        context.deleteDatabase(nomBase);
        helper = new HistoriqueDbHelper(context, nomBase);
    }

    @After
    public void tearDown() {
        if (helper != null) {
            helper.close();
            helper = null;
        }
        if (nomBase != null) {
            context.deleteDatabase(nomBase);
        }
    }

    @Test
    public void baseNeuve_retourneHistoriqueVide() {
        assertTrue(helper.toutLire().isEmpty());
        assertEquals(0, helper.compter());
    }

    @Test
    public void analyseInseree_retrouveeAvecCinqChamps() {
        Analyse a = new Analyse("SMS test", true, "spam", 0.99, 123456789L);
        helper.inserer(a);

        List<Analyse> lus = helper.toutLire();
        assertEquals(1, lus.size());
        Analyse lu = lus.get(0);
        assertEquals("SMS test", lu.getTexte());
        assertTrue(lu.isSpam());
        assertEquals("spam", lu.getLabel());
        assertEquals(0.99, lu.getProbabiliteSpam(), 1e-9);
        assertEquals(123456789L, lu.getHorodatage());
    }

    @Test
    public void labelNull_conserveLeHamEtLInformationAbsente() {
        helper.inserer(new Analyse("sans label", false, null, 0.1, 10L));

        List<Analyse> lus = helper.toutLire();
        assertEquals(1, lus.size());
        assertNull(lus.get(0).getLabel());
        assertEquals(0.1, lus.get(0).getProbabiliteSpam(), 1e-9);
    }

    @Test
    public void plusieursAnalyses_ordreChronologiqueDecroissant() {
        helper.inserer(new Analyse("a", false, "ham", 0.1, 1000L));
        helper.inserer(new Analyse("b", true, "spam", 0.9, 2000L));
        helper.inserer(new Analyse("c", false, "ham", 0.2, 3000L));

        List<Analyse> lus = helper.toutLire();
        assertEquals(3, lus.size());
        assertEquals(3000L, lus.get(0).getHorodatage());
        assertEquals(2000L, lus.get(1).getHorodatage());
        assertEquals(1000L, lus.get(2).getHorodatage());
    }

    @Test
    public void memeHorodatage_ordreDeterministeParIdentifiant() {
        helper.inserer(new Analyse("premier", false, "ham", 0.1, 5000L));
        helper.inserer(new Analyse("deuxieme", true, "spam", 0.9, 5000L));
        helper.inserer(new Analyse("troisieme", false, "ham", 0.2, 5000L));

        List<Analyse> lus = helper.toutLire();
        assertEquals(3, lus.size());
        // Les identifiants les plus récents (donc les insertions les plus
        // récentes) passent en premier, même horodatage ou non.
        assertEquals("troisieme", lus.get(0).getTexte());
        assertEquals("deuxieme", lus.get(1).getTexte());
        assertEquals("premier", lus.get(2).getTexte());
    }

    @Test
    public void suppression_videReelementLaBase() {
        helper.inserer(new Analyse("x", true, "spam", 0.5, 1L));
        helper.toutSupprimer();
        assertTrue(helper.toutLire().isEmpty());
        assertEquals(0, helper.compter());
    }

    @Test
    public void recreationHelper_conserveLesAnalyses() {
        helper.inserer(new Analyse("persistant", true, "spam", 0.8, 42L));
        helper.close();

        HistoriqueDbHelper h2 = new HistoriqueDbHelper(context, nomBase);
        try {
            List<Analyse> lus = h2.toutLire();
            assertEquals(1, lus.size());
            assertEquals("persistant", lus.get(0).getTexte());
            assertEquals(0.8, lus.get(0).getProbabiliteSpam(), 1e-9);
        } finally {
            h2.close();
        }
    }

    @Test
    public void migrationVersion1_conserveLesDonneesExistantes() {
        // Prépare une base au schéma v1 (sans l'index composite).
        SQLiteDatabase v1 = context.openOrCreateDatabase(nomBase, Context.MODE_PRIVATE, null);
        v1.execSQL(
                "CREATE TABLE historique (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "texte TEXT NOT NULL, " +
                        "spam INTEGER NOT NULL, " +
                        "label TEXT, " +
                        "probabilite REAL NOT NULL, " +
                        "horodatage INTEGER NOT NULL)"
        );
        ContentValues values = new ContentValues();
        values.put("texte", "analyse v1");
        values.put("spam", 1);
        values.put("label", "spam");
        values.put("probabilite", 0.75);
        values.put("horodatage", 123L);
        v1.insertOrThrow("historique", null, values);
        v1.setVersion(1);
        v1.close();

        // L'ouverture par le helper v2 déclenche onUpgrade (migration additive).
        List<Analyse> lus = helper.toutLire();
        assertEquals(1, lus.size());
        assertEquals("analyse v1", lus.get(0).getTexte());
        assertEquals(0.75, lus.get(0).getProbabiliteSpam(), 1e-9);
        assertEquals(2, helper.getReadableDatabase().getVersion());
    }
}

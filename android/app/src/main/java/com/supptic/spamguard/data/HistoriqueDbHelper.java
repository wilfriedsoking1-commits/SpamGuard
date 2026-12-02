package com.supptic.spamguard.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.supptic.spamguard.model.Analyse;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper SQLite pour la persistance locale de l'historique des analyses.
 *
 * <p>Table {@code historique} : {@code id}, {@code texte}, {@code spam},
 * {@code label}, {@code probabilite}, {@code horodatage}. Le mapping entre
 * SQLite et {@link Analyse} est réalisé ici, sans modifier {@code Analyse}.</p>
 *
 * <p>L'ordre de lecture est déterministe : horodatage décroissant, puis
 * identifiant décroissant. Deux analyses enregistrées dans la même
 * milliseconde restent donc ordonnées de la plus récente à la plus ancienne.</p>
 */
public class HistoriqueDbHelper extends SQLiteOpenHelper {

    public static final String NOM_BASE = "spamguard_historique.db";

    /**
     * Version 2 : ajout de l'index composite (horodatage, id) pour rendre le
     * tri déterministe performant. Migration strictement additive, aucune
     * donnée n'est supprimée.
     */
    public static final int VERSION_BASE = 2;

    public static final String TABLE = "historique";
    public static final String COL_ID = "id";
    public static final String COL_TEXTE = "texte";
    public static final String COL_SPAM = "spam";
    public static final String COL_LABEL = "label";
    public static final String COL_PROBABILITE = "probabilite";
    public static final String COL_HORODATAGE = "horodatage";

    private static final String SQL_CREATE =
            "CREATE TABLE " + TABLE + " (" +
                    COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COL_TEXTE + " TEXT NOT NULL, " +
                    COL_SPAM + " INTEGER NOT NULL, " +
                    COL_LABEL + " TEXT, " +
                    COL_PROBABILITE + " REAL NOT NULL, " +
                    COL_HORODATAGE + " INTEGER NOT NULL" +
                    ")";

    private static final String SQL_INDEX =
            "CREATE INDEX IF NOT EXISTS idx_hist_horodatage_id ON " + TABLE +
                    "(" + COL_HORODATAGE + " DESC, " + COL_ID + " DESC)";

    public HistoriqueDbHelper(Context context) {
        this(context, NOM_BASE);
    }

    /** Constructeur permettant un nom de base différent (tests, base isolée). */
    public HistoriqueDbHelper(Context context, String nomBase) {
        super(context, nomBase, null, VERSION_BASE);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE);
        db.execSQL(SQL_INDEX);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Migration additive uniquement : on ne détruit jamais la table ni les
        // analyses déjà enregistrées. Toute future colonne devra être ajoutée
        // via ALTER TABLE dans un nouveau palier de version.
        if (oldVersion < 2) {
            db.execSQL(SQL_INDEX);
        }
    }

    /** Insère une analyse et lève en cas d'erreur d'écriture. */
    public void inserer(Analyse analyse) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_TEXTE, analyse.getTexte());
        values.put(COL_SPAM, analyse.isSpam() ? 1 : 0);
        values.put(COL_LABEL, analyse.getLabel());
        values.put(COL_PROBABILITE, analyse.getProbabiliteSpam());
        values.put(COL_HORODATAGE, analyse.getHorodatage());
        db.insertOrThrow(TABLE, null, values);
    }

    /**
     * Lit toutes les analyses, de la plus récente à la plus ancienne.
     *
     * <p>Le second critère {@code id DESC} garantit un ordre stable lorsque
     * plusieurs analyses partagent le même horodatage.</p>
     */
    public List<Analyse> toutLire() {
        List<Analyse> resultat = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE,
                null,
                null,
                null,
                null,
                null,
                COL_HORODATAGE + " DESC, " + COL_ID + " DESC"
        );
        try {
            while (cursor.moveToNext()) {
                resultat.add(fromCursor(cursor));
            }
        } finally {
            cursor.close();
        }
        return resultat;
    }

    /** Supprime toutes les analyses et lève en cas d'échec d'écriture. */
    public void toutSupprimer() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE, null, null);
    }

    /** Compte les enregistrements. */
    public int compter() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE, null);
        try {
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
            return 0;
        } finally {
            cursor.close();
        }
    }

    /** Mapping Cursor -> Analyse (testable). */
    public static Analyse fromCursor(Cursor cursor) {
        String texte = cursor.getString(cursor.getColumnIndexOrThrow(COL_TEXTE));
        boolean spam = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SPAM)) != 0;
        String label = cursor.getString(cursor.getColumnIndexOrThrow(COL_LABEL));
        double proba = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_PROBABILITE));
        long horodatage = cursor.getLong(cursor.getColumnIndexOrThrow(COL_HORODATAGE));
        return new Analyse(texte, spam, label, proba, horodatage);
    }
}

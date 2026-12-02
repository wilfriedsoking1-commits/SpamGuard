"""SpamGuard — Étape 1 : Entraînement du classifieur SMS (binôme ITT3-IR).

Pipeline strict du TP (Partie 1) :
    1. Chargement du dataset UCI (TSV, tab-séparé) via pandas.
    2. Découpage train/test (80/20, stratifié, seed=42).
    3. Comparaison de DEUX modèles candidats exacts :
         - "Naive Bayes"            : TF-IDF + MultinomialNB(alpha=0.1)
         - "Régression logistique"  : TF-IDF + LogisticRegression(max_iter=1000,
                                            class_weight="balanced")
    4. Sélection du meilleur modèle (meilleur F1 de la classe spam ;
       départage déterministe par ordre d'insertion en cas d'égalité).
    5. Persistance :
         - ml/modele/spam_model.joblib  : SEULEMENT le Pipeline gagnant (Pipeline brut).
         - ml/modele/metrics.json       : JSON PLAT, 8 clés exactes :
              algorithme, exactitude, precision_spam, rappel_spam, f1_spam,
              nb_entrainement, nb_test, date_entrainement

Exécution :
    python ml/train.py
    python ml/train.py --algorithme "Naive Bayes"   # force un candidat
"""

from __future__ import annotations

import argparse
import csv
import json
import sys
from datetime import datetime
from pathlib import Path

import joblib
import pandas as pd
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    f1_score,
    precision_score,
    recall_score,
)
from sklearn.model_selection import train_test_split
from sklearn.naive_bayes import MultinomialNB
from sklearn.pipeline import Pipeline
from sklearn.feature_extraction.text import TfidfVectorizer

# ---------------------------------------------------------------------------
# Chemins (ancrés à la racine du dépôt, indépendant du CWD d'exécution)
# ---------------------------------------------------------------------------
REPO_ROOT = Path(__file__).resolve().parent.parent
FICHIER_DATA = REPO_ROOT / "ml" / "data" / "SMSSpamCollection"
DOSSIER_MODELE = REPO_ROOT / "ml" / "modele"
MODELE_FILE = "spam_model.joblib"
METRIQUES_FILE = "metrics.json"

# Noms affichés (français) dans metrics.json
NOM_MODELE_NB = "Naive Bayes"
NOM_MODELE_LR = "Régression logistique"


# ---------------------------------------------------------------------------
# 1. Chargement des données (spec exacte du TP)
# ---------------------------------------------------------------------------
def charger_donnees(path: Path = FICHIER_DATA) -> pd.DataFrame:
    """Charge le dataset UCI (TSV : <classe>\t<texte>)."""
    df = pd.read_csv(
        path,
        sep="\t",
        header=None,
        names=["label", "texte"],
        quoting=csv.QUOTE_NONE,
        encoding="utf-8",
    )
    return df


# ---------------------------------------------------------------------------
# 2. Modèles candidats (definitions exactes du TP — 2 modèles, sans RandomForest)
# ---------------------------------------------------------------------------
def construire_modeles() -> dict[str, Pipeline]:
    """Retourne les deux pipelines candidats du TP (TF-IDF 1-2gramme, min_df=2)."""
    tfidf = lambda: TfidfVectorizer(lowercase=True, ngram_range=(1, 2), min_df=2)
    return {
        NOM_MODELE_NB: Pipeline([
            ("tfidf", tfidf()),
            ("clf", MultinomialNB(alpha=0.1)),
        ]),
        NOM_MODELE_LR: Pipeline([
            ("tfidf", tfidf()),
            ("clf", LogisticRegression(max_iter=1000, class_weight="balanced")),
        ]),
    }


# ---------------------------------------------------------------------------
# 3. Entraînement, évaluation et sélection
# ---------------------------------------------------------------------------
def entrainer_choisir(
    df: pd.DataFrame, force: str | None = None, test_size: float = 0.2
) -> tuple[Pipeline, dict, int, int]:
    """Entraîne les candidats, évalue sur la partie test, retourne le gagnant.

    Returns
    : pipeline_gagnant : le Pipeline déjà `fit` (Pipeline brut, pas un dict)
    : metrics : dictionnaire au format plat exact de metrics.json (8 clés)
    : nb_entrainement, nb_test : effectifs du découpage
    """
    # Découpage 80/20 stratifié (spec exacte du TP).
    X_train, X_test, y_train, y_test = train_test_split(
        df["texte"],
        df["label"],
        test_size=test_size,
        random_state=42,
        stratify=df["label"],
    )
    nb_entrainement = int(len(X_train))
    nb_test = int(len(X_test))

    candidats = construire_modeles()
    if force:
        if force not in candidats:
            raise ValueError(f"Algorithme inconnu : {force!r}")
        candidats = {force: candidats[force]}

    meilleurs = None
    meilleurs_mets = None
    meilleure_nom = None
    for nom, pipeline in candidats.items():
        pipeline.fit(X_train, y_train)
        y_pred = pipeline.predict(X_test)
        mets = {
            "exactitude": round(accuracy_score(y_test, y_pred), 4),
            "precision_spam": round(
                precision_score(y_test, y_pred, pos_label="spam", zero_division=0), 4
            ),
            "rappel_spam": round(
                recall_score(y_test, y_pred, pos_label="spam", zero_division=0), 4
            ),
            "f1_spam": round(
                f1_score(y_test, y_pred, pos_label="spam", zero_division=0), 4
            ),
        }
        # Critère de sélection du TP : le MEILLEUR F1 de la classe spam.
        # En cas d'égalité de F1 (arrondi à 4 décimales), départage déterministe
        # par l'ordre des candidats dans le dictionnaire (insertion) :
        # le premier rencontré l'emporte. On ne fait donc qu'un changement
        # strict (>), jamais (>=), pour garantir la déterminisme du gagnant.
        if meilleurs_mets is None or mets["f1_spam"] > meilleurs_mets["f1_spam"]:
            meilleurs, meilleurs_mets, meilleure_nom = pipeline, mets, nom

    assert meilleurs is not None and meilleurs_mets is not None
    if force:
        meilleure_nom = force

    # Format plat exact du TP (8 clés, français).
    metrics = {
        "algorithme": meilleure_nom,
        **meilleurs_mets,
        "nb_entrainement": nb_entrainement,
        "nb_test": nb_test,
        "date_entrainement": datetime.now().strftime("%Y-%m-%d %H:%M"),
    }
    return meilleurs, metrics, nb_entrainement, nb_test


# ---------------------------------------------------------------------------
# 4. Persistance
# ---------------------------------------------------------------------------
def sauver(modeles: dict[str, Pipeline], meilleur: Pipeline, metrics: dict) -> None:
    """Écrit le Pipeline gagnant (seul) et metrics.json (JSON plat exact)."""
    DOSSIER_MODELE.mkdir(parents=True, exist_ok=True)

    # spam_model.joblib : UNIQUEMENT l'objet Pipeline gagnant.
    joblib.dump(meilleur, DOSSIER_MODELE / MODELE_FILE)

    # metrics.json : JSON plat, aucune autre clé que le contrat du TP.
    (DOSSIER_MODELE / METRIQUES_FILE).write_text(
        json.dumps(metrics, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )


# ---------------------------------------------------------------------------
# Point d'entrée
# ---------------------------------------------------------------------------
def main() -> int:
    parser = argparse.ArgumentParser(description="SpamGuard — Étape 1 (TP Partie 1)")
    parser.add_argument(
        "--algorithme",
        choices=[NOM_MODELE_NB, NOM_MODELE_LR],
        default=None,
        help="Forcer un candidat (sinon comparaison des deux).",
    )
    parser.add_argument(
        "--test-size", type=float, default=0.2,
        help="Proportion de test (TP : 0.2).",
    )
    args = parser.parse_args()

    # Robustesse console Windows (cp1252) pour les accents.
    if sys.stdout.encoding and sys.stdout.encoding.lower() != "utf-8":
        try:
            sys.stdout.reconfigure(encoding="utf-8")
        except Exception:
            pass

    print("SpamGuard - Étape 1 : Entraînement du classifieur SMS (TP, 2 modèles)")
    print("=" * 56)

    df = charger_donnees()
    counts = df["label"].value_counts().to_dict()
    print(f"\n[1/3] Dataset : {len(df)} SMS "
          f"(ham={counts.get('ham', 0)}, spam={counts.get('spam', 0)})")

    print("\n[2/3] Entraînement + comparaison (TF-IDF 1-2gramme, test=20 %)")
    meilleur, metrics, nb_train, nb_test = entrainer_choisir(df, args.algorithme, args.test_size)
    print(f"  découpage  : train={nb_train}  test={nb_test}")
    print(f"  modèle     : {metrics['algorithme']}")
    print(f"  exactitude : {metrics['exactitude']:.4f}")
    print(f"  precision  : {metrics['precision_spam']:.4f}")
    print(f"  rappel     : {metrics['rappel_spam']:.4f}")
    print(f"  F1 (spam)  : {metrics['f1_spam']:.4f}")

    print("\n[3/3] Écriture des artefacts dans ml/modele/…")
    sauver(construire_modeles(), meilleur, metrics)
    print(f"  → {MODELE_FILE}  (Pipeline uniquement)")
    print(f"  → {METRIQUES_FILE}  (JSON plat, 8 clés)")

    # Smoke test : rechargement du Pipeline brut + vérification API.
    re = joblib.load(DOSSIER_MODELE / MODELE_FILE)
    assert isinstance(re, Pipeline), "spam_model.joblib doit contenir un Pipeline"
    sample = "WINNER!! You have been selected for a 5000 prize. Text PRIZE to 89575"
    pred = re.predict([sample])[0]
    proba = re.predict_proba([sample])[0].max()
    print(f"\nSmoke test : \"{sample[:40]}...\"")
    print(f"  prediction = {pred}   proba max = {proba:.3f}")
    print(f"  classes_   = {list(re.classes_)}")
    print("\n[OK] Étape 1 terminée.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

"""SpamGuard — Étape 1 : Entraînement du classifieur SMS (binôme ITT3-IR).

Pipeline strict du TP :
    1. Chargement du dataset UCI (TSV, tab-séparé) via pandas.
    2. Découpage train/test (80/20, stratifié, seed=42).
    3. Comparaison de TROIS modèles candidats exacts :
         - "RandomForest"            : TF-IDF + RandomForestClassifier(n_estimators=200, seed=42)
         - "MultinomialNB"           : TF-IDF + MultinomialNB(alpha=0.1)
         - "LogisticRegression"      : TF-IDF + LogisticRegression(max_iter=1000, class_weight="balanced")
    4. Sélection du meilleur modèle par exactitude test (critère du TP).
    5. Persistance :
         - ml/modele/spam_classifier.joblib  : SEULEMENT le Pipeline gagnant (Pipeline brut).
         - ml/modele/metrics.json            : format exact du TP (snake_case, comparaison 3 modèles).

Exécution :
    python ml/train.py
    python ml/train.py --algorithme "RandomForest"   # force un candidat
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
from sklearn.ensemble import RandomForestClassifier
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score
from sklearn.model_selection import train_test_split
from sklearn.naive_bayes import MultinomialNB
from sklearn.pipeline import Pipeline

# ---------------------------------------------------------------------------
# Chemins (ancrés à la racine du dépôt, indépendant du CWD d'exécution)
# ---------------------------------------------------------------------------
REPO_ROOT = Path(__file__).resolve().parent.parent
FICHIER_DATA = REPO_ROOT / "ml" / "data" / "SMSSpamCollection"
DOSSIER_MODELE = REPO_ROOT / "ml" / "modele"
MODELE_FILE = "spam_classifier.joblib"
METRIQUES_FILE = "metrics.json"

# Noms affichés (français) → noms des candidats (correspondent aux clés du doc TP)
NOMS_CANDIDATS = ["RandomForest", "LogisticRegression", "MultinomialNB"]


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
# 2. Modèles candidats (3 pipelines TF-IDF, spec exacte du TP)
# ---------------------------------------------------------------------------
def construire_modeles() -> dict[str, Pipeline]:
    """Retourne les 3 pipelines candidats du TP (TF-IDF 1-2gramme, min_df=2)."""
    tfidf = lambda: TfidfVectorizer(lowercase=True, ngram_range=(1, 2), min_df=2)
    return {
        "RandomForest": Pipeline([
            ("tfidf", tfidf()),
            ("clf", RandomForestClassifier(n_estimators=200, random_state=42)),
        ]),
        "LogisticRegression": Pipeline([
            ("tfidf", tfidf()),
            ("clf", LogisticRegression(max_iter=1000, class_weight="balanced")),
        ]),
        "MultinomialNB": Pipeline([
            ("tfidf", tfidf()),
            ("clf", MultinomialNB(alpha=0.1)),
        ]),
    }


# ---------------------------------------------------------------------------
# 3. Entraînement, évaluation et sélection
# ---------------------------------------------------------------------------
def entrainer_choisir(
    df: pd.DataFrame, force: str | None = None, test_size: float = 0.2
) -> tuple[Pipeline, dict]:
    """Entraîne les 3 candidats, évalue, retourne le gagnant + metrics au format TP.

    Returns
    : pipeline_gagnant : le Pipeline déjà `fit` (Pipeline brut, pas un dict)
    : metrics : dictionnaire au format exact de metrics.json (snake_case, comparison[])
    """
    # Découpage 80/20 stratifié (spec exacte du TP).
    X_train, X_test, y_train, y_test = train_test_split(
        df["texte"],
        df["label"],
        test_size=test_size,
        random_state=42,
        stratify=df["label"],
    )
    nb_train = int(len(X_train))
    nb_test = int(len(X_test))

    candidats = construire_modeles()
    if force:
        if force not in candidats:
            raise ValueError(f"Algorithme inconnu : {force!r}")
        candidats = {force: candidats[force]}

    # Évaluation de chaque candidat sur la partie test.
    comparison: list[dict] = []
    meilleur_pipeline = None
    meilleur_nom = None
    meilleur_test_acc = -1.0
    meilleur_train_acc = -1.0
    for nom in NOMS_CANDIDATS:
        if nom not in candidats:
            continue
        pipeline = candidats[nom]
        pipeline.fit(X_train, y_train)
        y_pred = pipeline.predict(X_test)
        y_train_pred = pipeline.predict(X_train)
        test_acc = round(accuracy_score(y_test, y_pred), 4)
        train_acc = round(accuracy_score(y_train, y_train_pred), 4)
        f1 = round(f1_score(y_test, y_pred, pos_label="spam", zero_division=0), 4)
        comparison.append({
            "model": nom,
            "test_accuracy": test_acc,
            "f1": f1,
        })
        # Sélection : exactitude test la plus haute (critère du TP).
        if test_acc > meilleur_test_acc:
            meilleur_test_acc = test_acc
            meilleur_train_acc = train_acc
            meilleur_pipeline = pipeline
            meilleur_nom = nom

    assert meilleur_pipeline is not None, "Aucun modèle n'a pu être entraîné."

    # Timestamp au format ISO (le doc TP montre "2026-07-29T15:00:00").
    timestamp = datetime.now().strftime("%Y-%m-%dT%H:%M:%S")

    metrics = {
        "model": meilleur_nom,
        "test_accuracy": meilleur_test_acc,
        "training_accuracy": meilleur_train_acc,
        "nb_train_samples": nb_train,
        "nb_test_samples": nb_test,
        "timestamp": timestamp,
        "comparison": comparison,
    }
    return meilleur_pipeline, metrics


# ---------------------------------------------------------------------------
# 4. Persistance
# ---------------------------------------------------------------------------
def sauver(meilleur: Pipeline, metrics: dict) -> None:
    """Écrit le Pipeline gagnant (seul) et metrics.json (format exact du TP)."""
    DOSSIER_MODELE.mkdir(parents=True, exist_ok=True)

    # spam_classifier.joblib : UNIQUEMENT l'objet Pipeline gagnant.
    joblib.dump(meilleur, DOSSIER_MODELE / MODELE_FILE)

    # metrics.json : format exact du TP (snake_case, comparison[]).
    (DOSSIER_MODELE / METRIQUES_FILE).write_text(
        json.dumps(metrics, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )


# ---------------------------------------------------------------------------
# Point d'entrée
# ---------------------------------------------------------------------------
def main() -> int:
    parser = argparse.ArgumentParser(description="SpamGuard — Étape 1 (TP)")
    parser.add_argument(
        "--algorithme",
        choices=NOMS_CANDIDATS,
        default=None,
        help="Forcer un candidat (sinon comparaison des trois).",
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

    print("SpamGuard - Étape 1 : Entraînement du classifieur SMS (TP, 3 modèles)")
    print("=" * 56)

    df = charger_donnees()
    counts = df["label"].value_counts().to_dict()
    print(f"\n[1/3] Dataset : {len(df)} SMS "
          f"(ham={counts.get('ham', 0)}, spam={counts.get('spam', 0)})")

    print("\n[2/3] Entraînement + comparaison (TF-IDF 1-2gramme, test=20 %)")
    meilleur, metrics = entrainer_choisir(df, args.algorithme, args.test_size)
    print(f"  découpage  : train={metrics['nb_train_samples']}  test={metrics['nb_test_samples']}")
    for c in metrics["comparison"]:
        print(f"  {c['model']:20s}  test_acc={c['test_accuracy']:.4f}  f1={c['f1']:.4f}")
    print(f"\n[3/3] Modèle retenu : {metrics['model']} "
          f"(exactitude test = {metrics['test_accuracy']:.4f})")

    print("\n[4/4] Écriture des artefacts dans ml/modele/…")
    sauver(meilleur, metrics)
    print(f"  → {MODELE_FILE}  (Pipeline uniquement)")
    print(f"  → {METRIQUES_FILE}  (format TP, 3 modèles)")

    # Smoke test : rechargement du Pipeline brut + vérification API.
    re = joblib.load(DOSSIER_MODELE / MODELE_FILE)
    assert isinstance(re, Pipeline), "spam_classifier.joblib doit contenir un Pipeline"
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

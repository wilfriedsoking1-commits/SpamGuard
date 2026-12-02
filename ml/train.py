"""SpamGuard — Étape 1 : Entraînement du classifieur SMS (binôme ITT3-IR).

Pipeline strict du TP :
    1. Chargement du dataset UCI (TSV, tab-séparé) via pandas.
    2. Découpage train/test (80/20, stratifié, seed=42).
    3. Comparaison de deux modèles candidats exacts :
         - "Naive Bayes"            : TF-IDF + MultinomialNB(alpha=0.1)
         - "Régression logistique"  : TF-IDF + LogisticRegression(max_iter=1000,
                                            class_weight="balanced")
    4. Sélection du meilleur modèle : priorité au F1 spam, puis précision spam,
       rappel spam, exactitude, et enfin nom lexicographique (déterministe).
    5. Persistance :
         - ml/modele/spam_model.joblib  : SEULEMENT le Pipeline gagnant.
                                         L'API (Étape 2) l'utilise directement
                                         via `modele.classes_` et `modele.predict_proba(...)`.
         - ml/modele/metrics.json       : JSON PLAT au contrat exact du TP.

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
# 2. Modèles candidats (definitions exactes du TP — pas de SGD, pas de
#    sublinear_tf, pas de stop_words)
# ---------------------------------------------------------------------------
def construire_modeles() -> dict[str, Pipeline]:
    """Retourne les deux pipelines candidats du TP."""
    return {
        "Naive Bayes": Pipeline([
            ("tfidf", TfidfVectorizer(lowercase=True, ngram_range=(1, 2), min_df=2)),
            ("clf", MultinomialNB(alpha=0.1)),
        ]),
        "Régression logistique": Pipeline([
            ("tfidf", TfidfVectorizer(lowercase=True, ngram_range=(1, 2), min_df=2)),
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
    : pipeline_gagnant : le Pipeline déjà `fit`
    : metrics : dictionnaire au format plat exact de metrics.json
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
    meilleur_nom = None
    # Clé de sélection (priorités décroissantes du TP) :
    #   1. F1 spam → 2. précision spam → 3. rappel spam → 4. exactitude
    #   → 5. nom lexicographique croissant (le plus petit gagne, déterministe).
    # Les 4 métriques sont MAXIMISÉES ; le nom est MINIMISÉ, on l'encode donc
    # comme le 5ᵉ élément avec une comparaison dédiée pour rester déterministe.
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
        if meilleurs_mets is None:
            meilleurs, meilleurs_mets, meilleur_nom = pipeline, mets, nom
            continue
        # On veut max sur les 4 métriques, min sur le nom.
        # On compare les 4 métriques (max) puis le nom (min).
        mets_sup = (mets["f1_spam"], mets["precision_spam"], mets["rappel_spam"], mets["exactitude"])
        mets_inf = (
            meilleurs_mets["f1_spam"],
            meilleurs_mets["precision_spam"],
            meilleurs_mets["rappel_spam"],
            meilleurs_mets["exactitude"],
        )
        if mets_sup > mets_inf:
            meilleurs, meilleurs_mets, meilleur_nom = pipeline, mets, nom
        elif mets_sup == mets_inf and nom < meilleur_nom:
            # Départage par le nom (ordre lexicographique croissant).
            meilleurs, meilleurs_mets, meilleur_nom = pipeline, mets, nom

    assert meilleurs is not None and meilleurs_mets is not None
    # meilleur_nom a été maintenu pendant la boucle ; on l'utilise directement.
    meilleure_nom = meilleur_nom
    if force:
        meilleure_nom = force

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
    """Écrit le Pipeline gagnant (seul) et metrics.json (format plat exact)."""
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
    parser = argparse.ArgumentParser(description="SpamGuard — Étape 1 (TP)")
    parser.add_argument(
        "--algorithme",
        choices=["Naive Bayes", "Régression logistique"],
        default=None,
        help="Forcer un candidat (sinon comparaison des deux).",
    )
    parser.add_argument(
        "--test-size", type=float, default=0.2,
        help="Proportion de test (TP : 0.2).",
    )
    args = parser.parse_args()

    # Robustesse console Windows (cp1252) pour les accents / émojis.
    if sys.stdout.encoding and sys.stdout.encoding.lower() != "utf-8":
        try:
            sys.stdout.reconfigure(encoding="utf-8")
        except Exception:
            pass

    print("SpamGuard - Étape 1 : Entraînement du classifieur SMS (TP)")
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
    print(f"  → {METRIQUES_FILE}  (JSON plat)")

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

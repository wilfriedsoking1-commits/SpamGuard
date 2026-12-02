"""SpamGuard — Étape 1 : Entraînement du classifieur SMS (binôme ITT3-IR).

Pipeline d'apprentissage automatique :
    1. Chargement du dataset UCI (SMSSpamCollection, format TSV tab-séparé).
    2. Prétraitement : vectorisation TF-IDF (anagrammes).
    3. Comparaison de deux modèles :
         - Naive Bayes (multinomial)
         - Régression logistique (SGDClassifier, loss=log_loss)
    4. Sélection du meilleur modèle (score de validation).
    5. Persistance :
         - ml/modele/spam_model.joblib  (pipeline gagnant + métadonnées)
         - ml/modele/metrics.json        (comparaison complète des métriques)

Exécution :
    python ml/train.py
    python ml/train.py --model logistic    # force la régression logistique
    python ml/train.py --model naive-bayes # force le Naive Bayes

Les artefacts sont écrits dans ml/modele/ (dossier du dépôt).
"""

from __future__ import annotations

import argparse
import json
import sys
import time
from dataclasses import asdict, dataclass, field
from pathlib import Path

import joblib
import pandas as pd
from sklearn.linear_model import SGDClassifier
from sklearn.metrics import (
    accuracy_score,
    classification_report,
    confusion_matrix,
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
DATASET_PATH = REPO_ROOT / "ml" / "data" / "SMSSpamCollection"
MODELE_DIR = REPO_ROOT / "ml" / "modele"
MODEL_PATH = MODELE_DIR / "spam_model.joblib"
METRICS_PATH = MODELE_DIR / "metrics.json"


# ---------------------------------------------------------------------------
# 1. Chargement des données
# ---------------------------------------------------------------------------
def load_dataset(path: Path = DATASET_PATH) -> pd.DataFrame:
    """Charge le dataset UCI (TSV : <classe>\t<sms>) en DataFrame.

    Gère les fins de ligne Windows (\\r\\n) et les espaces résiduels.
    """
    df = pd.read_csv(
        path,
        sep="\t",
        header=None,
        names=["label", "sms"],
        encoding="utf-8",
    )
    # Nettoyage défensif : casse les fins de ligne Windows et les espaces.
    df["label"] = df["label"].astype(str).str.strip()
    df["sms"] = df["sms"].astype(str).str.replace("\r", "", regex=False).str.strip()

    # On ne garde que les lignes valides (étiquette connue, SMS non vide).
    valid = df["label"].isin({"ham", "spam"}) & (df["sms"] != "")
    df = df.loc[valid].reset_index(drop=True)

    if {"ham", "spam"} != set(df["label"].unique()):
        raise ValueError(f"Étiquettes inattendues : {df['label'].unique()}")
    return df


def build_pipeline(model_name: str) -> Pipeline:
    """Construit le pipeline TF-IDF + modèle demandé.

    Parameters
    : model_name : "naive-bayes" ou "logistic"
    """
    vectorizer = TfidfVectorizer(
        lowercase=True,
        ngram_range=(1, 2),  # unigrammes + bigrammes
        min_df=2,
        stop_words="english",
        sublinear_tf=True,
    )

    if model_name == "naive-bayes":
        estimator = MultinomialNB()
    elif model_name == "logistic":
        # Régression logistique via SGD (gradients stochastiques), loss log.
        estimator = SGDClassifier(
            loss="log_loss",
            penalty="l2",
            alpha=1e-4,
            max_iter=1000,
            tol=1e-4,
            random_state=42,
        )
    else:
        raise ValueError(f"Modèle inconnu : {model_name!r}")

    return Pipeline(steps=[("tfidf", vectorizer), ("clf", estimator)])


# ---------------------------------------------------------------------------
# 2. Évaluation
# ---------------------------------------------------------------------------
@dataclass
class ModelResult:
    """Métriques d'un modèle évalué sur la partie test."""

    model: str
    accuracy: float
    precision: float
    recall: float
    f1: float
    confusion_matrix: list[list[int]] = field(default_factory=list)
    classification_report: dict = field(default_factory=dict)

    def to_json(self) -> dict:
        return asdict(self)


def evaluate(pipeline: Pipeline, X_test, y_test, model_name: str) -> ModelResult:
    """Évalue un pipeline entraîné et produit les métriques complètes."""
    y_pred = pipeline.predict(X_test)

    report = classification_report(
        y_test,
        y_pred,
        output_dict=True,
        zero_division=0,
        labels=["ham", "spam"],
    )
    cm = confusion_matrix(y_test, y_pred, labels=["ham", "spam"])

    return ModelResult(
        model=model_name,
        accuracy=round(accuracy_score(y_test, y_pred), 4),
        precision=round(precision_score(y_test, y_pred, pos_label="spam"), 4),
        recall=round(recall_score(y_test, y_pred, pos_label="spam"), 4),
        f1=round(f1_score(y_test, y_pred, pos_label="spam"), 4),
        confusion_matrix=cm.tolist(),  # [[ham_ok, ham_err], [spam_ok, spam_err]]
        classification_report=report,
    )


# ---------------------------------------------------------------------------
# 3. Entraînement + comparaison + sélection
# ---------------------------------------------------------------------------
def train_and_select(
    df: pd.DataFrame,
    forced_model: str | None = None,
    test_size: float = 0.25,
) -> tuple[Pipeline, dict, list[ModelResult]]:
    """ Entraîne les deux modèles, les compare et retourne le gagnant.

    Returns
    : pipeline : le pipeline gagnant (déjà fit sur l'ensemble train)
    : winner : dictionnaire des métriques du modèle retenu
    : results : résultats de chaque modèle (pour metrics.json)
    """
    X_train, X_test, y_train, y_test = train_test_split(
        df["sms"],
        df["label"],
        test_size=test_size,
        random_state=42,
        stratify=df["label"],  # préserve le déséquilibre ham/spam
    )

    candidates = (
        [forced_model]
        if forced_model
        else ["naive-bayes", "logistic"]
    )

    results: list[ModelResult] = []
    pipelines: dict[str, Pipeline] = {}
    for name in candidates:
        started = time.perf_counter()
        pipeline = build_pipeline(name)
        pipeline.fit(X_train, y_train)
        elapsed = time.perf_counter() - started
        result = evaluate(pipeline, X_test, y_test, name)
        result.classification_report["_training_seconds"] = round(elapsed, 3)
        results.append(result)
        pipelines[name] = pipeline
        print(f"  [ok] {name:12s}  accuracy={result.accuracy:.4f}  "
              f"f1={result.f1:.4f}  ({result.classification_report['_training_seconds']}s)")

    # Sélection : F1 (spam) prioritaire, puis accuracy, puis précision.
    best = max(results, key=lambda r: (r.f1, r.accuracy, r.precision))
    winner = pipelines[best.model]

    return winner, best.to_json(), results


def persist_model(pipeline: Pipeline, winner: dict, dataset_info: dict) -> None:
    """Écrit spam_model.joblib (pipeline + métadonnées) dans ml/modele/."""
    payload = {
        "pipeline": pipeline,          # vectorizer + classeur prêts à l'emploi
        "model": winner["model"],
        "metrics": winner,
        "dataset": dataset_info,
        "version": "1.0.0",
    }
    MODELE_DIR.mkdir(parents=True, exist_ok=True)
    joblib.dump(payload, MODEL_PATH)
    print(f"  → {MODEL_PATH.relative_to(REPO_ROOT)}  "
          f"({MODEL_PATH.stat().st_size / 1024:.0f} Ko)")


def persist_metrics(all_results: list[ModelResult], winner: dict) -> None:
    """Écrit metrics.json avec la comparaison de tous les modèles."""
    payload = {
        "selected": winner,
        "all_models": [r.to_json() for r in all_results],
        "note": "Metrics de validation (test split 25 %, stratifié).",
    }
    # ensure_ascii=True (défaut) → sortie pure ASCII, robuste sur toutes
    # les plateformes ; le JSON reste lisible et portable.
    METRICS_PATH.write_text(
        json.dumps(payload, indent=2),
        encoding="utf-8",
    )
    print(f"  → {METRICS_PATH.relative_to(REPO_ROOT)}")


# ---------------------------------------------------------------------------
# Point d'entrée
# ---------------------------------------------------------------------------
def main() -> int:
    parser = argparse.ArgumentParser(description="SpamGuard — Entraînement ML (Étape 1)")
    parser.add_argument(
        "--model",
        choices=["naive-bayes", "logistic"],
        default=None,
        help="Forcer un modèle (sinon comparaison des deux).",
    )
    parser.add_argument(
        "--test-size",
        type=float,
        default=0.25,
        help="Proportion de données de test (défaut : 0.25).",
    )
    args = parser.parse_args()

    # Rend stdout robuste aux consoles Windows (cp1252) : on force UTF-8
    # pour les caractères accentués et les symboles Unicode.
    if sys.stdout.encoding and sys.stdout.encoding.lower() != "utf-8":
        try:
            sys.stdout.reconfigure(encoding="utf-8")
        except Exception:
            pass

    print("SpamGuard - Étape 1 : Entraînement du classifieur SMS")
    print("=" * 56)

    # 1. Données
    df = load_dataset()
    label_counts = df["label"].value_counts().to_dict()
    dataset_info = {
        "source": "UCI SMS Spam Collection",
        "path": DATASET_PATH.name,
        "rows": int(len(df)),
        "ham": int(label_counts.get("ham", 0)),
        "spam": int(label_counts.get("spam", 0)),
    }
    print(f"\n[1/4] Dataset : {dataset_info['rows']} SMS "
          f"(ham={dataset_info['ham']}, spam={dataset_info['spam']})")

    # 2/3. Entraînement + comparaison + sélection
    print(f"\n[2/4] Entraînement (TF-IDF unigramme+bigramme, "
          f"test={args.test_size:.0%}, stratifié, seed=42)")
    pipeline, winner, results = train_and_select(df, args.model, args.test_size)

    print(f"\n[3/4] Modèle retenu : {winner['model']} "
          f"(accuracy={winner['accuracy']}, f1={winner['f1']})")

    # 4. Persistance
    print("\n[4/4] Écriture des artefacts…")
    persist_model(pipeline, winner, dataset_info)
    persist_metrics(results, winner)

    # Vérification rapide : rechargement du modèle persisté.
    reloaded = joblib.load(MODELE_DIR / "spam_model.joblib")["pipeline"]
    sample = "Congratulations! You have won a 500 voucher. Call 08719500000 now."
    proba = reloaded.predict_proba([sample])[0].max()
    pred = reloaded.predict([sample])[0]
    print(f"\nSmoke test  : \"{sample[:40]}...\"")
    print(f"              prediction={pred}  (proba max={proba:.3f})")
    print("\n[OK] Entrainement termine.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

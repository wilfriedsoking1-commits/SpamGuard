"""SpamGuard — Étape 2 : API FastAPI.

Contrat exact du TP (SUP'PTIC ITT3-IR) :

    GET  /api/sante    → { "statut": "ok", "version": "…" }
    GET  /api/modele   → { "algorithme": "…", "exactitude": …, "precision_spam": …,
                            "rappel_spam": …, "f1_spam": …,
                            "nb_entrainement": …, "nb_test": …, "date_entrainement": "…" }
    POST /api/analyser → { "sms": "…", "label": "ham"|"spam",
                            "probabilite": 0.0–1.0, "confiance": 0.0–100.0 }

Le modèle (Pipeline TF-IDF + classifieur) et les métriques sont chargés
au démarrage dans le module (singleton).  Aucune dépendance sur ml/ ou
android/ — l'API consomme UNIQUEMENT les artefacts déjà versionnés dans
ml/modele/.

Lancement :
    cd api
    python -m uvicorn main:app --host 0.0.0.0 --port 8000
"""

from __future__ import annotations

import json
from pathlib import Path

import joblib
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

# ---------------------------------------------------------------------------
# Chemins
# ---------------------------------------------------------------------------
REPO_ROOT = Path(__file__).resolve().parent.parent
MODELE_DIR = REPO_ROOT / "ml" / "modele"
MODELE_PATH = MODELE_DIR / "spam_model.joblib"
METRIQUES_PATH = MODELE_DIR / "metrics.json"


# ---------------------------------------------------------------------------
# Chargement au démarrage (singleton)
# ---------------------------------------------------------------------------
def _charger_modele() -> tuple[object, dict]:
    """Charge le Pipeline et les métriques une seule fois au démarrage."""
    if not MODELE_PATH.exists():
        raise FileNotFoundError(
            f"Modèle introuvable : {MODELE_PATH} — lancez d'abord `python ml/train.py`."
        )
    pipeline = joblib.load(MODELE_PATH)
    if not hasattr(pipeline, "predict_proba") or not hasattr(pipeline, "classes_"):
        raise TypeError(
            "spam_model.joblib ne contient pas un Pipeline scikit-learn valide "
            "(attendu : un objet avec .predict_proba() et .classes_)."
        )

    metriques: dict = {}
    if METRIQUES_PATH.exists():
        metriques = json.loads(METRIQUES_PATH.read_text(encoding="utf-8"))
    return pipeline, metriques


_modele, _metriques = _charger_modele()


# ---------------------------------------------------------------------------
# Schémas Pydantic
# ---------------------------------------------------------------------------
class DemandeAnalyse(BaseModel):
    sms: str = Field(..., min_length=1, description="Texte du SMS à analyser.")


class ReponseSante(BaseModel):
    statut: str
    version: str


class ReponseModele(BaseModel):
    algorithme: str
    exactitude: float
    precision_spam: float
    rappel_spam: float
    f1_spam: float
    nb_entrainement: int
    nb_test: int
    date_entrainement: str


class ReponseAnalyse(BaseModel):
    sms: str
    label: str
    probabilite: float
    confiance: float


# ---------------------------------------------------------------------------
# Application FastAPI
# ---------------------------------------------------------------------------
app = FastAPI(
    title="SpamGuard API",
    description="Détection de SMS spam — API REST (Étape 2, TP SUP'PTIC ITT3-IR).",
    version="1.0.0",
)

VERSION_API = "1.0.0"


@app.get("/api/sante", response_model=ReponseSante)
def sante() -> ReponseSante:
    """Endpoint de santé : vérifie que l'API est opérationnelle."""
    return ReponseSante(statut="ok", version=VERSION_API)


@app.get("/api/modele", response_model=ReponseModele)
def infos_modele() -> ReponseModele:
    """Retourne les métadonnées du modèle (format plat de metrics.json)."""
    if not _metriques:
        raise HTTPException(
            status_code=500,
            detail="metrics.json introuvable ou vide — lancez `python ml/train.py`.",
        )
    # On retourne exactement le JSON plat (aucune clé supplémentaire).
    return ReponseModele(**_metriques)


@app.post("/api/analyser", response_model=ReponseAnalyse)
def analyser(req: DemandeAnalyse) -> ReponseAnalyse:
    """Analyse un SMS et retourne la prédiction (label + probabilité)."""
    sms = req.sms.strip()
    if not sms:
        raise HTTPException(status_code=400, detail="SMS vide.")

    probas = _modele.predict_proba([sms])[0]
    classes = list(_modele.classes_)
    idx = int(max(range(len(probas)), key=lambda i: probas[i]))
    label = classes[idx]
    probabilite = float(probas[idx])

    return ReponseAnalyse(
        sms=sms,
        label=label,
        probabilite=round(probabilite, 4),
        confiance=round(probabilite * 100, 2),
    )


# ---------------------------------------------------------------------------
# Lancement direct (convenience)
# ---------------------------------------------------------------------------
if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=8000)

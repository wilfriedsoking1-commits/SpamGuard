"""SpamGuard — Étape 2 : API FastAPI (contrat exact du TP, SUP'PTIC ITT3-IR).

Routes :
    GET  /api/sante    → { "statut": "ok", "version": "…" }
    GET  /api/modele   → le JSON plat de metrics.json (8 clés).
    POST /api/analyser → { "spam": bool, "label": "ham"|"spam",
                            "probabilite_spam": 0.0–1.0 }
                         (RequeteAnalyse : champ "texte", 1–1000 caractères)

Le modèle (Pipeline TF-IDF + classifieur) et les métriques sont chargés
au démarrage dans le module (singleton).  Aucune dépendance sur ml/ ou
android/ — l'API consomme UNIQUEMENT les artefacts versionnés dans
ml/modele/.

Lancement :
    cd api
    python -m uvicorn main:app --host 0.0.0.0 --port 8000
"""

from __future__ import annotations

import json
from pathlib import Path
from typing import Annotated

import joblib
from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, StringConstraints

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
# Schémas Pydantic (contrat exact du TP)
# ---------------------------------------------------------------------------
class RequeteAnalyse(BaseModel):
    # Champ "texte" (et non "sms") : 1 à 1000 caractères, whitespace stripé.
    texte: Annotated[
        str,
        StringConstraints(strip_whitespace=True, min_length=1, max_length=1000),
    ]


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
    spam: bool
    label: str
    probabilite_spam: float


# ---------------------------------------------------------------------------
# Application FastAPI
# ---------------------------------------------------------------------------
app = FastAPI(
    title="SpamGuard API",
    description="Détection de SMS spam — API REST (Étape 2, TP SUP'PTIC ITT3-IR).",
    version="1.0.0",
)

VERSION_API = "1.0.0"


# Gestionnaire d'erreur 422 exact (contrat TP) — réponse plate :
# { "status": 422, "message": "Le texte doit contenir entre 1 et 1000 caractères." }
@app.exception_handler(RequestValidationError)
async def erreur_validation(
    request: Request, exc: RequestValidationError
) -> JSONResponse:
    return JSONResponse(
        status_code=422,
        content={
            "status": 422,
            "message": "Le texte doit contenir entre 1 et 1000 caractères.",
        },
    )


@app.get("/api/sante", response_model=ReponseSante)
def sante() -> ReponseSante:
    """Endpoint de santé : vérifie que l'API est opérationnelle."""
    return ReponseSante(statut="ok", version=VERSION_API)


@app.get("/api/modele", response_model=ReponseModele)
def infos_modele() -> ReponseModele:
    """Retourne les métadonnées du modèle (JSON plat de metrics.json)."""
    if not _metriques:
        # metrics.json introuvable / vide → erreur 500 (cas de configuration).
        raise HTTPException(
            status_code=500,
            detail="metrics.json introuvable ou vide — lancez `python ml/train.py`.",
        )
    # On retourne exactement le JSON plat (aucune clé supplémentaire).
    return ReponseModele(**_metriques)


@app.post("/api/analyser", response_model=ReponseAnalyse)
def analyser(req: RequeteAnalyse) -> ReponseAnalyse:
    """Analyse un SMS (champ "texte") et retourne spam / label / probabilité.

    Le Pipeline a été entraîné avec classes_ = ["ham", "spam"], donc :
      - probabilite_spam = probabilité prédite de la classe "spam"
      - spam             = (probabilite_spam >= 0.5)
      - label            = "spam" si spam, sinon "ham"
    """
    texte = req.texte
    probas = _modele.predict_proba([texte])[0]
    classes = list(_modele.classes_)
    idx_spam = classes.index("spam")
    probabilite_spam = float(probas[idx_spam])
    spam = probabilite_spam >= 0.5

    return ReponseAnalyse(
        spam=spam,
        label="spam" if spam else "ham",
        probabilite_spam=round(probabilite_spam, 4),
    )


# ---------------------------------------------------------------------------
# Lancement direct (convenience)
# ---------------------------------------------------------------------------
if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=8000)

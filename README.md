# SpamGuard

Détection de SMS spam par apprentissage automatique (TF-IDF + Naive Bayes / Régression logistique), avec API FastAPI et application Android (Java).

> **Cours :** Développement des Services et Applications Mobiles — SUP'PTIC, Classe ITT3-IR
> **Binôme :**
> - **Keumeka Soking Wilfried Gullit** (Développeur A / Lead)
> - **Habiba Mechoup Yasmine** (Développeur B)

---

## Arborescence du projet

```text
SpamGuard/
├── ml/
│   ├── data/
│   │   └── SMSSpamCollection       # Dataset UCI (versionné)
│   └── modele/
│       └── .gitkeep                # spam_model.joblib + metrics.json (Étape 1)
├── api/
│   └── .gitkeep                    # main.py — API FastAPI (Étape 2)
├── android/                        # Application Android Studio (Java, Min SDK 24)
├── captures/
│   └── .gitkeep                    # 4 captures d'écran (Étape 7)
├── requirements.txt
├── .gitignore
├── README.md
└── REPONSES.md
```

---

## Étape 1 — Entraînement ML

- Méthode principale : **TF-IDF Vectorizer**
- Modèles comparés :
  - **Naive Bayes** (multinomial)
  - **Régression logistique** (SGD)
- Métriques : précision, rappel, F1-score, matrice de confusion
- Artefacts : `ml/modele/spam_model.joblib` + `ml/modele/metrics.json`
- Branche : `feature/ml-training`

---

## Étape 2 — API FastAPI

- Framework : FastAPI + Uvicorn
- Routes :
  - `GET /api/sante` — endpoint de santé (retourne le statut du service)
  - `GET /api/modele` — retourne les métadonnées du modèle (metrics, version)
  - `POST /api/analyser` — accepte un SMS en corps JSON `{ "sms": "..." }`, retourne `{ "label": "spam"|"ham", "score": 0.0–1.0 }`
- Branche : `feature/api`

---

## Étapes 3 à 5 — Application Android

| Étape | Contenu | Branche |
|-------|---------|---------|
| 3 | Configuration Retrofit + service API | `feature/android-network` |
| 4 | ViewModel + écran d'analyse (appel API) | `feature/android-analyse` |
| 5 | Écran Historique (persistance locale) | `feature/android-historique` |
| 6 | Intégration du modèle (démo hors-ligne) | `feature/android-modele` |

Architecture : MVVM (ViewModel + LiveData + Retrofit).
Min SDK : 24 · Compile SDK : 34 · Java 17.

---

## Étape 7 — Captures d'écran

4 captures à placer dans `captures/` :
1. Écran d'analyse (SMS spam détecté)
2. Écran d'analyse (SMS ham)
3. Écran Historique
4. Écran principal avec bouton « Démo »

Branche : `feature/captures`

---

## Installation

### 1. Cloner le dépôt

```bash
git clone <url-du-depot> spamguard
cd spamguard
```

### 2. Python (ML + API)

```bash
python -m venv .venv
# Windows :
# .venv\Scripts\activate
# Linux/macOS :
# source .venv/bin/activate

pip install -r requirements.txt
```

### 3. Android

Ouvrir le dossier `android/` dans Android Studio (Min SDK 24, compileSdk 34, Java 17).

---

## Branches

- `main` — dépôt stable, ne se merge que via PR validées.
- `develop` — branche de développement principale, cible des PR `feature/*`.
- `feature/ml-training` — Étape 1 (ML)
- `feature/api` — Étape 2 (FastAPI)
- `feature/android-network` — Étape 3 (Retrofit)
- `feature/android-analyse` — Étape 4 (analyse)
- `feature/android-historique` — Étape 5 (historique)
- `feature/android-modele` — Étape 6 (modèle local)
- `feature/captures` — Étape 7 (captures)

# SpamGuard

Détection de SMS spam par apprentissage automatique, avec API FastAPI et application Android (Java).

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

## Étapes du projet

| Étape | Contenu                                   | Branche          | Statut |
|-------|-------------------------------------------|------------------|--------|
| 0     | Initialisation du dépôt, arborescence, squelettes | `main` / `develop` | ✅ |
| 1     | Entraînement ML (`train.py`)               | `feature/train`  |        |
| 2     | API FastAPI (`api/main.py`)               | `feature/api`    |        |
| 3–5   | Application Android (Retrofit, ViewModel) | `feature/android`|        |
| 7     | Captures d'écran                          | `feature/captures`|      |

> Chaque étape se développe sur sa branche `feature/*` et se merge via Pull Request croisée.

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
source .venv/bin/activate    # Linux/macOS
# .venv\Scripts\activate      # Windows

pip install -r requirements.txt
```

### 3. Android

Ouvrir le dossier `android/` dans Android Studio (Min SDK 24, compileSdk 34+).

---

## Branches

- `main` — dépôt stable, ne se merge que via PR validées.
- `develop` — branche de développement principale, cible des PR `feature/*`.
- `feature/<étape>` — une branche par étape du projet.

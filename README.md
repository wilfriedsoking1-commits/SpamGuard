# SpamGuard

Application mobile de **détection de SMS spam** par apprentissage automatique : un modèle
TF-IDF entraîné en Python (Naive Bayes / Régression logistique), exposé par une API REST
**FastAPI**, et consommé par une application **Android (Java, MVVM + Retrofit)**.

> **Contexte :** SUP'PTIC — Licence 3 IR-RC · Cours *Développement des Services et Applications Mobiles*
> **Binôme :**
> - **KEUMEKA SOKING Wilfried (étudiant A)** — `wilfriedsoking1-commits`
> - **Yassmine Habiba (étudiant B)** — `elhabibi30`

---

## 1. Présentation

SpamGuard classe un SMS en **« spam »** ou **« ham »** (légitime) à l'aide d'un
classifieur d'apprentissage automatique appliqué au jeu de données UCI
*SMS Spam Collection* (5 574 SMS : **4 827 ham** — 86,6 % — et **747 spam** — 13,4 %).
Le classifieur est exposé sous forme de service HTTP pour être consommé par
l'application mobile, qui affiche le résultat et conserve un historique local.

> **Source du jeu de données :** Almeida, T. & Hidalgo, J. (2011). *SMS Spam
> Collection*. UCI Machine Learning Repository. `https://doi.org/10.24432/C5CC84`
> — licence **CC BY 4.0**. Dataset versionné dans `ml/data/SMSSpamCollection`.

### Architecture 3 tiers

| Tier | Technologie | Rôle |
|------|-----------|------|
| **1. Machine learning** (Python) | scikit-learn, TF-IDF, joblib | Entraîne le modèle (`ml/train.py`) et le sérialise (`spam_model.joblib`) avec ses métriques (`metrics.json`). |
| **2. API** (FastAPI) | FastAPI + Uvicorn + Pydantic | Charge le modèle et sert les 3 routes du contrat (`api/main.py`). |
| **3. Mobile** (Android Java) | Min SDK 24 · Java 17 · MVVM (ViewModel + LiveData) · Retrofit | Appelle l'API, affiche le résultat, gère l'historique. |

La frontière entre chaque tier est un **contrat JSON figé** (voir §3) : le modèle est
sérialisé en `joblib` côté Python, les métriques en JSON plat côté API, et les DTO
Retrofit/Gson côté Android.

---

## 2. Arborescence

```text
SpamGuard/
├── ml/
│   ├── data/
│   │   └── SMSSpamCollection       # Dataset UCI (5574 SMS, versionné)
│   ├── modele/
│   │   ├── spam_model.joblib       # Pipeline TF-IDF + classifieur (versionné)
│   │   └── metrics.json            # Métriques du modèle retenu (JSON plat, versionné)
│   └── train.py                    # Entraînement + comparaison + sélection
├── api/
│   └── main.py                     # API FastAPI (3 routes du contrat)
├── android/                        # Application Android Studio (Java, Min SDK 24)
├── captures/                       # 4 captures d'écran (Étape 7)
├── requirements.txt
├── .gitignore
├── README.md
└── REPONSES.md
```

---

## 3. Contrat d'API (FastAPI — `api/main.py`)

| Méthode | Route | Corps / réponse |
|---------|-------|-----------------|
| `GET`  | `/api/sante`    | → `{ "statut": "ok", "version": "1.0.0" }` |
| `GET`  | `/api/modele`   | → le JSON plat de `metrics.json` (8 clés : `algorithme`, `exactitude`, `precision_spam`, `rappel_spam`, `f1_spam`, `nb_entrainement`, `nb_test`, `date_entrainement`) |
| `POST` | `/api/analyser` | ← `{ "texte": "…" }` (1–1000 car., `strip_whitespace`) → `{ "spam": bool, "label": "ham"\|"spam", "probabilite_spam": float }` |

En cas de texte invalide (vide, absent ou > 1000 caractères), l'API renvoie **422**
avec la réponse plate :
```json
{ "status": 422, "message": "Le texte doit contenir entre 1 et 1000 caractères." }
```

---

## 4. Installation & lancement

### 4.1. Cloner le dépôt

```bash
git clone <url-du-depot> spamguard
cd spamguard
```

### 4.2. Environnement Python (ML + API)

```bash
python -m venv .venv
# Windows :
.venv\Scripts\activate
# Linux / macOS :
source .venv/bin/activate

pip install -r requirements.txt
```

### 4.3. Entraîner le modèle (Étape 1)

```bash
python ml/train.py
```
> Produit `ml/modele/spam_model.joblib` (Pipeline retenu) et `ml/modele/metrics.json`.
> Optionnel : `python ml/train.py --algorithme "Naive Bayes"` pour forcer un candidat.

### 4.4. Lancer l'API (Étape 2)

```bash
uvicorn main:app --reload --host 0.0.0.0 --port 8000
```
> Lancer depuis le dossier `api/` (ou avec `--app-dir api`). L'interface Swagger est
> disponible sur `http://0.0.0.0:8000/docs`.

### 4.5. Application Android (Étapes 3–6)

Ouvrir le dossier `android/` dans Android Studio (Min SDK 24, compileSdk 34, Java 17).
Configurer l'URL de base Retrofit vers l'API (ex. `http://10.0.2.2:8000` sur émulateur).

---

## 5. Résultats de l'Étape 1 — Comparaison des modèles

Entraînement sur le dataset UCI (5 574 SMS), découpage **train 4 459 / test 1 115**
(80/20, stratifié, `random_state=42`). Vectorisation **TF-IDF** (unigrammes + bigrammes,
`min_df=2`). Métriques relevées **sur le jeu de test** :

| Métrique (classe `spam`) | Naive Bayes | Régression logistique |
|--------------------------|:-----------:|:---------------------:|
| Exactitude (accuracy)    | **0,9874**  | 0,9830 |
| Précision spam           | **0,9927**  | 0,9392 |
| Rappel spam              | 0,9128      | **0,9329** |
| F1 spam                  | **0,9510**  | 0,9360 |
| Matrice de confusion `[ham; spam]` | `[[965, 1], [13, 136]]` | `[[957, 9], [10, 139]]` |

> Légende matrice : `[[TP_ham, FN_ham], [FP_spam, TN_spam]]` — première ligne = classe
> `ham`, deuxième ligne = classe `spam`.

**Modèle retenu : Naive Bayes** — il obtient à la fois la meilleure exactitude (0,9874)
et le meilleur F1 spam (0,9510), avec une précision spam quasi parfaite (0,9927). C'est ce
pipeline (TF-IDF + `MultinomialNB(alpha=0.1)`) qui est sérialisé dans
`ml/modele/spam_model.joblib` et servi par l'API.

---

## 6. Réponses aux questions de l'Étape 1

### Q1 — Exactitude d'un modèle « naïf » qui répond toujours `ham`, et pourquoi l'exactitude est trompeuse

Le dataset est **déséquilibré** : 4 827 ham (86,6 %) contre 747 spam (13,4 %).
Un modèle qui prédit systématiquement `ham` réussit 4 827 SMS sur 5 574, soit une
**exactitude de ≈ 86,6 %** (0,866). Ce chiffre semble « correct » mais le modèle n'a
apparemment rien appris : il **manque 100 % des spams** (rappel spam = 0) et ne distingue
rien. L'exactitude globale est donc **trompeuse sur un jeu déséquilibré** — elle est
dominée par la classe majoritaire (`ham`). C'est pourquoi le TP impose de raisonner sur
les métriques **par classe** (précision, rappel, F1) et sur la matrice de confusion, et
non sur l'exactitude seule. Un modèle « bon » doit ici faire bien mieux que le taux de
ham (86,6 %) tout en capturant les spams.

### Q2 — Faux positif vs faux négatif dans un filtre anti-arnaque, et métrique à surveiller

- **Faux négatif (FN)** = un **spam classé `ham`** : l'arnaque **passe et atteint
  l'utilisateur**. C'est le plus dangereux pour un filtre anti-arnaque (fraude, usurpation
  d'identité, propagation).
- **Faux positif (FP)** = un **SMS légitime classé `spam`** : l'utilisateur perd un message
  utile, mais ce n'est pas rédhibitoir.

Priorité absolue : **minimiser les faux négatifs**, donc surveiller en premier le
**rappel (recall) sur la classe `spam`** — la fraction de spams réellement capturés. On
veut qu'il soit le plus élevé possible. La **F1 spam** (moyenne harmonique précision/rappel)
est la métrique de synthèse à suivre, car elle pénalise un modèle qui augmente le rappel
en dégradant la précision. Dans la comparaison ci-dessus, Naive Bayes offre un excellent
équilibre (précision spam 0,9927 + rappel spam 0,9128 → F1 0,9510, seulement 13 spams manqués
sur 149).

---

## 7. Branches & étapes du TP

- `main` — dépôt stable, merge uniquement via PR validées.
- `develop` — branche de développement principale, cible des PR `feature/*`.

| Étape | Contenu | Branche |
|-------|---------|---------|
| 0 | Initialisation du dépôt, squelettes | `main` / `develop` |
| 1 | Entraînement ML (`ml/train.py`) + artefacts | `feature/ml-training` |
| 2 | API FastAPI (`api/main.py`) | `feature/api` |
| 3 | Android — configuration Retrofit + service API | `feature/android-network` |
| 4 | Android — écran d'analyse (ViewModel + LiveData) | `feature/android-analyse` |
| 5 | Android — écran Historique (persistance locale) | `feature/android-historique` |
| 6 | Android — démo hors-ligne (modèle embarqué) | `feature/android-modele` |
| 7 | Captures d'écran (`captures/`) | `feature/captures` |
| Finale | API hébergée HTTPS (`spamguard.sikapal.org`), pastille serveur, bonus (individuel) | `feature/api-hebergee` |

Chaque étape est développée sur sa branche `feature/*` et intégrée vers `develop` par
Pull Request croisée.

---

## 8. Application Android — périmètre Développeur B (Habiba)

### 8.1 Écrans

- **Analyse** (`ui/MainActivity`, `activity_analyse.xml`) : saisie d'un SMS (max 1000
caractères côté client, validé aussi par l'API), bouton « SMS de démonstration »,
appel `POST /api/analyser`, affichage chargement / succès / erreur, pastille de
confiance de la **classe prédite** (spam → probabilité de spam ; ham → 1 − probabilité).
- **Historique** (`ui/HistoriqueActivity`, `activity_historique.xml`, `AnalyseAdapter`) :
interface d'affichage uniquement ; la persistance durable est prise en charge par
l'autre développeur. Ici l'historique est conservé en mémoire par le dépôt singleton
`AnalyseRepository` (perdu à la fermeture de l'application).
- **Modèle** (`ui/ModeleActivity`, `activity_modele.xml`, `ModeleViewModel`) :
affiche `GET /api/modele` ; en cas d'échec réseau, bascule sur `assets/metrics.json`
et affiche une bannière explicite (« API injoignable — métriques lues depuis le cache
local ») avec la cause réseau. Le bouton « Réessayer » relance l'appel.

### 8.2 Architecture

MVVM : `AnalyseViewModel` / `ModeleViewModel` exposent des `LiveData<Resultat<T>>`
(trois états : `CHARGEMENT`, `SUCCES`, `ERREUR`) ; `AnalyseRepository` est la seule
classe à connaître Retrofit. Navigation par activités (`MainActivity` →
`HistoriqueActivity` / `ModeleActivity`) lancées par intent ; retour via `btnRetour`
(`finish()`).

### 8.3 Contrat d'API respecté

| Route | Méthode ApiService | DTO |
|-------|-------------------|-----|
| `GET /api/sante` | `getSante()` | `SanteResponse` (`statut`, `version?`) |
| `GET /api/modele` | `getModele()` | `InfosModele` (8 champs, `@SerializedName("f1_spam")` avec le **chiffre 1**) |
| `POST /api/analyser` | `analyser()` | `RequeteAnalyse` / `ReponseAnalyse` ; extraction du champ `message` en cas de 422 |

Depuis la Partie Finale, l'URL par défaut est le serveur hébergé
`https://spamguard.sikapal.org/` (bascule hébergé/local via `SharedPreferences`,
voir §10) ; `network_security_config.xml` a été supprimé (trafic HTTPS) ; la
permission `INTERNET` est conservée ; `windowSoftInputMode="adjustResize"`.

### 8.4 Build & tests

```bash
export JAVA_HOME="$HOME/jdk-17.0.21.1+2"   # ou Android Studio
cd android
./gradlew assembleDebug      # APK dans app/build/outputs/apk/debug/
./gradlew testDebugUnitTest  # tests JVM (ConfianceTest)
./gradlew lintDebug          # 0 erreur attendue
```

### 8.5 Mise à jour des métriques embarquées

`assets/metrics.json` est une copie de `ml/modele/metrics.json` (voir `android/METRICS.md`).
Après réconciliation ML : `cp ml/modele/metrics.json android/app/src/main/assets/metrics.json`,
puis rebuild. Ne jamais saisir de valeurs à la main.

## 9. Captures (Étape 7)

Captures prises sur l'application Android connectée à l'API réelle :

**Écran Analyse — SMS spam détecté**

![](captures/spam.png)

**Écran Analyse — SMS légitime (fiable / ham)**

![](captures/fiable.png)

**Écran Historique (plusieurs analyses persistées)**

![](captures/historique.png)

**Écran Modèle (métriques du modèle entraîné)**

![](captures/modele.png)

---

## 10. Partie Finale — Questions de compréhension (KEUMEKA SOKING Wilfried)

> Partie réalisée **individuellement** par **KEUMEKA SOKING Wilfried**
> (`Wilfried Soking <wilfriedsoking1@gmail.com>`), serveur de production :
> `https://spamguard.sikapal.org/`.

### Q1 — L'architecture MVVM est-elle dépendante de l'URL du serveur ?

**Non.** L'URL n'apparaît qu'à un seul endroit de l'application :
`RetrofitClient`, qui construit l'instance Retrofit et l'`ApiService`.
Le `ViewModel` ne manipule que des `LiveData<Resultat<T>>` et délègue au
`AnalyseRepository` ; celui-ci ne connaît que l'interface `ApiService` et
ignore complètement l'adresse appelée. Changer de serveur (hébergé ↔ local)
ne modifie donc ni les écrans, ni les ViewModels, ni les layouts : seule
`RetrofitClient` reconstruit sa base URL (choix persisté dans les
`SharedPreferences`), puis `AnalyseRepository.rafraichirApi()` reprend le
nouveau client. C'est précisément l'intérêt du découpage MVVM : l'UI dépend
d'un **contrat** (les routes et DTO), pas d'une adresse réseau.

### Q2 — Comment fonctionne `10.0.2.2` dans l'émulateur, et qu'en est-il sur un téléphone réel ?

Dans l'**émulateur Android (AVD)**, l'appareil est isolé derrière un routeur
virtuel : `127.0.0.1` désigne l'émulateur lui-même, tandis que **`10.0.2.2` est
un alias réservé vers la loopback du PC hôte** (`127.0.0.1` de la machine).
Une API FastAPI lancée sur le PC (`uvicorn … --port 8000`) est donc joignable
depuis l'AVD via `http://10.0.2.2:8000/`.

Sur un **téléphone réel**, cet alias n'existe pas. Il faut soit utiliser
l'**adresse IP locale du PC** sur le même Wi-Fi (ex. `http://192.168.1.20:8000/`,
pare-feu ouvert), soit brancher l'appareil en USB et exécuter
`adb reverse tcp:8000 tcp:8000` pour exposer le port du PC sur `127.0.0.1`
du téléphone. En production, ces adresses de développement sont remplacées par
le nom public HTTPS `https://spamguard.sikapal.org/`.

### Q3 — Quelle est la différence entre `onFailure` et un `onResponse` 404/422 ?

- **`onFailure`** est appelé quand l'**échange HTTP n'a pas abouti** : le nom
  d'hôte est introuvable (`UnknownHostException`), la connexion est refusée ou
  expirée (`ConnectException`, `SocketTimeoutException`), le TLS échoue, ou le
  trafic en clair est bloqué (`UnknownServiceException`, CLEARTEXT). Il n'y a
  **aucune réponse HTTP exploitable** : on affiche le nom de l'exception et son
  message (`Log.e("SpamGuardNetwork", …)`).
- **`onResponse`** est appelé dès qu'une **réponse HTTP a été reçue**, même en
  erreur. Un **404** signifie que le serveur a répondu mais qu'aucune route ne
  correspond au chemin demandé (ex. `api/sant` au lieu de `api/sante`) ; un
  **422** signifie que la route existe mais que le contenu est refusé par la
  validation Pydantic (texte vide ou > 1000 caractères). Dans les deux cas
  `response.isSuccessful()` vaut `false` : on lit `response.code()` et le
  `errorBody()` pour afficher le message du serveur.

En résumé : `onFailure` = problème **réseau/transport** ; `onResponse` 4xx =
le serveur **a parlé** mais a refusé la requête.

### Q4 — Pourquoi `network_security_config.xml` devient-il inutile avec HTTPS ?

Depuis **Android 9 (API 28)**, le trafic HTTP en clair est **interdit par
défaut** ; seuls les domaines explicitement exemptés dans une configuration de
sécurité réseau pouvaient l'autoriser. Le fichier `network_security_config.xml`
ne servait donc qu'aux adresses de développement locales (`10.0.2.2`,
`127.0.0.1`) appelées en `http://`.

En production, l'API est servie en **HTTPS** : la connexion est chiffrée par
TLS et le certificat est validé par les autorités de certification du système.
Aucune exception « cleartext » n'est nécessaire — le fichier et l'attribut
`android:networkSecurityConfig` ont donc été supprimés du manifest, la
permission `INTERNET` restant indispensable. Corollaire volontairement assumé :
si l'on rebascule en mode local `http://10.0.2.2:8000/`, la politique par
défaut bloque la connexion et lève l'erreur CLEARTEXT de la Partie D.3.

### Captures sur téléphone réel (sonde `chipServeur`)

Deux captures complètent la Partie Finale, disponibles dans
`captures/api-hebergee/` :

| Fichier | État à montrer |
| --- | --- |
| `captures/api-hebergee/serveur_en_ligne.png` | chip **vert** « Serveur en ligne » (`GET /api/sante` → `statut = ok`) |
| `captures/api-hebergee/serveur_hors_ligne.png` | chip **rouge** « Serveur hors ligne » en mode avion |

![Serveur en ligne — GET /api/sante](captures/api-hebergee/serveur_en_ligne.png)

*Sonde en ligne : chip verte « Serveur en ligne » après `GET /api/sante`.*

![Serveur hors ligne — Mode avion](captures/api-hebergee/serveur_hors_ligne.png)

*Mode avion : chip rouge « Serveur hors ligne ».*

Le script `tools/capture_api_hebergee.py` installe l'APK, vérifie que SpamGuard
a le focus, capture l'état en ligne, active le mode avion, capture l'état hors
ligne, puis rétablit le réseau. Il s'exécute depuis la racine du dépôt :

```bash
python tools/capture_api_hebergee.py
```

# SpamGuard — Rapport final de finalisation et de validation

> **Date :** 2 décembre 2026
> **Branche de travail :** `feature/android-persistance-integration`
> **Worktree :** `C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard-Android-Integration`
> **Base :** `origin/feature/android-modele` — HEAD `4411c37` (0 commit d'avance, 0 de retard)
> **Dépôt principal :** `C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard`, branche
> `feature/ml-training` — **non modifié par cette mission**.

---

## 1. Verdict final

### **B — Projet fonctionnel et compilable, validation sur appareil/émulateur encore requise**

Ce qui est **réellement validé** :

- l'intégration SQLite compile et l'APK debug est généré ;
- l'APK des tests instrumentés compile ;
- le lint Android ne remonte **aucune erreur** (10 avertissements non bloquants après corrections) ;
- le backend FastAPI répond correctement en **HTTP réel** (santé, modèle, spam, ham, 422) ;
- le pipeline ML est **réexécuté** et choisit bien Naive Bayes selon le critère du TP ;
- les métriques recalculées sont **identiques** à celles déclarées ;
- le contrat JSON API ↔ DTO Android est cohérent ;
- le travail de Habiba (écrans, ViewModel, repository, signatures) est préservé.

Ce qui **n'est pas validé** :

- les **8 tests instrumentés SQLite n'ont pas été exécutés** : aucun appareil connecté,
  aucun AVD, aucune image système Android installée, et pas de `sdkmanager`/`avdmanager`
  disponibles sur ce poste ;
- le fonctionnement réel de l'application sur émulateur/téléphone (analyse → historique →
  redémarrage) n'a donc pas été observé.

Le projet mérite **B** et non **A** uniquement pour cette raison : le code est prêt, mais la
preuve d'exécution sur device manque. Aucun défaut fonctionnel connu n'a été identifié dans
le périmètre demandé.

---

## 2. Périmètre et contraintes respectées

| Contrainte | Respect |
|---|---|
| Ne pas toucher au dépôt principal ni à son travail ML non commité | ✅ `SpamGuard` est resté sur `feature/ml-training`, avec ses 3 modifications ML et ses 4 fichiers non suivis intacts |
| Ne pas écraser le travail de Habiba | ✅ signatures, écrans, layouts, adapter, ViewModel et navigation conservés |
| Travail Android isolé | ✅ worktree dédié, branche dédiée, basé sur `origin/feature/android-modele` |
| Pas de `reset --hard`, `clean -fd`, `checkout -- .`, rebase, merge, push, suppression de branche | ✅ aucune de ces opérations n'a été exécutée |
| Un seul rapport final | ✅ ce document |
| Ne pas déclarer un test réussi sans exécution réelle | ✅ distinction systématique compilation / exécution |

Aucun commit, aucun push, aucun merge, aucune PR n'a été créé.

---

## 3. État Git

### Worktree Android (`SpamGuard-Android-Integration`)

```
branche : feature/android-persistance-integration
HEAD    : 4411c37 fix(android): supprime les textes concaténés en Java et annote le champ SMS
base    : origin/feature/android-modele (4411c37)
```

Modifications **non commitées** (volontairement, aucune autorisation de commit) :

```
 M android/app/build.gradle.kts
 M android/app/src/main/AndroidManifest.xml
 M android/app/src/main/java/com/supptic/spamguard/data/AnalyseRepository.java
 M android/app/src/main/java/com/supptic/spamguard/ui/AnalyseAdapter.java
 M android/app/src/main/java/com/supptic/spamguard/ui/HistoriqueActivity.java
 M android/app/src/main/java/com/supptic/spamguard/viewmodel/AnalyseViewModel.java
 M android/app/src/main/res/layout/activity_analyse.xml
 M android/app/src/main/res/layout/activity_historique.xml
 M android/app/src/main/res/layout/activity_modele.xml
 M android/app/src/main/res/values/strings.xml
 M ml/modele/metrics.json
 M ml/modele/spam_model.joblib
 M ml/train.py
?? RAPPORT_FINAL_SPAMGUARD.md
?? android/app/src/androidTest/java/com/supptic/spamguard/data/HistoriquePersistenceTest.java
?? android/app/src/main/java/com/supptic/spamguard/SpamGuardApplication.java
?? android/app/src/main/java/com/supptic/spamguard/data/HistoriqueDbHelper.java
```

### Dépôt principal (`SpamGuard`)

```
branche : feature/ml-training
HEAD    : 4f6604e fix(ml): réaligne sur le contrat TP Partie 1 (2 modèles, spam_model.joblib)
```

État préservé :

```
 M ml/modele/metrics.json
 M ml/modele/spam_model.joblib
 M ml/train.py
?? AUDIT-RAPPORT.md
?? MONKEY-MASTER-PROMPT-DEV-A.md
?? MONKEY-MASTER-PROMPT-DEV-B.md
?? MONKEY-PLAN.md
```

Aucun fichier du dépôt principal n'a été ajouté, supprimé ou modifié par cette mission.

---

## 4. Problèmes identifiés et corrections

### 4.1 Persistance SQLite absente

`AnalyseRepository` conservait l'historique **uniquement en mémoire** : toute analyse
disparaissait à la fermeture de l'application.

**Correction :** ajout d'un `HistoriqueDbHelper` (SQLiteOpenHelper), branchement du
repository sur une base locale, chargement de l'historique au démarrage via
`SpamGuardApplication`.

### 4.2 Tests A12 avec `":memory:"`

Le nom spécial `":memory:"` ne crée pas de base mémoire fiable avec `SQLiteOpenHelper`
sur Android (le helper ouvre un fichier portant ce nom, avec un cycle de vie ambigu).

**Correction :** chaque test utilise une **base fichier isolée** au nom unique
(`spamguard_test_<nanoTime>.db`), supprimée avant et après le test.

### 4.3 Tri non déterministe

L'ancien tri `ORDER BY horodatage DESC` seul laissait l'ordre indéfini pour deux analyses
enregistrées dans la même milliseconde.

**Correction :** tri `ORDER BY horodatage DESC, id DESC`, plus index composite
`idx_hist_horodatage_id(horodatage DESC, id DESC)`.

### 4.4 Verrou `enCours` libéré trop tôt

Le verrou anti-analyse-concurrente pouvait être libéré à la réception de la réponse HTTP,
avant la fin de l'écriture SQLite.

**Correction :** le verrou est conservé jusqu'à la **fin de la tentative de persistance**,
puis libéré sur le thread principal ; il est aussi libéré si `enqueue()` lève une exception.

### 4.5 Erreur SQLite ignorée / succès mensonger

Une réponse API réussie pouvait être présentée comme « enregistrée » alors que l'écriture
locale avait échoué.

**Correction :**

- la réponse API reste un **succès** si l'écriture échoue, mais l'analyse est seulement
  conservée **en mémoire** et l'échec est journalisé (`Log.e`) ;
- l'écran ne prétend jamais que l'analyse est durablement persistée.

### 4.6 Suppression pouvant publier une liste vide à tort

`viderHistorique()` pouvait vider la liste affichée même si la suppression SQLite échouait.

**Correction :** la liste mémoire n'est vidée **qu'après le succès effectif** de
`DELETE FROM historique`. En cas d'échec, l'historique affiché est conservé.

### 4.7 Opérations DB sur le thread UI / callbacks hors thread principal

**Correction :**

- toutes les opérations SQLite passent par un `ExecutorService` mono-thread dédié
  (`spamguard-historique-db`) ;
- tous les callbacks et toutes les publications `LiveData` sont exécutés sur le
  **thread principal** via un `Handler(Looper.getMainLooper())` ;
- si l'appelant est déjà sur le thread principal, l'action est exécutée directement.

### 4.8 Migrations sans perte

**Correction :** base en version **2**. `onUpgrade` est strictement **additif** : ajout de
l'index uniquement, jamais de `DROP TABLE`. Les analyses existantes sont conservées.

### 4.9 Critère de sélection ML non conforme au TP

Le script sélectionnait d'abord par exactitude puis par F1 spam.

**Correction :** priorité exacte du TP :

1. F1 spam (max)
2. précision spam (max)
3. rappel spam (max)
4. exactitude (max)
5. nom lexicographique croissant (min, déterministe)

---

## 5. Fichiers créés / modifiés

### Créés

| Fichier | Rôle |
|---|---|
| `android/app/src/main/java/com/supptic/spamguard/data/HistoriqueDbHelper.java` | Schéma SQLite v2, CRUD, index, migration additive, mapping `Cursor` → `Analyse` |
| `android/app/src/main/java/com/supptic/spamguard/SpamGuardApplication.java` | Initialise `AnalyseRepository` avec le contexte Application |
| `android/app/src/androidTest/java/com/supptic/spamguard/data/HistoriquePersistenceTest.java` | 8 tests instrumentés SQLite |
| `RAPPORT_FINAL_SPAMGUARD.md` | Le présent rapport |

### Modifiés

| Fichier | Modification |
|---|---|
| `data/AnalyseRepository.java` | Persistance asynchrone, verrou, callbacks main thread, repli mémoire, suppression sûre |
| `ui/AnalyseAdapter.java` | Remplacement de `notifyDataSetChanged()` par `DiffUtil` (Lint `NotifyDataSetChanged`) |
| `ui/HistoriqueActivity.java` | Bouton `Vider`, confirmation, délégation à `viderHistorique()` |
| `viewmodel/AnalyseViewModel.java` | Ajout de `viderHistorique()` |
| `res/layout/activity_analyse.xml` | Suppression du fond racine redondant (Lint `Overdraw`) |
| `res/layout/activity_historique.xml` | Bouton `btnVider` + suppression du fond racine redondant |
| `res/layout/activity_modele.xml` | Suppression du fond racine redondant (Lint `Overdraw`) |
| `res/values/strings.xml` | Libellés `Vider`, confirmation, annulation |
| `AndroidManifest.xml` | `android:name=".SpamGuardApplication"` (ajout non destructif) |
| `build.gradle.kts` | Runner d'instrumentation + dépendances `androidx.test` |
| `ml/train.py` | Critère de sélection réaligné sur le TP |
| `ml/modele/metrics.json`, `ml/modele/spam_model.joblib` | Artefacts du modèle retenu |

### Non touchés (périmètre Habiba)

`MainActivity`, `ModeleActivity`, `AnalyseViewModel` (hors ajout de délégation),
`ModeleViewModel`, `RetrofitClient`, `ApiService`, `Rappel`, `Resultat`, DTO Gson,
`ModeleLocal`, `Analyse` et navigation existante. Les seules retouches sur les fichiers
de Habiba sont les corrections Lint ciblées (`AnalyseAdapter`, fonds racine des layouts) ;
aucune signature ni fonctionnalité n'a été modifiée.

---

## 6. Comportement final de la persistance

1. `SpamGuardApplication.onCreate()` appelle `AnalyseRepository.init(this)`.
2. La base `spamguard_historique.db` est créée en version 2 (table `historique` + index).
3. Au démarrage, `chargerDepuisBase()` lit la base **hors thread UI** et publie la liste.
4. `analyser()` : une seule requête à la fois ; en cas de succès API, l'analyse est écrite
   en base sur l'executor, puis l'historique est relu et publié sur le thread principal.
5. Si l'écriture échoue : le résultat API est quand même affiché, l'analyse est ajoutée à
   la liste mémoire et l'incident est journalisé — sans prétendre à une persistance.
6. `viderHistorique()` : suppression SQLite d'abord, publication d'une liste vide seulement
   en cas de succès.
7. Tri d'affichage : `horodatage DESC, id DESC` (stable même à horodatage égal).

---

## 7. Résultats de validation

### 7.1 Android — compilation et lint

| Vérification | Commande | Résultat réel |
|---|---|---|
| APK debug | `.\android\gradlew.bat -p .\android assembleDebug` | ✅ **BUILD SUCCESSFUL** — `app-debug.apk` (6 632 999 octets) |
| APK tests instrumentés | `.\gradlew.bat :app:assembleDebugAndroidTest` | ✅ **BUILD SUCCESSFUL** — `app-debug-androidTest.apk` (360 729 octets) |
| Tests unitaires JVM | `.\gradlew.bat :app:testDebugUnitTest` | ⚠️ **NO-SOURCE** (aucun test JVM dans le projet) |
| Lint | `.\android\gradlew.bat -p .\android lintDebug` | ✅ **BUILD SUCCESSFUL** — **0 erreur, 10 warnings** (14 avant corrections) |
| Tests instrumentés | `.\gradlew.bat :app:connectedDebugAndroidTest` | ❌ **NON EXÉCUTÉS** — `DeviceException: No connected devices!` |

> Le build a été lancé avec `ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk` (SDK 34 présent).
> Aucun `local.properties` n'a été créé.

### 7.2 Tests instrumentés — contenu réel (8 tests)

Fichier : `android/app/src/androidTest/java/com/supptic/spamguard/data/HistoriquePersistenceTest.java`

1. `baseNeuve_retourneHistoriqueVide`
2. `analyseInseree_retrouveeAvecCinqChamps`
3. `labelNull_conserveLeHamEtLInformationAbsente`
4. `plusieursAnalyses_ordreChronologiqueDecroissant`
5. `memeHorodatage_ordreDeterministeParIdentifiant`
6. `suppression_videReelementLaBase`
7. `recreationHelper_conserveLesAnalyses`
8. `migrationVersion1_conserveLesDonneesExistantes`

Ces 8 tests **compilent** et sont empaquetés dans l'APK de test. Ils **n'ont pas été
exécutés** faute de device. Il ne faut donc pas les présenter comme « passés ».

### 7.3 Backend FastAPI — HTTP réel

`api/` ne contient pas `main.py` dans ce worktree (uniquement `.gitkeep`). Pour valider le
contrat sans modifier la branche, `api/main.py` a été extrait de `origin/develop` dans un
dossier temporaire, avec les artefacts ML **du worktree**, puis lancé avec `uvicorn` et
interrogé en HTTP réel.

| Requête | Résultat réel |
|---|---|
| `GET /api/sante` | `{"statut":"ok","version":"1.0.0"}` |
| `GET /api/modele` | `{"algorithme":"Naive Bayes","exactitude":0.9874,"precision_spam":0.9927,"rappel_spam":0.9128,"f1_spam":0.951,"nb_entrainement":4459,"nb_test":1115,"date_entrainement":"2026-12-02 20:46"}` |
| `POST /api/analyser` (spam) | `{"spam":true,"label":"spam","probabilite_spam":0.9999}` |
| `POST /api/analyser` (ham) | `{"spam":false,"label":"ham","probabilite_spam":0.0894}` |
| `POST /api/analyser` texte vide | HTTP 422 — `{"status":422,"message":"Le texte doit contenir entre 1 et 1000 caractères."}` |
| `POST /api/analyser` champ absent | HTTP 422 — même message |
| `POST /api/analyser` texte > 1000 | HTTP 422 — même message |
| `POST /api/analyser` texte = 1000 exactement | HTTP 200 — réponse normale |

Le backend charge bien le **Pipeline réel** (`joblib.load`) et utilise
`predict_proba` : les probabilités varient selon le texte, elles ne sont pas codées en dur.

### 7.4 Contrat API ↔ Android

| Élément | Contrat | DTO Android | Verdict |
|---|---|---|---|
| Endpoint analyse | `POST /api/analyser` | `@POST("api/analyser")` | ✅ |
| Corps requête | `{"texte": "..."}` | `RequeteAnalyse.getTexte()` | ✅ |
| Réponse analyse | `spam`, `label`, `probabilite_spam` | `ReponseAnalyse` + `@SerializedName` | ✅ |
| Endpoint modèle | `GET /api/modele` | `@GET("api/modele")` | ✅ |
| Réponse modèle | 8 clés plates | `InfosModele` (8 champs annotés) | ✅ |
| Erreur 422 | `{"status":422,"message":"..."}` | `messageDErreur()` lit `message` | ✅ |
| URL de base | `http://10.0.2.2:8000/` | `RetrofitClient.BASE_URL` | ✅ (émulateur) |

### 7.5 ML — réexécution réelle

Le pipeline a été réexécuté dans une **copie temporaire** (`ml/train.py` du worktree +
dataset du worktree), sans écrire dans le dépôt :

```
Dataset      : 5574 SMS (ham=4827, spam=747)
Découpage    : train=4459, test=1115 (80/20 stratifié, seed=42)
Candidats    : Naive Bayes / Régression logistique
Modèle retenu: Naive Bayes
Exactitude   : 0.9874
Précision    : 0.9927
Rappel       : 0.9128
F1 spam      : 0.9510
Classes      : ['ham', 'spam']
Pipeline     : TfidfVectorizer(min_df=2, ngram_range=(1, 2)) + MultinomialNB(alpha=0.1)
```

Validation croisée des artefacts (script indépendant) :

```
CALCULE  {'exactitude': 0.9874, 'precision_spam': 0.9927, 'rappel_spam': 0.9128, 'f1_spam': 0.951}
DECLARE  {'exactitude': 0.9874, 'precision_spam': 0.9927, 'rappel_spam': 0.9128, 'f1_spam': 0.951}
COHERENT True
```

Smoke test du modèle rechargé :

```
prediction = spam   proba max = 1.000   classes_ = ['ham', 'spam']
```

> Les artefacts ML du worktree (`date_entrainement` 2026-12-02 20:46) diffèrent de ceux
> du dépôt principal (2026-12-02 18:38) mais les métriques sont identiques. Ces fichiers
> étaient déjà présents dans le worktree ; ils ont été **conservés et vérifiés**, pas
> écrasés par cette mission.

---

## 8. Ce qui reste bloqué et pourquoi

### 8.1 Exécution des tests instrumentés

```
> Task :app:connectedDebugAndroidTest FAILED
com.android.builder.testing.api.DeviceException: No connected devices!
```

Constats sur le poste :

- `adb devices` → aucun appareil ;
- `%LOCALAPPDATA%\Android\Sdk\emulator\emulator.exe` existe ;
- **aucune image système** dans `Sdk\system-images` ;
- **aucun AVD** dans `%USERPROFILE%\.android\avd` ;
- **aucun `sdkmanager` / `avdmanager`** installé (`cmdline-tools` absent).

Il est donc impossible de créer un émulateur sans installer d'abord les outils de ligne
de commande et une image système. Cette installation n'a pas été faite (hors périmètre,
téléchargement lourd et non autorisé explicitement).

### 8.2 Validation sur device

Non réalisée. Les scénarios à valider manuellement restent :

1. analyser un SMS → l'analyse apparaît dans l'historique ;
2. tuer l'application → la relancer → l'historique est toujours là ;
3. appuyer sur `Vider` → confirmer → l'historique disparaît ;
4. relancer → l'historique reste vide ;
5. couper l'API → analyser → message d'erreur réseau clair ;
6. envoyer un texte vide ou > 1000 caractères → message 422 attendu.

### 8.3 Intégration finale des branches

`api/main.py` n'est **pas** dans la branche `feature/android-modele` : il vit sur
`origin/develop` / `origin/feature/api`. L'intégration finale devra unifier :

- `feature/android-modele` + cette branche de persistance ;
- `api/main.py` (depuis `develop` ou `feature/api`) ;
- les artefacts ML du worktree.

Tant que cette unification n'est pas faite, le projet complet n'est pas « une seule
branche prête à livrer », même si chaque brique est validée séparément.

---

## 9. Procédure de lancement

### 9.1 Backend

```powershell
cd C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard-Android-Integration
# récupérer api/main.py depuis develop si absent (encodage UTF-8 explicite) :
git show origin/develop:api/main.py | Set-Content -Encoding utf8 api\main.py

# environnement Python (exemple avec le venv de validation) :
C:\Users\Wilfried\AppData\Local\Temp\spamguard-venv\Scripts\python.exe -m uvicorn main:app --host 0.0.0.0 --port 8000 --app-dir api
```

> L'API attend `ml/modele/spam_model.joblib` et `ml/modele/metrics.json` à la racine du
> dépôt (le `REPO_ROOT` est le parent du dossier `api/`).

### 9.2 Application Android

```powershell
cd C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard-Android-Integration\android
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
# installer app\build\outputs\apk\debug\app-debug.apk sur un appareil/émulateur
```

- Émulateur : `RetrofitClient.BASE_URL = http://10.0.2.2:8000/` (déjà configuré).
- Téléphone réel : remplacer `10.0.2.2` par l'IP du poste dans
  `android/.../network/RetrofitClient.java`.

### 9.3 Tests instrumentés

```powershell
cd C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard-Android-Integration\android
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:connectedDebugAndroidTest
```

À exécuter **avec un appareil connecté ou un AVD démarré**. C'est la seule commande
manquante pour pouvoir envisager un verdict A.

---

## 10. Checklist pour passer de B à A

- [ ] Installer `cmdline-tools`, une image système (ex. `system-images;android-34;google_apis;x86_64`)
      et créer un AVD.
- [ ] Lancer `connectedDebugAndroidTest` et obtenir **8/8 tests verts**.
- [ ] Valider manuellement les 6 scénarios du §8.2 sur l'émulateur.
- [ ] Vérifier la persistance après un vrai `force-stop` / relance de l'app.
- [ ] Unifier `api/main.py` dans la branche finale et refaire un test HTTP de bout en bout.
- [ ] Décider du sort des modifications ML non commitées (commit contrôlé ou régénération
      officielle des artefacts).

---

## 11. MISSION FINALE — CORRECTIONS ET VALIDATIONS

### 11.1 Dépôt et branche utilisés

| Élément | Valeur |
|---|---|
| Chemin de travail | `C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard-Android-Integration` |
| Branche active | `feature/android-persistance-integration` |
| HEAD | `4411c37` — `fix(android): supprime les textes concaténés en Java et annote le champ SMS` |
| Upstream | `origin/feature/android-modele` (0 commit d'avance, 0 de retard) |
| Dépôt principal | `C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard`, branche `feature/ml-training`, **non modifié** |

### 11.2 État Git avant / après

**Avant la mission** : 10 fichiers modifiés (Android + ML) et 4 chemins non suivis
(`RAPPORT_FINAL_SPAMGUARD.md`, `androidTest/`, `SpamGuardApplication.java`,
`HistoriqueDbHelper.java`).

**Après la mission** : les mêmes fichiers, plus les corrections Lint ciblées :

```
 M android/app/src/main/java/com/supptic/spamguard/ui/AnalyseAdapter.java
 M android/app/src/main/res/layout/activity_analyse.xml
 M android/app/src/main/res/layout/activity_modele.xml
 M android/app/src/main/res/layout/activity_historique.xml   (déjà modifié pour btnVider)
```

Aucun commit, push, merge, rebase, reset, `clean -fd`, `restore` global ou changement de
branche n'a été effectué. `git clean` n'a **pas** été utilisé ; seul le `clean` Gradle
(suppression des artefacts de build) a été exécuté.

Le dépôt principal est resté strictement identique :

```
 M ml/modele/metrics.json
 M ml/modele/spam_model.joblib
 M ml/train.py
?? AUDIT-RAPPORT.md
?? MONKEY-MASTER-PROMPT-DEV-A.md
?? MONKEY-MASTER-PROMPT-DEV-B.md
?? MONKEY-PLAN.md
```

### 11.3 Correction du manifeste Android

Constat dans le worktree d'intégration :

- `android/app/src/main/AndroidManifest.xml` : `<manifest xmlns:android="...">`,
  **sans attribut `package`** ;
- `android/app/build.gradle.kts` : `namespace = "com.supptic.spamguard"` et
  `applicationId = "com.supptic.spamguard"` ;
- le manifeste à `HEAD` (`4411c37`) ne contient déjà plus `package=` ;
- le manifeste fusionné généré contient bien :
  - `com.supptic.spamguard.SpamGuardApplication`
  - `com.supptic.spamguard.ui.MainActivity` (LAUNCHER)
  - `com.supptic.spamguard.ui.ModeleActivity`
  - `com.supptic.spamguard.ui.HistoriqueActivity`
- `aapt dump badging app-debug.apk` confirme :
  `package: name='com.supptic.spamguard'` et
  `launchable-activity: name='com.supptic.spamguard.ui.MainActivity'`.

**Conclusion :** l'avertissement `package="..." found in source AndroidManifest.xml`
**n'est pas reproductible dans le worktree d'intégration**. Le build propre
`assembleDebug --warning-mode all` ne l'émet pas.

**Origine probable de l'avertissement observé :** le dépôt principal contient une copie
Android plus ancienne dont le manifeste porte encore `package="com.supptic.spamguard"`
(alors que son `build.gradle.kts` définit déjà `namespace`). Cette copie est protégée par
la consigne « dépôt principal intact » : elle n'a **pas** été modifiée. Si une correction
y est souhaitée, elle se limite à retirer l'attribut `package` de la balise `<manifest>`
(une ligne), sans toucher aux packages Java ni aux activités.

### 11.4 Analyse des dépréciations Gradle

Commandes exécutées :

```powershell
cd C:\Users\Wilfried\Documents\Developpement_Mobile\SpamGuard-Android-Integration
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\android\gradlew.bat -p .\android help --warning-mode all --console=plain
.\android\gradlew.bat -p .\android clean assembleDebug assembleDebugAndroidTest lintDebug testDebugUnitTest --warning-mode all --console=plain
```

Résultats :

- `help --warning-mode all` → **BUILD SUCCESSFUL**, aucune dépréciation ;
- build propre complet → **BUILD SUCCESSFUL in 47s**, aucune ligne
  `Deprecated Gradle features were used in this build` ;
- **aucune dépréciation provenant de nos scripts Gradle** n'a été observée dans le
  worktree (Gradle wrapper **8.7**, AGP **8.4.2**).

Classement :

| Catégorie | Constat |
|---|---|
| A. Nos scripts Gradle | Aucune dépréciation détectée |
| B. Plugins/dépendances externes | Aucune dépréciation émise dans ce worktree |
| C. Sans correction immédiate | Aucune |

**Hypothèse sur l'avertissement observé :** il provient très probablement de la copie
Android du dépôt principal, dont le wrapper Gradle est en **9.6.0** alors que l'AGP reste
en **8.4.2** (configuration incohérente), ou d'un ancien build antérieur à l'alignement du
worktree sur Gradle 8.7. Aucune mise à niveau massive de Gradle/AGP n'a été faite et le
dépôt principal n'a pas été construit ni modifié.

### 11.5 Résultat Lint

- **Avant :** 0 erreur, **14 warnings**.
- **Après corrections :** 0 erreur, **10 warnings**.

Corrections appliquées (4 avertissements évitables) :

| Avertissement | Fichier | Correction |
|---|---|---|
| `NotifyDataSetChanged` | `ui/AnalyseAdapter.java` | Remplacement de `notifyDataSetChanged()` par `DiffUtil.calculateDiff(...)` + `dispatchUpdatesTo(...)` |
| `Overdraw` | `res/layout/activity_analyse.xml` | Suppression du `android:background="@color/surface"` racine (le thème peint déjà `windowBackground`) |
| `Overdraw` | `res/layout/activity_historique.xml` | Idem |
| `Overdraw` | `res/layout/activity_modele.xml` | Idem |

Avertissements restants (10), volontairement non corrigés :

| Catégorie | Nombre | Détail | Décision |
|---|---|---|---|
| Compatibilité (`OldTargetApi`) | 1 | `targetSdk = 34` alors que 35/36 existe | Reporté : passer à `targetSdk 35` change le comportement (edge-to-edge) et nécessite AGP/tests dédiés |
| Dépendances (`GradleDependency`) | 9 | Versions plus récentes disponibles (appcompat, constraintlayout, recyclerview, material, lifecycle ×2, androidx.test ×3) | Non appliqué : consigne explicite de ne pas changer les versions uniquement pour masquer un warning |

- Aucune catégorie **sécurité** ni **accessibilité** n'est signalée.
- Lint n'a **pas** été désactivé, aucune baseline n'a été ajoutée, aucune suppression
  globale n'a été introduite.

### 11.6 Compilation finale

Commande réellement exécutée :

```powershell
.\android\gradlew.bat -p .\android clean assembleDebug assembleDebugAndroidTest lintDebug testDebugUnitTest --warning-mode all --console=plain
```

Résultat : **BUILD SUCCESSFUL in 47s**, `71 actionable tasks: 70 executed, 1 up-to-date`.

APK produits :

| APK | Taille | Date |
|---|---|---|
| `android/app/build/outputs/apk/debug/app-debug.apk` | **6 632 999 octets** | 02/12/2026 22:20:40 |
| `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | **360 729 octets** | 02/12/2026 22:20:41 |

### 11.7 Tests JVM

`testDebugUnitTest` → **NO-SOURCE**. Le projet ne contient toujours aucun test JVM ;
ce n'est pas un échec, mais il n'y a rien à exécuter sur la JVM.

### 11.8 Tests instrumentés SQLite

- **8 tests** présents et compilés dans `HistoriquePersistenceTest.java`.
- Commande exécutée :

```powershell
.\android\gradlew.bat -p .\android connectedDebugAndroidTest --console=plain
```

- Résultat réel : **ÉCHEC ≠ tests rouges** —

```
Execution failed for task ':app:connectedDebugAndroidTest'.
com.android.builder.testing.api.DeviceException: No connected devices!
BUILD FAILED in 3s
```

- Environnement constaté :
  - `adb devices` → aucun appareil ;
  - Android Emulator **37.2.13** installé ;
  - **aucune image système** (`Sdk\system-images` absent) ;
  - **aucun AVD** (`~/.android/avd` vide) ;
  - **aucun `sdkmanager` / `avdmanager`** (`cmdline-tools` absent) ;
  - hyperviseur présent, 16 Go de RAM, ~25 Go libres sur `C:`.
- Composants manquants et tailles exactes :
  - `cmdline-tools;latest` Windows : **148 405 829 octets** (~141 Mo) ;
  - `system-images;android-34;google_apis;x86_64` : **1 563 721 130 octets**
    (~1,46 Gio) ;
  - total : **~1,71 Go** de téléchargement, ~2,5 Go sur disque.
- Décision utilisateur : **installation/connection effectuée par l'utilisateur**, pas de
  téléchargement automatique lancé par cette session.

**Aucun test n'a été supprimé ou désactivé pour obtenir un résultat vert.**

### 11.9 Tests fonctionnels

**Non exécutés** : aucun appareil/émulateur disponible. Les scénarios restent à valider :

1. démarrage de l'application ;
2. navigation Analyse / Modèle / Historique ;
3. analyse d'un SMS et affichage du verdict ;
4. persistance après `force-stop` puis relance ;
5. suppression durable via `Vider` + confirmation ;
6. erreur réseau API coupée ;
7. rejet 422 des entrées invalides.

Aucune de ces étapes n'est déclarée « testée » : seule la compilation a été vérifiée.

### 11.10 État du backend et du contrat API

Le backend n'a pas été réécrit. `api/main.py` est toujours absent de la branche Android
(seul `api/.gitkeep` est suivi) ; il a été extrait de `origin/develop` dans un dossier
temporaire avec les artefacts ML du worktree, puis lancé avec `uvicorn --host 0.0.0.0`.

Résultats HTTP réels :

| Test | Résultat |
|---|---|
| `GET /api/sante` | `{"statut":"ok","version":"1.0.0"}` |
| `GET /api/modele` | 8 clés, `Naive Bayes`, `f1_spam = 0.951` |
| `POST /api/analyser` (spam) | `{"spam":true,"label":"spam","probabilite_spam":0.9999}` |
| `POST /api/analyser` (ham) | `{"spam":false,"label":"ham","probabilite_spam":0.0894}` |
| texte vide | HTTP 422 + message attendu |
| champ `texte` absent | HTTP 422 + message attendu |
| texte > 1000 | HTTP 422 + message attendu |
| texte = 1000 exactement | HTTP 200 |
| accès via IP LAN (`http://172.20.10.3:8013/api/sante`) | `{"statut":"ok","version":"1.0.0"}` |

Le serveur écoute bien sur `0.0.0.0` ; `10.0.2.2:8000` reste l'adresse correcte côté
émulateur, et `network_security_config.xml` autorise explicitement le cleartext vers
`10.0.2.2` uniquement.

### 11.11 APK final

Voir §11.6. Les APK correspondent bien à l'état courant du worktree après corrections
Lint (build final relancé après modification de `AnalyseAdapter` et des trois layouts).

### 11.12 Problèmes restants

1. **Aucun appareil/émulateur** : tests instrumentés et validation fonctionnelle non
   exécutés.
2. **Avertissement manifeste** : présent dans la copie Android du dépôt principal
   (protégée), absent du worktree d'intégration.
3. **`api/main.py` hors branche** : à unifier lors de l'intégration finale.
4. **Modifications ML non commitées** : à trancher (commit contrôlé ou régénération
   officielle).
5. **10 warnings Lint résiduels** : 1 `OldTargetApi` + 9 `GradleDependency`, différés
   volontairement.

### 11.13 Actions nécessitant encore une intervention humaine

- [ ] Installer `cmdline-tools` + l'image système, ou connecter un appareil, puis relancer
      `connectedDebugAndroidTest` (objectif 8/8) et les scénarios du §11.9.
- [ ] Décider si l'attribut `package` doit être retiré du manifeste de la copie Android du
      dépôt principal (une ligne, même correctif que dans le worktree).
- [ ] Décider du sort de `api/main.py` dans la branche finale.
- [ ] Décider du commit ou de la régénération des artefacts ML.

---

## 12. Conclusion

L'intégration de la persistance SQLite est **techniquement terminée** : le code compile,
l'APK est produit, le lint est à **0 erreur / 10 warnings** (contre 14 avant la mission
finale), le backend et le ML sont validés par exécution réelle, et le contrat API/Android
est cohérent. Le travail de Habiba est préservé.

La mission finale a en outre confirmé que l'avertissement `package=` ne concerne pas le
worktree d'intégration (déjà corrigé), mais la copie Android protégée du dépôt principal,
et qu'aucune dépréciation Gradle n'est émise par le build propre du worktree.

La seule réserve sérieuse reste l'**absence d'exécution des tests instrumentés et de
validation sur device**, due à l'environnement (aucun émulateur/appareil disponible et
installation volontairement laissée à l'utilisateur). C'est précisément ce qui empêche un
**A**.

**Verdict : B — bon travail, livrable après validation émulateur.**

# SpamGuard — Réponses aux questions du cours

> **AUTEUR DE LA PARTIE FINALE (TRAVAIL INDIVIDUEL) :** **KEUMEKA SOKING
> Wilfried** (`Wilfried Soking <wilfriedsoking1@gmail.com>`)
>
> **STATUT :** Partie Finale réalisée **individuellement (sans binôme)** sur la
> branche `feature/api-hebergee`.
>
> **NOTE POUR L'ÉVALUATION :** les parties précédentes du TP ont pu être
> réalisées en binôme avec Yassmine Habiba, mais **l'intégralité de la Partie
> Finale** — intégration de `https://spamguard.sikapal.org/`, pastille d'état
> `/api/sante`, gestion détaillée des erreurs réseau, bonus (chronométrage et
> bascule serveur), captures prises sur téléphone réel et réponses de cette
> partie — est **l'œuvre individuelle de KEUMEKA SOKING Wilfried**.

> **Binôme (parties 1 à 7 uniquement) :** KEUMEKA SOKING Wilfried (Dév A) · Yassmine Habiba (Dév B)
> **Cours :** Développement des Services et Applications Mobiles — SUP'PTIC, Licence 3 ITT-IR

> **COMPLÉMENT D'IDENTIFICATION — CONTRIBUTION DE YASSMINE HABIBA** `[Yassmine Habiba]`
>
> Ce bloc a été ajouté par **Yassmine Habiba** pour distinguer sa contribution
> de celle de Wilfried Soking. Il **ne modifie aucune** réponse, section ou
> tableau existant, notamment ceux attribués à Wilfried Soking.

### Auteure / contribution individuelle (Partie Finale & captures réelles) — Yassmine Habiba `[Yassmine Habiba]`

- **Auteure** : Yassmine Habiba `<elhabibi702@gmail.com>`
- **Branche** : `feature/api-hebergee`
- **Commit** : `f55be53` — `docs(captures): ajoute les 2 captures reelles de la sonde serveur` (les 2 PNG sont dans `captures/api-hebergee/`)
- **Captures réelles** sur téléphone **HUAWEI MGA-LX3** (Android 10, 720×1604) :
  - `captures/api-hebergee/serveur_en_ligne.png` — chip vert, `GET /api/sante` → `statut = ok` ;
  - `captures/api-hebergee/serveur_hors_ligne.png` — chip rouge en mode avion.
- **Outillage de capture** : `tools/capture_api_hebergee.py` (commit `9edcbdd`).
- **PR de suivi** : **#6** `feature/api-hebergee → develop` —
  <https://github.com/wilfriedsoking1-commits/SpamGuard/pull/6>

### Contribution binôme / travail précédent de Wilfried Soking — conservé intact `[Yassmine Habiba]`

- **Auteur** : KEUMEKA SOKING Wilfried `<wilfriedsoking1@gmail.com>`
- **Commits** : `7215f0b` (API hébergée HTTPS, pastille serveur, bonus) et
  `65e97a8` (captures `captures/serveur_*.png`).
- Les réponses, tableaux et sections attribués à Wilfried Soking ci-dessous sont
  **inchangés**.

---

## Question 1 (Étape 1.4) — Exactitude d'un modèle « toujours ham »

Le jeu de données UCI *SMS Spam Collection* contient **5 574 SMS** :
**4 827 ham** (86,6 %) et **747 spam** (13,4 %).

Un modèle qui répond **toujours `ham`** prédit correctement les 4 827 SMS légitimes
et rate les 747 spams :

```
Exactitude = 4827 / 5574 ≈ 0,866 ≈ 86,6 %
```

C'est un chiffre qui peut sembler « bon » (supérieur à 80 %), mais il est
**trompeur** sur un **dataset déséquilibré** : le modèle n'a rien appris, il
exploite simplement la proportion majoritaire de `ham`. Son **rappel spam** est
de **0** (aucun spam n'est détecté) et sa **précision spam** est **définie à 0**
(division par zéro). C'est pourquoi le TP impose de raisonner sur les métriques
**par classe** (précision, rappel, F1) et sur la matrice de confusion, et non sur
l'exactitude globale. Un classifieur « bon » doit ici faire **significativement
mieux que 86,6 %** tout en captant la majorité des spams — c'est le rôle du
**F1 spam**, qui combine précision et rappel sans être biaisé par le déséquilibre.

---

## Question 2 (Étape 1.4) — Faux positif vs faux négatif dans un filtre anti-arnaque

- **Faux négatif (FN)** = un **spam classé ham** : l'arnaque **passe** et
  atteint l'utilisateur (fraude, usurpation d'identité, propagation). C'est le
  type d'erreur le plus dangereux pour un filtre anti-arnaque.

- **Faux positif (FP)** = un **SMS légitime classé spam** : l'utilisateur perd
  un message utile, mais aucun dommage direct. C'est moins grave.

Dans ce contexte, **minimiser les Faux Négatifs est la priorité absolue** : on
préfère perdre quelques SMS légitimes (FP) plutôt que de laisser passer une
arnaque (FN). La métrique à surveiller en premier est donc le **Rappel spam**
(`TP / (TP + FN)`) — la fraction de spams réellement capturés.

Le **Score F1 spam** (`2 × Précision × Rappel / (Précision + Rappel)`) est la
métrique de synthèse à suivre, car il pénalise un modèle qui augmente le rappel
au prix d'une précision trop dégradée (trop de FP). Dans notre projet, le modèle
retenu (Naive Bayes) obtient **F1 spam = 0,9510** avec un rappel de 0,9128 et une
précision de 0,9927 : seuls **13 spams sur 149** sont manqués.

---

## Question 3 (Étape 5.6) — Que devient l'historique quand on ferme l'application ?

### En mémoire seule (`ArrayList` dans `AnalyseRepository`)

L'historique est conservé dans un `MutableLiveData<List<Analyse>>` qui vit dans
le singleton `AnalyseRepository`. À la **fermeture complète** de l'application
(tuée par l'utilisateur ou par le système pour libérer la mémoire), **le process
Android est détruit** : toutes les données en mémoire sont perdues. Au
redémarrage, `AnalyseRepository` re-crée une instance avec une liste vide →
**l'historique disparaît**.

### Pour le conserver durablement

C'est exactement le problème traité dans le TP **« Carnet de Personnes »** : une
liste simplement gardée en mémoire est perdue à la fermeture, il faut donc la
**persister sur le stockage du téléphone**. Ce TP compare trois solutions :

| Technologie | Principe | Avantages | Inconvénients |
|---|---|---|---|
| `SharedPreferences` | K/V simple (string/int/boolean) | Très simple, idéal pour quelques préférences | Pas adapté à une **liste structurée** d'enregistrements ; taille limitée |
| **`SQLiteOpenHelper`** | Accès direct à une base SQLite via SQL | Contrôle total, pas de dépendance externe, rapide | Code CRUD à écrire (insertion, lecture, suppression, mapping Cursor ↔ objet) |
| `Room` | Wrapper AndroidX sur SQLite (annotations + DAO) | Code plus concis, migrations versionnées, inspection | Dépendance supplémentaire ; nécessite un compilateur kapt/ksp |

### Notre implémentation : `HistoriqueDbHelper` (SQLite)

Le projet utilise **`SQLiteOpenHelper`** via la classe `HistoriqueDbHelper`
(pas `Room`, pour rester dans le périmètre du cours sans dépendance kapt).
La table `historique` stocke les 5 champs métier (`texte`, `spam`, `label`,
`probabilite`, `horodatage`). `AnalyseRepository` **persiste** chaque analyse
réussie dans SQLite (via un `ExecutorService` single-thread pour ne pas bloquer
l'UI) et **recharge** l'historique au démarrage de l'application
(`SpamGuardApplication.onCreate()` → `AnalyseRepository.init(context)`).
L'historique **survit donc à la fermeture complète de l'application**.

---

## Test bonus (Étape 4.8 & 7.3) — SMS d'arnaque en français

### Protocole réellement exécuté
API locale lancée avec `uvicorn main:app --port 8000`, puis appels
`POST /api/analyser` sur le modèle Naive Bayes TF-IDF versionné dans
`ml/modele/spam_model.joblib` (mêmes artefacts que l'APK). Les valeurs
ci-dessous sont **mesurées**, pas estimées.

| SMS testé | `label` | `probabilite_spam` | Verdict |
|---|---|---|---|
| « Félicitations ! Vous avez gagné 500 000 FCFA. Cliquez vite sur http://bit.ly/gain-rapide pour réclamer votre prix. » | `spam` | **0,929** | ✅ détecté |
| « Votre colis est en attente. Payez 2,99 EUR de frais sur http://livr-fr.info pour le recevoir. » | `spam` | **0,636** | ✅ détecté |
| « URGENT: votre compte bancaire est suspendu. Verifiez vos informations sur http://secure-banque.net » | `spam` | **0,965** | ✅ détecté |
| « Bonjour, as-tu 5 min pour un café ? » (témoin légitime) | `spam` | **0,789** | ❌ **faux positif** |

**Résultat principal :** le SMS d'arnaque en français est bien classé `spam`,
avec une probabilité mesurée de **0,929** (et non ≈ 99 % : l'estimation
précédente n'avait pas été vérifiée).

### Explication technique
Le modèle est entraîné **exclusivement sur le corpus UCI *SMS Spam Collection*,
100 % anglophone** (5 574 SMS). Sa vectorisation **TF-IDF (unigrammes +
bigrammes, `min_df=2`)** ne contient donc aucun mot français. Sur un texte
français, presque tous les termes sont hors vocabulaire (OOV) ; la décision
repose sur les **signaux structurels** généralisés pendant l'entraînement :
URL/lien court, chiffres, ponctuation d'urgence, motif loterie/prime. Ces
signaux expliquent la détection des trois arnaques… mais aussi le **faux
positif** sur le message légitime.

### Limite de généralisation inter-langue (constatée)
Le témoin « Bonjour, as-tu 5 min pour un café ? » est classé `spam` à 0,789 :
ce n'est pas un cas hypothétique, c'est un **faux positif reproduit**. Un texte
français neutre, majoritairement OOV, est poussé vers la classe minoritaire
apprise (`spam`), car le modèle ne peut pas s'appuyer sur le sens des mots.
Conséquences pour la conception de SpamGuard :

- le modèle reste un **filtre d'alerte**, pas un décideur autonome ;
- il faut **réentraîner** sur un corpus bilingue/français, ou ajouter une
  détection de langue + un seuil de confiance ajustable ;
- le rappel élevé (0,913) se paie par des faux positifs : c'est cohérent avec
  le choix produit de privilégier la détection des arnaques (Question 2).

**Bilan honnête : 3 arnaques détectées sur 3, mais 1 faux positif sur 1 message
légitime français.** Le modèle est donc utile en l'état pour une démonstration,
mais pas déployable tel quel sur du trafic français réel.

---

## Note d'attribution (historique Git)

Les commits antérieurs au 7 décembre 2026 contenaient un trailer
`Co-Authored-By: Codebuff <noreply@codebuff.com>` ajouté automatiquement par
l'assistant de codage utilisé pendant le développement. **L'historique Git a
été réécrit le 7 décembre 2026** : ces trailers ont été supprimés de tous les
messages de commits et le nom de l'auteure a été uniformisé en
**Yassmine Habiba** (`elhabibi702@gmail.com`, GitHub `elhabibi30`). Aucun
trailer de ce type n'est ajouté à partir de maintenant.

---

## Partie Finale — Travail individuel de KEUMEKA SOKING Wilfried

> **API hébergée en production :** `https://spamguard.sikapal.org/`.
> Cette partie finale est réalisée **seule** par **KEUMEKA SOKING Wilfried**
> (`Wilfried Soking <wilfriedsoking1@gmail.com>`), branche
> `feature/api-hebergee`. Le binôme n'intervient pas sur cette partie.

### Partie A — Interrogation réelle du serveur (9 décembre 2026)

Requêtes exécutées avec `curl` depuis le PC sur l'API de production
`https://spamguard.sikapal.org`. Codes et corps **relevés tels quels** :

| # | Requête | HTTP | Réponse JSON exacte |
|---|---------|:----:|---------------------|
| 1 | `GET /api/sante` | **200** | `{"statut":"ok"}` |
| 2 | `GET /api/modele` | **200** | `{"algorithme":"Naive Bayes","exactitude":0.9874,"precision_spam":0.9927,"rappel_spam":0.9128,"f1_spam":0.951,"nb_entrainement":4459,"nb_test":1115,"date_entrainement":"2026-11-11 19:17"}` |
| 3 | `POST /api/analyser` avec `{"texte":"Congratulations! You won a free iPhone. Click here to claim"}` | **200** | `{"spam":true,"label":"spam","probabilite_spam":0.9906}` |
| 4 | `POST /api/analyser` avec `{"texte":""}` | **422** | `{"status":422,"message":"Le texte doit contenir entre 1 et 1000 caractères."}` |

**Classes Java correspondantes :**

- **`network/ApiService.java`** — interface Retrofit qui décrit les routes :
  `getSante()` / `verifierSante()` (`GET api/sante`), `getModele()`
  (`GET api/modele`) et `analyser()` (`POST api/analyser`).
- **`model/ReponseAnalyse.java`** — DTO Gson de la réponse de `/api/analyser`
  (`spam`, `label`, `probabilite_spam` mappé par `@SerializedName`).
- En complément : `model/EtatServeur.java` et `model/SanteResponse.java` pour
  `/api/sante`, `model/InfosModele.java` pour `/api/modele`,
  `model/RequeteAnalyse.java` pour le corps envoyé.

### Partie B — Migration HTTPS, bascule de serveur et icône

**1. Ligne modifiée dans `RetrofitClient.java`.** L'URL de base pointe désormais
vers le serveur hébergé (le « / » final est **obligatoire** pour Retrofit) :

```java
// Avant (API locale uniquement)
private static final String URL_EMULATEUR = "http://10.0.2.2:8000/";
// ...
retrofit = new Retrofit.Builder().baseUrl(URL_EMULATEUR) /* ... */ .build();

// Après (serveur hébergé par défaut, reconstruit au changement de mode)
public static final String URL_HEBERGEE = "https://spamguard.sikapal.org/";
public static final String URL_LOCALE   = "http://10.0.2.2:8000/";
// ...
retrofit = new Retrofit.Builder().baseUrl(baseUrl) /* ... */ .build();
```

**Bonus 2 — bascule hébergé / local sans recompiler.** Le choix est mémorisé
dans les `SharedPreferences` (`spamguard_preferences`, clé
`mode_serveur_local`) via `isModeLocal(Context)` / `setModeLocal(Context,
boolean)` ; chaque bascule **reconstruit l'instance Retrofit** (donc
`ApiService`) et `AnalyseRepository.rafraichirApi()` reprend le nouveau client.
Le menu de la barre d'action (`action_serveur`, item `never`) bascule le mode,
affiche une `Snackbar` de confirmation et relance immédiatement
`viewModel.verifierServeur()`. Le mode choisi est réappliqué au démarrage dans
`SpamGuardApplication.onCreate()`.

**2. Suppression de `network_security_config.xml`.** L'attribut
`android:networkSecurityConfig="@xml/network_security_config"` a été retiré de
`<application>` dans `AndroidManifest.xml` et le fichier
`res/xml/network_security_config.xml` a été supprimé (le trafic de production
est chiffré en HTTPS). La permission `android.permission.INTERNET` est
conservée.

**Message d'erreur exact si le « / » final est oublié :**

```
java.lang.IllegalArgumentException: baseUrl must end in /: https://spamguard.sikapal.org
```

> Conséquence assumée : avec `targetSdk 34`, le trafic HTTP en clair est
> interdit par défaut. Le mode local `http://10.0.2.2:8000/` déclenche donc
> l'erreur CLEARTEXT décrite en Partie D.3 — c'est le comportement attendu du
> sujet, qui exige la suppression de la configuration réseau.

**3. Icône personnalisée (bouclier SpamGuard).** Le lanceur utilise un bouclier
blanc avec une coche verte sur fond bleu marine (`#1E3A8A` / `#16A34A`) :
`drawable/ic_launcher_foreground.xml` (vecteur, icône adaptative
`mipmap-anydpi-v26/ic_launcher.xml` avec fond `@color/primary`) et des PNG
`mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` (48 → 192 px) pour
les appareils antérieurs à Android 8. `drawable/ic_shield.xml` réutilise le
même visuel pour la pastille d'état.

### Partie D — Cinq situations d'erreur provoquées

| # | Situation provoquée | Méthode appelée | Exception / code | Explication |
|---|---------------------|-----------------|------------------|-------------|
| 1 | Mode avion activé | `onFailure` | `UnknownHostException` | Sans interface réseau, la résolution DNS de `spamguard.sikapal.org` échoue avant tout échange HTTP. |
| 2 | Faute de frappe dans le domaine (ex. `spamgurad.sikapal.org`) | `onFailure` | `UnknownHostException` | Le nom d'hôte n'existe pas : le DNS ne peut pas le résoudre, la requête ne part jamais. |
| 3 | `http://` au lieu de `https://` | `onFailure` | `UnknownServiceException: CLEARTEXT communication to spamguard.sikapal.org not permitted by network security policy` | Depuis Android 9 (API 28), le trafic en clair est interdit par défaut ; sans `network_security_config.xml`, OkHttp refuse la connexion. |
| 4 | Chemin erroné `api/sant` (au lieu de `api/sante`) | `onResponse` | HTTP `404 Not Found` | Le serveur répond (l'échange HTTP a bien eu lieu) mais aucune route ne correspond : `response.isSuccessful()` est faux. |
| 5 | Texte composé uniquement d'espaces, envoyé sans `trim` | `onResponse` | HTTP `422 Unprocessable Entity` | `strip_whitespace` + `min_length=1` ramènent le texte à une chaîne vide, rejetée par Pydantic avec le message du contrat ; c'est `messageDErreur()` qui extrait ce message. |

**Lecture :** `onFailure` = l'échange HTTP **n'a pas abouti** (problème de
transport : DNS, connexion, TLS, délai). `onResponse` = le serveur **a
répondu** ; un code 4xx/5xx est un échec applicatif traité dans `onResponse`
via `response.code()` et `errorBody()`. Les échecs transport affichent le nom
de l'exception et son message, et sont journalisés :
`Log.e("SpamGuardNetwork", detail, t)`. Le chronométrage (`SystemClock.elapsedRealtime()`)
affiche « Réponse en N ms » sous la carte de résultat à chaque analyse.

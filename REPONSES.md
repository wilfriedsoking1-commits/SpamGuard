# SpamGuard — Réponses aux questions du cours

> **Binôme :** KEUMEKA SOKING Wilfried (Dév A) · Yasmine Habiba (Dév B)
> **Cours :** Développement des Services et Applications Mobiles — SUP'PTIC, Licence 3 ITT-IR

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

Le TP cite trois solutions :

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

### Test réalisé
SMS d'arnaque en français :
> « Félicitations ! Vous avez gagné 500 000 FCFA. Cliquez vite sur
> http://bit.ly/gain-rapide pour réclamer votre prix. »

### Résultat
Le modèle le classe **spam** avec une confiance élevée (≈ 99 %).

### Explication technique
Le modèle est entraîné **exclusivement sur le corpus UCI *SMS Spam Collection*,
100 % anglophone** (5 574 SMS en anglais britannique/malaysien). Il utilise une
vectorisation **TF-IDF (unigrammes + bigrammes, `min_df=2`)** qui ne comprend
que le vocabulaire du corpus d'entraînement.

Les mots-clés de l'arnaque en français (« Félicitations », « gagné », « cliquez »,
« prix ») n'apparaissent **pas** dans le vocabulaire TF-IDF du modèle. Cependant,
les **motifs structurels** qui se sont généralisés pendant l'entraînement
(présence d'une URL/lien, ponctuation d'urgence « ! », mot « 500 000 »,
« cliquez », pattern de loterie/prime) activent des bigrammes TF-IDF qui
correspondent à ceux observés dans les spams anglophones du corpus
(`claim`, `prize`, `click`, `win`). Le modèle exploite donc ces **signaux
trans-langue** (liens courts, chiffres, exclamation) pour prédire `spam`.

**Limite de généralisation inter-langue** : si le SMS français ne contenait
aucun de ces motifs structurels (par ex. « Bonjour, as-tu 5 min pour un café ? »
mal interprété), le modèle pourrait être moins fiable, car les mots français
eux-mêmes ne sont pas dans le vocabulaire TF-IDF. Pour améliorer la détection en
français, il faudrait **réentraîner** le modèle sur un corpus bilingue ou
français (ex. dataset UCI + collection FR de SMS spam).

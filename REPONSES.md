# SpamGuard — Réponses aux questions du cours

> **Binôme :** KEUMEKA SOKING Wilfried (Dév A) · Yassmine Habiba (Dév B)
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

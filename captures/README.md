# Captures d'écran — Étape 7

Ce dossier doit contenir les 4 captures demandées. Elles sont prises **sur l'émulateur**,
depuis Android Studio : `View > Tool Windows > Logcat` n'est pas nécessaire, utilisez le
bouton **Camera** de la barre latérale de l'émulateur (ou `Ctrl + S` dans l'émulateur).

## Fichiers attendus

| Fichier | Écran | Ce qu'il doit montrer |
| --- | --- | --- |
| `01_analyse_spam.png` | Analyse | Un SMS de spam collé, puis le résultat **« Spam détecté »** avec la pastille rouge et le pourcentage de confiance. |
| `02_analyse_ham.png` | Analyse | Un SMS légitime, puis le résultat **« Ham (légitime) »** avec la pastille verte. |
| `03_historique.png` | Historique | La liste des analyses (badge `SPAM` / `HAM`, score, date) après au moins deux analyses. |
| `04_accueil_demo.png` | Analyse | L'écran principal avec le bouton **« SMS de démonstration »** visible et le texte d'exemple chargé. |

## Mode opératoire

1. Démarrer l'API sur le PC : `uvicorn main:app --reload --host 0.0.0.0 --port 8000`
   (depuis le dossier `api/`).
2. Lancer l'application sur l'émulateur : elle joint l'API via `http://10.0.2.2:8000/`.
3. Faire les analyses puis capturer chaque écran avec les noms ci-dessus.
4. Ajouter les fichiers dans ce dossier, puis committer sur une branche dédiée
   (`chore/captures` ou la branche de l'étape en cours) — jamais directement sur `develop`.

> Les captures ne sont pas générées automatiquement : elles doivent provenir de l'application
> réellement exécutée sur l'émulateur.

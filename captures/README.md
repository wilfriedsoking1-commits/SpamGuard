# Captures d'écran — Étape 7

Ce dossier doit contenir les **4 captures** demandées par le TD. Elles doivent
provenir de l'**application réellement exécutée** (émulateur ou téléphone),
connectée à l'API locale.

## Fichiers attendus

Les noms ci-dessous sont ceux référencés dans le `README.md` racine.

| Fichier | Écran | Ce qu'il doit montrer |
| --- | --- | --- |
| `spam.png` | Analyse | Un SMS d'arnaque collé, puis le résultat **« Spam détecté »** avec la pastille rouge et le pourcentage de confiance. |
| `fiable.png` | Analyse | Un SMS légitime, puis le résultat **« Fiable / Ham »** avec la pastille verte. |
| `historique.png` | Historique | La liste des analyses (badge `SPAM` / `HAM`, score, date) après au moins deux analyses. |
| `modele.png` | Modèle | Les métriques du modèle (`f1_spam`, précision, rappel, exactitude) lues via `GET /api/modele`. |

## Mode opératoire

1. Démarrer l'API sur le PC : `uvicorn main:app --host 0.0.0.0 --port 8000`
   (depuis le dossier `api/`).
2. Lancer l'application :
   - **émulateur** → elle joint l'API via `http://10.0.2.2:8000/` ;
   - **téléphone réel** → exécuter `adb reverse tcp:8000 tcp:8000`, l'app utilise
     `http://127.0.0.1:8000/`.
3. Effectuer au moins une analyse « spam » et une analyse « fiable » (pour
   alimenter l'historique), ouvrir l'écran Modèle.
4. Capturer chaque écran avec les 4 noms ci-dessus et les placer dans ce dossier.
5. Committer les images avec le correctif associé.

> Les captures ne sont pas générées automatiquement : elles doivent refléter
> l'application réellement exécutée. Les PNG sont versionnés (pas de `.gitkeep`
> nécessaire une fois les 4 fichiers présents).

> **Partie Finale (API hébergée)** : les 2 captures de la sonde `chipServeur`
> (vert « en ligne » / rouge « hors ligne » en mode avion) vont dans le
> sous-dossier `captures/api-hebergee/`. Voir la section « Captures sur
> téléphone réel » du `README.md` et `tools/capture_api_hebergee.py`.

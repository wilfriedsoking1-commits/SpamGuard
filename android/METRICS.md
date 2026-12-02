# Métriques embarquées — `app/src/main/assets/metrics.json`

## Rôle

`assets/metrics.json` est une **copie statique** de `ml/modele/metrics.json`, utilisée
uniquement comme **repli hors ligne** quand `GET /api/modele` échoue (serveur coupé,
réseau indisponible). Ce n'est **pas** un modèle : l'application Java ne peut pas
charger le `.joblib` Python, donc ce fichier ne sert qu'à l'affichage.

La **source de vérité reste l'API** (`GET /api/modele`). Les métriques embarquées
peuvent être périmées si le modèle est ré-entraîné : il faut les resynchroniser.

## Schéma attendu (8 clés, identique au contrat d'API)

```json
{
  "algorithme": "Naive Bayes",
  "exactitude": 0.9874,
  "precision_spam": 0.9927,
  "rappel_spam": 0.9128,
  "f1_spam": 0.951,
  "nb_entrainement": 4459,
  "nb_test": 1115,
  "date_entrainement": "2026-12-02 04:53"
}
```

Les clés doivent correspondre **exactement** à celles d'`InfosModele.java`
(`@SerializedName`), sous peine d'un champ `null`/`0` à l'affichage.

## Procédure de mise à jour (après réconciliation ML)

1. L'autre développeur régénère `ml/modele/metrics.json` (ré-entraînement ou
   réconciliation).
2. Copier le fichier à l'identique dans l'application :

   ```bash
   cp ml/modele/metrics.json android/app/src/main/assets/metrics.json
   ```

3. Vérifier que le JSON est valide et que les 8 clés sont présentes :

   ```bash
   python -m json.tool android/app/src/main/assets/metrics.json
   ```

4. Rebuild et contrôler le repli hors ligne (serveur coupé) sur l'émulateur.

> Ne jamais modifier `assets/metrics.json` à la main avec des valeurs inventées :
> toujours repartir de `ml/modele/metrics.json` produit par l'entraînement.

# 🇫🇷 GlucoCalculateur

Une application toute simple destinée aux personnes diabétiques pour leur permettre de calculer facilement et de suivre leur consommation de glucides.  
L'idée est de proposer une alternative gratuite et facile d'utilisation pour calculer ses glucides et pouvoir adapter ses doses d'insulines.

L'app fonctionne en 3 onglets:
  - Ajout d'aliments de bases
  - Ajout de recettes
  - Ajout de repas

    
<div>
  <img src="https://github.com/user-attachments/assets/e2d8f179-2311-4ff7-b4bd-5dd52c4d17f5" width="24%">
  <img src="https://github.com/user-attachments/assets/e0b31fbd-7698-4690-ad51-d0c34d22eb40" width="24%">
  <img src="https://github.com/user-attachments/assets/51bc3949-e3a7-45a5-b061-4636c4779108" width="24%">
  <img src="https://github.com/user-attachments/assets/6d663465-9215-47b6-8c2a-83cac4f85497" width="24%">
</div>  

<br>

## Import et export

Tout se passe dans les paramètres de l'app.

### Aliments et recettes (CSV)

L'import d'aliments ou de recettes par fichier CSV est faisable, vous pouvez utiliser le fichier de données disponible avec la version 1.0.2 comme point de départ ([DBglucides.csv](https://github.com/Enneite-fr/GlucoCalculateur/releases/download/v1.0.2/DBglucides.csv)).  
Penser à créer un aliment neutre en glucides (l'eau par exemple) pour respecter les proportions lors de la création d'une recette.

Aliments : `nom ; glucides pour 100 g`

```csv
Aliment;Glucides pour 100 g
Farine de blé tendre ou froment T65;71,5
Eau;0
```

Recettes : `recette ; ingrédient ; poids en grammes`, avec une ligne par ingrédient

```csv
Recette;Ingrédient;Poids (g)
Pâte à pain;Farine de blé tendre ou froment T65;500
Pâte à pain;Eau;325
```

  - Les colonnes sont séparées par un point-virgule, les décimales s'écrivent avec une virgule ou un point.
  - La ligne d'en-tête est facultative.
  - Importez les aliments avant les recettes : une recette dont un ingrédient est inconnu est ignorée.
  - Un aliment ou une recette qui porte déjà le même nom est mis à jour.

### Sauvegarde complète (JSON)

À partir de la version 1.1.0, la sauvegarde complète regroupe les aliments, les recettes et les repas dans un seul fichier, pratique pour changer de téléphone.  
À l'import, les repas déjà présents ne sont pas ajoutés une deuxième fois.

## Attention

Ce projet est entièrement réalisé avec l'aide de Google Gémini et Android Studio. Je ne suis pas développeur.  
Cette application devait répondre à un besoin d'un proche je ne garanti donc aucun support dédié ni l'ajout de fonctionnalité dans le futur.

## Virus Total Scan
SHA-256 (version 1.2.0) : 5950e927438800faca33a75c8677192bdf0e3d329936ba4907bd4ecf2b7ad9d7

# 🇬🇧 GlucoCalculator

A simple app designed for people with diabetes to help them easily calculate and track their carbohydrate intake.
The idea is to offer a free, easy-to-use alternative for calculating carbohydrates and adjusting insulin doses.

The app features three tabs:
  - Add basic foods
  - Add recipes
  - Add meals

    
<div>
  <img src="https://github.com/user-attachments/assets/e2d8f179-2311-4ff7-b4bd-5dd52c4d17f5" width="24%">
  <img src="https://github.com/user-attachments/assets/e0b31fbd-7698-4690-ad51-d0c34d22eb40" width="24%">
  <img src="https://github.com/user-attachments/assets/51bc3949-e3a7-45a5-b061-4636c4779108" width="24%">
  <img src="https://github.com/user-attachments/assets/6d663465-9215-47b6-8c2a-83cac4f85497" width="24%">
</div>  

<br>


You can switch to English in the app settings.

## Import and Export

Everything is in the app settings.

### Foods and recipes (CSV)

You can import foods or recipes via a CSV file; you can use the data file provided with version 1.0.2 as a starting point ([DBglucides.csv](https://github.com/Enneite-fr/GlucoCalculateur/releases/download/v1.0.2/DBglucides.csv), in French).  
Consider creating a carbohydrate-neutral food (water, for example) to maintain the correct proportions when creating a recipe.

Foods: `name ; carbs per 100 g`

```csv
Food;Carbs per 100 g
Wheat flour;71.5
Water;0
```

Recipes: `recipe ; ingredient ; weight in grams`, with one line per ingredient

```csv
Recipe;Ingredient;Weight (g)
Bread dough;Wheat flour;500
Bread dough;Water;325
```

  - Columns are separated by a semicolon; decimals can use a point or a comma.
  - The header line is optional.
  - Import foods before recipes: a recipe with an unknown ingredient is skipped.
  - A food or recipe that already has the same name is updated.

### Full backup (JSON)

From version 1.1.0, the full backup puts foods, recipes and meals in a single file, which is handy when changing phones.  
When importing, meals that are already there are not added a second time.

## Important Notice

This project was developed entirely using Google Gemini and Android Studio. I am not a developer.
This app was created to meet the needs of a loved one, so I cannot guarantee any dedicated support or future feature updates.

## VirusTotal Scan
SHA-256 (version 1.2.0): 5950e927438800faca33a75c8677192bdf0e3d329936ba4907bd4ecf2b7ad9d7

## Publication

Création de la clé, signature, publication automatique et mise en ligne sur le Play Store : voir [PUBLICATION.md](PUBLICATION.md). Politique de confidentialité : [PRIVACY.md](PRIVACY.md).

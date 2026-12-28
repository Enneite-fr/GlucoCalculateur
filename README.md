# GlucoCalculateur

🇫🇷 [Français](#français) · 🇬🇧 [English](#english) · ⬇️ [Télécharger / Download](https://github.com/Enneite-fr/GlucoCalculateur/releases/latest)

## Français

GlucoCalculateur est une application Android gratuite qui calcule les glucides de vos repas. Elle est pensée pour les personnes diabétiques qui comptent leurs glucides.

Vous indiquez ce que vous mangez et en quelle quantité : l'app affiche le total de glucides et garde l'historique de vos repas. Vos données restent sur votre téléphone, sans compte et sans publicité. L'app n'utilise Internet que pour l'analyse de photos par une IA, si vous l'activez.

<div>
  <img src="docs/captures/repas.png" width="32%" alt="Les repas de la journée et leur total de glucides">
  <img src="docs/captures/repas-composition.png" width="32%" alt="La composition d'un repas">
  <img src="docs/captures/recettes.png" width="32%" alt="La liste des recettes et le détail des crêpes">
  <img src="docs/captures/recette-dupliquer.png" width="32%" alt="La duplication d'une recette">
  <img src="docs/captures/aliments.png" width="32%" alt="La recherche dans la liste des aliments">
  <img src="docs/captures/theme-sombre.png" width="32%" alt="Les repas en thème sombre">
</div>

### Comment ça marche

L'app a trois onglets :

  - **Aliments** : une liste d'environ 500 aliments est fournie, avec leurs glucides pour 100 g. Elle est tirée de la [table Ciqual](https://ciqual.anses.fr/) de l'Anses. Vous pouvez les modifier et ajouter les vôtres.
  - **Recettes** : indiquez les ingrédients et leur poids, l'app calcule les glucides pour 100 g de la recette. Une recette se duplique pour en créer une variante.
  - **Repas** : ajoutez des aliments et des recettes avec leur poids. Le total se calcule au fur et à mesure, pour chaque repas et pour chaque jour.

Exemple : pour 90 g de crêpes à 22,58 g de glucides pour 100 g, l'app affiche 20,32 g de glucides.

**Astuce pour les recettes :** comptez aussi les ingrédients sans glucides, car leur poids compte dans le calcul. Si vous ajoutez de l'eau, créez un aliment « Eau » à 0 g de glucides.

### Repas et recettes par photo (facultatif)

Une IA peut proposer les aliments d'un repas ou d'une recette et leur poids à partir d'une photo. Une description facultative, comme « riz complet, 150 g », l'aide à être plus juste. Vous vérifiez chaque ligne, puis l'app calcule les glucides avec vos propres aliments. Un aliment absent de votre liste peut être créé, et l'assiette enregistrée comme recette.

L'app ne fournit pas d'IA : vous connectez la vôtre.

1. Dans un repas, touchez *Analyser une photo* : l'app vous guide pas à pas. Vous pouvez aussi passer par les réglages.
2. Choisissez un service :
   - **guidés, en Europe** : Mistral AI (France), Berget AI (Suède), Infomaniak ou Lumo de Proton (Suisse) ;
   - **sur le téléphone**, s'il est compatible : Gemini Nano, après un avertissement à accepter ;
   - **réglages avancés** : Scaleway, OVHcloud, IONOS ou votre propre serveur, comme [Ollama](https://ollama.com/) ;
   - **hors Europe**, dans les réglages avancés : Google Gemini, OpenAI et Claude.
3. Collez votre clé : l'app la teste aussitôt. Gemini Nano n'en demande pas.

Ces services sont payants ou offrent un essai limité, sauf Gemini Nano, et un abonnement comme ChatGPT Plus ou Claude Pro ne suffit pas.

L'app demande votre accord avant le premier envoi à chaque service. La photo et la description lui parviennent directement, sans le lieu ni la date de la photo. La clé est chiffrée sur le téléphone et exclue de toutes les sauvegardes. Avec Gemini Nano, la photo reste sur le téléphone, mais Google reçoit des mesures techniques d'utilisation.

**L'IA se trompe, surtout sur les poids.** Pesez vos aliments chaque fois que possible et n'utilisez pas une estimation non vérifiée pour calculer une dose d'insuline.

### Réglages

Dans les paramètres, vous pouvez choisir le thème clair ou sombre et la langue : français, allemand, anglais, danois, espagnol, finnois, italien, néerlandais, norvégien, polonais, portugais (Portugal ou Brésil) ou suédois. Le pays choisi fixe le séparateur décimal et le format des dates et des heures. Les noms des aliments fournis restent en français.

### Installation

L'app fonctionne à partir d'Android 9.

1. Sur votre téléphone, téléchargez le fichier `.apk` de la [dernière version](https://github.com/Enneite-fr/GlucoCalculateur/releases/latest).
2. Ouvrez-le et, si Android le demande, autorisez l'installation depuis cette source.

**Vous utilisez la version 1.0.2 ?** La nouvelle app s'installe à côté de l'ancienne et ne reprend pas ses données. Exportez vos aliments et vos recettes en JSON depuis les paramètres de l'ancienne, puis importez le fichier dans la nouvelle. La version 1.0.2 n'exporte pas les repas : gardez-la installée si vous voulez conserver votre historique.

### Import et export

Tout se passe dans les paramètres de l'app.

#### Sauvegardes automatiques

  - **Sauvegarde Android** : si elle est activée sur votre téléphone, Android copie les données de l'app dans votre compte Google. Vous les retrouvez en réinstallant l'app ou en changeant de téléphone.
  - **Sauvegarde dans un dossier** : choisissez un dossier et l'app y dépose un fichier chaque jour ou chaque semaine, seulement si vos données ont changé. Elle garde les 10 dernières sauvegardes. Le bouton *Restaurer* les remet dans l'app sans supprimer vos données actuelles.

**Vers un cloud ou votre serveur** (Nextcloud, WebDAV, SFTP, FTP…) : l'app n'envoie pas elle-même ses sauvegardes, mais une application de synchronisation comme [FolderSync](https://foldersync.io/) peut envoyer le dossier à sa place :

1. Dans GlucoCalculateur, choisissez un dossier, par exemple `Documents/GlucoCalculateur`. Android n'accepte ni la racine du stockage ni le dossier Téléchargements.
2. Dans l'application de synchronisation, ajoutez le compte de votre serveur, puis une synchronisation programmée de ce dossier **du téléphone vers le serveur**.

Les fichiers ne sont pas chiffrés et contiennent l'historique de vos repas : préférez SFTP ou HTTPS à FTP, qui envoie tout en clair.

#### Sauvegarde complète (JSON)

Elle regroupe les aliments, les recettes et les repas dans un seul fichier, pratique pour changer de téléphone. À l'import, les repas déjà présents ne sont pas ajoutés une deuxième fois.

#### Aliments et recettes (CSV)

Ces fichiers se modifient dans un tableur. Vous pouvez partir de [DBglucides.csv](https://github.com/Enneite-fr/GlucoCalculateur/releases/download/v1.0.2/DBglucides.csv), fourni avec la version 1.0.2.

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

#### Repas (CSV)

`date ; heure ; repas ; élément ; poids en grammes ; glucides pour 100 g ; glucides`, avec une ligne par élément de repas

```csv
Date;Heure;Repas;Élément;Poids (g);Glucides pour 100 g;Glucides (g)
2026-11-11;12:30;Déjeuner;Pâte à pain;150;43,33;65
2026-11-11;12:30;Déjeuner;Pomme;120;12;14,4
```

  - Les lignes de même date, heure et nom forment un seul repas.
  - Un repas de même nom, à la même date et à la même heure qu'un repas enregistré, n'est ni ajouté ni modifié.
  - Un élément qui porte le nom d'un aliment ou d'une recette de l'app lui est relié et suit ses glucides actuels. Sinon, les glucides pour 100 g du fichier sont utilisés.
  - La dernière colonne est ignorée à l'import : l'app recalcule les glucides.
  - Si une ligne d'un repas est invalide, le repas entier est ignoré et la ligne est signalée.

### À savoir

GlucoCalculateur est une aide au calcul, pas un dispositif médical : elle ne donne ni diagnostic ni conseil médical. Vérifiez les valeurs des aliments que vous utilisez et suivez les recommandations de votre équipe soignante.

Ce projet est entièrement réalisé avec l'aide de Google Gemini puis de Claude Code. Je ne suis pas développeur. Cette application répond initialement au besoin d'un proche : je ne garantis donc ni support dédié, ni ajout de fonctionnalités dans le futur.

Vos données : [politique de confidentialité](PRIVACY.md).

## English

GlucoCalculateur is a free Android app that works out the carbohydrates in your meals. It is designed for people with diabetes who count carbs.

Enter what you eat and how much of it: the app shows the total carbs and keeps a history of your meals. Your data stays on your phone, with no account and no ads. The app uses the Internet only for photo analysis by an AI, if you turn it on.

The [screenshots above](#français) show the app in French. You can switch it to English in the settings, but the built-in food names are in French only.

### How it works

The app has three tabs:

  - **Food**: a list of about 500 foods is included, with their carbs per 100 g. It comes from the [Ciqual table](https://ciqual.anses.fr/) published by Anses, the French food safety agency. You can edit them and add your own.
  - **Recipes**: enter the ingredients and their weights, and the app works out the carbs per 100 g of the recipe. You can duplicate a recipe to create a variant.
  - **Meals**: add foods and recipes with their weights. The total is updated as you go, for each meal and each day.

Example: for 90 g of crêpes at 22.58 g of carbs per 100 g, the app shows 20.32 g of carbs.

**Recipe tip:** include carb-free ingredients too, because their weight counts in the calculation. If you add water, create a "Water" food with 0 g of carbs.

### Meals and recipes from a photo (optional)

An AI can suggest the foods in a meal or recipe and their weights from a photo. An optional description, such as "brown rice, 150 g", helps it be more accurate. You check every line, then the app works out the carbs from your own foods. A food missing from your list can be created, and the plate saved as a recipe.

The app does not include an AI: you connect your own.

1. In a meal, tap *Analyze a photo*: the app guides you step by step. You can also start from the settings.
2. Choose a service:
   - **guided, in Europe**: Mistral AI (France), Berget AI (Sweden), Infomaniak or Proton's Lumo (Switzerland);
   - **on the phone**, if compatible: Gemini Nano, after a warning you must accept;
   - **advanced settings**: Scaleway, OVHcloud, IONOS or your own server, such as [Ollama](https://ollama.com/);
   - **outside Europe**, in the advanced settings: Google Gemini, OpenAI and Claude.
3. Paste your key: the app tests it right away. Gemini Nano does not need one.

These services charge or offer a limited trial, except Gemini Nano, and a subscription such as ChatGPT Plus or Claude Pro is not enough.

The app asks for your consent before the first upload to each service. The photo and description go to it directly, without the photo's location or date. The key is encrypted on the phone and excluded from every backup. With Gemini Nano, the photo stays on the phone, but Google receives technical usage measurements.

**The AI makes mistakes, especially on weights.** Weigh your food whenever you can, and do not use an unchecked estimate to work out an insulin dose.

### Settings

In the settings, you can choose a light or dark theme and the language: French, Danish, Dutch, English, Finnish, German, Italian, Norwegian, Polish, Portuguese (Portugal or Brazil), Spanish or Swedish. The country you choose sets the decimal separator and the date and time formats. The names of the included foods remain in French.

### Installation

The app runs on Android 9 and later.

1. On your phone, download the `.apk` file from the [latest release](https://github.com/Enneite-fr/GlucoCalculateur/releases/latest).
2. Open it and, if Android asks, allow installation from this source.

**Using version 1.0.2?** The new app installs alongside the old one and does not take over its data. Export your foods and recipes as JSON from the old app's settings, then import the file into the new one. Version 1.0.2 does not export meals: keep it installed if you want to keep your history.

### Import and export

Everything is in the app settings.

#### Automatic backups

  - **Android backup**: if it is turned on for your phone, Android copies the app's data to your Google Account. You get it back when you reinstall the app or change phones.
  - **Backup to a folder**: choose a folder and the app saves a file there every day or every week, only if your data has changed. It keeps the last 10 backups. The *Restore* button puts them back in the app without deleting your current data.

**To a cloud or your own server** (Nextcloud, WebDAV, SFTP, FTP…): the app does not send its backups itself, but a sync app such as [FolderSync](https://foldersync.io/) can send the folder for it:

1. In GlucoCalculateur, choose a folder, for example `Documents/GlucoCalculateur`. Android accepts neither the storage root nor the Download folder.
2. In the sync app, add your server account, then a scheduled sync of this folder **from the phone to the server**.

The files are not encrypted and contain your meal history: prefer SFTP or HTTPS to FTP, which sends everything in the clear.

#### Full backup (JSON)

It puts foods, recipes and meals in a single file, which is handy when changing phones. When importing, meals that are already there are not added a second time.

#### Foods and recipes (CSV)

You can edit these files in a spreadsheet. [DBglucides.csv](https://github.com/Enneite-fr/GlucoCalculateur/releases/download/v1.0.2/DBglucides.csv) (in French), provided with version 1.0.2, is a good starting point.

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

#### Meals (CSV)

`date ; time ; meal ; item ; weight in grams ; carbs per 100 g ; carbs`, with one line per meal item

```csv
Date;Time;Meal;Item;Weight (g);Carbs per 100 g;Carbs (g)
2026-11-11;12:30;Lunch;Bread dough;150;43.33;65
2026-11-11;12:30;Lunch;Apple;120;12;14.4
```

  - Lines with the same date, time and name make up one meal.
  - A meal with the same name, date and time as a saved one is neither added nor changed.
  - An item named like a food or recipe in the app is linked to it and follows its current carbs. Otherwise the file's carbs per 100 g are used.
  - The last column is ignored when importing: the app works out the carbs again.
  - If a line of a meal is invalid, the whole meal is skipped and the line is reported.

### Good to know

GlucoCalculateur is a calculation aid, not a medical device: it gives no diagnosis and no medical advice. Check the values of the foods you use and follow your care team's recommendations.

This project was developed entirely with the help of Google Gemini and Claude Code. I am not a developer. The app was created to meet the needs of a loved one, so I cannot guarantee dedicated support or future features.

Your data: [privacy policy](PRIVACY.md).

## Vérifier le fichier / Check the file

`GlucoCalculateur-v1.2.0.apk` · [VirusTotal](https://www.virustotal.com/gui/file/5950e927438800faca33a75c8677192bdf0e3d329936ba4907bd4ecf2b7ad9d7)

SHA-256 : `5950e927438800faca33a75c8677192bdf0e3d329936ba4907bd4ecf2b7ad9d7`

## Projet / Project

Publier une nouvelle version / Publishing a new version : [PUBLICATION.md](PUBLICATION.md) · Licence / License : [GNU GPL v3](LICENSE)

Aliments fournis / Included foods : Anses, table de composition nutritionnelle des aliments Ciqual, <https://ciqual.anses.fr/>, [Licence Ouverte / Open Licence](https://www.data.gouv.fr/pages/legal/licences/etalab-2.0).

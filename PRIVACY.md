# Politique de confidentialité de GlucoCalculateur

🇫🇷 Français · 🇬🇧 [English](#privacy-policy-for-glucocalculateur)

*Dernière mise à jour : 25 décembre 2026*

Cette politique concerne l'application Android GlucoCalculateur (`fr.enneite.glucocalculateur`), éditée par Enneite.

**En bref :** l'application fonctionne sur votre appareil. Son éditeur ne reçoit, ne consulte et ne vend aucune de vos données. Une photo de repas n'est envoyée à un service d'IA que si vous en connectez un et choisissez une photo à analyser.

## Données enregistrées par l'application

L'application enregistre sur votre appareil ce que vous y saisissez :

- les aliments et leurs glucides pour 100 g ;
- les recettes, leurs ingrédients et leurs poids ;
- les repas, avec leur nom, leur date, leur heure et leur composition ;
- vos réglages (thème et langue) ;
- si vous connectez une IA : le service choisi, son adresse, le modèle et votre clé API.

L'historique de vos repas peut donner des indications sur votre santé. Il sert uniquement à calculer et à afficher vos glucides dans l'application.

L'application ne demande ni nom, ni adresse e-mail, ni compte.

## Collecte et partage

L'application n'envoie aucune donnée à son éditeur. Elle ne contient ni publicité, ni outil de mesure d'audience, ni suivi. Elle n'envoie rien à des tiers, sauf pour l'analyse de photo décrite ci-dessous, seule fonction qui utilise l'accès à Internet. Elle ne demande pas l'autorisation d'accéder à votre position, à vos contacts ou à l'ensemble de vos photos.

## Analyse de photo par une IA (facultative)

Cette fonction est inactive tant que vous n'avez pas connecté une IA de votre choix : Google Gemini, OpenAI, Claude (Anthropic), Mistral, Lumo (Proton), Infomaniak, Scaleway, OVHcloud, une adresse que vous saisissez ou Gemini Nano, intégré à certains téléphones.

- **Ce qui est envoyé** : la photo que vous prenez ou choisissez, réduite et sans son lieu ni sa date, la description que vous écrivez éventuellement, une consigne fixe et votre clé API. Vos aliments, vos recettes et l'historique de vos repas ne sont pas envoyés.
- **À qui** : directement au service que vous avez connecté, sans passer par l'éditeur de l'application. Ce service traite la photo et la description selon ses propres conditions, éventuellement hors de l'Union européenne. Certaines offres gratuites utilisent les données reçues pour améliorer leurs produits : consultez ses conditions avant de l'utiliser.
- **Sur votre appareil** : la photo prise depuis l'application est supprimée quand vous quittez l'écran d'analyse. La clé API est chiffrée et exclue des sauvegardes.
- **Avec Gemini Nano** : la photo et la description sont analysées sur votre téléphone et n'en sortent pas. Le composant de Google utilisé, ML Kit, peut envoyer à Google des informations techniques sur l'appareil et l'utilisation de la fonction (modèle du téléphone, identifiants techniques, langue, durée, erreurs), sans la photo, la description ni la réponse. C'est aussi le cas quand l'écran de connexion vérifie si votre téléphone est compatible. Voir les [conditions de ML Kit](https://developers.google.com/ml-kit/terms).
- **Pour arrêter** : touchez « Oublier cette clé » dans l'écran de connexion. Vous pouvez aussi révoquer la clé auprès du service.

Évitez de photographier des personnes, une ordonnance ou tout autre document personnel. Une adresse en `http://`, non chiffrée, n'est acceptée que sur votre réseau local.

## Sauvegarde Android

Si la sauvegarde est activée sur votre appareil, Android peut copier les données de l'application dans votre compte Google et les transférer lors d'un changement de téléphone. Cette sauvegarde est gérée par Android et par Google, selon les [règles de confidentialité de Google](https://policies.google.com/privacy). L'éditeur de l'application n'y a pas accès. Vous pouvez la désactiver dans les paramètres de votre appareil.

## Import et export

L'application lit ou crée un fichier CSV ou JSON uniquement quand vous le demandez, à l'emplacement que vous choisissez, sauf si vous activez la sauvegarde automatique décrite ci-dessous. Un fichier exporté n'est pas chiffré : vous décidez où le conserver et avec qui le partager.

## Sauvegarde automatique dans un dossier

Si vous activez cette option, l'application dépose régulièrement un fichier JSON dans le dossier que vous avez choisi et y garde les 10 dernières sauvegardes. Ces fichiers contiennent vos aliments, vos recettes et vos repas, et ne sont pas chiffrés. L'application ne les envoie nulle part. Si vous choisissez un dossier géré par une autre application, ou synchronisé par elle, cette application applique sa propre politique de confidentialité. Vous pouvez désactiver l'option à tout moment ; les fichiers déjà créés restent dans le dossier.

## Sécurité

Les données sont enregistrées dans l'espace privé de l'application, auquel Android interdit l'accès aux autres applications. Le verrouillage de votre appareil contribue à les protéger.

## Conservation et suppression

Les données restent sur votre appareil jusqu'à ce que vous les supprimiez. Vous pouvez :

- supprimer un aliment, une recette ou un repas dans l'application ;
- tout effacer dans les paramètres Android de l'application, ou en la désinstallant.

Les fichiers que vous avez exportés et les sauvegardes Android sont à supprimer séparément. L'éditeur ne détient aucune donnée et n'a donc rien à supprimer de son côté.

## Liens externes

Les paramètres de l'application contiennent des liens vers GitHub, qui s'ouvrent dans votre navigateur. GitHub applique alors sa propre politique de confidentialité.

## Modifications

Toute modification de cette politique est publiée sur cette page, avec sa date de mise à jour.

## Contact

Pour toute question sur vos données, écrivez à l'adresse e-mail indiquée sur la fiche de l'application dans Google Play, ou ouvrez une [demande sur GitHub](https://github.com/Enneite-fr/GlucoCalculateur/issues). Les demandes GitHub sont publiques : n'y indiquez aucune information de santé.

---

# Privacy policy for GlucoCalculateur

*Last updated: December 25, 2026*

This policy covers the GlucoCalculateur Android app (`fr.enneite.glucocalculateur`), published by Enneite.

**In short:** the app works on your device. Its publisher does not receive, view or sell any of your data. A meal photo is sent to an AI service only if you connect one and choose a photo to analyze.

## Data stored by the app

The app stores what you enter on your device:

- foods and their carbs per 100 g;
- recipes, their ingredients and their weights;
- meals, with their name, date, time and contents;
- your settings (theme and language);
- if you connect an AI: the chosen service, its address, the model and your API key.

Your meal history may reveal information about your health. It is used only to calculate and display your carbs in the app.

The app does not ask for a name, an email address or an account.

## Collection and sharing

The app sends no data to its publisher. It contains no ads, analytics or tracking. It sends nothing to third parties except for the photo analysis described below, the only feature that uses Internet access. It does not request permission to access your location, your contacts or your whole photo library.

## Photo analysis by an AI (optional)

This feature is inactive until you connect an AI of your choice: Google Gemini, OpenAI, Claude (Anthropic), Mistral, Lumo (Proton), Infomaniak, Scaleway, OVHcloud, an address you enter or Gemini Nano, built into some phones.

- **What is sent**: the photo you take or choose, reduced in size and without its location or date, the description you may write, a fixed instruction and your API key. Your foods, recipes and meal history are not sent.
- **To whom**: directly to the service you connected, without going through the app's publisher. That service processes the photo and description under its own terms, possibly outside the European Union. Some free tiers use the data they receive to improve their products: read the service's terms before using it.
- **On your device**: a photo taken from the app is deleted when you leave the analysis screen. The API key is encrypted and excluded from backups.
- **With Gemini Nano**: the photo and description are analyzed on your phone and do not leave it. The Google component used, ML Kit, may send Google technical information about the device and the use of the feature (phone model, technical identifiers, language, duration, errors), without the photo, the description or the answer. This also applies when the connection screen checks whether your phone is compatible. See the [ML Kit terms](https://developers.google.com/ml-kit/terms).
- **To stop**: tap "Forget this key" on the connection screen. You can also revoke the key with the service.

Avoid photographing people, prescriptions or other personal documents. An unencrypted `http://` address is accepted only on your local network.

## Android backup

If backup is turned on for your device, Android may copy the app's data to your Google Account and transfer it when you change phones. This backup is handled by Android and Google, under [Google's privacy policy](https://policies.google.com/privacy). The app's publisher has no access to it. You can turn it off in your device settings.

## Import and export

The app reads or creates a CSV or JSON file only when you ask, in the location you choose, unless you turn on the automatic backup described below. Exported files are not encrypted: you decide where to keep them and who to share them with.

## Automatic backup to a folder

If you turn on this option, the app regularly saves a JSON file in the folder you chose and keeps the last 10 backups there. These files contain your foods, recipes and meals, and are not encrypted. The app does not send them anywhere. If you choose a folder managed or synced by another app, that app's own privacy policy applies. You can turn the option off at any time; files already created stay in the folder.

## Security

Data is stored in the app's private storage, which Android prevents other apps from accessing. Your device's screen lock helps protect it.

## Retention and deletion

Data stays on your device until you delete it. You can:

- delete a food, recipe or meal in the app;
- erase everything from the app's Android settings, or by uninstalling it.

Files you exported and Android backups must be deleted separately. The publisher holds no data, so there is nothing to delete on its side.

## External links

The app's settings contain links to GitHub, which open in your browser. GitHub's own privacy policy then applies.

## Changes

Any change to this policy is published on this page, with its update date.

## Contact

For any question about your data, write to the email address shown on the app's Google Play listing, or open a [request on GitHub](https://github.com/Enneite-fr/GlucoCalculateur/issues). GitHub requests are public: do not include any health information.

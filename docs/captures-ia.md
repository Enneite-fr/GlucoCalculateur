# Captures de l'assistant de connexion à une IA

L'assistant affiche une illustration par étape. Les captures manquantes n'apparaissent pas dans la version publiée ;
pour voir leur emplacement, compiler avec `-PemplacementsCaptures=true`.

## Ajouter une capture

1. Masquer toute clé, tout nom, tout e-mail et tout numéro de téléphone.
2. Enregistrer l'image en WebP, en largeur 1080 px au plus, dans `app/src/main/res/drawable-nodpi/`, avec le nom
   indiqué ci-dessous.
3. Dans `photo/AiProviders.kt`, ajouter `R.drawable.<nom>` à la fin de l'étape concernée.

## Liste

| Service | Étape | Ce que la capture doit montrer | Nom |
| --- | --- | --- | --- |
| Mistral AI | Créez votre compte | Le bouton de l'offre gratuite « Experiment » | `ia_mistral_compte` |
| Mistral AI | Protégez vos photos | L'option « Anonymous improvement data » désactivée | `ia_mistral_confidentialite` |
| Mistral AI | Créez puis copiez votre clé | Le bouton de création, puis la clé masquée | `ia_mistral_cle` |
| Berget AI | Créez votre compte | L'inscription | `ia_berget_compte` |
| Berget AI | Créez puis copiez votre clé | La page des clés | `ia_berget_cle` |
| Infomaniak | Créez votre compte | La page AI Tools et l'emplacement de l'ID produit | `ia_infomaniak_produit` |
| Infomaniak | Créez puis copiez votre clé | La création du token, avec l'accès AI Tools | `ia_infomaniak_cle` |
| Scaleway | Créez puis copiez votre clé | La création de la clé et sa partie secrète masquée | `ia_scaleway_cle` |
| OVHcloud | Créez puis copiez votre clé | Le menu AI Endpoints et la création de la clé | `ia_ovh_cle` |
| IONOS | Créez puis copiez votre clé | Le bouton « Generate an authentication token » | `ia_ionos_cle` |
| Lumo, si activé | Créez puis copiez votre clé | La page « API » et la gestion des clés | `ia_lumo_cle` |

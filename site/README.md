# Page de présentation

Page statique servie sur <https://glucocalculateur.enneite.fr>. Ni compilation, ni JavaScript, ni ressource externe.

- `public/` : la page, ses images et sa police
- `nginx/glucocalculateur.conf` : la configuration du site
- `compose.exemple.yml` : un nginx complet, si vous n'en avez pas encore

## Ajouter la page à un nginx existant

1. Créez un enregistrement DNS `glucocalculateur.enneite.fr` vers votre serveur.
2. Ajoutez ces deux volumes au conteneur nginx, en adaptant le chemin de gauche :

   ```yaml
   - ./glucocalculateur/public:/usr/share/nginx/glucocalculateur:ro
   - ./glucocalculateur/nginx/glucocalculateur.conf:/etc/nginx/conf.d/glucocalculateur.conf:ro
   ```

3. Recréez le conteneur avec `docker compose up -d`.

La configuration écoute en HTTP sur le port 80. Le HTTPS est à gérer par votre reverse proxy, ou à ajouter dans ce
fichier avec votre certificat.

## Ouvrir le lien Google Play

L'app est en test fermé : la page annonce « Bientôt sur Google Play ». Quand la fiche sera publique, cherchez
`Google Play :` dans `public/index.html`. Les deux commentaires contiennent les lignes à mettre à la place.

## Modifier la page

Les textes sont dans `public/index.html`. Les captures viennent de `docs/captures/`, réduites à 540 px de large et
converties en WebP. Si l'adresse change, remplacez `glucocalculateur.enneite.fr` dans `index.html` et dans la
configuration nginx.

La police Inter est sous [licence SIL OFL 1.1](public/fonts/LICENCE-inter.txt).

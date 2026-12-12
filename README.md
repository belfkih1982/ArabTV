# Arab TV — appli Android (chaînes arabes + marocaines)

Appli simple : choisir un pays (Maroc en premier), rechercher une chaîne, regarder.
Compatible Android 5.0+ donc **Android 9 inclus**. Fonctionne aussi sur **box / Android TV** à la télécommande : liste des chaînes à gauche, lecteur à droite.

## Ma playlist
Bouton « Ma playlist » : collez le lien M3U de votre liste (abonnement légal, etc.). Il est mémorisé et rechargé à chaque lancement ; les chaînes apparaissent dans « Ma playlist » du menu.

## Commandes télécommande
- Haut/Bas/Gauche/Droite : naviguer. **OK** sur une chaîne : la lancer. **OK** de nouveau : plein écran.
- En plein écran : **Haut/Bas** ou **CH+/CH-** = chaîne suivante/précédente, **OK** ou **Retour** = quitter le plein écran.


- ~450 chaînes de pays embarquées + catégories Sport (beIN Sports disponibles en listes publiques) et Dessins animés (arabe, français, anglais) (listes publiques iptv-org), mises à jour automatiquement au lancement si internet est disponible.
- Lecteur : Media3 ExoPlayer (HLS / DASH).
- Les flux gratuits sont gérés par leurs diffuseurs : certains peuvent être coupés ou limités géographiquement.

## Obtenir l'APK (méthode 1 : sans rien installer, via GitHub)
1. Créez un compte gratuit sur github.com, puis un nouveau dépôt (ex. `ArabTV`).
2. Envoyez-y tout le contenu de ce dossier (bouton « Add file > Upload files »), y compris le dossier `.github`.
3. Onglet **Actions** > « Build APK » > **Run workflow** (ou attendez qu'il démarre seul après l'envoi).
4. Quand c'est vert (3 à 6 min), ouvrez l'exécution et téléchargez l'artefact **ArabTV-apk** (un zip contenant `app-debug.apk`).
5. Copiez l'APK sur le téléphone, ouvrez-le et autorisez « sources inconnues » si Android le demande.

## Méthode 2 : Android Studio
Ouvrez ce dossier dans Android Studio > Build > Build APK(s). L'APK est dans `app/build/outputs/apk/debug/`.

## Application « Cinéma » (module `films`)
Seconde appli du dépôt (box TV + smartphone) : films du domaine public (catalogue Internet Archive, collection « feature_films »), classés par **langue** (arabe / français / anglais) et par **catégorie** (comédie, drame, action, horreur, science-fiction, policier, western, romance, animation, documentaire, famille, guerre/histoire, musical). Recherche par titre. Lecteur plein écran avec sous-titres : choix de la langue préférée (arabe / français / anglais / aucun) en haut de l'écran, bouton « CC » dans le lecteur. Les sous-titres ne sont proposés que si le film en possède.
Compilation : le même workflow produit deux artefacts, `ArabTV-apk` et `Cinema-apk`.

## Liste importée « Monde »
Entrée « 🌍 Monde (liste importée) » : environ 1 850 chaînes du monde entier, classées par pays/thème (chaînes arabes d'abord) ; le pays est indiqué entre crochets devant le nom, la recherche fonctionne dessus (ex. « [Italy] »). Retirés à l'import : chaînes israéliennes, films à la demande (VOD), liens YouTube/Twitch non lisibles et doublons.

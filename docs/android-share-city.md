# Carte de partage : de la rue à l’empire

L’image 4:5 montre le point de départ à côté de l’ère réellement atteinte, avec les illustrations déjà présentes dans le jeu et le nombre actuel de quartiers bâtis. Une partie neuve sans construction ni ère débloquée montre uniquement le point de départ. Le premier stand est visible sur la carte de départ actuelle une fois qu’il existe. La carte ne prétend pas être une capture du jeu ; elle illustre la progression.

La carte FR/EN est générée sur l’appareil au moment du partage. Elle est remise au sélecteur Android, sans envoi automatique ni serveur. Une nouvelle image n’écrase pas une carte encore ouverte ; les anciennes cartes temporaires sont supprimées lors d’un partage ultérieur. Aucun nouveau média dans l’APK.

Vérification Android : ouvrir Objectifs et toucher Partager ; contrôler l’aperçu Android sur une partie neuve et une partie ayant plusieurs ères, puis quitter le sélecteur sans publication.

La génération et l’écriture du PNG se font hors du fil de l’interface. Les appuis se regroupent dans une préparation unique par écran ; si le joueur quitte l’écran, aucun sélecteur ne s’ouvre. L’émulateur ouvre le partage depuis une partie industrielle préparée, mesure le cadre du PNG et ferme l’aperçu sans destinataire.

La vérification ne confond pas l’existence du PNG et l’ouverture du partage : elle attend l’activité système au premier plan avant de prendre sa capture. La carte ne promet pas que le jeu est déjà publié sur Google Play.

Le composant Android au premier plan peut être `ChooserActivityLauncher` même quand le composant de base est `ChooserActivity`. Le contrôle le reconnaît explicitement ; une image en cache ou une activité du jeu seule ne suffit pas.

La carte ouverte depuis la ville permet de choisir le quartier mis à l’honneur dès que deux quartiers illustrés sont construits. Le quartier choisi apparaît au premier plan, entouré d’au plus deux autres quartiers déjà bâtis. L’aperçu, le PNG et le texte du partage utilisent la même sélection et les mêmes niveaux, figés à l’ouverture. Aucun fichier n’est créé en changeant de quartier. Les partages rapides restent sur le quartier le plus avancé.

Au prochain contrôle Android groupé, ouvrir la carte avec plusieurs quartiers, changer le quartier à l’honneur, vérifier que les deux descriptions diffèrent et que le cache reste inchangé. Vérifier également l’accès aux boutons sur petit écran avec le texte à 120 %, puis exporter sans envoyer pour comparer le PNG à l’aperçu.

Le bâtiment vedette se distingue par un halo doré et une ombre au sol ; les autres bâtiments gardent leur silhouette en arrière-plan. Les illustrations sont décodées à une taille adaptée au cadre, sans appliquer la densité de l’écran au PNG. Les dimensions restent 540 × 675 pour l’aperçu et 1080 × 1350 pour l’export.

Le reçu d’une nouvelle construction propose la carte lorsque celle-ci est débloquée. Le quartier qui vient d’être bâti est mis à l’honneur, même s’il est moins avancé qu’un autre. Fermer l’aperçu ramène au même reçu et à la même position. Ce raccourci ne relance ni achat ni partage. Au prochain contrôle Android, ouvrir la carte depuis le reçu, vérifier le quartier sélectionné et revenir au montant réellement payé sans second débit ni PNG en cache.

Le reçu fige le prix payé et les gains du portefeuille constatés à la construction, hors bonus temporaires. Le gain hors ligne n’apparaît que si le portefeuille produit réellement davantage hors ligne. Les taux courants et le recrutement restent des informations séparées.

Sur Android 10 et versions ultérieures, le bouton « Enregistrer l’image » crée le PNG 1080 × 1350 dans Images / Zero to Empire, sans sélecteur de partage ni permission de stockage. La galerie ne voit le fichier qu’après écriture complète. Sur les appareils plus anciens, le partage Android reste disponible. Au contrôle Android groupé, vérifier le PNG, son quartier vedette et l’absence de fichier lors d’un simple aperçu.

Le choix du quartier se fait dans une liste des quartiers construits, avec le quartier actif signalé visuellement et aux lecteurs d’écran. Le parcours Android vérifie désormais la sélection par nom et la création d’un seul PNG complet de 1080 × 1350 dans la galerie de l’émulateur. Le contrôle visuel du quartier figurant sur le PNG reste distinct.

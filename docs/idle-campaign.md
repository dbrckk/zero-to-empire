# Zero to Empire · Campagne v5

Le guide de départ propose six objectifs jusqu’à l’ascension. Il peut être ignoré. Le terminer rapporte 20 gemmes. La barre de capital indique les revenus, le temps de bonus restant et les récompenses disponibles.

## Dynastie

- **Bilan** regroupe les missions, le calendrier des bonus, les maîtrises et les derniers gains. Les objectifs utilisent 12 modèles quotidiens et 10 modèles hebdomadaires déclinés en quatre niveaux, filtrés selon la progression.
- **Automatisation** permet d’anticiper les dépenses, d’exclure des commerces et de réserver du capital. Le franchissement des paliers et le recrutement automatiques demandent une activation. Les gérants investissent en jeu uniquement.
- **Merveilles** présente six chantiers de cinq étapes à partir de la dernière ère. Quand les conditions de niveau et de production sont remplies, les investissements automatiques préservent le prix du chantier.
- **Expéditions** s’ouvre après la sixième merveille. Asterra, Ferrum et Nébulis comportent chacune six secteurs de trois étapes. Le joueur choisit la route et l’équipement d’une expédition à la fois. Les conquêtes donnent successivement +5 % de revenus, −5 % sur les recrutements et une heure d’absence rémunérée supplémentaire. Les trois mondes permettent de réunir 36 reliques.

Au retour, les gains des commerces gérés sont déjà crédités. Le plan de réinvestissement propose de mobiliser 25, 50, 75 ou 100 % du gain, sous réserve de l’épargne protégée. Il est possible de retirer des achats, de rétablir les suggestions ou de conserver le capital. Seule la confirmation dépense des fonds.

Après les six merveilles et les 54 étapes d’expédition, le bilan de l’empire devient accessible dans la Dynastie et après la dernière découverte. Il présente les trois colonies, le record de capital, les ascensions et les reliques. Les parties qui avaient déjà terminé la campagne y accèdent aussi. Le musée et la transcendance prolongent la partie après le bilan.

Chaque ascension permet de choisir une spécialisation. Les 14 commerces gardent leurs maîtrises aux niveaux 25, 50, 100, 250 et 500, soit +2 % par palier acquis. Les neuf premiers cycles de transcendance attribuent chacun un point à répartir entre trois branches. Les suivants donnent des étoiles.

## Simulation sur 180 jours

Avec Java 17 et GRADLE_HOME pointant vers Gradle 8.13, exécuter `tools/android/campaign_pacing.sh`. Le départ est fixé au lundi 5 janvier 2026 à 9 h UTC. Un toucher et une décision d’achat toutes les deux secondes, sans achat réel, dépense de gemmes, cadeau quotidien ni vidéo. Le simulateur commence par un stand de niveau 5 et une boutique de niveau 1, privilégie ensuite le rendement et évite une ascension pendant les 45 dernières secondes de chaque session. Après les merveilles, il lance les trajets rapides avec scanner à la prochaine connexion.

Le mode manuel désactive les réinvestissements des gérants. Le mode auto autorise jusqu’à quatre décisions de gérants par seconde. Le troisième mode ajoute au mode auto la confirmation de chaque plan de retour à 75 %. Les résultats dépendent des choix, du calendrier et des horaires de connexion.

| Profil quotidien | Mode | Ascension en temps actif | Ère 11 | Merveille 1 | Merveille 6 | Colonie 3 |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Industriel 3 × 5 min | Manuel | 5 min 01 | J7 | J8 | J33 | J69 |
| Industriel 3 × 5 min | Auto | 5 min 01 | J7 | J8 | J26 | J62 |
| Industriel 3 × 5 min | Auto + retour | 5 min 01 | J7 | J9 | J26 | J62 |
| Investisseur 1 × 5 min | Manuel | 5 min 01 | J20 | J23 | J42 | J97 |
| Investisseur 1 × 5 min | Auto | 5 min 01 | J21 | J24 | J55 | J110 |
| Investisseur 1 × 5 min | Auto + retour | 5 min 01 | J21 | J26 | J55 | J110 |
| Entrepreneur 6 × 20 min | Manuel | 5 min 13 | J3 | J4 | J54 | J90 |
| Entrepreneur 6 × 20 min | Auto | 5 min 13 | J3 | J4 | J47 | J83 |
| Entrepreneur 6 × 20 min | Auto + retour | 5 min 13 | J3 | J4 | J47 | J83 |

Dans les sessions de cinq minutes, la première ascension tombe au début de la deuxième session, après les revenus d’absence. Les neuf parcours atteignent 10 cycles, 9 points investis et 36 reliques dans la fenêtre simulée. L’automatisation ralentit le profil à une seule connexion par jour. Pour ce profil, privilégier les achats manuels si le but est de finir au plus vite.

L’option `--stand-first` simule deux jours en poussant le stand au niveau 10 avant la boutique. Maya arrive à 67 secondes contre 119 pour le scénario principal. L’ascension devient possible à 4 min 13, sous la cible de 5 à 10 minutes. Ces durées excluent les temps de lecture et les interactions avec les dialogues.

## Vérification avant distribution

- Lancer le scénario Android `tools/android/emulator_functional_smoke.sh` et examiner les captures, dont `campaign.png`, `asterra.png` et `ferrum.png`. Vérifier les petits écrans et le défilement en français et en anglais.
- Vérifier les vidéos avec les identifiants de test. Attendre 60 secondes actives lors de la première session locale puis fermer un bilan de palier, d’ère ou d’ascension. Contrôler que la vidéo ne coupe pas les actions. Une absence de 30 minutes ou un redémarrage le même jour fait passer le délai à 120 secondes. Une vidéo volontaire affichée relance le compteur.
- En production, choisir un bloc interstitiel vidéo uniquement dans AdMob avant d’activer `-PAUTOMATIC_VIDEO_ADS=true`. Le SDK interstitiel ne garantit pas à lui seul un format vidéo. Sans cette propriété, les vidéos volontaires restent disponibles sous réserve du consentement et de la disponibilité des annonces.
- Tester avec un compte Play de licence les achats en attente, les restaurations et la fermeture du jeu après crédit. Vérifier que Supprimer les pubs désactive les interstitiels et conserve les récompenses volontaires.
- Le format v5 accepte les exports v1 à v4. Les droits d’achat restent locaux et les jetons de transaction restent dans le stockage privé. L’import manuel ne constitue pas un mécanisme de validation antifraude.

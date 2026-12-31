# Campagne idle

Le bouton Dynastie dans Empire ouvre le bilan, les missions du jour, les réglages des gérants et les merveilles. Les seuils de rang sont affichés à gauche des options. Le passage automatique des paliers et le recrutement sont désactivés par défaut. Les gérants investissent uniquement en jeu. Hors ligne, seuls les commerces gérés produisent, à 75 % ou 90 % selon la spécialisation.

## Équilibrage

Pour reproduire les mesures, définir GRADLE_HOME sur une distribution Gradle 8.13 et exécuter `tools/android/campaign_pacing.sh` avec Java 17 ou supérieur. La simulation couvre 90 jours à partir du lundi 5 janvier 2026 à 9 h UTC. Elle utilise les règles du jeu, un toucher toutes les deux secondes, les coffres de palier et les revenus hors ligne. Elle exclut les dépenses de gemmes, les vidéos, les achats réels et les cadeaux quotidiens. Les achats sont pilotés par le simulateur, sans les réinvestissements automatiques des gérants. Il évite de relancer une partie dans les 45 dernières secondes d’une session et garde sa dernière partie pour les chantiers.

| Profil | Sessions par jour | Première ascension en secondes actives | Dernière ère | Première merveille | Six merveilles |
| --- | --- | ---: | ---: | ---: | ---: |
| Industriel | 3 × 5 min | 301 | J7 | J8 | J33 |
| Investisseur | 1 × 5 min | 301 | J21 | J25 | J55 |
| Entrepreneur | 6 × 20 min | 313 | J3 | J4 | J47 |

Pour les sessions de cinq minutes, la première ascension tombe au début de la deuxième session, après les revenus d’absence. Les résultats dépendent du calendrier et des choix de dépenses. Les profils ne représentent pas des données de joueurs.

## Vérification avant distribution

- Lancer le scénario Android `tools/android/emulator_functional_smoke.sh` et examiner les captures, dont `campaign.png`. Vérifier les petits écrans et le défilement en français et en anglais.
- Vérifier les vidéos avec les identifiants de test. Attendre 60 secondes actives lors de la première session locale puis fermer un bilan de palier, d’ère ou d’ascension. Contrôler que la vidéo ne coupe pas les actions. Une absence de 30 minutes ou un redémarrage le même jour fait passer le délai à 120 secondes. Une vidéo volontaire affichée relance le compteur.
- En production, choisir un bloc interstitiel vidéo uniquement dans AdMob avant d’activer `-PAUTOMATIC_VIDEO_ADS=true`. Le SDK interstitiel ne garantit pas à lui seul un format vidéo. Sans cette propriété, les vidéos volontaires restent disponibles sous réserve du consentement et de la disponibilité des annonces.
- Tester avec un compte Play de licence les achats en attente, les restaurations et la fermeture du jeu après crédit. Vérifier que Supprimer les pubs désactive les interstitiels et conserve les récompenses volontaires.
- Le format v4 accepte les exports v1 à v3. Les droits d’achat restent locaux et les jetons de transaction restent dans le stockage privé. L’import manuel ne constitue pas un mécanisme de validation antifraude.

# Zero to Empire : passage à une version Android publiable

Ce guide concerne la [PR brouillon #259](https://github.com/dbrckk/zero-to-empire/pull/259). Une compilation réussie n'autorise ni fusion, ni signature, ni publication. Les contrôles ci-dessous distinguent un parcours reproductible sur émulateur d'un essai sur téléphone et d'une vérification des services Play.

## Ce qui a déjà été observé

| Parcours | Résultat et périmètre |
| --- | --- |
| Récompenses groupées | [Sur émulateur](https://github.com/dbrckk/zero-to-empire/actions/runs/52177772986), trois missions annoncent 57 gemmes ; 57 sont versées, conservées après relance et non proposées une seconde fois. Ne couvre pas le versement réel depuis les écrans Succès ou Défis. |
| Défis et devis | [Sur émulateur](https://github.com/dbrckk/zero-to-empire/actions/runs/52180688389), le devis sépare les revenus en jeu et hors ligne. Une sauvegarde représentative d'une après-ascension garde un défi déjà réclamé terminé et propose l'objectif à 350/500. L'ascension elle-même n'a pas été jouée dans ce scénario. |
| Retour après absence | Le reçu rappelle que le capital de base est déjà versé et qu'aucune pub n'est requise. L'affichage détaillé des entreprises productives, le mode épargne dans la ville et la reprise brève doivent être confirmés sur le candidat qui les contient. |

Pour chaque candidat, conserver son SHA, les liens vers Android CI et Android Emulator Smoke, et les marqueurs réellement observés. Ne pas reprendre un résultat d'un SHA précédent pour valider un changement ultérieur. Les captures d'émulateur et les journaux n'attestent pas le rendu, l'audio, la fluidité ou la chauffe sur un Redmi.

## Parcours final sur téléphone

Ne pas désinstaller une installation existante pour simuler une mise à jour. Utiliser une sauvegarde et un appareil autorisés ; relever les soldes et droits avant modification. Ne pas effectuer d'achat réel pour obtenir une preuve.

1. **Première partie.** Ouvrir la ville, acheter le premier stand, observer son revenu, engager Maya et identifier le prochain achat. Noter le premier endroit où le joueur cherche quoi faire. Essayer aussi le guide masqué puis réactivé.
2. **Épargne et revenu.** Comparer le devis avec et sans gérant. Mettre les achats automatiques en pause sur une somme insuffisante ; vérifier qu'aucun niveau ne s'achète seul, mais que le capital augmente. Reprendre depuis la ville et vérifier la cohérence dans Gérants. L'estimation exclut les bonus temporaires ; elle ne doit pas promettre un délai quand les gérants réinvestissent.
3. **Retour et sauvegarde.** Quitter brièvement, puis suffisamment longtemps pour déclencher le reçu. Les gains sont versés une seule fois ; un retour bref ne bloque pas la ville. Après une absence qui dépasse le plafond, ouvrir Automatisation profonde depuis le reçu : le prochain plafond doit apparaître sans achat. Après une relance forcée, vérifier le solde de gemmes et les missions déjà réclamées. Essayer au moins une fois avec connexion coupée.
4. **Lisibilité et fluidité.** Vérifier les écrans Ville, Objectifs et Gérants en français et à 120 % de taille de police. Sur une partie d'au moins dix minutes, noter les ralentissements et la chauffe en plus de la cadence, puis vérifier les réglages de son, vibration et mouvements réduits. Pas de note de fluidité basée seulement sur l'émulateur.
5. **Retour de frappe.** Appuyer sur le Cœur avec et sans mouvements réduits : le montant doit correspondre au gain réellement ajouté, avec une confirmation statique quand les animations sont coupées. Le bouton du guide doit respecter le réglage de vibration. Vérifier la lisibilité et TalkBack sur téléphone.
6. **Services Play, séparément.** Sur un compte de licence autorisé et sans dépense réelle, contrôler achat en attente, interruption, restauration et absence de double versement ; comparer le reçu au solde. Pour la publicité facultative, contrôler indisponibilité, annulation et succès : le revenu de base ne doit jamais dépendre du réseau ni d'une vidéo. Pour les détails de sauvegarde, voir [Fiabilité Android](android-save-reliability.md).

### Cas limites à couvrir pour la boutique

- Sur une sauvegarde isolée, tester un lot de 120 gemmes lorsqu'il reste exactement 120 places, puis avec 119 places. Le premier peut s'ouvrir ; le second ne doit pas ouvrir la feuille de paiement et doit indiquer une seule gemme à dépenser. Répéter à 120 % avec le bouton Restaurer les achats.
- Pour un achat consommable autorisé en environnement de licence, simuler un paiement en attente, remplir ensuite le portefeuille, puis confirmer le paiement. Le jeu ne doit ni créditer une partie du lot ni finaliser la transaction avant d'avoir la place et une sauvegarde durable. Après avoir libéré la place et restauré, confirmer un crédit unique après relance. Un versement différé n'est pas garanti si la transaction expire ou est remboursée.
- Contrôler séparément le Pack de départ : après confirmation Play sur un portefeuille trop plein, le pack apparaît « À créditer », sans bonus partiel ni nouvel achat. Libérer la place puis utiliser Restaurer les achats : 250 gemmes et un seul bonus de production. Relancer et restaurer à nouveau : aucun deuxième crédit. Les packs déjà marqués livrés dans les anciennes sauvegardes ne sont pas redistribués. Ne pas traiter ce scénario comme validé sans un compte de licence.
- Confirmer un achat permanent pendant qu'une restauration précédente est encore active. Le bouton indique que la restauration est en cours et ne déclenche pas un deuxième appel. Le lot confirmé ne redevient ni achetable ni en attente. Un contrôle ultérieur, distinct, doit encore refléter une éventuelle révocation Play.

## Décision

- **Bloquant :** perte ou duplication de progression, sortie inopinée, écran inaccessible, annonce de gain différente du solde, ou publicité imposée pour poursuivre.
- **À corriger avant diffusion :** tutoriel qui n'explique pas le prochain geste, texte tronqué, rythme d'image instable, commandes d'épargne divergentes entre écrans.
- **Après feu vert :** préparer un seul artefact final sur le SHA vérifié, consigner le canal et demander l'autorisation de publier. Pas de démo ni de diffusion automatique.

Consigner : `SHA | appareil / Android | scénario | attendu | observé | preuve | décision`.

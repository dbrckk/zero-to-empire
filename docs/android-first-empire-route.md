# Premiers pas dans Zero to Empire

Le parcours commence dans la ville. Le guide dans le dock montre une seule action utile : ouvrir le stand, l'améliorer jusqu'au premier palier ×2, ouvrir la supérette si elle aide à financer la suite, puis recruter Maya. Le joueur peut aussi utiliser la ville et la navigation habituelles ou masquer le guide. Coûts, courbe de revenus et sauvegardes existantes restent inchangés.

Au premier recrutement de Maya dans le parcours guidé, l'écran explique le revenu hors ligne de base pour une minute, sans bonus temporaire ou événement. Cela ne nécessite pas de publicité. Le rythme cible (stand ≤ 15 s, palier ≤ 2 min, Maya en 3–5 min) doit être mesuré sur des parties neuves non préremplies ; ce ne sont pas des résultats mesurés sur téléphone.

Avant fusion : vérifier une ouverture directe, un achat en un geste, la progression vers le palier, puis l'embauche et une vraie reprise hors ligne. Contrôler FR/EN, grande police, économie d'énergie et l'absence de guide sur une sauvegarde qui a déjà terminé l'introduction. Le parcours CI utilise des données préremplies après le premier achat, donc ne mesure pas le délai jusqu'à Maya.

Le parcours émulateur vérifie le budget affiché après le premier achat réel. Le scénario prérempli qui suit recrute Maya via le guide, puis vérifie que le guide disparaît et que le statut de la gérante est bien enregistré. Il ne valide pas le délai naturel jusqu’à l’embauche.


## Passage de Maya à Noah

La [comparaison sur émulateur](https://github.com/dbrckk/zero-to-empire/actions/runs/52794154162) a réutilisé le même APK (`a0c0177f`) sur deux parties neuves, sans capital injecté, publicité ni action sur le Cœur de puissance. L'épicerie était au niveau 2 à l'embauche de Maya dans les deux parcours. Le parcours avec investissement a payé **158,70** pour passer au niveau 3, débit et niveau confirmés par la sauvegarde.

| Après Maya | Épargne seule | Épargne + un investissement |
| --- | ---: | ---: |
| Noah recruté pendant la fenêtre | Non | Non |
| Dernier capital manquant affiché | 6,27 k | 849 |
| Arrêt depuis la ville lisible | 9 min 52 s | 9 min 46 s |

Les deux résultats s'arrêtent avant l'embauche : les montants à la fin ne donnent pas un gain de temps mesuré. Les captures n'ont pas exactement le même horodatage et les gains du calendrier peuvent intervenir. La prochaine comparaison prolongée vise jusqu'à 11 min par parcours après la sauvegarde de Maya, relève les montants manquants à des jalons communs et conserve le temps exact de chaque observation. Ce ne sont ni des temps joueur ni des mesures sur Redmi. Aucun changement de prix n'est justifié par cette comparaison seule.

## Du quartier technologique à la mégapole

Après l’ouverture manuelle du quartier technologique, Nova a un objectif distinct avec coût, revenu hors ligne de base et accès à sa fiche sans embauche. Son recrutement explicite remplace cet objectif par l’aperçu gratuit de la mégapole : revenu de Nova, seuil du quartier, coût de construction et budget à réunir. Le joueur peut avancer autrement ; un quartier suivant déjà construit met fin à ce conseil. Aucun prix, gain d’économie, placement ou automatisme d’achat ne change.


### Comparaison prolongée, 30 décembre

La [comparaison sur le même APK `8016d4b`](https://github.com/dbrckk/zero-to-empire/actions/runs/52805954828) a recruté Noah **366 s après Maya** avec l’épargne seule et **128 s après Maya** avec un passage de l’épicerie du niveau 2 au niveau 10. Les prix sont inchangés ; le débit vérifié est 2 178,44618857. À 123 s après Maya, il manquait respectivement 21 900 et 1 160 selon le montant affiché. La partie avec achat pouvait bénéficier du boost de palier normal. Il ne s’agit pas d’une mesure humaine ni de la preuve que toute amélioration accélère autant le recrutement.

Le guide d’épargne compare désormais aussi une courte attente pour un palier non encore abordable (35 s maximum aux revenus de base) au meilleur choix immédiat. Il n’affiche cette attente que si le gain projeté dépasse le seuil d’utilité. Le conseil n’achète rien et disparaît quand Noah est finançable directement. Si le palier devient achetable, la décision revient au joueur.

# Coût de la ville à l’écran

L’horloge ne tourne que si la scène est visible et l’application au premier plan. La phase est conservée au défilement pour que les animations reprennent sans saut de temps. La réduction des animations et l’économie d’énergie restent prioritaires. Le mode de capture à image imposée garde sa géométrie et n’utilise pas d’interpolation de l’horloge active.

Le parent de la scène ne lit plus le compteur dix fois par seconde. Le trafic lit la phase dans son Canvas et les personnages dans leur propre sous-arbre ; les bâtiments statiques, ressource graphique et décor n’ont pas à se recomposer à chaque pas de l’horloge. Les trajectoires, densités, sprites, achats et cadence de simulation économique restent inchangés.

Le retrait des lectures d’état du parent est vérifiable dans le code. Ni un pourcentage de gain, ni une cadence sur Redmi ne sont établis sans profiler la même ville et la même manipulation sur appareil.

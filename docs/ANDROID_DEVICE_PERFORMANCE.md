# Comparer la fluidité sur Redmi 13C

Ne pas comparer les chiffres du Redmi à ceux de l’émulateur. Utiliser le même APK déjà installé, la même sauvegarde, une luminosité et une fréquence d’écran comparables, sans publicité pendant la mesure. Ne pas effacer les données du jeu ni installer un APK qui remplace la version Play Store.

1. Ouvrir la ville. Répéter une trace courte : vue du Cœur d’Énergie, trois allers-retours de défilement dans les quartiers, retour à la ville. Noter la qualité visuelle, le mode mouvement réduit et l’économiseur Android. Refaire la trace en mouvement réduit pour un contrôle séparé.
2. Capturer de nouveau la même trace après dix minutes de jeu. Avant chaque trace, réinitialiser seulement les compteurs graphiques Android de ce processus (cela ne touche pas la sauvegarde) :

   ```bash
   adb shell dumpsys gfxinfo com.zerotoempire.game reset
   # Jouer la même trace, puis lancer sans attendre :
   adb shell dumpsys gfxinfo com.zerotoempire.game framestats > gfxinfo.txt
   adb shell dumpsys meminfo com.zerotoempire.game > meminfo.txt
   ```

3. Produire un résumé par trace. Ajouter `--refresh-hz 60` ou `--refresh-hz 90` uniquement si la fréquence réellement utilisée est connue et fixe. Omettre l’option en cas de fréquence variable ou inconnue.

   ```bash
   python3 tools/android/parse_emulator_performance.py --source device \
     --gfxinfo gfxinfo.txt --meminfo meminfo.txt --output resume.json
   ```

Comparer p95, nombre de trames admissibles et PSS. P95 mesure le délai de rendu, pas les images réellement affichées par seconde. Noter les à-coups perceptibles et relire le jeu à 120 % avant de conclure. La température batterie, si relevée, ne prouve pas une limitation thermique du processeur. Ne pas publier les captures brutes de l’appareil.

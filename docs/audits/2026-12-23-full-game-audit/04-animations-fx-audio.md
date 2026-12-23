# 04 — Animations, FX, mouvement et audio

## Inventaire des animations

| Animation / FX | Fichier(s) | Déclencheur / durée | Boucle | Garde mouvement réduit | Preuve / risque |
|---|---|---|---|---|---|
| Horloge ville | `CityWorldClock.kt` | tick 100 ms, smooth frame 16 ms | boucle 10 080 frames (PPCM 168/180/6/8/10) | `MotionQuality.reducedMotion` fourni à l'appel | Statique/ralenti en mode réduit |
| Ambiance aérienne | `AmbientLifeLayer.kt` | 4 feuilles 4×2, `AmbientLoopTicks=14f` (1,4 s à 10 ticks/s) | 8 frames | `lowPower` supprime les seconds exemplaires | QA airship 8/10, drone 7/10, holo 8/10, steam 6/10 |
| Ciel / aurores / étoile filante | `EmpireSkyMotion.kt` | cycle lié à `cityClock` | boucle lente | vérifié via `MotionQuality` dans les composants voisins | à confirmer en mouvement réel |
| Bâtiments / production | `BusinessGroup01Art.kt` … `BusinessGroup04Art.kt`, `EmpireArt.kt`, `BusinessProductionMotion.kt`, `IndustrialBusinessFx.kt`, `WorldBusinessVisual.kt` | `rememberInfiniteTransition` conditionnelle ; crossfade de tier | animation continue + transitions | garde `reduced`/`lowPower` dans les groupes 01–04 et `EmpireArt` | `WorldBusinessVisual` crossfade tier ; FX production 0..13 |
| Foundry | `FoundryWorldMotion.kt` | animations liées aux 4 `*_runtime.xml` utilisés | selon scène | à vérifier dans les sous-composants | dépend de `zte_foundry_delivery_v1_runtime`, etc. |
| Personnages | `CityCharacterDirector.kt` | mood ville (`MILESTONE` sur montée de tier), frame atlas | boucle | clock réduite | `CHARACTER_QA_EMULATOR_PASS=1` |
| Orbe doré | `GoldenOrb.kt` | spawn 46–70 s, vie 14 s, pulse | boucle pendant apparition | `pulse` lié à l'horloge | capture `golden-orb-reward.png` |
| Power Core | `EmpireCoreArt.kt`, `AscendantCityWorld.kt` | pulse + tap | boucle | `reducedMotion` présent | capture `01-empire.png` |
| Shimmer CTA | `EmpireVisuals.kt` | `rememberInfiniteTransition` si `shimmer` | boucle 2,4 s | `reduced` désactive | utilisé sur « prochain investissement » achetable |
| Compteur capital | `AnimatedMoneyText.kt` | animation 220 ms / 680 ms au montage | one-shot | `reducedMotion`/`lowPowerMode` snap | HUD + reward offline |
| Burst achat | `PurchaseDeltaBurst.kt` | achat | one-shot | à vérifier dans le composant | non observable sur capture fixe |
| Onboarding | `OnboardingArt.kt` | pulse 3,2 s sur artwork 0 + animations étapes suivantes | boucle / one-shot | `reduced` / `lowPower` | `initial.png`, `onboarding-step-*.xml` |
| Transitions onglets | `PremiumGameUiV2.kt` | `AnimatedContent` 180/240 ms | one-shot | `MotionQuality.animationDuration` | smoke navigation PASS |
| Fin de partie | `EndgameAtmosphere.kt`, `EndgameBusinessSprites.kt`, `SingularityLensPulse.kt` | particules / pulses | boucle | `EndgameAtmosphere` gardé ; `EndgameBusinessSprites` non gardé | voir AUD-MOTION-01 |

## Vérifications exécutées

- `python3 tools/art/generate_ambient_pack.py --check` → code 0 ; 4 feuilles `1024x512`, 8 frames, alpha `(0,255)` pour airship/drone/holo et `(0,199)` pour steam.
- `grep -RIn 'rememberInfiniteTransition' app/src/main/java/com/zerotoempire/game` → 13 fichiers ; vérification des gardes :
  - gardés : `BusinessGroup01Art`, `BusinessGroup02Art`, `BusinessGroup03Art`, `BusinessGroup04Art` (conditionnel), `EmpireArt`, `EmpireCoreArt`, `EmpireVisuals`, `EndgameAtmosphere`, `EraVistaAAA`, `MetaSpriteArt`, `OnboardingArt` ;
  - non gardés : `EndgameBusinessSprites.kt`, `PremiumSprites.kt` (voir finding).
- `gradle :app:testDebugUnitTest` → `BUILD SUCCESSFUL` (dont `AmbientCharacterMotionTest`, `AmbientTrafficMotionTest`, `RuntimePerformanceInvariantTest`).
- Captures de preuve : `character-qa-playing.png`, `character-qa-stepped.png`, `stage-era2.png`, `performance-scene.png`, `golden-orb-reward.png` (run `51208555116`).

## Findings

### AUD-MOTION-01 — Deux composants d'art utilisent une transition infinie sans garde mouvement réduit
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `app/src/main/java/com/zerotoempire/game/PremiumSprites.kt:37` (`val motion = rememberInfiniteTransition(...)` inconditionnel) ; `app/src/main/java/com/zerotoempire/game/EndgameBusinessSprites.kt:30` idem ; `EmpireArtCompat.kt:262` appelle `PremiumBusinessSprite` seulement dans la branche `else` (ids hors 0..13), actuellement inatteignable avec les 14 business, et `EndgameBusinessSprite` n'est référencé nulle part.
- **Constat** : si le catalogue dépasse 14 business ou si `EndgameBusinessSprite` est rebranché, ces sprites continueront à animer en mode mouvement réduit, contrairement aux autres groupes.
- **Impact joueur / produit** : violation de l'accessibilité mouvement réduit et consommation CPU inutile dans un futur contenu.
- **Correctif proposé** : ajouter `val reduced = MotionQuality.reducedMotion(context)` et utiliser `if (reduced) 0f else rememberInfiniteTransition(...)` (ou supprimer le composant mort `EndgameBusinessSprites`).
- **Effort** : S
- **Vérification après correctif** : `grep` des gardes + test de rendu avec `reduceMotion=true` ; aucun `rememberInfiniteTransition` non conditionné dans les deux fichiers.

### AUD-MOTION-02 — Fluidité et boucles non observables sur capture fixe / émulateur software
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `performance-summary.json` du run `51208555116` — 56 frames, p50 `264.1 ms`, p90 `475.84 ms`, 100 % au-delà de 16,67 ms ; source `android-emulator-api35-debug-observational` ; limitations explicites « Emulator timing is not device FPS ».
- **Constat** : aucune mesure de fluidité réelle ni observation vidéo des boucles (ambiance, personnages, FX, transitions) n'existe ; les captures sont des stills.
- **Impact joueur / produit** : risque de saccades, d'animations trop discrètes ou de surconsommation sur appareil réel non détecté avant publication.
- **Correctif proposé** : enregistrer une session écran sur appareil physique (60/90/120 Hz) et profiler avec Android Studio/Perfetto ; vérifier au minimum transition d'onglet, achat, offline, orbe, personnages et ambiance.
- **Effort** : M
- **Vérification après correctif** : vidéo 30 s + rapport de frame times appareil réel (p90 < 16,7 ms ou budget décidé).

### AUD-AUDIO-01 — Audio et haptique non vérifiés à l'oreille
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `.github/workflows/android-emulator-smoke.yml` ligne `emulator-options: ... -noaudio ...` ; `PremiumSfx.kt` (cues `TAP, PURCHASE, REWARD, MILESTONE, PRESTIGE, UI, HIRE`, WAV synthétisés en cache `_v3.wav`, 44 100 Hz), `AdaptiveMusic.kt` (`ambientLayer` 0/1 vent+cloche, 2/3 machine+vapeur, 4/5 data, 6–8 cosmic+balise, ≥9 chœur), `GameHaptics.kt`.
- **Constat** : la chaîne audio est implémentée et réglable (musique/SFX/vibrations dans Paramètres) mais aucune écoute ni mesure de niveau/latence n'a été faite ; l'émulateur CI coupe l'audio.
- **Impact joueur / produit** : qualité sonore, équilibre musique/SFX, latence de tap et comportement haptique non garantis.
- **Correctif proposé** : test sur appareil avec écouteurs, vérifier les 7 cues, la musique adaptative par ère, le mute/reprise arrière-plan et les vibrations ; mesurer la latence de tap.
- **Effort** : S
- **Vérification après correctif** : checklist audio signée + captures d'écran Paramètres avec réglages ON/OFF.

## Limites

- Les feuilles `zte_chr_*` et `zte_fx_*` ne sont pas toutes auditées frame par frame ; l'outil d'inventaire signale leurs dimensions mais pas leur cadence ou leur sémantique.
- `Character Review` fournit des captures de pause/step mais pas de vidéo ; la qualité perçue en mouvement reste à confirmer.

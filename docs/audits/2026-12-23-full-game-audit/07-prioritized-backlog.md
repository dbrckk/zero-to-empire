# 07 — Backlog priorisé

## Synthèse par sévérité

- **P0** : 0 finding bloquant prouvé dans le périmètre audité (build, tests, lint, smoke debug et preuves statiques).
- **P1** : 1 finding — captures Play Store obsolètes / workflow épinglé à un ancien run (`AUD-STORE-01`).
- **P2** : 17 findings — qualité visuelle/UX, validation réelle, assets, release/Play, dette lint, performance.
- **P3** : 14 findings — finitions, accessibilité de repli, doublons, workflow, opportunités.

## Tableau priorisé

| ID | Sév. | Domaine | Titre | Preuve principale | Correctif proposé | Effort |
|---|---|---|---|---|---|---:|
| AUD-STORE-01 | P1 | Store | Captures Play Store obsolètes, workflow épinglé à `39173005057` / `f58e9469...` | `screenshots-manifest.json`, `.github/workflows/play-phone-screenshots.yml:24-25`, run courant `51208555116` | Mettre à jour `SOURCE_RUN_ID`/`SOURCE_SHA`, dispatcher le workflow, vérifier 5 PNG 1080×2160 et le manifeste | M |
| AUD-GAME-01 | P2 | Gameplay | Équilibrage/pacing long non mesurés | `GameViewModel.kt`, `OfflineProgress.kt`, smoke debug uniquement | Playtest long instrumenté + télémétrie de jalons | M |
| AUD-GAME-03 | P2 | Gameplay | Achat Play Billing réel non testé | tests JVM, preflight `NEEDS_ACTION` | Licence test Play Console + scénario achat/restauration | M |
| AUD-UI-01 | P2 | UI | Scène Empire surchargée, Street Stand non ancrée | `01-empire.png` run `51208555116`, `AscendantCityWorld.kt` | Ancrer la carte à une parcelle ou bottom sheet compact | M |
| AUD-UI-02 | P2 | UI | Bas de scène sombre, parcelles vides peu affordantes | `01-empire.png`, `stage-era2.png`, `EmpireStageGrade.kt` | Adoucir fade, contraster parcelles, états vide/locked | M |
| AUD-UI-03 | P2 | UI | Weekly Operation coupée au fold (scroll à confirmer) | `04-goals.png` | Vérifier scroll, ajouter fondu/marge | S |
| AUD-UI-04 | P2 | UI | Points terminaux des progress bars trompeurs à 0 % | `04-goals.png`, `03-upgrades.png` | Supprimer le point terminal à progression nulle | S |
| AUD-UI-08 | P2 | UI | Managers : grand vide résiduel sous la carte, coût d'achat ambigu | `02-managers.png` run `51211687749` (7.5/10) | Prévisualisation prochain manager, CTA `HIRE · coût`, règle d'auto-invest en une ligne | S |
| AUD-GFX-01 | P2 | Assets | 12 assets non référencés (11 XML runtime + `zte_machine_04_0_final.webp`) | `asset-inventory.csv` | Vérifier références dynamiques puis supprimer/brancher | S |
| AUD-GFX-03 | P2 | Assets | Ère industrielle hétérogène, 4 bâtiments trop semblables | `stage-era2.png` | Bible d'ère + refonte des 4 bâtiments héros et props | L |
| AUD-MOTION-02 | P2 | Animations | Fluidité/boucles non observables sur émulateur software | `performance-summary.json` | Vidéo + profiling appareil réel | M |
| AUD-AUDIO-01 | P2 | Audio | Audio/haptique non vérifiés (`-noaudio`) | workflow emulator, `PremiumSfx.kt`, `AdaptiveMusic.kt` | Écoute appareil des 7 cues, musique/ère, latence, vibrations | S |
| AUD-STORE-02 | P2 | Store | Première capture Store montre l'état le plus pauvre | `01-empire.png`, `emulator_functional_smoke.sh:248-268` | Capturer un état représentatif/ère avancée | M |
| AUD-STORE-03 | P2 | Release | Signature production + IDs AdMob manquants | preflight `NEEDS_ACTION` | Configurer secrets GitHub, build AAB release signé | M |
| AUD-TECH-01 | P2 | Technique | Pas de mesure de performance appareil réel | `performance-summary.json` p50 264 ms / p90 476 ms | Profiling Perfetto/appareil, budget animations | M |
| AUD-TECH-02 | P2 | Technique | 84 avertissements lint | `lint-results-debug.html` | Trier/corriger `PluralsCandidate`, `UnusedResources`, `ExportedReceiver`, etc. | M |
| AUD-TECH-03 | P2 | Release | Aucun build release signé/AAB installé vérifié | manifest screenshots `signed_aab_installation_verified:false` | AAB release signé + smoke critique | M |
| AUD-TECH-05 | P2 | Technique | Émulateur sans audio/GPU réel : angles morts | options workflow | Passe manuelle appareil réel / device farm | M |
| AUD-GAME-02 | P3 | Gameplay | `claimAllChallenges()` écrase la célébration intermédiaire | `GameViewModel.kt:273-279` | Une célébration agrégée pour le lot | S |
| AUD-GAME-04 | P3 | Gameplay | Rétention/sessions non instrumentées | `GrowthRuntime.kt` | Définir événements + tableau de bord | M |
| AUD-UI-05 | P3 | UI | Coûts/gains sans unité ni format unifié | `01-empire.png`, `stage-era2.png` | Icône monnaie + format homogène | S |
| AUD-UI-06 | P3 | UI | CTA or concurrents | `01-empire.png`, `04-goals.png` | Un seul CTA or principal par écran | S |
| AUD-UI-07 | P3 | UI | Labels 8–10.sp / troncature | `grep` `fontSize` + captures | Audit FR 360 dp, tailles minimales | S |
| AUD-UI-09 | P3 | UI | Bords de viewport ère 2 à confirmer (scroll vs bug) | `stage-era2.png` | Reproduire avec/sans swipe ; padding si confirmé | S |
| AUD-GFX-02 | P3 | Assets | Doublon SHA `raster_f0`/`raster_f2` | `asset-inventory.csv` | Vérifier storyboard worker, régénérer ou documenter | S |
| AUD-GFX-04 | P3 | Assets | Vapeur/drone perfectibles en mouvement | `generate_ambient_pack.py --check`, QA vision | Vérifier appareil, ajuster amplitude/fréquence | S |
| AUD-GFX-05 | P3 | Assets | Icône thématique/masque/splash non vérifiés | ressources présentes, preflight PASS | 4 captures launcher Android 13+ | S |
| AUD-GFX-06 | P3 | Assets | 14 `UnusedResources` lint | `lint-results-debug.html` | Revue et suppression/justification | S |
| AUD-MOTION-01 | P3 | Animations | Transitions infinies non gardées dans `PremiumSprites`/`EndgameBusinessSprites` | `PremiumSprites.kt:37`, `EndgameBusinessSprites.kt:30` | Garde `reducedMotion` ou suppression du composant mort | S |
| AUD-STORE-04 | P3 | Viralité | Partage texte seulement, pas de carte visuelle/parrainage | `ViralUi.kt`, `SettingsUi.kt` | Partage image + parrainage léger | L |
| AUD-STORE-05 | P3 | CI | Actions non épinglées dans `play-phone-screenshots.yml` | `uses: actions/checkout@v4` | Épingler par SHA | S |
| AUD-TECH-04 | P3 | CI | Épinglage hétérogène selon workflows | `grep uses:` workflows | Épingler toutes les actions critiques | S |

## Ordre d'exécution recommandé

1. **P1 d'abord** : `AUD-STORE-01` — régénérer les captures Store depuis le dernier run vert (procédure dans `05-virality-play-store-release.md`).
2. **Débloquer la release** : `AUD-STORE-03`, `AUD-TECH-03` — secrets signature/AdMob, AAB release signé, installation interne.
3. **Vérifier la vérité réelle** : `AUD-MOTION-02`, `AUD-AUDIO-01`, `AUD-GFX-05`, `AUD-TECH-01`, `AUD-TECH-05` — session appareil réel (fluidité, audio, icône, splash).
4. **Corriger la première impression visuelle** : `AUD-UI-01`, `AUD-UI-02`, `AUD-GFX-03`, puis `AUD-UI-03/04`.
5. **Hygiène** : `AUD-GFX-01`, `AUD-GFX-02`, `AUD-TECH-02`, `AUD-MOTION-01`, `AUD-STORE-05`, `AUD-TECH-04`.
6. **Croissance** : `AUD-STORE-02`, `AUD-STORE-04`, `AUD-GAME-01`, `AUD-GAME-04`.

## Questions ouvertes

- Le run `51211687749` (carte Managers) est `success` ; la capture `02-managers.png` montre un layout propre mais un grand vide résiduel sous la carte de briefing (AUD-UI-08).
- La numérotation « ERA 3 / INDUSTRIAL AGE » de `stage-era2.png` est probablement un simple `index + 1` d'affichage ; à confirmer dans `EmpireEras` avant de qualifier d'off-by-one.
- La carte Weekly Operation de `04-goals.png` est peut-être simplement sous le fold scrollable ; ne pas corriger sans reproduction réelle du scroll.
- Les 12 assets non référencés peuvent être utilisés par un mécanisme dynamique hors grep ; confirmer avant suppression.
- La décision de régénérer les captures Store pendant l'audit ou dans une passe séparée appartient au mainteneur ; le plan fournit la procédure exacte.

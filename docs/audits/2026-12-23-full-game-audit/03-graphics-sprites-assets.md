# 03 — Graphismes, sprites et assets

## Inventaire reproductible

- Script : `tools/audit/collect_game_audit_inventory.py` (lecture seule).
- Sortie : `docs/audits/2026-12-23-full-game-audit/asset-inventory.csv` — **259 lignes** (en-tête + 259 fichiers de `app/src/main/res/drawable-nodpi/`).
- Commande : `python3 tools/audit/collect_game_audit_inventory.py` → `INVENTORY_ROWS=259`, `UNREFERENCED_ROWS=12`.
- Répartition exacte :
  - `zte_business=105` (98 WebP 512×512 RGBA + 7 XML runtime 512dp)
  - `zte_chr=24` (WebP/PNG 1024×1024 RGBA — atlas de personnages, cadrage à vérifier)
  - `zte_fx=18` (512×256 RGBA — feuilles FX)
  - `zte_machine=28` (256×256 RGBA)
  - `zte_prop=28` (256×256 RGBA)
  - `zte_terrain=14` (256×256 RGBA)
  - `zte_vehicle=18` (256×256 RGBA)
  - `zte_power=7` (384×384 RGBA)
  - `zte_ambient=4` (1024×512 RGBA — 8 frames 4×2)
  - `zte_onboarding=1` (640×640 RGBA)
  - `zte_foundry=11` (4 WebP 128×128 + 7 XML runtime 96–256dp)
  - `zte_worker=1` (XML 256dp)
- Manifeste de production : `art/production/master-asset-queue.json` → **235 assets**, **235 STRICT_DONE**, aucun `NON_DONE` (vérifié le 2026-12-23).
- QA visuelle récente : `01-empire.png` 7/10 ; `03-upgrades.png` 9/10 ; `stage-era2.png` richesse d'assets présente mais cohérence à revoir ; ambiantes : airship 8/10, drone 7/10, holo 8/10, steam 6/10 (QA vision antérieure sur fond sombre).

## Findings

### AUD-GFX-01 — 12 assets ne sont référencés nulle part dans `app/src/main` ni `tools`
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : colonne `reference_status=UNREFERENCED (verify)` de `asset-inventory.csv` :
  - `app/src/main/res/drawable-nodpi/zte_business_00_t0_runtime.xml`
  - `.../zte_business_01_t0_runtime.xml`
  - `.../zte_business_01_t1_runtime.xml`
  - `.../zte_business_02_t0_runtime.xml`
  - `.../zte_business_02_t1_runtime.xml`
  - `.../zte_business_03_t0_runtime.xml`
  - `.../zte_business_03_t1_runtime.xml`
  - `.../zte_foundry_forklift_t0_runtime.xml`
  - `.../zte_foundry_worker_idle_v1_runtime.xml`
  - `.../zte_foundry_worker_walk_v1_runtime.xml`
  - `.../zte_machine_04_0_final.webp`
  - `.../zte_worker_foundry_t0_runtime.xml`
- **Constat** : ces ressources ne sont pas citées directement dans le code/outillage indexé. `FoundryWorldMotion.kt` référence bien 4 autres `*_runtime.xml` (`delivery`, `forklift_load`, `forklift`, `machine_activity`), mais pas les 11 autres XML. Aucun accès dynamique par `getIdentifier` n'a été trouvé dans `app/src/main/java`.
- **Impact joueur / produit** : poids APK/AAB inutile, confusion de maintenance et risque de divergence entre sprites historiques et runtime.
- **Correctif proposé** : vérifier chaque ressource avec `git grep`/runtime dynamique, puis supprimer les fichiers réellement morts ou les brancher explicitement ; ne pas supprimer par lot sans revue.
- **Effort** : S
- **Vérification après correctif** : relancer l'inventaire → `UNREFERENCED_ROWS=0` pour les assets supprimés ou `reference_status=referenced` pour les assets conservés.

### AUD-GFX-02 — Doublon binaire exact entre deux frames du worker foundry
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `asset-inventory.csv` — `zte_foundry_worker_raster_f0.png` et `zte_foundry_worker_raster_f2.png` partagent le même SHA-256 `9a383d97fb5fa999c15ccd643d5209551a3c09e7a9070b81498349a6de989556`.
- **Constat** : deux frames d'animation sont identiques ; soit l'animation est volontairement en 2 poses répétées, soit une frame a été dupliquée par erreur.
- **Impact joueur / produit** : animation possiblement saccadée ou perte de détail si le cycle devait avoir 4 poses distinctes.
- **Correctif proposé** : vérifier le storyboard/worker foundry ; si 4 poses sont attendues, régénérer f2 ; sinon documenter le cycle 2 poses.
- **Effort** : S
- **Vérification après correctif** : comparaison SHA-256 des 4 frames ou capture Character Review.

### AUD-GFX-03 — Langage visuel de l'ère industrielle hétérogène et bâtiments trop semblables
- **Sévérité** : P2
- **Confiance** : moyenne
- **Preuve** : revue vision de `stage-era2.png` (run `51208555116`) : quatre bâtiments en bois/rouille se lisent comme des variantes de la même cabane ; camions modernes, skyline moderne, dirigeable steampunk et Power Core futuriste cohabitent. Sprites `zte_business_*` 512×512 vs props 256×256.
- **Constat** : la direction « scrappy/industrial » est lisible mais les fonctions (Stand, Shop, Workshop, Factory) ne sont pas distinguables sans le texte ; l'échelle et l'époque des props ne sont pas homogènes.
- **Impact joueur / produit** : moins de fierté visuelle et de crédibilité « AAA » ; difficulté à reconnaître les bâtiments au premier coup d'œil.
- **Correctif proposé** : définir une mini-bible par ère (matériaux, palette, échelle, éléments distinctifs par bâtiment) et refaire les 4 sprites héros prioritaires ; aligner les props de circulation.
- **Effort** : L
- **Vérification après correctif** : planche contact des 4 bâtiments + capture `stage-era2.png`, test « reconnaissable sans label » à 10 personnes ou revue vision structurée.

### AUD-GFX-04 — Ambiance vapeur et drone encore perfectibles
- **Sévérité** : P3
- **Confiance** : moyenne
- **Preuve** : `tools/art/generate_ambient_pack.py --check` PASS ; QA vision antérieure : airship 8/10, holo 8/10, drone 7/10 (mouvement des rotors peu lisible à petite taille), steam 6/10 (mouvement volontairement subtil, risque de paraître statique).
- **Constat** : les feuilles ambiantes sont cohérentes et sans défaut technique bloquant, mais leur animation peut disparaître à la taille d'affichage réelle.
- **Impact joueur / produit** : la ville perd une partie de sa vie perçue.
- **Correctif proposé** : vérifier en mouvement sur appareil ; si nécessaire augmenter légèrement l'amplitude du bob/des volutes ou la fréquence de boucle.
- **Effort** : S
- **Vérification après correctif** : capture vidéo/GIF ou observation appareil à taille réelle.

### AUD-GFX-05 — Icône thématique, masque adaptatif et splash non vérifiés sur launcher réel
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `ic_empire_monochrome.xml`, `mipmap-anydpi-v33/ic_launcher{,_round}.xml`, `splash_background.xml` présents ; preflight `play_icon_size_type`/`play_feature_size_type` PASS ; aucune capture de launcher réel Android 13+ dans l'artefact emulator (l'app est lancée directement).
- **Constat** : la qualité du masque rond/adaptatif et de l'icône thématique Material You n'est pas prouvée visuellement.
- **Impact joueur / produit** : risque de rognage ou de silhouette peu lisible sur certains launchers.
- **Correctif proposé** : installer l'APK sur un appareil Android 13+ et capturer icône normale, ronde, thématique et splash.
- **Effort** : S
- **Vérification après correctif** : 4 captures launcher/splash sur appareil réel.

### AUD-GFX-06 — 14 ressources inutilisées signalées par lint
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : rapport `app/build/reports/lint-results-debug.html` — catégorie `UnusedResources (14)` ; croiser avec `asset-inventory.csv`.
- **Constat** : lint signale 14 ressources inutilisées, en plus des 12 assets non référencés de l'inventaire (périmètres différents : XML/values/drawables).
- **Impact joueur / produit** : dette de maintenance et poids inutile.
- **Correctif proposé** : revue manuelle des 14 occurrences lint, suppression ou justification documentée.
- **Effort** : S
- **Vérification après correctif** : `gradle :app:lintDebug` → catégorie `UnusedResources` réduite à zéro ou documentée.

## Marque et supports vérifiés

- `marketing/play-store-assets/zero-to-empire-icon-512.png` → `(512, 512)` PNG, preflight PASS.
- `marketing/play-store-assets/zero-to-empire-feature-1024x500.png` → `(1024, 500)` PNG, preflight PASS.
- `app/src/main/res/drawable/ic_empire_foreground.xml` : mégapole or/cyan ; `ic_empire_monochrome.xml` : silhouette pour Material You ; `splash_background.xml` : fond marine + halo or/cyan.
- `docs/art/PREMIUM_AMBIENT_ART_BIBLE.md` et `app/src/main/res/values/themes`/`GameTheme.kt` : palette cohérente `#050914` / or `#FFC857` / cyan `#48E5E9`.

## Limites

- L'inventaire `usage_refs` est textuel (recherche du stem) : un asset peut être utilisé par réflexion ou par nom dynamique, et un asset généré peut être cité seulement par un outil. Les 12 `UNREFERENCED` doivent être confirmés avant suppression.
- Les tailles/dimensions des XML runtime sont des dimensions déclaratives, pas des pixels rendus.
- Les verdicts visuels proviennent de captures d'émulateur compressées, pas d'écrans physiques.

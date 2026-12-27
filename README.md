# ZERO → EMPIRE

A premium-feeling Android idle/incremental game built with Kotlin and Jetpack Compose.

[Guide de validation avant publication Android (FR)](docs/android-release-readiness-fr.md)

## Product pillars

- Satisfying 5–30 second micro-loop
- Meaningful offline progression
- Layered automation and prestige
- Fast visual feedback, haptics and motion
- Rewarded ads that accelerate without blocking play
- Ethical IAP and optional ad removal
- Data-driven economy that can be balanced without rewriting UI
- Viral, shareable progression milestones

## Core loop

Earn → Invest → Automate → Multiply → Unlock → Prestige → Expand

The player starts with a tiny street stand and compounds their way through increasingly absurd economic scales: businesses, factories, cities, nations, planets and beyond.

## Technical direction

- Kotlin
- Jetpack Compose + Material 3
- MVVM / unidirectional state flow
- Kotlin Coroutines + StateFlow
- DataStore for durable local state
- Google Play Billing integration layer
- Ad provider abstraction
- Offline earnings with capped, validated elapsed time
- Deterministic economy formulas

## Core-loop fixes — 19 December 2026

- **Ascension is reachable from the main Empire screen**: the previously unused private ascension card is rendered at the end of the world feed with the Legacy advisor ribbon, and a top `ASCENSION READY` banner scrolls straight to it when `LateGame.recommendedPrestige` is true.
- **Offline return dialog**: credited idle income is now surfaced in a modal (`WELCOME BACK`, amount, paid vs away time) with `COLLECT PROFITS` and an optional `WATCH AD ×2` action.
- **Remove Ads no longer disables optional rewarded videos** (the Store copy already promised this): rewarded placements remain available while interstitials stay disabled.
- Emulator smoke now asserts and dismisses the offline dialog; `testDebugUnitTest` and `lintDebug` pass locally.

## Idle quality pass — 19 December 2026

- **Persistent empire era**: `GameState.allTimeCash` survives ascension, so era visuals, endgame atmosphere, transcendence bonus and asset unlocks keep progressing instead of resetting to Scrapy Start.
- **Milestones continue past level 1000**: production doubles at every ×2 level beyond 1000 through one source of truth (`GameEconomy.nextMilestoneLevel`), and milestone purchases grant a Reward Chest (gems + timed ×2 boost).
- **Live feedback surfaced**: weekend LiveOps events and the active ×2 boost now appear in the HUD with a live countdown (`EmpirePulseBar`); a single celebration overlay owns milestone/era popups.
- **Settings sheet** from the HUD gear: music and SFX toggles + volume, vibration toggle, language (English / Français / Auto), save export and import via clipboard, all-time stats and a double-confirmed local reset. Audio and haptic playback honour these settings.
- **Hardened saves**: versioned sanitized JSON export/import (`SaveTransfer`) plus an atomic local JSON backup that is automatically recovered if the DataStore file is emptied or corrupted.
- **French localization** of the main UI chrome through `values/strings.xml` + `values-fr/strings.xml`, `localeConfig` and an in-app language switch; content catalogs (business, manager, mission and achievement text) remain English for now.
- **Previously dormant UI wired**: richer Command Center (`PremiumGoalsCenter`), progression strip, viral milestone share chip and reward chests; dead tabs, screens and legacy stubs removed. The Store shows localized Google Play Billing prices when available.
- **Accessibility**: larger minimum label sizes, 48 dp controls, haptics on Power Core taps and purchases, semantics for the Power Core, settings button and asset cards.
- Emulator functional smoke additionally asserts the ascension card and the settings sheet.
- Local verification on this pass: `testDebugUnitTest`, `lintDebug` and `assembleDebug` pass (APK debug 98 Mo) ; le smoke émulateur hébergé a validé le flux complet sur `3477bbbc`.

## Living city visual pass — 19 December 2026

- **Crash de rendu corrigé aux ères Industrial/Megacity** : `ReviewedMachineLayer` indexait une liste de 4 offsets avec un groupe de 5 sprites ; les machines sont désormais placées à partir du nombre réel de sprites et ancrées sur les bords de la route.
- **Scène 2.5D unifiée** : `CitySceneLayout` porte une géométrie normalisée unique (horizon, route trapézoïdale, pads des 4 lots héros, parcelles de terrain, conduits d'énergie) consommée par `CityGroundLayer`, `ReviewedTerrainLayer`, `ReviewedMachineLayer`, `ReviewedCharacterLayer` et `WorldTrafficArt`. Les offsets absolus en dp et le Canvas inline minifié sont remplacés par une composition responsive dont la hauteur reste plafonnée à 620 dp pour garder le Power Core visible.
- **Horloge partagée** : `CityWorldClock` expose `worldFrame` (10 i/s pour les atlas/FX, 10 080 ticks) et `smoothFrame` (60 i/s lu uniquement dans les lambdas de dessin/`graphicsLayer`). Les marcheurs et les véhicules interpolent leurs translations sans recomposition ; le trafic suit des voies de route, s'oriente selon le sens de circulation et les props statiques vivent dans un Canvas séparé.
- **24 atlas personnages utilisés** : `CityCharacterDirector` joue `CARRY`/`REPAIR` lors d'un achat, `CELEBRATE` lors d'un palier ou d'une ascension (beats temporisés de 2,2 s / 4,2 s), puis revient aux boucles continues `IDLE`/`WALK`/`WORK` exigées par le contrat d'animation. `audit_character_runtime.py` passe de 8 à 24 atlas exercés.
- **Businesses animés sans nouvel asset** : `BusinessProductionMotion` boucle les feuilles FX 8 frames sur les businesses 0, 1, 4, 5, 6 et 13 (les autres avaient déjà leurs FX dédiés), avec cache partagé `SpriteSheets` ; reduced motion/battery saver figent une frame représentative.
- **Lisibilité** : cartes de lots héros avec scrim, bordures et tailles 12/10 sp, ombres de contact intégrées aux machines, retrait du double trafic d'ambiance de `EraVistaAAA`.
- **Budget sprites** : `tools/sprites/audit_visual_budget.py` et `tools/sprites/resize_runtime_sprites.py` ramènent les copies runtime de 76,8 Mo à 13,0 Mo (business ≤ 512 px, terrain/machines/props/véhicules ≤ 256 px, power core ≤ 384 px) sans toucher aux masters `art/` ni aux atlas `zte_chr_*` (contrat 1024/256). Le faux webp `zte_business_00_t1_runtime.webp` non référencé est supprimé.
- **Smoke** : `SmokeSeedReceiver` accepte `cashText` (sauts d'ère), et le smoke vérifie désormais qu'une ère Industrial (`1e6`) démarre sans crash et affiche le Power Core (`stage-era2.png`).

## Stage composition v2 and golden orb — 20 December 2026

- **Composition de scène dégagée** : lots héros compacts 2×2 (122 dp) ancrés sur `CitySceneLayout`, bâtiments verrouillés en silhouette à 22 % avec prix affiché ; les tuiles de terrain deviennent les fondations des lots visibles ; les machines se regroupent sur les flancs bas de la route ; le calque de sol perd ses conduits de debug et gagne un halo sombre autour du Power Core.
- **Trafic par ère** : `WorldTrafficArt` décode uniquement le jeu de véhicules (5–6) et de props (8) de l'ère courante (moderne précoce, sci-fi intermédiaire, orbital tardif) au lieu des 46 sprites complets ; les props statiques restent dans un Canvas séparé.
- **Dock et lisibilité** : boutons STORE/BOOST remontés au-dessus des barres système avec dégradé de fond, options de confidentialité déplacées dans la boîte Boutique, et espaceur de fin de liste porté à 138 dp pour que le contenu ne passe plus derrière le dock.
- **Orbe dorée (jeu actif)** : une orbe temporaire apparaît sur la route centrale toutes les 46–70 s pendant 14 s ; un toucher donne un pic de trésorerie (45 s de revenus), un boost ×2 de 5 min ou des gemmes croissant avec l'ère. FX sprite 8 frames, toast localisé EN/FR, SFX/haptique et nettoyage au reset ; le smoke émulateur attend l'orbe, la touche et vérifie le toast de récompense.
- **Pastille Quêtes** : un point doré sur l'onglet GOALS signale la récompense quotidienne disponible.
- Vérifications locales : `:app:testDebugUnitTest` PASS, `compileDebugKotlin` PASS ; CI hébergée Android CI + Android Emulator Smoke vertes sur les PR #248, #249 et #250.

## Command Center expansion and contrast pass — 20 December 2026

- **20 missions de campagne** (au lieu de 4) : touchers de 50 à 50 000, achats d'actifs, niveaux possédés sur une partie, gestionnaires recrutés, liquidités carrières via `allTimeCash` (jamais perdues à l'ascension), ères Industrial/Planetary/Galactic et ascensions, chacune avec sa récompense de gemmes.
- **Contenu Quêtes localisé EN/FR** : `GoalCopy` résout titres et descriptions des missions, succès et défis hebdomadaires par identifiant stable ; 261 clés par langue, parité vérifiée.
- **Lisibilité finale** : pastille Quotidien sur GOALS, navigation basse à contraste renforcé (or actif, libellés 11 sp), rail d'achat sur teinte or discrète au lieu du bloc violet, dock STORE/BOOST opaque au-dessus de la barre système sans fantôme de texte, toast de récompense dorée visible 6 s.
- **Smoke** : l'émulateur attend l'orbe dorée, la touche et vérifie le toast de récompense (`FUNCTIONAL_GOLDEN_ORB_PASS=1`) en plus des parcours existants ; vert sur PR #251 et #252.
- Vérifications locales : `:app:testDebugUnitTest` PASS ; CI Android + Android Emulator Smoke vertes sur #248, #249, #250, #251 et #252.

## Release candidate status — 19 October 2026

- **235/235 canonical game assets approved and installed**: the character promotion pipeline passed full runtime checks, debug build, unit tests, Android lint and unsigned release bundle assembly.
- **Android API 36** target; application ID `com.zerotoempire.game`.
- Play Store artwork exported in `marketing/play-store-assets/`, and localized copy in `marketing/play-store-listing-fr-FR.md`.
- A public [privacy policy](https://dazzling-rift-vw8829a.shipstatic.com/) is hosted and linked in the store checklist.
- **Not yet live on Google Play.** The signed upload AAB, AdMob production settings, Play Billing console products, Play Console compliance declarations and signed-track testing require configuration.
- Publish readiness can be inspected via [Google Play Release Preflight](https://github.com/dbrckk/zero-to-empire/actions/workflows/play-submission-preflight.yml). Signing is intentionally fail-closed until valid private credentials are configured.

See **[Play Store release runbook](marketing/PLAY_STORE_RELEASE_RUNBOOK.md)** for the exact steps and links. The initial version deliberately keeps user-approved character animation quality stable; visual polish is scheduled for a later update.

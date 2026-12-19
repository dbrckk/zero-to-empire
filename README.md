# ZERO → EMPIRE

A premium-feeling Android idle/incremental game built with Kotlin and Jetpack Compose.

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
- Local verification on this pass: `testDebugUnitTest`, `lintDebug` and `assembleDebug` pass; hosted CI and emulator smoke remain to be run on the new head.
- Local verification on this pass: `testDebugUnitTest`, `lintDebug` and `assembleDebug` pass; hosted CI and emulator smoke remain to be run on the new head.

## Release candidate status — 19 October 2026

- **235/235 canonical game assets approved and installed**: the character promotion pipeline passed full runtime checks, debug build, unit tests, Android lint and unsigned release bundle assembly.
- **Android API 36** target; application ID `com.zerotoempire.game`.
- Play Store artwork exported in `marketing/play-store-assets/`, and localized copy in `marketing/play-store-listing-fr-FR.md`.
- A public [privacy policy](https://dazzling-rift-vw8829a.shipstatic.com/) is hosted and linked in the store checklist.
- **Not yet live on Google Play.** The signed upload AAB, AdMob production settings, Play Billing console products, Play Console compliance declarations and signed-track testing require configuration.
- Publish readiness can be inspected via [Google Play Release Preflight](https://github.com/dbrckk/zero-to-empire/actions/workflows/play-submission-preflight.yml). Signing is intentionally fail-closed until valid private credentials are configured.

See **[Play Store release runbook](marketing/PLAY_STORE_RELEASE_RUNBOOK.md)** for the exact steps and links. The initial version deliberately keeps user-approved character animation quality stable; visual polish is scheduled for a later update.

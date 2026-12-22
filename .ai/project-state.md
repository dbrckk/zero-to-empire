# Project state

Status: active — Android pipelines functional; original character art still requires premium visual-semantic and production approval.

## Working
- **2026-12-22 (viral share pass)**: milestone share cards now use localized headlines/bodies and localized share-chooser title EN/FR, and the share chip uses `EmpirePanel` instead of the old surface pill. No logic/save changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (live event localization pass)**: Friday Rush / Golden Saturday / Legacy Sunday names and descriptions plus their accessibility labels are localized EN/FR; fixed French apostrophe escaping in string resources. No logic/save changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (feedback pass)**: manual asset purchases now emit the `PURCHASE` sound via a dedicated cue instead of `totalPurchases`, preventing the new manager auto-invest from playing a purchase sound every 250 ms. Added long-press haptics on upgrade investment and goal/daily claim actions. No save-schema changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (automation control + ascension advisor pass)**: added persisted `AUTO-INVEST SURPLUS` / `RÉINVESTIR L'EXCÉDENT` setting, gates the manager reinvest loop, and shows `AUTO-INVEST OFF` on manager cards when disabled. Restyled the Ascension Advisor with `EmpirePanel` and localized its ready/charging/legacy-gain copy EN/FR. No save-schema changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (accessibility + settings pass)**: added a persisted `RÉDUIRE LES ANIMATIONS` / `REDUCE MOTION` override in Settings that feeds `MotionQuality` (instant, snapshot-backed, survives restarts), and localized the era label in Settings stats. No gameplay/save-schema changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS (source-invariant test for `MotionQuality` preserved).
- **2026-12-22 (secondary screens polish pass)**: unified Upgrade Tree, Goals reward/daily cards and Weekly Operation dock/dialog on `EmpirePanel` + `EmpireGoldButton`, animated upgrade/goal progress bars, made goal cards tappable, localized upgrade names/descriptions and reward-gem labels EN/FR, and fixed Android literal-percent string lint. No logic/save changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (brand icon pass)**: replaced the generic star/orbit launcher icon with a bold three-tower gold megacity emblem, cyan crown crystal and reactor slit; `ic_empire_foreground.xml` now drives both the Android adaptive launcher icon and the exported 512px Play icon. Local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; Play preflight artwork checks PASS; device launcher-mask smoke pending.
- **2026-12-22 (Play Store feature graphic pass)**: replaced the old abstract star feature graphic with a 1024×500 key-art composite built from the game's own tier-6 business sprites (`tools/marketing/render_feature_graphic.py`), dark-gold megacity, high-contrast ZERO / TO EMPIRE lockup, `IDLE CITY BUILDER` badge and `Build. Automate. Ascend.` tagline. Export pipeline and manifest now render the feature art from that script; real-phone marketing screenshots remain stale and still need an emulator/device capture. `play_release_preflight.py` passes artwork checks; production signing/AdMob preflight still needs owner secrets.
- **2026-12-22 (premium motion pass)**: added a smoothed capital counter (`AnimatedMoneyText`, disabled in reduced motion / low power), animated unlock progress strip, localized next-business name, gold `+N` purchase-delta bursts on hero and world business lots, and directional fade/slide tab transitions. No logic or save changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (root recomposition isolation)**: `PremiumZeroToEmpireApp` no longer collects full `GameState`/`PlayerMeta`; it derives only era index and daily-ready via remembered distinct flows, while each tab collects the state it needs. The 250 ms cash tick no longer recomposes the scaffold, nav, backdrop and inactive root. No behavior change; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device profile pending.
- **2026-12-22 (manager auto-invest pass)**: hired managers now reinvest surplus cash into their own business once per 250 ms tick, reserving the cost of the next unowned business, requiring 2× the next cost, and stopping before milestone levels so the player still triggers power-spike chests manually. Added visible auto/paused manager status and EN/FR copy. No save fields, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (celebration localization pass)**: major celebrations (power spike, era, challenge, purchase, offline ×2, overdrive, ascension, save, mass expansion, milestone) now carry structured copy ids/params and resolve through EN/FR string resources; era subtitles localized too. Existing `accent` values untouched for SFX routing. No new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual smoke pending.
- **2026-12-22 (premium ambient asset pack)**: added four generated 4×2 animated ambient sprite sheets (airship, drone, steam, holo sign, 256 px cells) via `tools/art/generate_ambient_pack.py`; integrated them in `AmbientLifeLayer.kt` behind/above the city with reduced-motion and low-power handling. Enriched 44.1 kHz synthesized SFX with a dedicated hire cue and added an era-reactive ambient bed to `AdaptiveMusic.kt` sharing the existing music toggle/volume. No existing raster replaced, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual/audio smoke pending.
- **2026-12-22 (localization pass)**: business names, manager titles, era names and store restore/purchase statuses now resolve through EN/FR string resources (`GoalCopy.kt` helpers + `values`/`values-fr`). Emoji, formulas, saves and product IDs unchanged. No new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual smoke still pending.
- **2026-12-22 (premium modals pass)**: restyled store rows/dialog, settings dialog/slider/rows/reset, onboarding chip/CTA, celebration overlay and offline return modal with shared `EmpirePanel` / `EmpireGoldButton` primitives. No new assets, logic, save fields or unit tests. Local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS (APK 98.35 MB); device visual smoke still pending.
- **2026-12-22 (living assets & animations pass)**: added `AmbientBuildingMotion` sprite sway on every business, tier artwork `Crossfade` with reveal, production FX coverage for businesses 7–12 plus earlier industrial loops at tier 1, `EmpireSkyMotion` fog/aurora/shooting-star layer over `EraVistaAAA`, and `CityMood.MILESTONE` on tier upgrades so characters celebrate with existing atlases. No new raster assets or unit tests. Local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; visual smoke pending on this head.
- **2026-12-22 (Nocturne doré visual pass)**: added shared premium primitives (`EmpireVisuals.kt`: gradient panels, gold CTA, buy tags, stat chips, vector tab icons, section headers), rebuilt the capital HUD hierarchy, added `EmpireStageGrade` cinematic grading/halo/dust/corner brackets, redesigned hero lots, next-investment and district cards, refined buy-mode rail, branded bottom nav, floated a discreet STORE/BOOST dock, wired `PowerCoreTapImpact` + floating `EmpireTapBurst`, and unified MANAGERS/UPGRADES/goals surfaces. Local `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; no new unit tests. Device screenshot/visual smoke still pending on this head.
- **2026-12-20 (Command Center + contrast pass)**: missions expanded 4→20 (taps, purchases, run levels/managers, career cash via allTimeCash, era and ascension goals); `GoalCopy` localizes missions/achievements/weekly challenges in EN/FR (261 keys per locale). Daily reward dot on GOALS tab; reward toast 6s; navigator unselected contrast/11sp labels; selected buy mode gold outline instead of purple; solid STORE/BOOST dock above nav with 178dp list clearance; machines around core flanks; props in free gaps. Smoke now claims the golden orb and asserts the reward toast (passed on #251/#252). Local testDebugUnitTest PASS.
- **2026-12-20 (stage v2 + golden orb)**: Stage decluttered after screenshot review: compact 2×2 hero lot cards (122 dp, silhouette teasers and price for locked lots), terrain foundations aligned to visible lot pads, era-zoned traffic/props (early/mid/late sets, only active set decoded), machines moved to lower flanks, cleaner ground layer with core halo, bottom dock raised above nav insets with scrim and privacy options moved to Store, LazyColumn bottom spacer 138 dp. Golden orb active-play event spawns 46–70 s, lives 14 s and rewards cash/boost/gems with FX/toast/SFX/haptic. Daily reward dot on GOALS tab. Emulator smoke now waits for the orb, taps it and asserts the reward toast. PRs #248, #249, #250 merged; hosted Android CI and Emulator Smoke green through #250.
- **2026-12-19 (living city visual pass)**: `CitySceneLayout` normalized 2.5D scene geometry; `CityGroundLayer` replaces inline canvas; machines/terrain/characters/traffic anchored on road lanes and pads; fixed `ReviewedMachineLayer` out-of-bounds crash for era 2/3 5-sprite group; responsive stage height (cap 620 dp) keeps Power Core above fold; hero lot contrast/scrim polish; shared `CityWorldClock` (10 fps atlas/FX + 60 fps draw-only interpolation) with smooth traffic and mirroring; `CityCharacterDirector` plays CARRY/REPAIR/CELEBRATE beats (audit 24/24 atlases exercised); `BusinessProductionMotion` adds FX loops to businesses 0/1/4/5/6/13; `SpriteSheets` shared FX cache; removed duplicate `EraVistaAAA` traffic; runtime sprites resized 76.8 MB → 12.96 MB via `tools/sprites/{audit_visual_budget,resize_runtime_sprites}.py` (characters untouched); invalid unused `zte_business_00_t1_runtime.webp` removed; `SmokeSeedReceiver` accepts `cashText`; emulator smoke adds Industrial-era (`1e6`) crash regression and `stage-era2.png`. Local: `testDebugUnitTest` PASS, `audit_character_runtime.py` 24/24 PASS, `validate_release_privacy.py` PASS, `validate_manifest_policy.py` PASS, `audit_visual_budget.py` PASS (12.96 MB); lint/assemble and hosted smoke pending re-verification on the new branch head.
- **2026-12-19 (idle quality pass)**: Settings sheet (music/SFX/volume, vibrations, EN/FR/Auto language, clipboard save export/import, all-time stats, double-confirmed reset); persistent empire era via `GameState.allTimeCash` and DataStore `all_time_cash`; milestones continue beyond level 1000 with RewardChest gems/boost on milestone purchases; unified `EmpireNumberFormat` money display; single celebration overlay; `PremiumGoalsCenter`, `PremiumProgressionStrip` and `ViralShareChip` wired; `EmpirePulseBar` shows weekend events and boost countdown; Google Play localized prices queried; French UI chrome via `values-fr/strings.xml` + `localeConfig`; haptics/audio honour settings; dead screens/stubs removed. Local `:app:testDebugUnitTest`, `:app:lintDebug` and `:app:assembleDebug` PASS (98 MB debug APK). Emulator smoke updated (ascension card, settings) but not run locally.
- **2026-12-19**: Core-loop surfaces restored on the current main head: `AscendantCityEmpireWorld` now ends with `AscensionAdvisor` + `PremiumAscensionCard` and shows an `ASCENSION READY` jump banner; `IdentityUi.EmpireRoot` shows the offline reward modal (`WELCOME BACK` / `COLLECT PROFITS` / `WATCH AD ×2`); `RewardedController` keeps optional rewarded ads available after Remove Ads; `emulator_functional_smoke.sh` asserts and dismisses the offline dialog. Local `gradle :app:testDebugUnitTest` and `:app:lintDebug` pass; hosted Android CI 50432508366, Android Emulator Smoke 50432508341 and Repository standards 50432510037 all SUCCESS on 48dfee0.
- **2026-10-18**: [PR #215](https://github.com/dbrckk/zero-to-empire/pull/215) merged emulator `gfxinfo framestats` and PSS evidence; Android CI and Emulator Smoke passed. First software-rendered API35/debug sample: 22 eligible frames, p95 916.06 ms, total PSS 409108 KiB. These noisy, small-sample numbers are **not production FPS**. [PR #217](https://github.com/dbrckk/zero-to-empire/pull/217) corrects nonzero flag filtering per Android docs and increases the bounded sample; verification pending.
- **2026-10-16**: [PR #205](https://github.com/dbrckk/zero-to-empire/pull/205) corrected ENG REPAIR composite station/actor geometry; source-verified static console in all 10 SVG poses. PR targeted [38937726736](https://github.com/dbrckk/zero-to-empire/actions/runs/38937726736) and Asset Pipeline [38937727160](https://github.com/dbrckk/zero-to-empire/actions/runs/38937727160), main targeted [38937862782](https://github.com/dbrckk/zero-to-empire/actions/runs/38937862782), main Asset Pipeline [38937862630](https://github.com/dbrckk/zero-to-empire/actions/runs/38937862630) and original candidate regen [38937862598](https://github.com/dbrckk/zero-to-empire/actions/runs/38937862598) **SUCCESS**. Updated report now **0/18 technical blockers**. Strict remains **219/235**; 16 candidates not semantically or production-approved.
- Canonical master queue: **219/235 strict DONE**, with 16 pending CHR actions (OP ×5, LOG ×5, ENG ×6).
- ENG REPAIR source candidate includes physically anchored repair fastener (PR #149); actual SVG contact QA and isolated Android emulator review passed. Not approved.
- OP WALK has an original locally authored eight-frame walk rig with anti-phase legs, operator-specific support and constant-speed planted foot (PRs #150 and #152). Source atlas, SVGs and GIFs reproduce; **no production drawable has been promoted**.
- OP WALK **eight real Android frames** verified by isolated emulator [38770555377](https://github.com/dbrckk/zero-to-empire/actions/runs/38770555377), PR #154.
- Actual **city character layer motion** verified by isolated emulator [38774032853](https://github.com/dbrckk/zero-to-empire/actions/runs/38774032853), PR #155: 24/24 role/action captures, OP WALK frames 480–487, two real-stage screenshots 0.7s apart with 5,251 thresholded changed stage pixels in [32,129][1048,1757].
- Android CI on [PR #155](https://github.com/dbrckk/zero-to-empire/pull/155) run 38772335910 **SUCCESS** and [main](https://github.com/dbrckk/zero-to-empire/actions/runs/38773512852) run 38773512852 **SUCCESS**. Isolated review APK run 38773513009 **SUCCESS**.

## Idle polish backlog (non-blocking)
- Asset payload: 78 MB in `res/drawable-nodpi`; review pixel budgets and visual QA before recompressing/resizing (debug APK 98 MB).
- French localization covers main UI chrome; business/manager/mission/achievement catalogs and store status alerts remain English.
- Economy rebalance (prestige/dynasty scaling) still needs a playtest; structural era and milestone fixes already landed.
- Performance: 250 ms state tick still drives root recomposition; profile on device before changing cadence.
- Hosted Android CI / Emulator Smoke must run on the new head (smoke now asserts ascension card + settings sheet).
- `PurchaseImpactVfx.kt` is kept because sprite-factory workflows patch it, even though the composable is currently unwired.

## Blockers
- The 16 unfinished CHR actions are still original-art QA candidates, **not AAA-approved runtime sprites**. The isolated stage is a simplified dark gradient containing the real character renderer, not the final decorated city scene.
- OP WALK's moving body is confirmed onscreen, but full-speed slide/weight evaluation in the actual shipping city, explicit semantic approval, exact production WebP staging and release resource verification remain outstanding.
- Never infer strict DONE from frame hashes, code tests, screenshots or debug-only presentation alone.

## Priority
1. Review OP WALK movement/art against real production city context and approved visual identity. Fix meaningful visual defects one at a time.
2. Only after explicit semantic approval, stage the exact resource into production and verify Android release/runtime; then update the strict master ledger.
3. Continue LOG/ENG/OP remaining actions one by one, prioritizing real material/tool/body interaction and consistent role silhouettes.
4. Preserve all existing progress, privacy and separate production save data.

## Last manual verification
- **2026-10-16**: master queue re-counted: **219 DONE / 235**, 16 `NEEDS_REVIEW`. Local candidate risk report: **18 assets, 0 blocking**, no automatic promotion. PR #205 merged as `1c9693b6`; exact production and semantic review still pending.
- **2026-10-15**: strict **219/235**, 16 pending. Source-of-truth `art/production/master-asset-queue.json`.
- Android screenshot evidence artifact: **11992229467** from run **38774032853**.
- No new unit tests added; PR #153 was closed without merge.

<!-- AUTO:START -->
## Automatic repository state

Generated: 2026-12-22T22:07:32Z

### Git
- Branch: `main`
- Head: `01a1e4e52be1`
- Commit date: 2026-12-22T22:07:13Z
- Commit: chore(ai): record live event localization pass
- Tracked files: 1887

### Recently changed files
- `app/src/main/java/com/zerotoempire/game/EmpirePulseBar.kt`
- `app/src/main/java/com/zerotoempire/game/GoalCopy.kt`
- `app/src/main/res/values-fr/strings.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/java/com/zerotoempire/game/GameViewModel.kt`
- `app/src/main/java/com/zerotoempire/game/PremiumGoalsCenter.kt`
- `app/src/main/java/com/zerotoempire/game/SfxRuntime.kt`
- `app/src/main/java/com/zerotoempire/game/UpgradeTreeUi.kt`
- `app/src/main/java/com/zerotoempire/game/AscensionAdvisor.kt`
- `app/src/main/java/com/zerotoempire/game/GameSettings.kt`
- `app/src/main/java/com/zerotoempire/game/PremiumGameUiV2.kt`
- `app/src/main/java/com/zerotoempire/game/SettingsUi.kt`
- `app/src/main/java/com/zerotoempire/game/MotionQuality.kt`

### Project signals
- `build.gradle.kts`
- `settings.gradle.kts`

> Generated by dbrckk/repo-standards. Keep manual priorities and blockers outside the AUTO markers.
<!-- AUTO:END -->

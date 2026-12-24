# Visual wave 02 manifest — authored skylines, traffic, UI sprites and FX

Status: shipped and verified on hosted emulator smoke run **51642323384** (`success` on attempt 2 after an emulator boot timeout/flake, head `1bbabaf4`), Play gallery refreshed by workflow run **51645693576** (`success`, archive commit `f67cdcbf`, `VISUAL_WAVE_02_MANIFEST_PASS=1`, source run `51642323384`). Local gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS on the final head (1m45s).

## Provenance

- Generator: `tools/art/visual_wave_02/generate_sprites.py` (deterministic, offline, Pillow).
- Manifest: `art/production/visual-wave-02/manifest.json` (49 assets, sha256 per file).
- Contact sheet: `art/production/visual-wave-02/contact-sheet.png`.
- Validation: `python3 tools/art/visual_wave_02/generate_sprites.py --check` and
  `python3 tools/art/visual_wave_02/inspect_sprites.py`.
- Canonical 235-asset queue is untouched; the Play gallery workflow additionally verifies
  this addendum manifest.

## Shipped asset families

| Family | Count | Runtime names | Viewed on |
|---|---:|---|---|
| Painted era skylines | 22 | `zte_skyline_far_era00..10_final`, `zte_skyline_near_era00..10_final` | Empire stage (all eras) |
| Era landmarks | 11 | `zte_landmark_era00..10_final` (512×512) | Authored icon per era layered above near skyline |
| Animated vehicle sheets | 5 | `zte_vehicle_wave2_{van,taxi,truck,scooter,bus}_final` | Empire avenue traffic |
| Boost flame sheet | 1 | `zte_ui_wave2_boost_flame_final` | Store icon / large boost icons |
| Daily chest icon | 1 | `zte_ui_wave2_daily_chest_final` | Goals → Daily Drop card |
| Store icons | 4 | `zte_store_wave2_{gems_120,gems_650,ad_shield,starter_pack}_final` (128×128) | Store rows: refill crystal / crown hoard / no-ads shield / starter crate |
| Reward / transition FX | 5 | `zte_fx_wave2_{coin_fountain,level_burst,chest_open,hire_beam,boost_ignite}_final` | Celebrations, level-up deltas |

Sheet layout: 4 columns × 2 rows, 8 frames, 128 px cells (512×256 WebP). Skylines are
1024×280 (far) and 1024×360 (near).

## Integration notes

- Painted skylines render before `CityGroundLayer`; old procedural rectangles/factories
  were removed from the ground layer to avoid duplicate silhouettes.
- Traffic actors reuse the existing road placements/motion but draw animation frames from
  the new sheets, with a warm headlight pool ahead of each vehicle and depth-consistent
  shadows. Exit fade/alpha behaviour is preserved.
- Motion samples `CityWorldClock` inside Canvas draw lambdas. `reducedMotion` freezes a
  readable frame; `lowPowerMode` keeps density/actor counts unchanged from the existing
  scene, and no new per-frame recomposition loops were added.
- Reward FX honour reduced motion by drawing the final readable frame statically.
- Vehicle sheets sample at ~7.5 fps (slowed to ~3.5 fps in low-power) from the shared `CityWorldClock`; the boost flame samples at 8 fps (3 fps in low-power).
- Painted skylines add era-tinted silhouette volume plus a baked bright-pixel bloom pass; QA found this improves depth without becoming noisy at mobile scale.

## Known limits / deferred

- Manager portraits generated for exploration were rejected (~5.8/10 vs existing 9.2);
  existing Canvas portraits are kept.
- Skylines are stylised painted silhouettes, not provider-rendered illustrations; if
  screenshot QA still reads them as too flat, the next iteration should thicken
  architecture/rim light and/or use lane B provider art for hero eras.
- Emulator performance (`gfxinfo`) and APK size delta have not been measured for this wave; the debug APK built locally is ~94 MB (debug, includes existing assets).
- Vision QA after the final run: Empire **7.5–8.5/10** (QA volume varies) — hero cards slimmed to 88 dp at the screen edges open the avenue; lower Avenue prop count cut from 8 to 6, actor placements cut from 8 to 6 (two lower-corner workers removed while keeping traffic, lamps and a worker at the Power Core approach), and locked Factory card compacted (45 dp art, tighter bar/readout). Hero buy tags are stacked two-line pills (`LV +1` over a banknote glyph + price) with the capital glyph repeated on disabled hero lots (`NEED [cash] 1.50K` / `SEUIL`), Factory threshold/ratio and Store costs; the Factory readout is now `LIFETIME CAPITAL` with a glyph + `x / 6.00K`, and disabled hero lots show the full next cost threshold instead of a confusing small shortfall. QA passes remain volatile: Store **9/10**; Empire ranged **6.5–7.5/10** on the last captures (tags complete and glyph coherent, `LIFETIME CAPITAL` + `4.60K / 6.00K` readable; residual: glyph still small, `LIFETIME CAPITAL` low contrast, small `LV` labels near card edges, mixed number formats; one QA pass misread an affordable Workshop gold tag as a missing `NEED` state). Upgrades QA after wiring: **8.5/10** — Tier 1 now shows an active gold `OPEN STORE` CTA with the store glyph when gems are short, routing to the real store dialog (attempts 1–2 of the smoke were emulator-boot infra failures, attempt 3 green). Goals QA: **7.5/10** (daily strip dense, redundant `WEEKLY OPERATION`/`WEEKLY COMMAND`, campaign bar empty-looking at 0%). Goals QA after declutter: **8.5/10** — `WEEKLY OPERATION` duplicate removed (single `WEEKLY COMMAND` card), `0 days` replaces `0D`, and the 0% Campaign bar carries a visible cyan start nub; residual: `+10×2` reward spacing, legend contrast, `MISSIONS` header sits just above the dock with no visible mission row. Upgrades connector pass: cyan dashed connectors with gold/cyan nodes and dark chevrons are now visible between tiers (QA **8.5/10**, CTA `OPEN STORE` clear; residual: connectors still small, duplicate dock Store button). Daily rewards now sit in cyan-outlined `×2` badges with a cyan `×2` in the legend; QA badge legibility remains borderline at 7.5 sp (passes ranged **6–8/10** on Goals).

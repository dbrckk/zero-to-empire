# Visual wave 02 manifest — authored skylines, traffic, UI sprites and FX

Status: shipped and verified on hosted emulator smoke run **51561393072** (`success` on attempt 2 after a launcher/Quickstep flake, head `5a0af58f`), Play gallery refreshed by workflow run **51565554737** (`success`, archive commit `697153e4`, `VISUAL_WAVE_02_MANIFEST_PASS=1`, source run `51561393072`). Local gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS on the final head (2m24s).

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
- Vision QA after the final run: Empire **7.5–8.5/10** (QA volume varies) — hero cards slimmed to 88 dp at the screen edges open the avenue; lower Avenue prop count cut from 8 to 6, actor placements cut from 8 to 6 (two lower-corner workers removed while keeping traffic, lamps and a worker at the Power Core approach), and locked Factory card compacted (45 dp art, tighter bar/readout). Hero buy tags are now stacked two-line pills (`LV +1` over `COST 35.2` / `NIV +1` / `COÛT`) so level gain and price read separately without truncation; locked hero cards use a solid panel (`translucent = active`) with .92 art, the Factory readout adds an explicit `LIFETIME` label above a 9 sp ratio, and STORE's gold border/tint was strengthened again. QA final: **Store 9/10**; **Empire 7.5/10** on the shipped capture (hero tags complete and clear, `LIFETIME 3.96K / 6.00K` readable, STORE/BOOST balance 8/10; residual: cost numbers lack a currency glyph/unit and mix `35.2`/`138`/`313`/`1.19K`, `LIFETIME` micro-label still small, Workshop state ambiguous when capital exceeds the shortfall number, Factory repeats `UNLOCK 6.00K` + `LIFETIME 3.96K/6.00K`). QA remains volatile between captures (Empire 7.5–8.5, Store 9). Store **8.5/10** (four authored icons, clear starter copy, brighter secondary text), Goals **8.5/10**, Managers **9/10**, Upgrades **~8.7/10**. The 9.5 target is still not reached. Remaining critique: crowded lower avenue around the Power Core, Store price transparency (`SEE PRICE` until Play returns prices) and micro-typography, Factory-card density, vehicle profile vs perspective road, plus motion unverifiable in still captures.

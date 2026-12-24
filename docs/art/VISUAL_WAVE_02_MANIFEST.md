# Visual wave 02 manifest — authored skylines, traffic, UI sprites and FX

Status: shipped and verified on hosted emulator smoke run **51528306047** (`success`, head `5f3e4079`), Play gallery refreshed by workflow run **51531151320** (`success`, archive commit `4687daa8`, `VISUAL_WAVE_02_MANIFEST_PASS=1`, source run `51528306047`). Local gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS on `c017f4cc` (2m21s); compile + `:app:testDebugUnitTest` PASS on `5f3e4079`.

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
- Vision QA after the final run: Store **8.5/10** (four authored icons — no-ads shield, single cyan crystal, violet crown hoard, open supply crate with gem + flame for the Starter Pack; concise `250 gems + 2× boost / for 30 min. One-time.` copy; brighter secondary text), Empire **7.5–8/10** (translucent hero panels let more scene through; locked Factory carries a 5 dp unlock bar plus `4.47K / 6.00K` readout; QA 8/10 confirmed ratio/gauge match and no overlap, though the readout is still small/soft), Goals **8.5/10** (days labelled `★1`/`✓n`), Managers **9/10**, Upgrades **~8.7/10**. The 9.5 target is still not reached. Remaining critique: side-card footprint and lower-block density, vehicle profile vs perspective road, Store price transparency (`SEE PRICE` until Play returns prices), `One-time` formatting and secondary-text size, locked-state progress wording, plus motion unverifiable in still captures.

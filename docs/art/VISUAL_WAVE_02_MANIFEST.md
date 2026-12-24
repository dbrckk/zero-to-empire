# Visual wave 02 manifest — authored skylines, traffic, UI sprites and FX

Status: integrated in code, awaiting emulator screenshots + gallery refresh.

## Provenance

- Generator: `tools/art/visual_wave_02/generate_sprites.py` (deterministic, offline, Pillow).
- Manifest: `art/production/visual-wave-02/manifest.json` (33 assets, sha256 per file).
- Contact sheet: `art/production/visual-wave-02/contact-sheet.png`.
- Validation: `python3 tools/art/visual_wave_02/generate_sprites.py --check` and
  `python3 tools/art/visual_wave_02/inspect_sprites.py`.
- Canonical 235-asset queue is untouched; the Play gallery workflow additionally verifies
  this addendum manifest.

## Shipped asset families

| Family | Count | Runtime names | Viewed on |
|---|---:|---|---|
| Painted era skylines | 22 | `zte_skyline_far_era00..10_final`, `zte_skyline_near_era00..10_final` | Empire stage (all eras) |
| Animated vehicle sheets | 4 | `zte_vehicle_wave2_{van,taxi,truck,scooter}_final` | Empire avenue traffic |
| Boost flame sheet | 1 | `zte_ui_wave2_boost_flame_final` | Store icon / large boost icons |
| Daily chest icon | 1 | `zte_ui_wave2_daily_chest_final` | Goals → Daily Drop card |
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

## Known limits / deferred

- Manager portraits generated for exploration were rejected (~5.8/10 vs existing 9.2);
  existing Canvas portraits are kept.
- Skylines are stylised painted silhouettes, not provider-rendered illustrations; if
  screenshot QA still reads them as too flat, the next iteration should thicken
  architecture/rim light and/or use lane B provider art for hero eras.
- Emulator performance (`gfxinfo`) and APK size delta have not yet been measured locally.

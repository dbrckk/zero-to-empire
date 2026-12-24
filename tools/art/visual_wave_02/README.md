# Visual wave 02 authored sprites

Deterministic, offline sprite generator for ZERO → EMPIRE. It paints authored WebP
assets directly into `app/src/main/res/drawable-nodpi/` and writes provenance to
`art/production/visual-wave-02/manifest.json` plus a flattened contact sheet.

## Contents (49 assets)

- 22 painted era skylines: `zte_skyline_{far,near}_era00..10_final.webp`
  (1024×280 far, 1024×360 near, RGBA, transparent sky).
- 4 store icons (128×128): `zte_store_wave2_{gems_120,gems_650,ad_shield,starter_pack}_final.webp`.
- 11 era landmarks: `zte_landmark_era00..10_final.webp` (512×512 RGBA, bottom-anchored, one iconic silhouette per era).
- 5 vehicle drive sheets: `zte_vehicle_wave2_{van,taxi,truck,scooter,bus}_final.webp`
  (4 columns × 2 rows, 8 frames, 128 px cells).
- 5 reward/transition FX sheets: coin fountain, level burst, chest opening, hire beam,
  boost ignition (4×2, 8 frames, 128 px cells).
- 1 boost flame loop sheet: `zte_ui_wave2_boost_flame_final.webp`.
- 1 daily chest icon: `zte_ui_wave2_daily_chest_final.webp` (128×128).

The canonical 235-asset queue (`art/production/master-asset-queue.json`) is untouched.
These are procedural-authored assets tracked in the addendum manifest above; provider
output never lands directly in `res/`.

## Commands

```bash
python3 tools/art/visual_wave_02/generate_sprites.py           # regenerate all + manifest + contact sheet
python3 tools/art/visual_wave_02/generate_sprites.py --check   # verify files, dims, manifest, hashes
python3 tools/art/visual_wave_02/inspect_sprites.py            # summary + per-family validation
```

Generation is deterministic (fixed seeds, supersampling, Lanczos downscale, WebP q86).
No text is baked into any runtime asset.

## Rejected exploratory lane

Fourteen vector manager portraits were generated during the first exploration
(`paint_manager_portrait` remains in the script for reference only and is not emitted).
Independent visual QA scored them ~5.8/10 versus the existing Canvas manager portraits
(~9.2/10), so they were rejected and removed from runtime and the manifest. Keep the
existing manager art until a genuinely richer lane B (provider or hand-authored 512+ px)
is produced.

## Runtime integration

- `VisualWaveArt.kt`: `PaintedSkylineLayer`, `Wave2StoreIcon` (far/near skyline + era landmark), `Wave2ChestIcon`, `Wave2CelebrationSprite`,
  `Wave2BoostFlameIcon`, sheet helpers.
- `WorldTrafficArt.kt`: vehicle actors now draw 8-frame sheets with headlight road pools.
- `AscendantCityWorld.kt`: painted skyline inserted before `CityGroundLayer`.
- `CityGroundLayer.kt`: old rectangular skyline/factory silhouettes removed.
- `MetaSpriteArt.kt`: large/store BOOST icons use the authored flame sheet; dock keeps
  the compact glyph at 22 dp.
- `PremiumGoalsCenter.kt`: authored chest icon in the Daily Drop card.
- `IdentityUi.kt` + `PurchaseDeltaBurst.kt`: animated celebration sprites and coin burst.

Motion policy: frames come from `CityWorldClock`; `reducedMotion` freezes a readable
frame, `lowPower` keeps the same reduced actor set, and all reads happen inside
`Canvas` draw lambdas (no per-frame recomposition). Assets are decoded once per
composition via `ImageBitmap.imageResource`.

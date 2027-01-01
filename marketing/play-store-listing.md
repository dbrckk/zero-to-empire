# ZERO → EMPIRE — Google Play listing

This file is the release-candidate source of truth for the Play Store text and asset checklist. Keep copy factual: no download-count, ranking, earnings, or performance claims that are not independently verified.

## App name

ZERO → EMPIRE

## Short description

Build, automate and evolve an idle empire from zero to cosmic scale.

## Full description

Start with a street stand and grow a futuristic metropolis in this free idle management game. Reinvest your income and watch your districts change across 11 eras.

- Grow 14 businesses and hire managers. Choose which purchases to automate and protect savings for your next goal.
- Earn offline income from managed businesses. Keep the proceeds or review and confirm a reinvestment plan when you return.
- Choose a specialty at each ascension. Build six wonders, explore Asterra, Ferrum and Nébulis, then revisit your empire summary. Discover 36 relics in the museum.

The campaign is free to play. Video ads may appear at gameplay transitions, subject to your privacy choices. You can also choose to watch a video for an in-game reward. Purchases are optional. Remove Ads removes automatic ads and keeps optional rewarded videos available.

## Release notes 6.3.0

Three colonies and six wonders lead to an illustrated finale. Revisit your empire records in Dynasty and keep collecting museum relics. The Store and save import show clearer confirmations and errors.

## Store classification notes

- Category candidate: Game / Simulation or Game / Casual. Final category must be selected in Play Console after reviewing the live catalog positioning.
- Contains ads: Yes, when consent and runtime policy allow ads.
- In-app purchases: Yes.
- Gambling: No gambling mechanic should be represented in store copy.
- Multiplayer: Do not claim multiplayer unless a real multiplayer feature is added.
- Offline: Do not market the app as fully offline; advertising, consent, billing and other service integrations can require network access.

## Graphic assets

- App icon: `marketing/play-store-assets/zero-to-empire-icon-512.png` (512×512 RGBA, generated from the Android VectorDrawable by `tools/marketing/export_play_store_artwork.py`).
- Feature graphic: `marketing/play-store-assets/zero-to-empire-feature-1024x500.png` (1024×500 RGB PNG, generated from the game's tier-6 sprites by `tools/marketing/render_feature_graphic.py`).
- French locale: `marketing/play-store-listing-fr-FR.md`.
- Social card: `marketing/social-share-card.svg`; not a substitute for required Play screenshots.
- Phone screenshots: still required from the final RC build. Capture real gameplay rather than mock screens.
- Recommended screenshot coverage: empire/business screen, manager automation, Power Core/permanent progression, era evolution, goals/challenges, store/optional monetization disclosure.

## RC screenshot matrix

Capture the final RC on at least:

| Profile | Target coverage |
| --- | --- |
| Compact phone | ~360dp width or smaller; verify no clipped primary actions |
| Typical phone | ~390–430dp width; primary Play Store screenshot set |
| Tall phone | Verify long content, dialogs and bottom navigation/insets |
| Rotated/recreated Activity | Verify state survives normal configuration recreation |
| Reduced motion / battery saver | Verify decorative motion is reduced without hiding required UI |

Do not claim physical-device validation in release notes unless the build was actually exercised on that device/profile.

## Privacy and Data Safety sources

- Public privacy-policy source: `marketing/privacy-policy.md`; live hosted page: https://dazzling-rift-vw8829a.shipstatic.com/ (verify public accessibility and contact mechanism before production submission).
- Data Safety working sheet: `marketing/data-safety.md` (must be reconciled against the exact production AAB and current SDK provider disclosures).
- The app exposes a readable in-app privacy policy from the Store surface.

## Play Console items that cannot be completed from repository code alone

Before production submission, complete and verify in Play Console:

- production app signing / upload key configuration;
- production `VERSION_CODE` and `VERSION_NAME`;
- production AdMob App ID and rewarded/interstitial unit IDs;
- Play Billing products matching the app catalog;
- verify https://dazzling-rift-vw8829a.shipstatic.com/ is publicly accessible and matches the final privacy policy; confirm a working privacy-contact method; complete Data safety from the final SDK/runtime behavior;
- ads declaration, content rating and target audience questionnaires;
- final screenshots from the release candidate;
- contact email and store listing locale(s);
- internal/closed testing install of the signed AAB before production rollout.

## Release-copy guardrails

Do not add claims such as “AAA”, “best”, “#1”, guaranteed earnings, exact battery savings, exact FPS, or user-count/review statistics to the Play listing unless they are objectively supportable and compliant with current Play policies. The visual target can be premium, but marketing copy should describe observable features rather than unverifiable quality claims.

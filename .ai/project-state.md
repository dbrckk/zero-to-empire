# Project state

Status: active — Android pipelines functional; original character art still requires premium visual-semantic and production approval.

## Next Android reliability gate — 2026-12-27

- Preserve purchase delivery history in ordinary saves and the private recovery checkpoint. Persist each consumable before finalizing it with Play, including restored and deferred purchases. The portable export remains unchanged.
- Resume saves offline income and its checkpoint together. Complete the branch Android checks and licensed-device matrix before declaring readiness; then prototype the guided first stand / first manager flow. No Play deployment in this branch.

## Integration candidate (2026-12-27)

- Combines the independent purchase/save, first-run and city growth drafts (#256–#258); main remains unchanged. Next Investment prioritizes the price in the panel. Combined build and emulator evidence are pending.

## Draft integration gate (2026-12-28)

- On `d3febb6`, Android CI passed. The smoke artifact shows that the sixth capture reached only the Ascension title at the viewport bottom; its target text was still below the fold. The new District Network shortcut links directly to the real card and respects reduced motion.
- This batch also reuses unchanged manager auto-invest plans and portfolio base rates without freezing live modifiers. The next grouped Android gate must prove the locked Ascension shortcut, district opening and manager handoff in MAX mode, and French persistence after restart. No Play deployment.

## Next draft batch: first minute after Ascension (2026-12-28)

- Confirming a valid Ascension returns to the city header and resets the purchase mode to ×1. If all lots are empty, a localized card offers the first stand at its real single-level price; the normal purchase guard still applies.
- The next Android run should confirm that the earned Legacy, career capital and gems survive the real reset and that the stand can be opened exactly once. No new unit tests or change to the reward formula.

## Next Android batch: economy readouts and manager progression

- Managers can cross their manual milestone from the roster at the normal price, with before/after base offline rates. The automatic reserve policy and actual reward remain unchanged.
- The optional offline receipt disclosure lists up to three contributing businesses, captured before active play resumes and without temporary bonuses. It never changes the credit.
- The city and manager screens reuse unchanged operating rates; a Power Core tap uses one captured amount for both wallet and run capital. Verify the manager, offline receipt and real ascension journeys after the previous run completes. No Redmi performance measurement or Play upload.

## Offline return reliability

- Android CI and emulator smoke passed on `56d4037`, including the current milestone, offline breakdown, Ascension restart and French readouts.
- The next draft keeps the first visible receipt and its optional ad quote intact when another background interval credits income. The new amount is shown separately and does not change the first receipt’s duration or reward. Earned video bonus credit now requests an immediate save.
- The Android journey backgrounds a second time without dismissing the receipt, then checks that the original duration and separate credit are both visible. Real ads, Android hardware and Play release remain outside this check.

## Optional rewarded videos

- The repeated offline return passed Android CI and emulator smoke on `5691151` (runs 52365489778 / 52365489793).
- Video callbacks are now bound to one attempt. Replacing the empire invalidates the old attempt; reward and close callbacks cannot consume a newer request. Only one rewarded video is shown at a time.
- The offline receipt can retry inventory after consent and lets the player watch once it is ready, without opening a video automatically or blocking the return to play. Validate the existing Android checks and the opted-in, licensed-device ad flow separately.

## Actionable campaign goals

- The next actionable campaign mission leads directly to the real Core, investment advisor, manager roster, or Ascension progress. A plain navigation tap does not buy, hire, claim or reset anything.
- On narrow screens and at 120% text, the daily claim button uses a separate full-width row. The smoke journey checks the first Core shortcut; reward values and ordering are unchanged.

## Calendar rollover without restarting

- The dock badge, daily reward and weekly goals use a shared foreground date. It refreshes on resume and at local midnight and uses the next local midnight even on clock-change days.
- A missed day no longer advertises an active streak, and switching the clock backwards does not reopen a daily reward already credited. Claiming preserves existing reward amounts and requests a save immediately.
- Scheduled Android checks remain grouped with the campaign changes. A real foreground day rollover is not covered by the normal emulator journey.

## Campaign and weekly accessibility

- Narrow screens and large text display campaign stats and card status on separate lines. Long objectives wrap instead of disappearing behind a pill. Read-only statuses are not advertised as disabled actions.
- Weekly challenge cards keep claim targets full width on small screens; claim amounts, progression and ordering are not changed. The campaign bar is now empty when actual progress is zero.

## Multi-category reward collection

- The Goals header offers one payout when at least two of missions, achievements and weekly challenges have ready rewards. IDs remain scoped to their catalogs; receipt and gem balance are persisted together without waiting for the normal autosave interval.
- The combined action is omitted if the wallet cannot fit the entire payout. Category actions and daily rewards remain separate. Reward tables are unchanged.

## Ascension protection for completed objectives

- The Ascension review compares the current run with the actual reset. It offers to collect only completed unclaimed rewards whose eligibility would be lost and leaves permanent, incomplete or already claimed objectives alone.
- Collecting does not Ascend, and a wallet without room keeps the confirmation honest. Both the optional collection and the confirmed reset request an immediate save.

## Investment advisor efficiency

- The previous Android compile and unit checks reached lint, which rejected a direct StateFlow read during composition. The navigation badge now observes the claimed date through a lifecycle-aware flow and computes availability against the campaign clock.

- The city reuses fixed purchase plans while cash ticks. MAX and genuinely partial purchases still use the real solver. The selector keeps catalog order for tied prices and the purchase still checks the displayed amount and level.
- On narrow screens and at 120% text, unavailable price and saving feedback follow the forecast in a wider row. A 100,000-case comparative numeric model agreed on level counts, cost and affordability; Android and hardware performance are not established by that model.

## Cold-start save recovery

- A corrupted preference store is marked for recovery persistently. Valid private backups still restore progress, while unreadable or missing required checkpoints stop startup instead of creating a fresh save.
- The player can retry storage after a failed startup. The economy and ad/billing setup begin only after loading succeeds. Real-device storage failure is not inferred from code review.

## Durable import acknowledgement

- Importing a reviewed clipboard save shows progress and waits for both the Android save and the private checkpoint before announcing success. A write failure keeps the running empire available and offers retry; it is not shown as a completed import.
- Replacing the empire also clears stale orb feedback and pending ad attempts without changing purchase bookkeeping. The emulator confirms the real reviewed import and reads the saved manager from its private debug checkpoint.

## Portable backup files

- Settings can export a standalone JSON file to a location selected in Android, or read one back through the same review used for clipboard saves. It never replaces progress automatically.
- The file path is optional, uses only the chosen document, and excludes the private backup and purchase delivery ledger. Size limits are enforced before parsing. The Android file picker has not yet been exercised on a physical device.

## Transparent manager reinvestment

- The network panel displays how much is already reserved toward the next opening, or why automatic purchases are waiting for additional cash, a manual milestone or an unopened managed business.
- The panel and the economy use the same static plan. Candidate order, opening reserve, twice-cost rule and manual milestone boundaries are unchanged.

## Direct route to the next manager milestone

- The network panel shows the cheapest pending manual milestone and directs the player to its actual manager card. Opening it does not spend capital, and the original guarded purchase stays separate.
- The smoke journey now reaches Noah’s level 10 through the shortcut and verifies that the buy button is still present before the explicit purchase.

## Import result always in view

- The previous Android smoke stopped after tapping Replace: the Settings dialog was open, but its save feedback sat below the scroll viewport. The acknowledgement and retry now stay in the fixed title area. The check still requires the positive acknowledgement and a real private checkpoint; it allows the write to finish without requiring a swipe.

## Portable backup file controls

- Export and import now have a dedicated Settings dialog with a short explanation, visible file-operation feedback and an unchanged comparison before replacement. Picker cancellation returns to the file controls without confirming an export or import.
- File decoding and validation run off the UI thread. Malformed UTF-8 is rejected; an initial UTF-8 BOM is accepted without consuming the portable size limit. Existing save and private checkpoints remain unchanged.
- The next Android gate checks that both system pickers open and cancel cleanly. Actual export and restore through a document provider and physical-device behavior are not yet verified.

## Manager yield on larger text

- Run 52395919922 confirmed the reviewed clipboard import and checked the persisted checkpoint. At 120% text its later snapshot showed Maya and the reinvestment controls but clipped the individual base-offline yield beneath the stacked button. Startup recovery and Noah's milestone were not reached in that run.
- At narrow widths and enlarged text, the manager card now shows the district and offline yield or opening cost before the main action. The production multiplier and automation status follow the action. The economy and wider card layout are unchanged.
- The grouped gate still requires Maya, a positive individual yield and the reinvestment switch in the same 120% viewport. The portable files dialog and document-picker cancellation are included in this same gate.

## Review exact balances before restoring

- The same clipboard/file review now compares cash and gems as well as district counts, era, managers and Legacy. A lower gem balance has its own warning. The progress warning now includes changed manager identities and lower individual business or upgrade levels, even if aggregate counts look identical.
- The parser hands the validated snapshot to the confirmation. Confirming applies that same snapshot without re-parsing raw input, while the existing protections for app entitlements and the local delivery ledger remain unchanged.
- The next grouped emulator run must show both balances before confirmation, alongside the existing copy/cancel/replace and durable checkpoint checks.

## French locale and recovery verification

- Android CI 52400185305 passed. Emulator 52400185367 confirmed durable clipboard import, both document picker cancellations, Maya’s income at 120% text and the manual milestone shortcut. The French Settings dialog remained correctly open after recreation; its translated FERMER button hid the city during the check.
- The smoke closes that translated dialog explicitly, reads the city labels, then restarts and checks French labels and decimal formatting. The offline receipt helper accepts the real French title and CTA during that stage.
- The late recovery path must still block a fresh empire while both synthetic save sources are invalid. After retry it now checks that the original stand, Maya, gems, Legacy and delivery ledger survive, not merely that the city renders. No real device or Play release.

## Portable file round trip

- Export success and the replacement review identify the document by its display name where Android's selected provider makes that available. Missing or unreadable metadata does not invalidate completed file I/O, and URI paths are not displayed.
- The smoke exports a genuine JSON document through the Android Downloads picker, checks that the file excludes the private checkpoint and delivery ledger, and makes one new Power Core tap. Previewing that same file must leave the new tap intact. Confirming must restore the exported tap count, stand, manager, gem balance and Legacy in the durable checkpoint.
- The round trip is appended after the recovery checks to avoid masking those results. It only uses the freshly created synthetic document, which is deleted after the scenario. It does not prove a real phone or a cloud provider.

## First stand milestone shortcut

- The guide shows a rough tap count when the current target is up to twelve taps away. The dedicated earn control cannot purchase anything. The usual one-level purchase remains available.
- Once the complete gap is affordable, a separate action quotes the whole level-10 climb using the existing bulk solver. It cannot open an unopened stand, spend more than the displayed quote or buy beyond the milestone. Reaching level 10 keeps Maya’s normal cost and foreground/offline behavior.
- The debug emulator fixture starts at level 1 with just enough for the nine normal levels. The smoke checks the exact debit and count, no auto-hire, and Maya as the next goal. A nominal model is not a measured first-session duration.

## Optional shop route before Maya

- After the stand milestone, the guide still prioritizes hiring Maya. It offers one separately priced Corner Shop opening if accessible and if the projected foreground income would recover the spend and reach Maya at least five seconds sooner. It never requires the shop, a boost or an ad.
- The player sees the real opening cost and estimated active income gain. The existing guarded quote opens exactly one level, does not hire Maya and disappears once the shop is open.
- The isolated French fixture verifies the level-10 shortcut first, then the separate shop quote, its debit, no double opening, and no hire. The nominal calculation at 125 cash gives about 30 seconds saved without taps or external bonuses; no claims about real session timing.

## Verified French startup recovery

- Exact head `071325f` passed Android CI 52405815817 and emulator 52405815858. The reviewed import showed cash and gems, the French city survived restart, and recovery retained the stand, Maya, gems, Legacy and delivery ledger in the synthetic checkpoint.
- The next grouped gate adds the actual file return and early stand/shop cases. Use the resolved clickable Power Core target for the one tap that distinguishes live progress from the exported file. Allow the expanded scenario to complete without trimming existing assertions. No release or real-device evidence.

## Portable save: compilation recovery and provider failures

- Android CI 52410982840 and emulator 52410982764 both stopped before gameplay on `474ef5f`: Settings used the Compose `TextOverflow` symbol without its import. The corrected batch also routes a document provider's URI rejection to the existing localized file error instead of crashing. Cancellation and missing optional filename metadata retain their prior behavior.
- Re-run one Android gate on the exact new head. Check the real Downloads export, preview and restore as well as both opening-guide assertions. The previous green head does not establish those new scenarios. No Play release.

## Downloads picker correction

- Android CI 52412804737 passed on `114aad6`. Emulator 52412804782 passed French restart and startup recovery, then exposed two Android controls both labelled Downloads. Its captured hierarchy shows the navigation drawer remained open when the smoke attempted Save, so the app never received a selected file.
- The smoke now scopes Downloads to the drawer root list and requires the drawer to be closed before tapping the actual Save button or an import file. Fresh verification still requires the real JSON and restore checkpoint; the correction does not change gameplay or bypass the picker. The next grouped run also covers the staged Maya–shop–Noah continuation.

## First expansion after Maya

- In the first run, while Maya is the only manager and no later business is open, the existing investment card presents the Corner Shop opening at its true single-level price. It stays a saving target when unaffordable, and does not inherit MAX or milestone mode. The same guarded quote handles the debit; no buy is automatic.
- After opening the shop, the ordinary advisor returns and a price-labelled shortcut opens Noah's actual roster card without hiring him. The shortcut leaves when another manager joins or a later business opens. No unlock thresholds, prices, save schema or ad rules changed.
- If Maya actually reserves the shop budget, the saving card now explains that the opening stays in the player's hands. The district-to-manager route lands directly on the requested card, even when the network summary fills the screen. The existing Nova journey now requires a direct landing without a manual scroll.
- A debug-only fixture leaves Maya operating a level-9 stand, with enough capital for multiple shop levels. The smoke selects MAX but demands precisely one shop at 120 capital, exactly one purchase, and a direct, read-only view of Noah's offline projection. It runs after the earlier save and onboarding scenarios. The insufficient-balance case, 120% text on a real device and a returning mature portfolio remain separate review cases.

## Faster-return option in the city advisor

- After the first expansion guide, the single-level advisor keeps its inexpensive recommendation and adds at most one optional, currently affordable upgrade. The second offer must produce higher base income, recover its cost at least 20% sooner, stay within twice the first price, and never reduce the displayed offline income gain relative to the first option.
- Compare permanent portfolio rates only: no temporary multiplier, ad, or purchase-triggered future income assumptions. A wallet tick does not recompute the alternatives' forecasts. The action uses the same level-and-price guard as the primary card.
- Check an eligible portfolio and a case where only the cheapest choice makes sense, at 120% text and with automatic purchases advancing the quoted business. Do not mix this candidate into the running Downloads/first-expansion gate. No Play release.

## Working
- **2026-12-24 (wave 02 — Goals x2 badges + cyan tier connectors)**: split daily reward labels into `+N` plus a cyan `×2` badge (tint .22, border .38, 7.5 sp), styled the legend's `×2` cyan via AnnotatedString, and upgraded `UpgradeConnector` to 48×16 dp cyan dashed lines (5.5/6.5 px strokes), 6.5/7.5 px nodes and dark chevrons. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51639926954** SUCCESS on `f3e54ec9` (first attempt) and **51642323384** SUCCESS on attempt 2 (attempt 1 emulator boot timeout) on `1bbabaf4`; gallery workflow **51645693576** SUCCESS archived `f67cdcbf` (source run 51642323384, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (1m45s). QA Upgrades **8.5/10** (cyan connectors now visible, `OPEN STORE` clear), Goals **6–8/10** volatile (legend `×2` cyan and badges contained; badges still small/edge-tight, `Start your streak`/`Keep the streak alive` repeats, `MISSIONS` header above dock with no visible row). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — Goals declutter + gauge zero-state)**: removed redundant `WEEKLY OPERATION` header (single `WEEKLY COMMAND` card), replaced `0D` with `0 days` / `0 jours` (`goals_streak_days`), seeded the 0% Campaign bar with a 2% visible start nub, brightened daily hint to `#DAE5F2` at 10 sp and GoalStat labels to 9.5 sp `#C9D7E8`. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51632743572** SUCCESS on attempt 2 (attempt 1 emulator boot timeout) on `0275577e`; gallery workflow **51636357969** SUCCESS archived `78d47342` (source run 51632743572, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (1m50s). QA Goals **8.5/10** (duplicate gone, 0 days clear, gauge start visible; residual `+10×2` spacing, legend contrast, empty-looking Missions header above dock). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — Upgrades CTA routes to Store)**: passed an `onOpenStore` callback from `CommerceUi` (sets `showStore`) through `EmpireRoot` → `PremiumZeroToEmpireApp` → `PremiumUpgradeTreeScreen` → `PremiumUpgradeTree` → `UpgradeTreeNode`; when gems are short on an unlocked tier the CTA now becomes an active gold `OPEN STORE` / `OUVRIR BOUTIQUE` button with the store glyph and opens the real StoreDialog. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51578956890** SUCCESS on attempt 3 (attempts 1–2 emulator boot timeout/launcher flake) on `88470640`; gallery workflow **51631851258** SUCCESS archived `5aa5f4c6` (source run 51578956890, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (1m54s). QA Upgrades **8.5/10** (CTA active/actionable, icon legible; residual duplicated Store CTA in dock, tiny connectors, 0/15 vs 0 GEMS distinction); Goals **7.5/10** (dense daily strip, Weekly title redundancy, empty campaign bar at 0%). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — capital glyphs on costs, lifetime capital, threshold copy)**: added `MetaSprite(CASH)` glyphs to hero buy pills, disabled hero thresholds and Factory ratio; disabled hero lots now show `NEED [cash] <full next cost>` / `SEUIL` instead of small-remainder `NEED 6.48`; Factory label became `LIFETIME CAPITAL` / `CAPITAL CUMULÉ` with glyph+ratio. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51570584294** SUCCESS on `1db72beb` (first attempt), then **51574341347** SUCCESS on `5d0e7c77` (first attempt); gallery workflow **51577544193** SUCCESS archived `a5449ac2` (source run 51574341347, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (2m31s). QA volatile: Store 9/10; Empire 6.5–7.5/10 (tags complete, glyph coherent, `LIFETIME CAPITAL` + ratio readable; residual glyph/LIFETIME small, small LV labels, mixed number formats; one QA pass misread affordable Workshop as missing NEED). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — stacked hero buy tags & lifetime label)**: added `HeroBuyTag` (two-line gold pill `LV +1` / `COST 35.2`, localized EN/FR) fixing the truncation introduced by the one-line `LV+1 · cost` label; locked hero cards now solid (`translucent = active`, art alpha .92), Factory adds `LIFETIME` above a brighter 9 sp `x / 6.00K`, STORE gold border .72/tint .30. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51561393072** SUCCESS on attempt 2 (attempt 1 launcher/Quickstep flake) on `5a0af58f`; gallery workflow **51565554737** SUCCESS archived `697153e4` (source run 51561393072, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (2m24s). QA final: Store **9/10**; Empire **7.5/10** (tags complete/clear, LIFETIME readable, STORE/BOOST 8/10; residual: missing currency glyph/unit, mixed number formats, small LIFETIME label, Workshop state ambiguity, Factory repeats unlock threshold). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — localized Power Core vignette, brighter locked art, gold STORE)**: replaced full-width bottom scrim with a 146 dp oval radial vignette under the Power Core; raised locked Workshop/Factory art alpha to .86/.80 and `LV 0` to `#C9D7E8`; warmed non-highlighted dock button border/text to gold (`#FFF0C8`, border alpha .48, tint) so STORE matches BOOST; Store subtitle 10.5 sp / 13 sp. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51553921856** SUCCESS on `3d5df1dc` (first attempt); gallery workflow **51556712509** SUCCESS archived `33b95bb5` (source run 51553921856, 49 assets). QA final: Store **9/10**, Empire **8.2/10** (Factory brighter, localized vignette, residual Workshop dimmer, vignette/plaque edge, `↑1 · 35.2`/`NEED 351` ambiguity, ratio read without lifetime label, STORE gold subtler than BOOST, Factory covering cranes, sun washing tower silhouette). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — Power Core pedestal scrim)**: added a 150 dp bottom `Brush.verticalGradient` scrim inside the stage before hero lots (`Color.Transparent` → `0xA6081120` → `0xE6081120`) so the Power Core sits on a dark foreground pedestal and the busiest lower-avenue strip calms down. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51546097518** SUCCESS on attempt 2 (attempt 1 launcher/Quickstep flake) on `2af7f9b2`; gallery workflow **51549653994** SUCCESS archived `7a94ec29` (source run 51546097518, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (2m26s). QA Empire **8.5/10** (lower avenue calmer, Power Core anchored; residual: bottom corners almost lost, tiny text, dark locked cards, BOOST outshining STORE). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — lighter worker corners)**: reduced `ReviewedCharacterLayer` production placements 8 → 6 by removing the lower-right technician work spot (`.895,.745`) and lower-left engineer idle spot (`.300,.855`); traffic, lamps and the operator walk at `.64,.795` remain. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51542863064** SUCCESS on `5da76335` (first attempt); gallery workflow **51545526813** SUCCESS archived `4f0a9818` (source run 51542863064, 49 assets). QA: scene stays alive with lighter lower corners; score volatile 6.5–8.5/10, residual notes on card/number microcopy, Power Core overlap, tiny secondary text. No new unit tests.
- **2026-12-24 (wave 02 — lower avenue declutter + compact locked card)**: reduced `worldTraffic` props from 8 to 6 by dropping the two inner lower-corner spots (`.19/.81, .885`) and trimming low-corner sizes, and compacted `AscendantLockedLot` (45 dp art, vertical padding 4 dp, tighter bar/readout spacing, 8.5 sp brighter ratio). Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51538182816** SUCCESS on `6ca9b79f` (first attempt); gallery workflow **51541885233** SUCCESS archived `a8621b97` (source run 51538182816, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (2m23s). QA Empire **7.5–8.5/10** (central corridor clearer, Factory compact and readable; residual lower-corner ambient clutter, small/soft ratio). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — slim hero cards open the avenue)**: shrank hero lot cards 94→88 dp and moved slots `.15/.85` → `.13/.87` in `CitySceneLayout`, reduced card art circles (54→48/50 dp, sprites 50→46/42), tighter `EmpireBuyTag` padding/font, 17 dp manager badge; shortened lock label to `UNLOCK %1$s` / `SEUIL %1$s` and progress readout stays current/threshold. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51534546778** SUCCESS on `5f4bd2d4` (first attempt); Play gallery workflow **51537277692** SUCCESS archived `d3cc7cc6` (source run 51534546778, 49 assets); final gate `testDebugUnitTest+lintDebug+assembleDebug` PASS (2m24s). QA Empire **8.5/10** (avenue visibly clearer, `UNLOCK 6.00K` and `Maya` complete, no truncation; remaining lower-scene density & tiny secondary text). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — unlock gauge readout + hero shortfall wording)**: `AscendantLockedLot` now shows a clearer 5 dp gold bar plus `money(eraLifetimeCash) / money(threshold)` readout (EN/FR `lot_unlock_progress`); hero lots use new `lot_need_cash` (`NEED %1$s` / `MANQUE %1$s`) instead of the terse `SHORT`. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51528306047** SUCCESS on `5f3e4079`; Play gallery workflow **51531151320** SUCCESS archived `4687daa8` (source run 51528306047, 49 assets). QA Empire 8/10 (gauge matches 4.47K / 6.00K, readable; readout small/soft). 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — starter pack authored icon + copy)**: added a 4th store icon `zte_store_wave2_starter_pack_final.webp` (open navy/gold supply crate with cyan gem + orange flame; 49 assets total, generated deterministically), wired into `StoreRow` for Starter Pack, clarified copy to `250 gems + 2× boost / for 30 min. One-time.` EN and FR, and brightened secondary store text. `--check`/`inspect` PASS (49); compile + `:app:testDebugUnitTest` PASS; final gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS (2m21s); hosted smoke **51524873780** SUCCESS on `c017f4cc`; Play gallery workflow **51527353524** SUCCESS archived `fd4a4af7` (49-asset manifest check, source run 51524873780). QA Store 8.5 (icons distinct, copy clear); 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — authored store icons, translucent hero cards, unlock gauge)**: added 3 deterministic 128×128 store icons to `generate_sprites.py` (48 assets total: `zte_store_wave2_{gems_120,gems_650,ad_shield}_final`) wired through `Wave2StoreIcon` into `StoreRow`; simplified footer (chips + Close, diagnostics inside Privacy Policy), made hero lot panels slightly translucent via `EmpirePanel(translucent = true)`, added an unlock progress bar to `AscendantLockedLot` from `state.eraLifetimeCash / threshold`. `--check`/`inspect` PASS; compile + `:app:testDebugUnitTest` PASS; final gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS (2m26s); hosted smoke **51520767093** SUCCESS on `f6aa1386`; Play gallery workflow **51523330943** SUCCESS archived `38a789f3` (48-asset manifest check, source run 51520767093). QA: Store 8.5, Empire 7.5–8 (QA volatile), Goals 8.5, Managers 9, Upgrades ~8.7; 9.5 not reached. No new unit tests.
- **2026-12-24 (wave 02 — store footer, goal labels, power core rim)**: moved debug-only billing diagnostics from the Store footer into the Privacy Policy dialog (diagnostics callback hoisted in `CommerceUi`), simplified footer to privacy chips + Close, added `★day`/`✓day` goal strip labels, a gold/cyan sweep ring around Power Core, stronger gold lock badge on locked lots, and warm base mist under the era landmark. Compile + `:app:testDebugUnitTest` PASS; hosted smoke **51513864581** SUCCESS on `e000eea2` (first attempt); Play gallery workflow **51516470346** SUCCESS archived `8054772c` (source run 51513864581). QA: Store 8.5, Goals 8.5, Empire 8.5, Managers 9, Upgrades ~8.7; 9.5 still outstanding. No new unit tests.
- **2026-12-24 (wave 02 follow-up — landmarks, bus, clarity)**: extended `tools/art/visual_wave_02/generate_sprites.py` to 45 authored assets: 11 bottom-anchored 512×512 era landmarks (backlit in `PaintedSkylineLayer` at 46% width, gentle glow pulse, reduced-motion frozen), a 5th 8-frame bus vehicle sheet scaled larger in traffic, Power Core CTA brightened (gold-bright border/halo, 10.5sp label at 11/6 pad), locked lot copy now `UNLOCK AT %1$s` (EN) / `DÉBLOQUE À %1$s` (FR) in gold with stronger card contrast, Managers locked portrait dimmed with lock badge and `SHORT`/`LOCKED` cost clarity, Upgrades tree compacted above dock (4 tiers visible) with truncated `%1$d GEMS NEEDED` lock CTA, daily-goal pills enlarged and store footer chips/restore/notice copy polished. OCR/vision QA: Empire 8.5/10, Store 8.5/10, Managers 9/10, Upgrades ~8.7/10; 9.5 target still not reached. Local compile + `:app:testDebugUnitTest`, and final gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS (2m35s); hosted smoke run **51508308796** SUCCESS on `ba954f16` (attempt 3, launcher/Quickstep flakes); Play gallery workflow **51512633909** SUCCESS archived `0fa5a98e` (source run 51508308796, 45-asset manifest check). No new unit tests.
- **2026-12-24 (visual wave 02 sprites & animations)**: added 33 deterministic authored assets (`tools/art/visual_wave_02/generate_sprites.py`, manifest/README/docs): 22 painted era skylines (11 eras far/near, era tint + bright-pixel bloom, replacing rectangular procedural skyline/factory silhouettes), 4 eight-frame vehicle sheets (van/taxi/truck/scooter with headlight road pools), 5 eight-frame reward/transition FX sheets (coin fountain, level burst, chest open, hire beam, boost ignite), a boost flame sheet, and a daily chest icon. Integrated `PaintedSkylineLayer`, animated traffic, flame icons in MetaSprite (dock + Store now unified), Daily Drop chest/rebalanced layout, celebration FX sprites and level-up coin burst. Motion samples `CityWorldClock` inside draw lambdas; reducedMotion freezes readable frames; low-power slows frame rates. Exploratory manager portraits rejected (~5.8 vs existing 9.2) and not shipped. Local gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS (no new tests); hosted smoke `51480928567` SUCCESS on `e0bd2d48` after one launcher/Quickstep dialog flake (`51477047793`); Play gallery refreshed by workflow `51483587548` SUCCESS (archive `f79cbd91`, source run `51480928567`, `VISUAL_WAVE_02_MANIFEST_PASS=1`). Vision QA: Empire 8.4/10 with bloom (7.1 before), Goals 8.5/10, Store boost consistency 8/10; Managers/Upgrades unchanged; 9.5 target not yet reached (remaining: generic silhouette architecture, heavy side cards, motion unverifiable in stills).
- **2026-12-23 (living city UX/UI delivery pass)**: completed the living-city polish plan: semantic tokens (`TrackEmpty`, `Warning`, `LockedInk`, `WindowWarm`, `Scrim`), living skyline/embers/affordable-lot pulse, era atmosphere/clock/prosperity layers, hero-lot warning states, progress tips and brighter empty tracks, compact `UPCOMING CREW` inside Next Unlock, active hires kept on top in Managers, labeled hero manager badge, warmer street paint/wash and locked-lot readability, dock scrim, framed Store dialog with fading scroll edge, clearer Upgrade/Goal status copy and a share-card empire signature. Local `:app:testDebugUnitTest` + `:app:lintDebug` + `:app:assembleDebug` PASS; emulator smoke `51421563159` (head `63226c63`) PASS; Play gallery refreshed from that run (workflow `51425610513` PASS, archive `29568922`, manifest `source_run_id=51421563159`). Existing tests only; no new unit tests per AGENTS.md.
- **2026-12-23 (living city color pass)**: added semantic tokens (`TrackEmpty`, `Warning`, `LockedInk`, `WindowWarm`, `Scrim`), applied readable empty progress tracks, warning/locked hero states and a distinct cyan BOOST accent; added `LivingCityAtmosphere.kt` skyline lights and street embers driven by `CityWorldClock` with reduced-motion/low-power guards plus an affordable-lot glow pulse; clarified `POWER CORE +x/TAP` EN/FR. Local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; emulator smoke `51386730497` (head `c25ac752`) PASS after transient launcher flakes; vision QA 8.2/10 Empire, 8/10 Managers, 8/10 Goals; gallery refreshed from run `51386730497` (workflow `51395921046` PASS).
- **2026-12-23 (post-audit clarity pass)**: replaced Material progress bars with shared `EmpireProgressBar` (no endpoint dot when empty; visible empty track and minimum fill for tiny progress), added Managers network overview + next-unlock card with clearer cash state, brightened hero lots and softened stage vignette, gated fallback sprite motion with `MotionQuality`, removed 12 unreferenced drawables, compacted Command Center so Weekly Operation clears the dock, added consistent lock badges and a `LIFETIME` next-district card on the fourth hero pad with real `NEED` shortfalls, tightened renown copy, hardened transient Quickstep ANR retries, and refreshed Play Store phone screenshots from green run `51373881518` (`f5dba787`) including a progressed Empire hero. Local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; emulator smoke `51373881518` PASS; screenshots workflow `51377007942` PASS; no new tests per AGENTS.md.
- **2026-12-22 (surface unification pass)**: replaced the remaining legacy `Surface` blocks in `EraChip` and the golden orb label/reward with `EmpirePanel` so every command-deck overlay shares the gold/cyan panel language. No logic/save changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (ambient steam art pass)**: rebuilt the ambient steam sheet from a stable stylized vapor column plus low-alpha rising wisps (clean wrap, stronger base contrast, no bead-chain), regenerated WebP + master PNG. `--check` PASS, vision QA 6/10 with consistent silhouette and no blocking technical defect. No gameplay changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (ambient drone/holo art pass)**: redesigned the drone (dark-bronze quad frame, cyan rotor rings, gold hubs) and hologram terminal (gold bezel, cyan inset/data bars, gold/cyan emblem, softened scanline) in `generate_ambient_pack.py`; regenerated WebP + master PNGs. `--check` PASS; vision QA on dark bg: drone 7/10, holo 8/10; no blocking defects. No gameplay changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (airship art pass)**: redesigned the ambient airship sprite sheet in `tools/art/generate_ambient_pack.py` (charcoal/gold armored envelope, swept stabilizers, attached gondola, twin cyan turbines, tinted canopy, stable bob loop) and regenerated the WebP + master PNG; `--check` PASS, vision QA 8/10 after dark-bg composition. No gameplay/logic changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (weekly challenge claim-all pass)**: added `claimAllChallenges()` and a localized `CLAIM ALL (N)` action at the top of the Weekly Operation dialog when multiple weekly rewards are ready, with haptic feedback. Uses existing challenge claim path; no save-schema changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (buy-mode polish pass)**: localized the `NEXT` milestone buy mode to `PALIER` in FR and added selection haptics on the purchase-mode rail. No logic/save changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (themed icon pass)**: added an Android 13+ monochrome adaptive-icon layer (`ic_empire_monochrome` + `mipmap-anydpi-v33`) matching the megatower emblem, so Material You themed launchers tint the game icon correctly. No gameplay changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device themed-icon smoke pending.
- **2026-12-22 (claim-all QoL pass)**: added `claimAllMissions()`/`claimAllAchievements()` and localized `CLAIM ALL (N)` gold buttons in Goals when more than one reward is ready, with haptic feedback. Uses existing claim paths, no save-schema changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device smoke pending.
- **2026-12-22 (CTA shimmer pass)**: added an optional gold shimmer sweep to `EmpirePanel`, used on the affordable "next investment" card to draw the eye to the primary purchase; respects reduced motion. No logic/save changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual smoke pending.
- **2026-12-22 (onboarding motion pass)**: first onboarding key art now breathes with a slow scale/float/opacity pulse (static fallback in reduced motion), matching the animated later onboarding steps. No logic/save changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual smoke pending.
- **2026-12-22 (offline reward animation pass)**: offline return reward now counts up from zero with gold styling via `AnimatedMoneyText`; reduced-motion/low-power modes snap immediately (no zero flash). No logic/save changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual smoke pending.
- **2026-12-22 (command deck surfaces pass)**: unified the ascension-ready banner, Power Core touch surface and Power Core label on `EmpirePanel` with gold accents, removing the last old `Surface` blocks from the main city screen. No logic/save changes, no new tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device visual smoke pending.
- **2026-12-22 (splash brand pass)**: aligned the Android splash backdrop with the new gold/cyan megatower icon (removed the leftover violet ring, gold/cyan radial glow), so first launch matches the Play icon and feature art. Local compile PASS; device splash-mask smoke pending.
- **2026-12-22 (Play Store conversion pass)**: added a COMMUNITY section in Settings with localized `RATE ON PLAY STORE` (market deep link with HTTPS fallback) and `SHARE THE GAME` (intent chooser with localized pitch/store URL). No logic/save changes, no new unit tests; local `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` PASS; device intent smoke pending.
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
- **2026-12-23**: Android Emulator Smoke **51421563159** `success` on `main` head `63226c63`; local gate `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` PASS; Play Store gallery exported by workflow **51425610513** (`source_run_id 51421563159`, five 1080×2160 RGB PNGs), archived in `29568922`.
- **2026-10-16**: master queue re-counted: **219 DONE / 235**, 16 `NEEDS_REVIEW`. Local candidate risk report: **18 assets, 0 blocking**, no automatic promotion. PR #205 merged as `1c9693b6`; exact production and semantic review still pending.
- **2026-10-15**: strict **219/235**, 16 pending. Source-of-truth `art/production/master-asset-queue.json`.
- Android screenshot evidence artifact: **11992229467** from run **38774032853**.
- No new unit tests added; PR #153 was closed without merge.

## Investment comparison: sub-minute and enlarged text

- Both offers show their own rounded-up base payback in seconds when under one minute. The comparison still excludes events and boosts and does not change purchase rules.
- The grouped Android gate now includes a final seeded two-district case with French text at 120%. It checks both payback times, online/offline gains and the exact durable debit after one shop improvement. No build was triggered by staging this lot.

## Exact fixed-size investment comparison

- The faster-payback option supports complete ×1, ×10 and ×25 purchases of already-owned districts. It never silently suggests a partial pack or compares unlike quantities in MAX or milestone mode. One guarded purchase uses the count and price on the button.
- Both offers identify milestone multipliers. Candidate forecasts share the permanent starting rates, so comparing several districts does not repeat those calculations per option. First expansion remains unchanged.
- The next grouped emulator check also covers an exact ×10 debit, a real milestone and preserved stand/manager state. Staging does not interrupt the preceding gate.

## Recovery controls stay visible in Settings

- Android CI 52420160186 compiled successfully. Emulator 52420160192 verified durable clipboard restoration, then stopped before the investment scenario: in three real UI hierarchies the fixed swipe crossed the volume slider and the settings viewport did not move.
- File export and import now have a fixed footer entry alongside Language and Close. The old below-the-fold duplicate is removed. English and French journeys must open the real file controls without scrolling; retained requirements include picker cancellations, actual JSON export and confirmed roundtrip. No save content or schema changes.

## Settings footer: select the real Compose button

- Android CI 52421950365 passed. Emulator 52421950446 verified durable clipboard restoration and saw all three footer actions, but mistook the Save files accessibility-description child for an independent overlay.
- The smoke now resolves the named action through its actual enabled clickable parent. The failing hierarchy resolves to (298, 2042) inside that button; the previous overlay resolver remains unchanged for unrelated controls. The real system picker and purchase checks are unchanged.

## First shop: show why Noah matters

- The city shows the exact cash shortfall, funding progress and the shop's base offline income after hiring Noah. The estimate uses the same calculation as the manager roster, with no temporary boosts, purchase or hire. If reinvestment is active, the card explains that available capital can be spent on upgrades.
- The existing first-expansion journey now also requires the funding and offline forecast to be visible before opening the read-only roster route. Existing purchase checks remain unchanged. This branch is staged separately while the parent emulator check runs.

## First shop: save for Noah without stopping production

- The city card offers an explicit pause and resume for automatic purchases, reusing the existing saved empire preference. Passive and offline income do not stop; the card does not spend, hire, or set a separate hidden budget. The estimate appears only while purchases are paused and excludes taps, boosts and future spending.
- The keyed card stays separate from the investment suggestion. The first-expansion smoke exercises the two settings changes and retains the single shop debit/no automatic hiring checks. Run with the next grouped Android gate, not during the base run.

## Offline receipt: separate later returns from the initial bonus

- An open receipt keeps the first amount and duration unchanged. It now shows how many later absences credited more cash and their combined earning duration. Opening or dismissing it does not change earnings.
- Optional video copy names the extra amount and explicitly restricts it to the original payout. The grant guard and saved state are unchanged. The existing second-return journey now checks the later return breakdown as well as the unchanged first duration.

## Share card is only visible after the PNG is complete

- Run 52428113478 validated the Settings shortcut and both picker cancellations. It later read an in-progress 213,366-byte share image with the right 1080×1350 header but no IEND chunk, before the app finished encoding it.
- Rendering now closes a temporary file before renaming it to the final .png in the same cache directory. The Android chooser only receives the final file. The smoke waits for the real chooser and validates dimensions, the final chunk and every chunk checksum; it never sends the image.
- Run the save/Noah/receipt/investment batch on one candidate. A previous lint runner JVM disappeared, so Android CI must be confirmed again.

## Save preview owns a single window

- Android CI 52431684758 passed. Run 52431587695 failed to capture an accessibility tree after opening clipboard review, but its screenshot showed the review correctly rendered over a second Settings dialog.
- During review the Settings and file dialogs are now hidden, with scroll position preserved. The comparison uses the game's state at review opening; the separate copy-current action still exports the latest live state. Cancel returns to the originating controls; confirming a file returns to Settings for the durable write result.
- The smoke still requires the actual preview, currency comparison and explicit confirmation. It now also checks that the underlying controls are absent during review.

## Stable early hiring goal

- Android CI 52437687336 passed. Emulator 52437687325 passed portable import/export, durable recovery, repeat offline receipts, and complete city PNG sharing. Before the investment scenarios, the Noah switch was tapped at y=1909 with its text clipped at y=1902; the advisor above it changed height by 63 px during the next capture, and the switch remained in its original state.
- Noah's goal is now directly beneath the city and above live investment quotes; opening the shop through the advisor reveals it without searching. Its actions come before changing guidance. While the goal is visible it owns the savings control, so pausing or resuming does not insert a duplicate banner above it; the global resume panel returns if the Noah goal is no longer active.
- The smoke taps from the same capture only in the safe viewport, reads the saved setting, then separately verifies the estimate and resumes purchases. Prices, income, and hire/purchase side effects remain unchanged. Validate the complete grouped route before release; no physical-device claim.

## Honest first-hire ETA

- Maya's no-tap estimate and the optional Corner Shop forecast now use permanent active income, not short-lived boosts or the daily event. The shop comparison factors in its full price and remaining Maya capital; the button shows how much earlier Maya becomes affordable with the game open.
- The guide reuses the shared investment formula and caches the portfolio forecast across wallet-only updates. Its progress bar exposes progress to accessibility services. The same optional one-level purchase remains guarded by its displayed price, and the smoke checks the new estimate before validating the debit.

## Dock layout and Android Back

- The guide, Store, and Boost controls now occupy real space in the Scaffold, instead of floating above game buttons. The city scroll area resizes to the dock's measured height, with the system navigation inset applied once. That keeps controls reachable without shrinking text on smaller devices.
- Android Back on a secondary tab returns to the city; from a focused manager it keeps the original city scroll position. Android Back on the city still behaves normally. Smoke checks the viewport against the guide and returns from Noah using the system Back button.

## Keep the global savings control reachable

- Android CI 52526527451 passed. Smoke 52526527428 confirmed durable clipboard import, repeat offline credit, city sharing and goal payouts. It stopped before the Noah and investment scenarios after the roster paused purchases: the city had a Noah goal, but no global resume banner. Captures in 18148890423 confirm the setting was paused and the goal had replaced the header access.
- The global resume control is restored above the city for every paused manager network. Noah stays above the live adviser, and the keyed city content keeps the scrolled goal anchored while the banner changes. The guide forecast, real dock layout and Android Back are included in this single grouped check.

## Lighter city atmosphere

- Keep the stars, colors and both glows. The animated glow now moves as a retained layer, and its shader plus the static sky are cached instead of being rebuilt on every frame. The animated canvas beneath the opaque Scaffold is no longer started.
- Decorative city actors use the display clock, with a 60 Hz update budget; the cadence pauses offscreen, in Android background, and while Settings covers the city. Fixed visual-review frames and reduced motion are unchanged. This touches neither income nor input pacing.
- Validate appearance across early and space eras and measure frame pacing on hardware before giving a performance claim. The first-empire Android gate stays on its current commit.

## City postcard and organic sharing — 2026-12-29

- The City offers an optional postcard once the stand reaches level 10 or at least two districts operate. Its panorama uses the same authored tiers as the live buildings, not locked lots. It does not open a chooser until requested.
- The 4:5 image contrasts the empty starting plot with the earned skyline. Localized first-evolution/expansion copy and an invitation work without a public link, backend, ad or reward. Retain the Goals route and PNG checks while capturing the City entry in the next grouped Android run. Device readability and audience response are still unmeasured.

## Era arrival and avenue materials — 2026-12-29

- Era changes now show the destination landmark in a localized non-modal notice. The city stays usable, offline receipts keep priority, and motion-reduction policy keeps the notice static. The transition no longer uses a full-screen flash or sweep.
- Four cached ground treatments distinguish the street, industrial rail, orbital and late-energy phases without adding textures or animations. Verify French era arrival, two real taps, terrain rendering and no replay after restart in grouped Android validation. No device performance claim or Play release.

## First-session benchmark routing repair — 2026-12-29

- Run 52623314034 booted the verified APK but entered the seeded progression suite because the timing route was nested inside the journey-only branch. Both timing routes now share only the fresh startup and must exit before any seeded fixture. Require the stand and a persisted Maya hire with zero Core taps. The previous run yielded no timing evidence and does not justify changes to prices.

## Visible construction reward — 2026-12-29

- Unowned actionable lots show a foundation; opening turns it into the earned authored storefront. The investment adviser and featured opening show a compact before/after only when the exact quote changes the visual tier. Price, quantity and stale-quote rules are unchanged.
- The French 120% investment pack path should verify the preview and retain its exact debit check. No release or performance claim.

## Buy quantity before the quote (2026-12-30)

- At French 120% text the captured ×10 control was clickable but below the usable area until the ninth scroll. The quantity selector now precedes the advisory offers, with an explicit label and a radio group. No spend, recommendation logic or rate changes.
- The grouped Android gate must select ×10 and MAX, then follow the offers below the control and still verify the exact debit and single-level opening.
- Backup file export was verified, but two identical Close labels let the progression script reuse the wrong dialog snapshot. Name the nested Back to Settings action and wait for the real city control before the import round-trip.


## First workshop funding after Noah (2026-12-30)

- Keep cumulative commercial earnings, workshop construction price and available wallet separate. The opening remains manual and the action still opens an inspection first.
- Show a base-income estimate only when saving is protected by the actual investment reserve or automatic investment is disabled. Neither income rules nor the reserve change.
- Group the localized under-budget reading and no-debit preview with the next Android checkpoint. Keep the existing Android run intact.


## Early workshop management (2026-12-30)

- Keep the early progression card in place once the workshop opens. Show Ava’s recruitment price, funding gap and expected permanent offline output.
- The city action only opens Ava’s real profile; city return preserves existing navigation. Check the level, manager list and exact debit again after visiting the profile.


## Android gate follow-up (2026-12-30)

- At `201feae` the real French ×10 purchase and exact debit succeeded on Android. The progression snapshot reached the Tech Company forecast but its full card was below the previous scroll limit after moving the quantity selector.
- The English backup journey also reached the correct dialog, where the capture showed “Back to settings”. Use that label, then close Settings separately. Rerun both with the Noah and Ava changes in one batch.


## Read-only city future previews (2026-12-30)

- Network objectives now link to the exact undeveloped plot and a static image of the next era using its actual in-game skyline and landmark.
- The era preview is on request; opening it suspends behind-dialog city animation and orb visibility, not production. It carries the real unlock threshold, never spends, shares or simulates an unlock.
- Keep the workshop gate running. At the next combined Android checkpoint, capture the era preview artwork with 120% text and verify normal return.


## Before and after the next era (2026-12-30)

- The next-era preview can switch between both real skylines in the same frame. The destination threshold stays visible while comparing. Only one skyline is composed at a time; no added artwork, animation, or game-state mutation.
- Capture both states during the next grouped Android check at 120% text and verify return to the city. The preceding run does not include this follow-up.

## Exact viewport actions in the grouped Android journeys (2026-12-30)

- At `5c6b842`, compilation and investment passed; the journey showed the Megacity panorama and threshold at enlarged text. The actual dialog label was “Back to the city”, not the phrase used by the script.
- In the French first expansion journey, six captures still showed the unopened shop after a tap at y=1921. The target label was clipped at y=1917. Resolve the real purchase control in a safe area, tap once, then look upward for Noah. Existing level and debit assertions stay in place.
- Group these evidence-based harness fixes with era comparison. No Android release or device validation is implied.

## From construction to the right manager (2026-12-30)

- Opening the first shop or workshop on the early path reveals the associated hiring goal after the exact on-screen purchase succeeds. A lot opened from the map still shows its construction receipt; only closing the lot reveals the city goal. Previewing a manager never recruits them.
- Next grouped Android run should verify the workshop receipt, returning via the manager profile, then Ava's actual goal visible without scrolling. No change to pricing, hiring, or automatic reinvestment.

## Saving for the workshop manager (2026-12-30)

- Ava's city goal can pause or resume automatic upgrades. Only while paused, show time to fund the missing amount at the permanent foreground rate, excluding temporary boosts. Opening the profile still spends nothing.
- The workshop fixture starts with auto-reinvestment paused and less than Ava's price. Verify the base-rate estimate and the resume action are visible, keeping the existing exact workshop debit and profile checks.

## Close the workshop hiring loop (2026-12-30)

- Once the workshop exists and Ava's actual quote is affordable, the city offers a separate priced hire beside her no-debit profile shortcut. It delegates to the existing opened-manager guard and private progress checkpoint. No level is purchased and no other manager is changed.
- A separate funded debug fixture exercises one explicit hire, checks the exact 500,000 debit and confirms all workshop levels and purchase counts are unchanged. Keep it in the next grouped Android gate, not the current run.

## From the managed workshop to the factory (2026-12-30)

- After the first three hires, the early city goal shows the workshop's actual base offline earnings, then leads to the exact factory plot. Distinguish the unlock threshold, actual opening price and missing cash; inspection never spends.
- The funded Ava test can now verify the factory is still level zero after opening its preview and that only Ava's price was debited. Normal city objectives resume after the next district opens.

## A second offline return can fund construction (2026-12-30)

- Keep the original receipt and rewarded quote; a later offline credit may now expose a newly funded district on the same receipt. If live automatic upgrades remove the available funds, the shortcut is hidden until the exact level-one quote fits again.
- Split the workshop fixture across two returns, assert the first credit is below the price, then open the funded plot without construction or a debit. The existing base/bonus and repeat-receipt checks remain in place.

## Read all offline production sources without crowding the receipt (2026-12-30)

- Keep the first payout and later credits separate; a second return also displays their credited total. The rewarded offer still references only the original payout.
- Income breakdown opens on the three highest base rates. Larger empires may expand to every contributing business; rates are captured at the original return, not recomputed after upgrades.
- The grouped journey checks that the cumulative line appears while the original paid time stays unchanged. No change to wallet, boosts, or the cap.

## Return to Settings from the new city handoff (2026-12-30)

- At `89205e7`, Android compiled, and the English journey proved one real 120 debit for the shop from the map. Its captured viewport after closing was headed “NEXT HIRE: NOAH”; the city header with Settings was above the viewport.
- Assert the new exact handoff, scroll back to the city header, and tap the owned Settings control from a fresh hierarchy. No UI, price, or fixture change.

## Make the factory saving plan trustworthy (2026-12-30)

- After Ava, the factory shows an in-game base-rate estimate only with automated purchases paused or when the real reinvestment plan protects the exact factory quote. An unprotected wallet can pause and resume purchases without interrupting income.
- The grouped funded Ava fixture checks that the price and the read-only preview still work and the paused budget exposes an estimate. Prices, income, and reinvestment rules are unchanged.

## Give the district journey a fresh emulator (2026-12-30)

- At `89205e7`, the shared APK compiled and progression reached Ava's profile, but the emulator process disappeared before the paid hire. The English journey also needs to follow the new post-shop viewport to reach Settings.
- Separate first guide and district progression from the long lab, save and ascension route. The new job selects French on its own emulator, runs all previous district assertions and still uses the shared APK and exact source/hash check. The required aggregate remains strict across all four jobs.

## Keep district and investment taps inside the playable viewport (2026-12-30)

- At `6ab53ff`, the fresh district job verified the workshop debit, Ava’s return and savings estimate. Its first rebuilt-workshop map node had a clickable midpoint at y=56, under the status bar; the next capture was still the city.
- In the 120% investment job the exact ×10 offer, milestone and estimated payback appeared, but the last capture clipped the action at the lower edge. Scroll until the same owned controls are safely inside the viewport. Keep exact price, level and checkpoint checks unchanged.

## Land purchase missions on their actual advisor (2026-12-30)

- The “Open the investment advisor” shortcut now takes the city to the purchase quantity controls immediately above the advisor, accounting for the early-game district goal and manual reinvestment gate. It no longer lands on a hiring card when that slot appears.
- The independent funded Ava fixture opens the actual campaign shortcut before any hire and requires both the quantity selector and advisor above the fold, without replacing the no-debit and hiring assertions.

## Close the loop from a purchase mission to Objectives (2026-12-30)

- Opening the investment advisor from Objectives adds a contextual “Back to objectives” action at the purchase controls. Android Back does the same for that visit only; manual tab navigation clears the origin. No automatic purchase or reward claim.
- The district journey checks both return paths leave the original task available, then re-enters the city through its ordinary tab before the Ava hire scenario.

## Keep the exact investment objective on return (2026-12-30)

- Purchase-mission navigation carries the real campaign ID and brings that card back to the top, even if income completes another task in the meantime. An available reward on that card stays explicit; a claimed mission falls back to the normal selection.
- An explicit offline receipt keeps its own focus and manual tab navigation clears the resumed focus. Verify the French resumed heading during the district journey.

## Show what a real investment adds to its mission (2026-12-30)

- For an advisor opened through a purchase/level objective, show its current progress and the effect of the exact affordable quote. Make a completing quote explicit; if funds are missing, do not project a purchase.
- The French district fixture checks the funded starting quote moves the display from 11/25 to a projected 12/25 without spending. Buying and claiming stay separate.

## Avoid overbuying to finish a mission (2026-12-30)

- If the selected pack is larger than the exact number of levels the current purchase mission needs, offer that smaller count and its actual price on the same built business. The ordinary pack remains available; this action never opens a new lot or claims the mission reward.
- Recheck the live mission remainder, level and price before using the existing quote commit path. If automatic purchases already changed the remainder, accept no debit and show the refreshed quote.

## Give passive income missions an honest horizon (2026-12-30)

- For the focused career-income mission, distinguish the retained record from what must actually be earned in this run. Show separate base estimates for playing and being away; if one absence cannot succeed under the cap, show its maximum base credit instead.
- The independent French fixture keeps a 90k career record and a 50k current run toward 100k. It checks both forecasts and the retained-record wording, without changing gain formulas or claiming rewards.

## Keep animated polish off the purchase layout thread (2026-12-30)

- Keep the existing shimmering highlight but cache its gradient and consume its animation state only in drawing. Gold button press feedback uses its graphics layer and goes static when reduced motion is enabled.
- Skip cash animation when the newly formatted amount is identical; update the animated text when its displayed digits actually change. Reduced motion still shows the live balance immediately.
- No change to quotes, income or effect timing where motion remains enabled. Compilation and physical-device frame time are not yet measured for this lot.

## Smooth ambient rendering without changing city interactions (2026-12-30)

- Keep colored sky, stars and both glows. The moving halo now follows a continuous loop, samples at most 30 times per second, and holds its position behind external dialogs or while Android is paused. Reduced motion keeps a static centered light.
- Business icon pulses read animation state in drawing only. The remaining layout is unchanged, and there is no change to progression or touch input. Validate the full staged rendering batch together; no phone frame-time measurement yet.

## Keep Maya’s recruitment budget safe from delayed guide clicks (2026-12-30)

- Stand upgrades and the exact level-10 shortcut recheck the first guide state before debiting. If Maya became affordable between press and click, those shortcuts spend nothing; she still requires an explicit hire.
- The suggested shop/stand shortcut recalculates the benefit of the same visible offer with current capital and permanent income. A no-longer-helpful or changed quote spends nothing. Ordinary purchases outside the guide remain unchanged. Validate with the staged Android checks; exact stand and shop purchases remain covered.

## Recover the exact mission purchase Android control (2026-12-30)

- The retry of 52755616330 passed the Workshop return, Ava’s debit/factory preview and the investment-mission round trip. The exact-purchase fixture reached 24/25 with its ×10 radio visibly available at [247,268][435,394]. The general y>300 diagnostic ignored it and each retry scrolled farther away.
- The mission fixture uses a safe upper band for this specific route and verifies the selected ×10 radio before seeking the separate one-level offer. Exact debit, no automatic reward, and later career-income assertions remain required.

## Show which hire the offline income just funded (2026-12-30)

- If the credited cash crosses the price of an unstaffed, already-open business, its manager replaces the generic roster shortcut on the offline receipt. The exact profile and price are visible without buying anything. The CTA falls back to the roster if the money is spent in the meantime.
- Track the new hiring opportunity alongside the existing district offer on cold launch and repeat returns. Do not change the original rewarded ad amount, credit, duration, or ordinary roster ordering. Confirm Android navigation and cash/hire state in the next grouped gate.

## Put the offline payout’s funded actions first (2026-12-30)

- Keep the credited/no-ad status directly below the amounts. Funded hires and construction are grouped before the income details and optional video, with the primary return button still fixed.
- Show a newly funded manager’s permanent offline income per minute before opening the profile. This uses the same manager rate as the roster and excludes temporary modifiers. Prices, credits and automatic purchases do not change.

## Keep restored onboarding playable with Maya already hired (2026-12-30)

- Progression run 52763748753 restored the guide and tapped the visible first stand, but the guide stayed open. The budget guard rejected any quote when Maya was hired, including an unopened stand.
- Allow the one allowed initial opening for a closed stand, even if Maya is hired. After opening, the normal onboarding completion and offline income apply. The existing restored-guide scenario remains the Android acceptance check.

## Noah recruitment benchmark and optional investment — 2026-12-30

- Exact APK `41c28a32`, run [52783520268](https://github.com/dbrckk/zero-to-empire/actions/runs/52783520268): guided Maya at 110 s, saving confirmed at 129 s, no Noah hire at 596 s. At the final snapshot the shortfall was 12,300 on the 35,000 hire. This was the path that did not make another investment.
- The Kotlin 2.2.10 JVM check compiled the actual planner and economy sources, and compared the selected offer against recomputed post-purchase portfolio rates for 412,200 balance and level combinations. It confirmed the quote disappears when Noah is affordable, and no quote is returned for closed-shop, after-hire or ascended states. It does not validate Compose or prove a real elapsed-time gain.
- Run the manual `compare_noah` Android Emulator Smoke input with a successful Android CI artifact for this branch. The two paths use the same APK and fresh saves. The second may accept exactly one explicitly priced offer and validates its debit and persisted level. A timeout is a censored observation, not a hire time. Authored milestone boosts may apply; do not infer a real-phone result.
- Prior Android gate (738ed020): the shop forecast and exact Noah debit passed, and the district emulator lost transport during the workshop/Ava handoff. No merge, signing, or production publication.

## Personalize the city postcard

- On the city postcard, choose among actually built districts. The selected building appears as the focal landmark at its real level, with the same frozen artwork and name in preview and export. No economy, save, or asset change.
- Next grouped Android checkpoint: exercise the landmark switch and no-cache preview, compare export to preview, and check the short-screen layout at 120% text. No build was started for the staging branch.

<!-- AUTO:START -->
## Grouped city candidate: rendering and Ascension (2026-12-29)

- On `dbbfbd6`, Android CI passed and the emulator verified repeated offline returns and its manager shortcut. The subsequent City dump had the Empire tab selected but was still near Power Core and Noah after three fixed swipes; the Ascension card had not been reached.
- The city no longer appends a 178dp spacer designed for an overlapping dock. Both shortcuts now resolve the last real list item. Emulator navigation uses observed viewport bounds for both natural scrolling and the separate district shortcut test.
- Integrate the staged city rendering changes in the same Android gate. Check the real Ascension card, Maya and Noah routes, investment protections and existing save controls. No Redmi, signing or Play deployment.

## Goals and daily drop: exact claims (2026-12-29)

- The daily drop shows the exact gems and any ×2 duration. The same streak helper drives preview, calendar and claim.
- Single goal claims and single-category batches no longer mark rewards collected if their full gem payout cannot fit. A blocked large reward does not hide a smaller collectible mission, and completed entries remain eligible until the usual calendar or challenge rules expire.
- Confirm the daily preview and the existing grouped payout in the next grouped Android gate. This staged lot did not interrupt the Android run for the city candidate.

## Golden orb: visible play time (2026-12-29)

- Orbs appear only in a visible and reachable city slot. Their 14-second collection clock pauses when the slot scrolls out of view, the app goes to the background, or a supported dialog or another tab covers the city. A stale tap cannot collect a different orb.
- The next grouped emulator run opens the store on detecting an orb, waits longer than the old wall-clock lifetime, then verifies and claims it in the same position. Payout tables and spawn cadence in uninterrupted play are unchanged.

## One build, two emulator sessions (2026-12-29)

- On `6479586`, Android CI passed and the emulator reached both Ascension paths, saved the protected Noah purchase and returned to his goal with Android Back. The emulator transport disappeared on the sixth investment comparison capture after a graphics buffer error. The previous hierarchy confirms the 31s primary quote, not the alternative purchase or bulk debit.
- Reuse the same built APK in a fresh emulator for the French 120% investment scenarios. Keep both exact debit assertions and fail the workflow unless the main journey and the investment session both succeed. The grouped candidate includes the daily rewards and visible orb work.

## Sound controls and pause behavior (2026-12-29)

- Settings can preview the actual hiring cue, at the selected effects level, without hiring or changing the save. The button explains when effects or volume are off and reports when Android has not started an audio stream.
- Turning effects off, setting the level to zero or losing foreground stops current effects. Paused cues are not replayed. Android hardware keys adjust media volume on the game screen.
- Keep this lot off the running draft until the grouped gate completes. Confirm the preview, mute and background behavior on Android; actual audibility needs a phone.

## Unblock manager reinvestment from the city (2026-12-29)

- When automatic purchases are enabled but no producing manager has an automatic next level, the investment area identifies the manual milestone, its price, the funding shortfall and the projected base offline gain for the portfolio. The button focuses the actual manager without spending anything.
- Reuse the same cached plan as the manager rules. Keep the Maya/Noah handoff and a deliberate reinvestment pause unchanged. Group with the staged audio settings after the current Android run.

## Gem packs: protect the full credit (2026-12-29)

- The store blocks opening a new purchase sheet when the gem pack cannot fit. A consumable delivered asynchronously is not recorded or consumed through Play until the full credit fits and the checkpoint is saved. An already credited token can retry persistence even at the cap, with no second grant.
- Remove the obsolete list-based restore credit path; permanent ownership restoration stays separate from token-based consumables. This does not change restoration of the historical Starter Pack entitlement.
- Check normal, exact-fit, one-short, and retry cases in the next grouped gate. Licensed Play delivery is still unverified; no purchases were made.

## Investment offers at large text (2026-12-29)

- Android CI and the main emulator journey passed on `59fd59c`, including the Golden Orb pause, French restart, Ascension and the backup round-trip. The second session showed the investment comparison, but the label of the alternate buy button was clipped at y=1917 and its button center was outside the scroll viewport. The exact debit assertion therefore did not pass; the pack scenario did not run.
- Shorten the redundant payback sentence, use a compact centered purchase label while retaining a 48 dp minimum, and require the complete owning button to be visible before the emulator taps either investment quote. Keep all price, level and debit assertions.
- Group this with staged hiring audio, city milestone guidance and full gem credit. No signed release or Play upload.

## Shop at large text and wallet capacity (2026-12-29)

- Android CI on `529175e` compiled the candidate but blocked on reading StateFlow.value during composition. Start the store from its first lifecycle-observed gem balance, preserving the authoritative read at checkout.
- Give Restore purchases its own full-width 48 dp target; show the exact number of gems to spend before a blocked pack rather than the pack's full size. Keep ad removal independent of wallet capacity. The Play license-device case matrix now separates delayed consumables from historical Starter Pack restore.
- Stage these changes without cancelling the active emulator run. No Play transaction, signed artifact or publication.

## Backups without scrolling past audio (2026-12-29)

- On `529175e` the fresh emulator validated both investment offers and their exact debits at French 120%. The main journey was blocked opening clipboard import: all three captures showed the same scroll position, while the gesture changed SFX volume from 85% to 44%.
- Group file and clipboard transfers under the fixed Backups shortcut; keep settings and the transfer/review dialogs mutually exclusive, preserve transfer cancellation and the durable-write confirmation, and keep reset separate. The updated smoke opens the real Backups control and still exercises both Android document pickers and clipboard confirmation.
- Integrate with the queued store lint fix and large-text shop changes. No tests on Redmi, no signing or Play upload.

## Reach Maya sooner without changing prices (2026-12-29)

- Before the first hire, compare saving alone with one exact investment: the unlocked shop, one stand level, or a nearby stand milestone. Show only a funded quote that saves at least five seconds at permanent rates after including the full cost. Temporary boosts, taps and offline earnings are not assumed.
- Stop suggesting a purchase once Maya can already be hired. A new recommendation cannot replace a held button's purchase; the existing level and cost guard remains authoritative. No grants, balance change, ads or automatic spending.
- Keep this lot off the running Backups+Shop candidate. Verify the guide's initial route and available choices during the next grouped gate.

## Deliver the full Starter Pack after a delayed payment (2026-12-29)

- Play still owns the permanent pack once payment is confirmed. If the wallet lacks space, the local delivery bit and balance remain unchanged; the store shows the exact shortfall and a Restore purchases path without a second payment.
- Checkout and restoration both wait for space for all 250 gems and the normal 30-minute boost. Credit, delivery bit and token ledger where available are saved together. Older accounts already marked delivered are not automatically credited again.
- Staged after the Maya guide, without cancelling the active Backups+Shop gate. A real licensed-device restore and process restart remain essential; no real charge or Play deployment.

## Recover shopping history without erasing a recent confirmation (2026-12-29)

- A restore can start before a delayed permanent purchase completes and finish later, after it has processed consumables. Merge permanent confirmations from that same query window before reporting ownership, and clear the corresponding stale pending flags. The next fresh query remains authoritative; repeated consumable records are not collapsed.
- Do not let a disconnected query report old ownership. Release waiting controls with a retry message on disconnect; display manual restore progress and block duplicate restore or purchase taps while it runs.
- Stage after the Starter Pack changes. No real Play event was triggered; test pending confirmation, overlapping restoration and a later authoritative query on a licensed device before release.

## Power Core: real tap receipts and gentler feedback (2026-12-29)

- The flying coin value now uses the amount actually added to the wallet, not the current estimate, which can move as a boost expires. Reduced-motion mode uses a short static receipt, and TalkBack gets feedback on the same action without a moving duplicate.
- The guide earn button uses the same credited amount and the vibration preference. The normal floating number uses compositing for its animation instead of remeasuring text each frame. No tap values or balance rules changed.
- Stage after Maya and billing changes. Verify normal/reduced motion and haptics on Android in a grouped gate; emulator timing alone does not measure Redmi FPS.

## Separate emulator lifetimes, keep one APK (2026-12-29)

- On `6bdc308`, Android CI passed; the emulator completed clipboard backup, document-picker cancellation and the Orb pause. The first virtual device disappeared at the later investment milestone after repeated color-buffer errors, while the independent fresh emulator verified both exact investment debits. This is not a confirmed application crash.
- Group the staged Maya, store and Power Core changes in one run. Install the same build on three fresh sessions: ordinary onboarding/backups/offline, seeded later progression/recovery, and French investment quotes at 120%. The combined marker requires all three, with no assertions removed.
- Differentiate an ADB transport loss from a hierarchy failure while the device is still connected. No device performance, signing, or publishing claim.

## Reach the offline upgrade directly from a capped receipt (2026-12-29)

- The capped return receipt shows the next payable duration and opens the actual Deep Automation card without spending. The card reports its current and next cap, and a fully upgraded empire no longer sees a promise that it can extend the cap.
- Reuse shared cap math and compose visible upgrade cards lazily. Price, unlock conditions, earned amount and optional ad behavior are unchanged.
- The next grouped emulator run can verify an isolated 12-hour absence at rank 2: 10 hours paid, 11 next, no change to 20 gems or the current rank when following the shortcut.

## See the next lab upgrade before spending gems (2026-12-29)

- Tap, base income, offline cap and Legacy upgrades show their next effect without temporary bonuses. Without a first Ascension, the Legacy example says it assumes one Legacy point.
- Validate the quoted rank, price, funds and unlock in the game engine. A stale quote cannot buy another rank, and the zero-spend shortcut cannot turn into a purchase during a held tap. Successful in-game purchases save promptly.
- When gems are missing, the lab leads to Objectives, not the paid store; the regular Store shortcut is still available. The next grouped progression run checks a precise 20-gem debit and the free Objective route.

## Keep an upgrade target while earning gems (2026-12-29)

- The free Objectives shortcut carries the actual upgrade. Show exactly what remains to earn and any existing eligible rewards; do not unlock, redeem, spend or start an ad automatically.
- The player can stop tracking, return with the card action or Android Back, or follow normal mission shortcuts before returning. Opening Objectives directly is unchanged. The planned upgrade returns to the same lazy-list card.
- The next grouped progression smoke will exercise a 20-gem shortfall, the return button, Android Back and verify there was no second debit.

## Keep earned weekly rewards through Monday (2026-12-29)

- Previously, loading the next week replaced the old counters before checking earned but unclaimed challenges. Preserve completed payouts at week rollover, not unfinished progress, and show a claim card in Objectives.
- Payout amounts still come from the challenge catalog. If the wallet is nearly full, claim only whole rewards that fit; other rewards stay available. Claim IDs and balance are persisted together, and no reward is granted automatically.
- Archived rewards survive both the Android save and the portable save. Roll the old week before crediting offline income so a return after Monday does not retroactively meet last week's wealth target. A temporary backward time-zone jump does not overwrite the current baseline.
- Android checkpoint: cover a Sunday save, Monday cold start, exact payout, a repeated tap/restart, and keeping the archive through portable backup. Keep the existing emulator gate intact; no release.

## Collect earned gems from the upgrade tracker (2026-12-29)

- The pinned upgrade now offers one explicit credit of available campaign rewards and any carried weekly rewards that fit. No purchase, navigation, ad or unlock happens automatically.
- Recheck the exact reward IDs and amounts before crediting; changing cash progress alone does not invalidate the offer. A date change or intervening claim cannot grant another set of rewards on the original touch.
- Validate a tracked shortage with ready older rewards, the resulting balance, and the unchanged lab rank in one Android pass. No release.

## Use an exact upgrade label in the Android gate (2026-12-29)

- The previous gate proved the offline-cap shortcut, then stopped because Android exposed `INVEST • 20 GEMS` with single spaces despite two spaces in the resource. The actual clickable button was visible in the screenshot hierarchy.
- Use the displayed single-space price and give the free route an explicit shortfall, so the 20-gem Deep Automation route is distinct from 35-gem Legacy Network. Keep the exact debit and both return assertions.

## Keep the tracked upgrade between sessions (2026-12-29)

- The exact upgrade pinned from the lab stays in Objectives after changing tabs, after process restart and in the portable save. Show an uncluttered gem progress bar against the actual cost.
- Stop tracking explicitly or complete the tracked purchase to clear the goal. Other gem transactions, navigation and unrelated upgrades leave it in place. Unknown, locked or mastered IDs are ignored on reload.
- Only a Goals visit entered from the lab changes Android Back; a normal visit after reopening the app falls back to the city. Preserve the existing open-at-city behavior.
- Keep the existing Android workflow running. The next batch extends its exact-debit fixture to verify durable tracking, normal Back on a cold launch, and clearing the target without spending. No release.

## Verify funding separately from buying (2026-12-29)

- The previous Android gate passed the 20-gem debit, both return actions, and the Monday reward payout.
- Make the tracked reward button explicitly add gems to the balance, not imply it purchases the rank. Keep the existing separate lab action.
- Exercise a restored target with 3 gems and two earned sources (5 from a mission, 20 from last week). Verify 28 gems with unchanged rank after collecting, then 8 gems and a cleared target only after the explicit lab purchase.

## Explain locked ranks and skip balance-only Lab redraws (2026-12-29)

- A locked card names the required earlier upgrade. A secondary action scrolls to the first reachable prerequisite and never invests or takes gems, including when several tiers are still locked.
- Collect a filtered Lab state: changes to wallet cash and temporary boosts alone no longer redraw the upgrade list. Permanent modifiers, commerce/manager changes, rank and gem changes still update prices and forecasts; transcendence changes remain live at endgame.
- The next Android gate extends the funded-goal fixture to open Golden Touch from locked Compound Engine and verify unchanged balance and ranks. No hardware frame-rate claim, no release.

## Show the next district and skyline era on honest run progress (2026-12-29)

- District Network now shows the next buildable district and next visual era as separate milestones, with the opening cost kept separate from the lifetime unlock.
- After Ascension, keep the old record visible, but calculate remaining capital from the current run. An estimate is based on permanent foreground production only (no ad, event, or hypothetical upgrade). If nothing is producing yet, show how to restart instead of a countdown.
- Existing economy targets and payouts are unchanged. The next grouped Android gate checks both milestones without interrupting the current run. No physical device or Play release.

## Explain the first locked districts directly on the city map (2026-12-29)

- The first locked map tile is now an inspectable button. The localized preview separates the free total-earnings unlock from its first construction price, exposes current-run progress and permanent-rate guidance, and explains that spending cash does not lower cumulative production.
- Opening or closing the preview cannot click the Core, open a business, or retarget to another district. A newly unlocked district dismisses its old locked preview; an open modal pauses city visual effects through the existing visibility gate.
- The next grouped early Android journey opens Corner Shop before earning or buying, checks both amounts are explained, then presses Android Back and confirms no balance or onboarding change. Keep the existing workflow in flight intact.

## Keep an opening forecast anchored as a district unlocks (2026-12-29)

- On e276c0b Android CI passed and the emulator verified the Lab prerequisite route without a debit. The early journey stopped before tapping: the captured description is a non-clickable child with the same bounds as its clickable parent. The existing owned-label mode resolves that exact control in the captured hierarchy.
- The district preview now stays on the same business as passive earnings unlock it, then shows the build price and missing cash, with no automatic purchase or replacement by another district. The era forecast has its own explanatory text; its check cannot accidentally match the district's number.
- Retry the grouped gate with the exact Corner Shop threshold and cost as well as the distinct era amount. No publication or physical-device performance claim.

## Explain waiting and protect first-guide actions (2026-12-29)

- The first-empire guide now explains how to afford the current goal: a short tap estimate when near the target, or a coarse seconds/minutes forecast when permanent foreground earnings can help. The forecast excludes temporary bonuses and does not promise offline income.
- The purchase card has a touch identity for the shown stand level or the Maya hire; the level-10 shortcut likewise stays bound to the exact quote. Unaffordable information is no longer announced as a disabled button. Prices and the hiring rules are unchanged.
- The existing French pre-Maya emulator journey now checks the foreground wording along with the exact optional shop debit. Do not interrupt the city gate already running. No publication.

## Checkpoint manual hires and first construction immediately (2026-12-29)

- Manual manager hires, openings and milestone rewards now request an immediate DataStore and verified recovery snapshot, including the same debit, guide state, rewards and purchase-delivery ledger. Ordinary level purchases and tick-driven income still use the existing debounce.
- If the required recovery write fails, preserve the current state and fall back to the existing save path; no second charge or reward. Android still cannot promise persistence if killed before the write completes.
- Extend the existing journey after the genuine Maya hire: verify the exact 2,500 debit independently of passive income, guide completion, unchanged delivery ledger and cold restart with Maya producing. Group with the waiting/affordability lot. No Play publication.

## Protect earned gems and Ascension (2026-12-29)

- Daily drops, individual and grouped objective claims, Lab rank purchases and Ascension now request a verified local recovery checkpoint immediately. A failed verification carries into retry; routine production saves stay debounced.
- The existing Ascension journey now forces a cold start before reopening the stand and compares Legacy, gems, claimed IDs, upgrades and the purchase delivery ledger. Run with the next grouped Android gate, not the current Maya gate. No publication.

## Measure the real first session (2026-12-29)

- Add an opt-in English debug-emulator journey: `bash tools/android/emulator_functional_smoke.sh first-session`. It reinstalls the existing debug APK and clears its data, only on an isolated Android emulator. It does not seed cash, run ads, tap the Power Core or change economy rules.
- Use `ZTE_FIRST_SESSION_ROUTE=stand-only` for the control or the default `guided` route for the guide's extra investment suggestions. Save CSV with times since first readable City, pre-purchase cash, dated UI snapshots, and paid Maya receipt in the private save. Compare same-date runs. Polling slows scripted decisions; neither route measures a novice player's behavior.
- Keep this separate from routine CI. The normal journey uses a debug fixture after the first real stand and cannot measure natural affordability. Budget: 360 s of game/UI time per route, recording a timeout as a missed milestone rather than passing it.

## Show what a new district earns (2026-12-29)

- A manually opened district gets a nine-second confirmation: an accessible check mark on the city map, or a base production receipt in the district list. It keeps existing controls in place, adds no render loop and never treats temporary boosts as base income.
- The existing Tech Company journey now checks the receipt after a real opening and still verifies one purchase, the exact debit and the route to Nova. No balances or upgrade rules change.

## Give the player a clear next step after an offline return (2026-12-29)

- The receipt now previews the same campaign mission as Objectives, with current progress or the payable gem reward. Opening Objectives is read-only and never triggers a video. Continue to Empire, Managers and the cap-upgrade shortcut remain separate.
- Extend the existing Android progression journey with a real receipt-to-Objectives click, validating unchanged gems, claims and upgrade rank. Do not start a build for this change in isolation.

## Avoid rebuilding city lighting every frame (2026-12-29)

- Street-lamp cones, paths and gradients and the district ground halo are cached until geometry or palette changes. Existing clock and reduced motion behavior are preserved; only draw opacity still follows the frame state. No economy or touch changes.
- The observational parser accepts physical-device evidence and an optional observed refresh budget. The Redmi protocol distinguishes latency from FPS and requires matching cold/warm traces. No hardware gain claimed before measurements.

## Open the exact mission shown in the offline receipt (2026-12-29)

- The Objectives shortcut now places the named, unclaimed mission before other goals on that visit, even if another reward becomes ready during the transition. The rank tracked in the Lab is untouched, and Android Back returns to the city. Normal Objectives entry keeps its existing order.
- Extend the existing journey to check the title on the first visible Objectives screen and the real Android Back action, with no claimed reward. Batch after the running gate.

## Settle a cold offline return only once (2026-12-29)

- If Android backgrounds the game before save loading completes, the first foreground return now owns the entire offline interval. It uses the original saved time and applies the earnings cap once, without an overlapping credit while still off-screen.
- Cold and warm earned cash and the optional doubling payout use the verified recovery checkpoint and bounded retry. Reward rates, video eligibility and the ordinary save debounce are unchanged. Keep existing short/repeated-return paths and verify the interrupted-load scenario separately on Android.

## Reproduce the interrupted cold load on Android (2026-12-29)

- Add a debug-only, private-file gate to pause after reading the save, let the real Android activity move to the background, then resume processing while still off-screen. Release has no wait, file access or logs.
- The grouped progression test checks that no save was written before return, a single ten-hour cap was applied, and the same gems, manager and purchase ledger survived. The gate opens automatically if the host disconnects. No new standalone build.

## Recruit Noah from the city (2026-12-29)

- Once the Corner Shop is open and Noah is affordable, the first-expansion card offers one explicit, priced hire in place. The existing read-only manager profile remains available. The engine rechecks the open shop, the price and the current balance, then uses the existing hiring checkpoint.
- Add a French Android scenario that separates a budget shortfall and a no-debit profile visit from a single live city hire with a 35,000 debit. Keep the current Android cohort running unchanged.

## Reuse sky and skyline visuals while the city moves (2026-12-29)

- Cache fog and aurora brushes, translating the whole drawing operation to preserve their authored tracks. Cache window positions and radii so each frame only changes the twinkle. The root keeps the extra wallet subscription only while the offline receipt is visible.
- Keep existing reduced-motion and battery-saver branches. Compare the early and late city screenshots on the next grouped Android gate, and measure Redmi performance separately.

## Make the daily drop status honest and show tomorrow’s prize (2026-12-29)

- The Objectives dot, daily calendar and claim action use one daily offer: a full wallet cannot advertise an actionable reward. The card gives the exact gem space needed; no prize is lost or partially delivered.
- After today's claim, show tomorrow's scheduled gem and boost amounts without changing the table, rollover, or requiring an ad. Group Android validation; no new build for the copy alone.

## Bind the daily claim to the visible day and amount (2026-12-29)

- The daily button now names its reward and validates the displayed local day and offer before crediting it. A tap held across midnight cannot silently claim tomorrow’s prize.
- The existing enlarged-text Android journey now checks the confirmed five-gem credit and tomorrow’s seven-gem preview. Keep this for the next grouped run, not a standalone compile.

## Distinguish opening payback from the automation budget (2026-12-29)

- A new district previews the opening-only payback while playing at the permanent rate. The separate manager plan shows what capital is still missing for opening and hiring together, plus the existing offline forecast.
- No prices or debit paths change. The featured Tech Company journey now checks the two projections and verifies that tapping forecast text does not spend anything.

## Run the first-session benchmark without recompiling (2026-12-29)

- Android Emulator Smoke now has a manual benchmark mode: give it the run ID of a successful Android CI and its exact APK commit SHA if different from the benchmark revision. It verifies provenance and uses that already-built debug APK for both unseeded routes on the same isolated emulator.
- Each route records purchases and elapsed time independently, including missed milestones. Normal pull-request checks are unchanged. No benchmark was run for this documentation/automation update; no pricing decision until the timing evidence exists.

## Tell players when a save could not be confirmed (2026-12-29)

- A failed write now exposes a small, accessible retry banner above navigation. Retrying writes the current session and recovery checkpoint, not another purchase or reward. A confirmed recovery write clears the banner; normal play has no banner or extra layout.
- Verify later with a debug storage fault and recovery. No extra APK build for this change in isolation.

## Reproduce a failed write without deleting the last save (2026-12-29)

- The existing first-stand Android journey now temporarily blocks only AtomicFile’s scratch path on a disposable emulator. It verifies the old backup stays intact, the warning and manual retry appear, and the recovered snapshot contains one exact stand purchase with the same gems and payment ledger.
- Test instrumentation logs only the use of the retry button in debug. Batch on the next Android check; no new publication or rebuild now.

## Group the construction preview with Android smoke recovery (2026-12-29)

- Run 52629041671 proved save retry and postcard sharing. The journey lost its emulator transport; the progression artifact also showed the offline dialog shifting 122 px between button resolution and the tap. The revised check resolves the same receipt action again without relaxing destination, debit or mission checks, and captures host state before a dead emulator is replaced.
- Include the unbuilt foundations and the before/after building preview in the next draft validation. Check the era banner and exact growth preview in addition to the complete smoke marker. No rollout or physical-device claim.

## Connect Noah to the third district

- After the first two districts have both managers, the city shows the Corner Shop’s current base offline output instead of dropping the hiring card. The same spot links to the Workshop estimate, separates the unlock threshold from construction cost, and never spends anything. It disappears when a third business starts or after Ascension.
- Android runs 52636227178 and 52636227189 rejected the foundation helper because Kotlin does not allow vararg Offset. The repaired helper uses a first point and a typed list, preserving all polygon vertices.
- Staged independently while Android checks finish on the construction draft. Extend the existing French large-text Noah journey to verify the Workshop preview, no debit and no construction. No price, reward or Play release changes.

## Show the same opening forecast before and at construction

- Inspecting a locked or available empty lot shows the actual level-one silhouette, base gain, opening-only payback, and separate manager cost. The featured lot uses the same component. Existing-portfolio offline gains no longer hide the manager requirement for the new district itself.
- Preserve the no-purchase Workshop check. Add art, base output and opening-only payback to its existing runtime assertions. Staged without a second build while the previous group is running.

## Let the player build without leaving the district preview

- A separate priced action opens exactly level one of an available and affordable lot. The ViewModel rejects locked, changed and already-open lots. Inspection and Back still do not pay; the open panel replaces the purchase button with the real building and its base income.
- Extend the existing French preview to distinguish locked, unaffordable and purchased states. The disposable fixture checks a 1,500 Workshop cost, one level and unchanged manager roster. Stage alongside forecasts for a grouped Android check.

## Continue from a completed construction to its manager

- A built lot shows the actual base offline rate if managed, or what its manager would add. Consultation opens the exact roster card without paying; both Back and Return to district restore the same property details, not the top of the city.
- Extend the existing French Workshop route to inspect Ava and return to the same built lot with the roster and debit unchanged. Keep this on the construction branch until one Android gate can cover it all.

## Review the real city postcard before sharing

- The City card opens a half-resolution preview made by the same renderer as the 1080×1350 export. It freezes the displayed milestone, pauses the city's visual clock underneath, and neither writes a file nor opens the chooser until an explicit share.
- The grouped Android gate checks visible local art, closing without cache output, and keeps the separate full PNG + chooser assertions.

## Let a genuine offline payout lead to a real construction choice

- When the original receipt moves the next unbuilt district from unavailable or unaffordable to ready, offer its exact preview. Opening the preview never buys; the separate priced action remains the only way to spend. Existing receipt caps, optional ads, reward collection and previews remain intact.
- Exercise a cold start after a funded Workshop absence, checking the precise route, the real credited wallet and no new building, manager or debit.

## Give empty city-map plots a safe inspection action

- A visible empty plot now has an explicit details label and a fixed one-level construction price, including when not affordable. Tapping the art only inspects; building is a separate priced action. Existing operating businesses still use their quick-upgrade mode.
- Exercise the funded Workshop directly from its map tile and prove it is still empty before the distinct construction click.

## Make the map artwork inspect an operating business too

- Built tiles split the visual target from the quoted quick upgrade. The art opens the district with its current level, base output and manager; the price row remains the explicit one-tap upgrade.
- The grouped Android journey reopens the completed Workshop directly from its art and confirms level one, Ava and the unchanged debit. No extra build while the earlier gate is running.

## Run Android journeys in parallel without rebuilding their APK

- Build the debug APK once for the emulator workflow. Three isolated runners verify the same checkout and APK digest, then run start/backup, progression and investment in parallel. Each keeps its own diagnostics; the store screenshot artifact name remains unchanged and the aggregate check only passes when every suite succeeds.
- Do not cancel the existing sequential run. Include this CI wiring with the staged district and share lot, check the exact SHA and read the appropriate matrix job logs.

## Show the alternate investment’s exact building evolution

- Run 52636779890 compiled and passed the early journey, including the corrected receipt handoff. Progression then lost its emulator transport. All seven investment captures showed the alternate Corner Shop pack with its ×2 and 14-second payback, but no render of the tier change: only the primary quote displayed it.
- Reuse the same artwork component on both offers and require the precise level 1 → 11 preview alongside the unchanged one-purchase debit test. Validate in the new parallel Android group; the transport root cause is not yet established.

## Give the completed district its own visual scene

- District details frame the actual current sprite against a cached architectural backdrop, with the era’s tone, a visible ground plane, and lamp accents for managed lots. The portrait does not animate or compete with the price, level and income.
- Capture the real constructed Workshop in the next grouped emulator run. No gameplay or purchase changes; verify visual readability on physical phones separately.

## Give construction a one-time confirmation

- The completed district panel states the exact capital paid after the action succeeds. The existing artwork has a short, local reveal with no layout movement or extra overlay; reduced-motion mode remains static, and ordinary inspection never replays it.
- In the French Workshop journey, verify the displayed 1,50K and its exact saved debit. Inspect the district again to prove the old receipt is not replayed.

## Align the first-session journey with inspect-before-build

- The parallel investment suite validated the alternative’s exact artwork and debit. In the early journey, tapping the Corner Shop correctly opened the preview but the old script still expected a one-tap purchase. It now verifies the 120 price, taps the explicit build, verifies the level and receipt, then returns to the city.

## Preview a working district’s next production milestone

- The district detail can expand a read-only projection of the next authentic milestone: cost from the current level, base income gain, production multiplier and actual before/after sprite when its tier changes. The card stays compact until requested.
- The French Workshop scenario will expand its level-ten forecast from level one, assert the tier artwork and no additional level or debit, then continue the existing grouped journey.

## Isolate the actual Workshop tap from unrelated automation

- Parallel run 52642524034 proved the alternative price and art, earlier saves and Noah’s offline-to-district route. Its Workshop capture showed level 0 for the Workshop and level 4 for the shop before the map tap: automatic purchases made the seeded purchase counter unsuitable for this assertion.
- Disable automatic upgrades only for the two disposable Workshop fixtures, assert the setting before testing, and log the compact level/count state. The live game’s reinvestment rules have not changed. The next group also renames the early journey’s old map-purchase gesture to explicit construction.

## Automatic repository state

Generated: 2026-12-23T19:41:17Z

### Git
- Branch: `main`
- Head: `63226c632fb6`
- Commit date: 2026-12-23T19:40:57Z
- Commit: fix(ui): unclip goals notification badge and warm lower street
- Tracked files: 1891

### Recently changed files
- `app/src/main/java/com/zerotoempire/game/CityGroundLayer.kt`
- `app/src/main/java/com/zerotoempire/game/EmpireVisuals.kt`
- `app/src/main/java/com/zerotoempire/game/PremiumGameUiV2.kt`
- `app/src/main/java/com/zerotoempire/game/UpgradeTreeUi.kt`
- `app/src/main/java/com/zerotoempire/game/AscendantCityWorld.kt`
- `app/src/main/java/com/zerotoempire/game/CommerceUi.kt`
- `app/src/main/java/com/zerotoempire/game/GameTheme.kt`
- `app/src/main/java/com/zerotoempire/game/UpgradeTreeScreen.kt`
- `app/src/main/res/values-fr/strings.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/java/com/zerotoempire/game/ChallengeUi.kt`

### Project signals
- `build.gradle.kts`
- `settings.gradle.kts`

> Generated by dbrckk/repo-standards. Keep manual priorities and blockers outside the AUTO markers.
<!-- AUTO:END -->

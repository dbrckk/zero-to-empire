# ZERO → EMPIRE — Audit complet du jeu (2026-12-23)

- **Date UTC** : 2026-12-23
- **Branche** : `main`
- **HEAD local au moment de l'audit** : `a1715ca5` (inclut `6420a4a7 feat(ui): add manager automation briefing card in EN/FR`, poussé pour l'audit)
- **Baseline visuelle complète de référence** : run GitHub Actions `Android Emulator Smoke` **`51211687749`** — `success`, `headSha = a1715ca53c30d0fad871526119f870ee0635be0b` (inclut la carte Managers) ; run précédent de référence `51208555116` sur `2407958d` également comparé.
- **Artefacts téléchargés** : `/opt/data/cache/scratch/audit-emulator-51211687749/`, `/opt/data/cache/scratch/audit-emulator-51208555116/` (preuves visuelles), `/opt/data/cache/scratch/audit-gradle.txt`, `/opt/data/cache/scratch/play-preflight-audit.txt`
- **Règle appliquée** : aucun nouveau test unitaire (`AGENTS.md`) ; chaque constat cite une commande, un code, un run CI ou une capture réelle.

## Périmètre

Gameplay/économie/progression, sauvegarde/offline/boutique/consentement, UI/UX écran par écran, accessibilité/contraste, marque et supports Play Store, inventaire exhaustif des 259 fichiers de `app/src/main/res/drawable-nodpi/`, animations/FX/mouvement réduit, audio/haptique, viralité, preflight release, qualité technique et risques.

## Méthode

1. Inspection du code et des ressources (lecture seule).
2. Inventaire reproductible par `tools/audit/collect_game_audit_inventory.py` → `asset-inventory.csv` (259 lignes).
3. Collecte de preuves réelles via `Android Emulator Smoke` sur GitHub Actions (captures PNG + dumps XML + performance-summary).
4. Revue visuelle des captures (statique uniquement : une capture ne prouve ni la fluidité ni l'audio).
5. Validation locale : `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` → `BUILD SUCCESSFUL` (2 min 10 s, `GRADLE_EXIT=0`).
6. Consolidation en findings `AUD-*` avec sévérité, preuve, impact, correctif et effort.

## Tableau de bord

| Domaine | Fichier | Statut |
|---|---|---|
| Gameplay / économie / progression | [`01-gameplay-economy-progression.md`](01-gameplay-economy-progression.md) | Audité |
| UI / UX / écrans | [`02-ui-ux-screens.md`](02-ui-ux-screens.md) | Audité |
| Graphismes / sprites / assets | [`03-graphics-sprites-assets.md`](03-graphics-sprites-assets.md) | Audité |
| Animations / FX / audio | [`04-animations-fx-audio.md`](04-animations-fx-audio.md) | Audité |
| Viralité / Play Store / release | [`05-virality-play-store-release.md`](05-virality-play-store-release.md) | Audité |
| Qualité technique / risques | [`06-technical-quality-risks.md`](06-technical-quality-risks.md) | Audité |
| Backlog priorisé | [`07-prioritized-backlog.md`](07-prioritized-backlog.md) | Audité |
| Inventaire des assets (CSV) | [`asset-inventory.csv`](asset-inventory.csv) | 259 assets |

## Scorecard honnête

| Domaine | Note | Justification courte |
|---|---:|---|
| Gameplay / économie / progression | 7.5/10 | Boucle idle complète et testée (revenus, achats, managers auto-invest, paliers, ères, ascension, défis, offline, boutique) ; pas de playtest long réel ni d'équilibrage mesuré sur appareil. |
| UI / UX | 7/10 | Cartes, HUD, navigation et dialogues cohérents et contrastés ; surcharge verticale de la scène principale, affordances de parcelles et hiérarchie des CTA à retravailler. |
| Graphismes / marque | 7/10 | Icône mégapole, splash, feature graphic et palette or/cyan cohérents ; styles d'assets hétérogènes à l'ère industrielle et assets non référencés. |
| Sprites | 7/10 | 259 fichiers inventoriés, familles complètes et manifeste 235/235 DONE ; bâtiments d'ère 2 visuellement proches, lisibilité à taille jeu perfectible. |
| Animations / FX | 9/10 | Beaucoup d'animations procédurales et sprites animés ; boucles ambiantes vérifiées par `--check` et QA vision ; garde-fou mouvement réduit à compléter sur deux composants de repli ; pas de mesure réelle de fluidité. |
| Audio / haptique | N/A | Synthèse SFX et musique adaptative implémentées et réglables ; émulateur CI lancé avec `-noaudio`, aucune écoute réelle. |
| Viralité / Play Store | 6.5/10 | Partage, notation, feature graphic et préflight OK ; captures Store obsolètes et non issues du build courant, pas de partage visuel ni de preuve sociale. |
| Qualité technique | 7.5/10 | Build, tests, lint et smoke verts ; 84 avertissements lint, performances non représentatives (émulateur software), release signée non testée. |

## Top 10 actions recommandées

1. **Régénérer les captures Play Store** depuis le dernier run emulator vert et mettre à jour `play-phone-screenshots.yml` (`SOURCE_RUN_ID`/`SOURCE_SHA`) — `AUD-STORE-01` (P1).
2. **Déclarer la signature de production et les IDs AdMob** hors dépôt, puis valider un build release signé — `AUD-STORE-03`.
3. **Alléger la scène Empire** : ancrer la carte Street Stand à une parcelle, réduire les overlays et éclaircir/contraster les parcelles vides — `AUD-UI-01`, `AUD-UI-02`.
4. **Vérifier sur appareil réel** : fluidité, audio, icône thématique Material You, splash, mode mouvement réduit — `AUD-MOTION-02`, `AUD-AUDIO-01`, `AUD-GFX-05`.
5. **Nettoyer ou documenter les assets non référencés** (12 lignes, dont `zte_machine_04_0_final.webp`) et les doublons exacts — `AUD-GFX-01`, `AUD-GFX-02`.
6. **Harmoniser le langage visuel de l'ère industrielle** (bâtiments trop semblables, mélange camions modernes/bâtiments en bois/core futuriste) — `AUD-GFX-03`.
7. **Corriger les détails UI** : points terminaux des barres de progression, unités monétaires, CTA or concurrents, coupure au fold des Goals — `AUD-UI-03`, `AUD-UI-04`, `AUD-UI-05`, `AUD-UI-06`.
8. **Trier les 84 avertissements lint** (dont 14 `UnusedResources`, 23 `LocalContextResourcesRead`) — `AUD-TECH-02`.
9. **Ajouter les garde-fous mouvement réduit** aux composants d'art de repli (`PremiumSprites.kt`, `EndgameBusinessSprites.kt`) — `AUD-MOTION-01`.
10. **Étoffer la boucle virale** : carte de partage visuelle, preuve sociale et captures Store montrant une progression plus riche — `AUD-STORE-02` et `05-virality-play-store-release.md`.

## Remédiations post-audit (2026-12-23)

- **AUD-STORE-01 résolu** : captures Store régénérées depuis le run vert `51373881518` (SHA `f5dba787...`) ; manifeste vérifié (`source_run_id=51373881518`, 5 PNG 1080×2160 RGB) ; workflow `play-phone-screenshots.yml` mis à jour.
- **AUD-UI-03 résolu** : Command Center compacté (carte Daily horizontale, paddings réduits, réserve dock 128 dp) ; `04-goals.png` montre la carte Weekly Operation complète au-dessus du dock (8/10), copie raccourcie et piste de progression vide renforcée.
- **AUD-STORE-02 amélioré** : `01-empire.png` capturé après achat + embauche (ère 2, Street Stand LV 9, manager actif) ; quatrième emplacement hero doté d'une carte Factory verrouillée (`LIFETIME 6.00K`) au lieu d'un losange vide, lot Workshop affichant `NEED` au lieu d'un `LOCKED` ambigu ; QA vision 8.7/10.
- **AUD-UI-01/AUD-UI-02 améliorés** : glow de lot, badges cadenas cohérents, `3/14 DISTRICTS`, piste vide visible même à 0 ou 1/60 ; smoke CI rendu résilient aux ANR Quickstep transitoires par double retry.
- **AUD-STORE-05 résolu** : actions du workflow de captures épinglées par SHA.
- **AUD-UI-04 résolu** : `EmpireProgressBar` partagé remplace `LinearProgressIndicator` (aucun point terminal à 0 %) ; vérifié sur capture `04-goals.png`.
- **AUD-UI-08 amélioré** : Managers doté d'une vue réseau (trésorerie, gérants, auto-invest) et d'une carte prochain déblocage ; capture `02-managers.png` passée de 7.5/10 à 8.5/10 ; espace résiduel réduit (~10–12 %).
- **AUD-UI-02 partiellement résolu** : parcelles vides plus visibles (alpha 0.22→0.36), terrain 0.78→0.90, vignette basse adoucie ; `01-empire.png` 7/10, lisibilité des lots 7/10.
- **AUD-GFX-01 résolu** : 12 assets non référencés supprimés (`zte_machine_04_0_final.webp` + 11 XML runtime).
- **AUD-MOTION-01 résolu** : `PremiumSprites.kt` et `EndgameBusinessSprites.kt` respectent `MotionQuality.reducedMotion`.
- Validation : `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` → `BUILD SUCCESSFUL` ; smoke `51231549014` `success` ; workflow captures `51233777567` `success`.

## Limites de l'audit

- Aucun appareil physique ni KVM local : les preuves visuelles viennent d'un émulateur API 35 GitHub Actions, build **debug**, avec `-noaudio`.
- Une capture fixe ne juge ni la fluidité, ni les boucles animées en mouvement réel, ni le son.
- Aucun build release signé ni installation AAB signée n'a été testé.
- Le preflight Play signale `NEEDS_ACTION production_signing_and_ad_ids_configured` ; les noms de secrets manquants sont masqués par l'outil et ne sont pas reproduits ici.
- Les verdicts visuels `/10` sont des appréciations argumentées, pas des mesures objectives.

## Preuves techniques clés

- `python3 tools/audit/collect_game_audit_inventory.py` → `INVENTORY_ROWS=259`, `wc -l asset-inventory.csv` = 260.
- `python3 tools/art/generate_ambient_pack.py --check` → code 0, 4 feuilles 1024×512, 8 frames.
- `python3 tools/marketing/play_release_preflight.py` → code 0, 14 `PASS`, 1 `NEEDS_ACTION`.
- `gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` → `BUILD SUCCESSFUL`, 2 min 10 s.
- Dernier run emulator complet analysé : `51208555116` → `success`.

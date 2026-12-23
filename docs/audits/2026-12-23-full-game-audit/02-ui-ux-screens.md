# 02 — UI / UX / écrans

## Preuves utilisées

- Captures réelles du run `51208555116` (`/opt/data/cache/scratch/audit-emulator-51208555116/play-store-preview/01-empire.png` … `05-store.png`), `stage-era2.png`, `golden-orb-reward.png`, `character-qa-*.png`, `performance-scene.png`, `final.png` ; capture `02-managers.png` du run plus récent `51211687749` (`/opt/data/cache/scratch/audit-emulator-51211687749/play-store-preview/`).
- Dumps XML du même artefact (`settings-save.xml`, `offline-welcome-dialog.xml`, `before-GOALS.xml`, etc.).
- Revue outil vision sur `01-empire.png` (7/10), `stage-era2.png`, `03-upgrades.png` (9/10 après fix), `04-goals.png` (6.5–7/10), `02-managers.png` (avant carte briefing, 6.5/10).
- Code : `PremiumGameUiV2.kt`, `AscendantCityWorld.kt`, `SettingsUi.kt`, `CommerceUi.kt`, `PremiumGoalsCenter.kt`, `ChallengeUi.kt`, `ViralUi.kt`, `GameTheme.kt`, `EmpireVisuals.kt`, `CitySceneLayout.kt`.

## Vérifié / résolu pendant les passes récentes

- **Status bar / insets** : `042ccfa5` + run `51205061027`/`51208555116` — la status bar n'est plus recouverte ; `PremiumGameUiV2.kt` utilise `contentWindowInsets = WindowInsets(0,0,0,0)` + `statusBarsPadding()`.
- **Dock qui masquait le contenu** : ajout d'une réserve basse de `72.dp` ; `03-upgrades.png` n'a plus de collision avec STORE/BOOST.
- **Power Core coupé** : `2407958d` réduit la hauteur de scène selon la hauteur d'écran (`CitySceneLayout.stageHeightDp`); le run `51208555116` montre le médaillon complet et le label `POWER CORE +1.00` au-dessus du dock.
- **Store** : `RESTORE PURCHASES` déplacé au-dessus des cartes produits (`0f911125`) ; le smoke `51208555116` valide `restore purchases`.
- **Paramètres** : section SAVE/EXPORT replacée avant automatisation/langue (`192499c5`) ; le smoke valide `export save to clipboard`.
- **Smoke** : attentes de niveau possédé adaptées à l'auto-invest (`70890864`) ; run `51208555116` `success`.
- **Contraste WCAG** de la palette `GameTheme.kt` calculé : `TextSecondary/Void 9.01:1`, `Gold/Void 12.93:1`, `Cyan/Void 12.94:1`, `TextPrimary/SurfaceHigh 13.99:1`, pire cas `Violet/SurfaceHigh 4.65:1` (petit texte encore au-dessus de 4.5:1). Aucun échec de contraste sur les couples de base.

## Findings

### AUD-UI-01 — Scène Empire surchargée et Street Stand non ancrée à une parcelle
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `play-store-preview/01-empire.png` (run `51208555116`) ; `AscendantCityWorld.kt` (carte `AscendantHeroLot` flottante, `heroLotOffset` avec clamp) ; revue vision 7/10.
- **Constat** : la carte Street Stand occupe une grande partie du flanc gauche de la scène, sans connecteur ni contour sélectionné vers une parcelle ; elle masque le dirigeable/le décor. Le dock, le médaillon Power Core et le HUD réduisent fortement la zone de jeu utile.
- **Impact joueur / produit** : l'action principale n'est pas reliée visuellement au monde ; lisibilité de la ville et hiérarchie visuelle dégradées.
- **Correctif proposé** : ancrer la carte à une parcelle (ligne/contour sélectionné) ou remplacer les cartes flottantes par un bottom sheet compact ; vérifier sur capture réelle.
- **Effort** : M
- **Vérification après correctif** : capture `01-empire.png` montrant une parcelle sélectionnée et une carte non ambiguë.

### AUD-UI-02 — Bas de scène trop sombre, parcelles vides peu affordantes
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `01-empire.png` et `stage-era2.png` (`51208555116`) ; `EmpireStageGrade.kt` (gradient bas `Color.Transparent → Void` à partir de `h * .80f`) ; `CitySceneLayout.kt` (parcelles en losange).
- **Constat** : les props/personnages du bas disparaissent dans un voile sombre ; les losanges de parcelles sont de simples contours peu contrastés, sans état vide/locked/affordable clair ; le médaillon Power Core recouvre la rangée basse.
- **Impact joueur / produit** : le monde paraît vide ou cassé, et le joueur ne comprend pas où construire.
- **Correctif proposé** : remonter la ligne de fade ou l'adoucir, éclaircir les contours de parcelles et ajouter un état visuel explicite (plus/glow pour disponible, cadenas pour verrouillé) ; réserver une safe-line au-dessus du Power Core.
- **Effort** : M
- **Vérification après correctif** : captures `01-empire.png` et `stage-era2.png` montrant parcelles et props lisibles à taille téléphone.

### AUD-UI-03 — Carte Weekly Operation coupée au fold dans Goals (scroll à confirmer)
- **Sévérité** : P2
- **Confiance** : moyenne
- **Preuve** : `play-store-preview/04-goals.png` (run `51208555116`) ; `PremiumGoalsCenter.kt` / `PremiumGameUiV2.kt` (`LazyColumn`, `contentPadding` bas 30.dp + réserve de 72.dp).
- **Constat** : la carte Weekly Operation est coupée net par le bas du viewport juste au-dessus du dock ; l'outil vision la décrit comme masquée. Le contenu est probablement scrollable, mais l'absence de fondu/indice de scroll donne une impression de carte tronquée.
- **Impact joueur / produit** : objectif hebdo peu lisible, perception de bug de layout.
- **Correctif proposé** : vérifier le scroll réel ; ajouter un fondu bas discret ou une marge visible avant le dock ; au besoin réduire le contenu au-dessus du fold.
- **Effort** : S
- **Vérification après correctif** : capture `04-goals.png` ou test de scroll montrant la carte complète (ou un fondu explicite).

### AUD-UI-04 — Points terminaux des barres de progression trompeurs à 0 %
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `04-goals.png` (barres Empire Momentum / Campaign avec petit point cyan à l'extrémité droite alors que progression faible/0) ; `03-upgrades.png` (points or/gris en bout de barres vides) ; `PremiumGoalsCenter.kt` / `UpgradeTreeUi.kt`.
- **Constat** : un point dessiné au bout d'une barre vide ressemble à un curseur ou à un marqueur de complétion.
- **Impact joueur / produit** : lecture faussée de la progression.
- **Correctif proposé** : supprimer le point quand la progression est nulle ou dessiner un remplissage proportionnel sans point terminal.
- **Effort** : S
- **Vérification après correctif** : capture Goals/Upgrades à progression 0 → aucun point terminal.

### AUD-UI-05 — Coûts et gains sans unité monétaire ni libellé explicite
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `01-empire.png` (`+1 · 10.0`), `stage-era2.png` (`+1 · 35.2`, `120`, `1.50K`, `25.0K`, `BUY +1` / `35.2`).
- **Constat** : les nombres sont lisibles mais ambigus : coût ou production, monnaie ou multiplicateur, format décimal incohérent (`10.0`, `35.2`, `1.50K`).
- **Impact joueur / produit** : friction de compréhension pour les nouveaux joueurs.
- **Correctif proposé** : icône de monnaie devant les coûts, format numérique unifié, libellé « ACHETER »/« BUY » distinct du montant.
- **Effort** : S
- **Vérification après correctif** : captures Empire/Ère 2 avec coûts iconographiés et format homogène.

### AUD-UI-06 — Plusieurs CTA or concurrents
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `01-empire.png` (4 boutons héros or, Power Core, STORE/BOOST, onglet actif), `04-goals.png` (`CLAIM DAILY REWARD` or + `×2 BOOST` or).
- **Constat** : l'or est utilisé partout ; aucune action n'émerge clairement.
- **Impact joueur / produit** : charge cognitive, clics moins dirigés.
- **Correctif proposé** : réserver l'or plein au CTA principal de l'écran ; passer BOOST en style secondaire orange/outline.
- **Effort** : S
- **Vérification après correctif** : revue visuelle de `01-empire.png` et `04-goals.png`.

### AUD-UI-07 — Libellés secondaires très petits (8–10.sp) et troncature possible
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `grep` des tailles dans `PremiumGameUiV2.kt`, `SettingsUi.kt`, `CommerceUi.kt` (`fontSize = 8.sp`, `9.sp`, `10.sp`, `maxLines = 1`, `TextOverflow.Ellipsis`) ; captures `01-empire.png`, `03-upgrades.png`.
- **Constat** : de nombreux labels informatifs sont en 8–10.sp avec `maxLines = 1`, donc sensibles à la troncature sur petits écrans ou en français (textes plus longs).
- **Impact joueur / produit** : informations secondaires difficiles à lire ; risque de coupure en FR.
- **Correctif proposé** : auditer les libellés critiques sur un écran 360 dp de large, remonter les tailles minimales et autoriser 2 lignes pour les descriptions.
- **Effort** : S
- **Vérification après correctif** : test FR sur largeur 360 dp + captures sans ellipsis sur les labels critiques.

### AUD-UI-08 — Onglet Managers : grand vide résiduel sous la carte de briefing
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `02-managers.png` du run `51211687749` (head `a1715ca5`, avec `6420a4a7`) — carte Maya + carte `AUTOMATION BRIEFING` lisibles, sans troncature ni chevauchement, puis ~35–40 % d'écran vide avant les boutons STORE/BOOST ; revue vision 7.5/10. La capture antérieure `51208555116` montrait 60–65 % de vide.
- **Constat** : le commit `6420a4a7` a réduit le vide et clarifié l'auto-invest, mais l'onglet reste déséquilibré ; le bouton de coût `2.50K` ressemble à une stat désactivée et le texte de briefing est dense (« next unowned venture », « milestone chest ») sans rappel de la trésorerie courante.
- **Impact joueur / produit** : écran qui paraît inachevé, achat manager peu évident.
- **Correctif proposé** : ajouter un élément utile dans l'espace vide (prochain manager prévisualisé, revenu passif total, avant/après), clarifier le bouton d'achat avec libellé « HIRE · 2.50K » et icône monnaie, et résumer la règle en une ligne conditionnelle.
- **Effort** : S
- **Vérification après correctif** : capture `02-managers.png` montrant un écran équilibré, un CTA d'achat explicite et aucune troncature.

### AUD-UI-09 — Écrans secondaires : statut à confirmer sur le run avec carte Managers
- **Sévérité** : P3
- **Confiance** : moyenne
- **Preuve** : `stage-era2.png` (run `51208555116`) montre un bandeau haut partiellement coupé et la carte Next Investment tronquée en bas ; `01-empire.png` montre le reste correct.
- **Constat** : ces captures peuvent refléter un état scrollé (le script fait un swipe avant `stage-era2.png`) plutôt qu'un bug global ; à distinguer avant correctif.
- **Impact joueur / produit** : incertitude sur les bords de viewport de l'ère industrielle.
- **Correctif proposé** : reproduire le parcours avec et sans swipe et comparer ; si la troncature persiste au scroll maximal, ajuster le padding.
- **Effort** : S
- **Vérification après correctif** : captures `stage-era2.png` et `01-empire.png` sans bord coupé après scroll contrôlé.

## Écrans/states vérifiés sans finding bloquant

- **Onboarding** : 5 étapes, illustration respirante, CTA `CONTINUE`/`BUILD MY EMPIRE` ; smoke `FUNCTIONAL_ONBOARDING_PASS=steps-3`.
- **Settings** : sections Audio, Automation, Visuals, Language, Save, Stats, Community ; export/import visibles ; reset confirmé ; smoke `UI_ASSERT_PASS=music` et `export save to clipboard`.
- **Offline** : dialogue « welcome back » + `COLLECT PROFITS`, animation de comptage ; smoke `OFFLINE_ECONOMY_PASS=1`.
- **Store** : `EMPIRE STORE`, `RESTORE PURCHASES` visibles, cartes produits et bouton CLOSE ; smoke `restore purchases` valide.
- **Golden Orb** : spawn et récompense capturés (`golden-orb-reward.png`).
- **Character Review** : `Animation QA`, `Pause`, `Lecture`, `+1` ; smoke `CHARACTER_QA_EMULATOR_PASS=1`.
- **Smoke global** : run `51208555116` `success` sur 11 min 21 s ; statut du run `51211687749` à mettre à jour dans le README si nécessaire.

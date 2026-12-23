# 05 — Viralité, Play Store et release

## État vérifié

- Preflight exécuté : `python3 tools/marketing/play_release_preflight.py` → code 0 ; lignes `PASS` :
  - `all_235_assets_approved`, `play_2026_target_api_36`, `package_id_fixed`, `billing_products_declared`, `privacy_policy_source_exists`, `public_privacy_page_documented`, `french_short_description_within_80`, `french_full_description_within_4000`, `play_icon_size_type`, `play_feature_size_type`, `five_authentic_play_phone_screenshots`, `english_app_name_within_30`, `english_short_description_within_80`, `english_full_description_within_4000`;
  - `NEEDS_ACTION production_signing_and_ad_ids_configured` ;
  - `MISSING_SECRET_NAMES=ADMOB_...WORD` (nom masqué par l'outil ; aucune valeur affichée).
- Captures Store versionnées : 5 PNG `1080x2160 RGB`, présentes dans `marketing/play-store-assets/screenshots/01-empire.png` … `05-store.png` ; `screenshots-manifest.json` déclare `screenshot_count: 5`, `source_build_type: debug`, `play_console_approval: false`, `signed_aab_installation_verified: false`.
- Manifeste des captures : `source_run_id = 39173005057`, `source_commit_sha = f58e9469eb567e2c379a3f659a96545f1067144a`.
- Workflow `play-phone-screenshots.yml` est épinglé aux mêmes `SOURCE_RUN_ID`/`SOURCE_SHA` et vérifie `git diff --exit-code "$SOURCE_SHA" HEAD -- app/src/main app/build.gradle.kts` avant de régénérer.
- Fonctionnalités de viralité présentes :
  - partage de jalons (`ViralMilestones` million/billion/trillion/planet/galaxy + `ViralUi.kt` + `GoalCopy.kt`) ;
  - `share_chooser_title`, `share_*_{headline,body}` EN/FR ;
  - Paramètres → section COMMUNAUTÉ : `NOTER SUR LE PLAY STORE` (deep link `market://` + repli HTTPS) et `PARTAGER LE JEU` (chooser texte localisé) ;
  - `share_chooser_title` etc. vérifiés par `grep` dans `SettingsUi.kt`, `ViralUi.kt`, `GoalCopy.kt`, `values/strings.xml`, `values-fr/strings.xml`.

## Findings

### AUD-STORE-01 — Captures Play Store obsolètes et workflow épinglé à un ancien run/SHA
- **Sévérité** : P1
- **Confiance** : haute
- **Preuve** : `marketing/play-store-assets/screenshots/screenshots-manifest.json` → `source_run_id 39173005057`, `source_commit_sha f58e9469...` ; `.github/workflows/play-phone-screenshots.yml:24-25` identiques ; or le run emulator courant de référence est `51208555116` sur `2407958d`, et le HEAD poussé pendant l'audit est `a1715ca5` avec la carte Managers.
- **Constat** : le préflight déclare `five_authentic_play_phone_screenshots` PASS au sens format/provenance historique, mais les pixels Store ne correspondent plus à l'UI actuelle (status bar, insets, dock, hauteurs de scène, carte Managers). Le garde-fou `git diff` du workflow refuserait de régénérer depuis l'ancien SHAs.
- **Impact joueur / produit** : la fiche Play Store montre un jeu visuellement différent de l'APK publié ; perte de confiance et risque de rejet/retour.
- **Correctif proposé** : après le dernier run emulator vert, mettre à jour `SOURCE_RUN_ID` et `SOURCE_SHA` dans `play-phone-screenshots.yml`, dispatcher le workflow (`gh workflow run play-phone-screenshots.yml --ref main`), vérifier le manifeste régénéré et les 5 PNG (1080×2160 RGB), puis committer les captures.
- **Effort** : M
- **Vérification après correctif** : `python3 - <<'PY'` sur `screenshots-manifest.json` → `source_run_id` = dernier run vert, `source_commit_sha` = SHA de ce run ; `gh run view <run_id>` `success`.

### AUD-STORE-02 — Première capture Store peu représentative de la richesse du jeu
- **Sévérité** : P2
- **Confiance** : moyenne
- **Preuve** : `tools/android/emulator_functional_smoke.sh:248-268` capture `01-empire.png` au début du parcours ; capture du run `51208555116` montre `CAPITAL 10.0`, `LV 0`, scène peu remplie ; `prepare_phone_screenshots.py` recadre uniquement 120 px haut/bas (pas d'overlay promotionnel).
- **Constat** : la première vignette Play Store montre l'état le plus pauvre du jeu (capital 10, aucune entreprise achetée) au lieu d'une scène plus vivante (manager, bâtiments, paliers, Power Core).
- **Impact joueur / produit** : taux de clic/installation moins élevé sur la fiche Play Store.
- **Correctif proposé** : capturer `01-empire.png` après un état de démonstration représentatif (sans truquer les chiffres ; via un seed debug assumé ou une session de jeu réelle) ou ajouter une capture supplémentaire montrant une ère avancée ; mettre à jour le manifeste.
- **Effort** : M
- **Vérification après correctif** : nouvelle capture Store lisible + validation `prepare_phone_screenshots.py` → `PLAY_PHONE_SCREENSHOTS_FORMAT_PASS=5`.

### AUD-STORE-03 — Signature de production et IDs AdMob manquants
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : sortie preflight `NEEDS_ACTION production_signing_and_ad_ids_configured` et `MISSING_SECRET_NAMES=ADMOB_...WORD` ; rapport non suivi généré `marketing/play-store-assets/play-release-preflight.json` (ne pas committer sans décision).
- **Constat** : le build debug/CI ne prouve pas un AAB release signé ni un fonctionnement publicitaire/consentement en production.
- **Impact joueur / produit** : blocage de publication Play Store et risque de crash/consentement sur build release.
- **Correctif proposé** : configurer les secrets de signature et IDs AdMob dans les réglages GitHub, produire un AAB release signé et installer sur appareil via piste interne.
- **Effort** : M
- **Vérification après correctif** : preflight sans `NEEDS_ACTION` ; AAB signé installé et lancé sur piste interne.

### AUD-STORE-04 — Boucle virale limitée au partage texte et à la note
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `SettingsUi.kt` (COMMUNAUTÉ), `ViralUi.kt` (`EmpirePanel` + `ACTION_SEND`), `ViralSystems.kt` ; aucune génération d'image de partage, aucun système de parrainage/code ami, aucune preuve sociale intégrée.
- **Constat** : les mécaniques virales sont propres mais basiques ; le partage ne produit pas de carte visuelle attrayante pour les réseaux.
- **Impact joueur / produit** : potentiel de bouche-à-oreille sous-exploité pour un jeu mobile visuel.
- **Correctif proposé** : ajouter un partage d'image/carte de résultat (jalons, empire) avec `FileProvider`/partage bitmap, et un léger bénéfice de parrainage sans monnaie payante ; mesurer les partages.
- **Effort** : L
- **Vérification après correctif** : test de partage image sur appareil + événement analytics de partage.

### AUD-STORE-05 — Workflow de captures et préflight utilisent des actions non épinglées
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `.github/workflows/play-phone-screenshots.yml` utilise `actions/checkout@v4` et `actions/setup-python@v5` (tags mutables), contrairement à `android-emulator-smoke.yml` qui épingle des SHA (`actions/checkout@3d3c...`, `gradle/actions/setup-gradle@9c97...`).
- **Constat** : chaîne d'approvisionnement moins reproductible sur le workflow qui écrit directement dans `main` et pousse des captures.
- **Impact joueur / produit** : risque de rupture/compromission de workflow ; pas un défaut visible joueur.
- **Correctif proposé** : épingler les actions par SHA comme les autres workflows.
- **Effort** : S
- **Vérification après correctif** : `grep -n 'uses:' .github/workflows/play-phone-screenshots.yml` → toutes les actions avec SHA de 40 hex.

## Points vérifiés sans finding bloquant

- Les descriptions FR/EN respectent les limites (preflight PASS).
- L'icône 512 et la feature 1024×500 sont aux bonnes dimensions et formats.
- Le workflow de captures recadre seulement 120 px en haut/bas et refuse les captures non opaques ; il ne retouche pas les pixels de jeu.
- Les captures sont bien des captures réelles d'émulateur, pas des renders synthétiques, mais elles restent issues d'un build debug.

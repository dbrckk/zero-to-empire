# 06 — Qualité technique, performance et risques

## Validation locale exécutée

Commande :
```bash
source /opt/data/tools/android-build/env.sh
gradle --console=plain :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
Résultat (2026-12-23, journal `/opt/data/cache/scratch/audit-gradle.txt`) :
- `BUILD SUCCESSFUL in 2m 10s`
- `GRADLE_EXIT=0`
- 53 tâches, 15 exécutées ; rapport lint : `app/build/reports/lint-results-debug.html`
- 30+ fichiers de tests existants dans `app/src/test/java/com/zerotoempire/game/` ; aucun test ajouté (règle `AGENTS.md`).

## CI / émulateur

- Dernier run complet de référence : `Android Emulator Smoke` **`51211687749`** — `success`, head `a1715ca5`, job smoke 11 min 2 s, artefact `android-emulator-smoke-evidence`.
- Run précédent de référence : **`51208555116`** — `success`, head `2407958d`, durée 11 min 21 s (captures comparées pour vérifier le fix de hauteur de scène).
- Le workflow `android-emulator-smoke.yml` construit l'APK debug, active KVM, lance un émulateur API 35 `pixel_6`, exécute `tools/android/emulator_functional_smoke.sh`, puis upload l'artefact même en cas d'échec (`if: always()`).
- Le smoke valide : onboarding, onglets, Power Core tap, achat, manager hire, auto-invest, Settings (musique, export), offline, boutique/restauration, persistance après force-stop, Character Review, ère 2, orbe doré, absence d'ANR/fatal.
- L'émulateur est lancé avec `-noaudio -no-window -gpu swiftshader_indirect -no-snapshot` : ce n'est pas une mesure de performance appareil réel.

## Performance observée (à interpréter avec prudence)

`/opt/data/cache/scratch/audit-emulator-51208555116/performance-summary.json` :
```json
{
  "frame_duration_definition": "FrameCompleted - IntendedVsync, ms",
  "frame_timings": {
    "frames": 56,
    "p50_ms": 264.1,
    "p90_ms": 475.84,
    "p95_ms": 487.63,
    "over_16_67ms": 56,
    "over_16_67ms_pct": 100.0,
    "sample_quality": "limited_under_60_frames",
    "status": "ok"
  },
  "memory": { "total_pss_kb": 220911 },
  "source": "android-emulator-api35-debug-observational",
  "limitations": "Emulator timing is not device FPS; different hardware/builds cannot be compared directly."
}
```
- 56 frames seulement, échantillon limité ; le renderer logiciel explique en partie les temps élevés.
- PSS mesuré : 220 911 Ko (~216 Mo) sur l'émulateur debug.

## Findings

### AUD-TECH-01 — Aucune mesure de performance sur appareil réel
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `performance-summary.json` ci-dessus (`android-emulator-api35-debug-observational`, 56 frames, p50 264 ms, p90 476 ms) ; aucun benchmark/FPS device dans le dépôt.
- **Constat** : les temps d'image de l'émulateur software ne sont pas représentatifs ; aucune preuve de fluidité 60/90/120 Hz sur téléphone réel ni de coût des nombreuses animations procédurales (shimmer, `rememberInfiniteTransition`, particules endgame, ambiance).
- **Impact joueur / produit** : risque de chauffe, de saccades ou de chute de batterie sur terminaux moyens.
- **Correctif proposé** : profiler sur appareil physique avec Android Studio/Perfetto, mesurer les onglets Empire/Endgame, achats, orbe et transitions ; ajouter un budget de particules/animations si nécessaire.
- **Effort** : M
- **Vérification après correctif** : rapport de frame times p90 et consommation sur appareil réel, avant/après.

### AUD-TECH-02 — 84 avertissements lint, dont ressources inutilisées et accès ressources localisés
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : catégories du rapport `app/build/reports/lint-results-debug.html` (aucune erreur bloquante, lint PASS) : `LocalContextResourcesRead 23`, `UnusedResources 14`, `VectorRaster 10`, `PluralsCandidate 9`, `GradleDependency 8`, `UseKtx 5`, `ConfigurationScreenWidthHeight 3`, `AutoboxingStateCreation 3`, `PrivateResource 2`, `AppBundleLocaleChanges 1`, `NewerVersionAvailable 1`, `ModifierParameter 1`, `ExportedReceiver 1`, `ObsoleteSdkInt 1`, `IconDuplicates 1`, `ButtonCase 1`.
- **Constat** : le build est vert mais la dette lint est notable ; `UnusedResources` recoupe l'inventaire (AUD-GFX-01/AUD-GFX-06), `PluralsCandidate` signale des chaînes potentiellement mal pluralisées, `LocalContextResourcesRead` des lectures de ressources dans des contextes non appropriés.
- **Impact joueur / produit** : risque de traductions tronquées, ressources mortes, dette de maintenance.
- **Correctif proposé** : trier par catégorie, corriger d'abord `PluralsCandidate` (risque FR/EN), `UnusedResources` et `ExportedReceiver` (sécurité) ; documenter les `GradleDependency` en attente de mise à jour.
- **Effort** : M
- **Vérification après correctif** : `gradle :app:lintDebug` + comptage des catégories en baisse ; aucune nouvelle erreur.

### AUD-TECH-03 — Aucun build release signé ni installation AAB vérifiée
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `marketing/play-store-assets/screenshots/screenshots-manifest.json` → `"signed_aab_installation_verified": false` ; preflight `NEEDS_ACTION production_signing_and_ad_ids_configured` ; validation locale/CI = debug uniquement.
- **Constat** : le comportement release (R8/minification éventuelle, signature, consentement publicitaire, Billing, resources shrink) n'est pas testé.
- **Impact joueur / produit** : risque de crash ou de fonctionnalité manquante uniquement en production.
- **Correctif proposé** : générer un AAB release signé en CI avec secrets, vérifier l'installation sur appareil/piste interne et rejouer le smoke critique.
- **Effort** : M
- **Vérification après correctif** : AAB installé, lancement, onboarding, achat test, offline, aucune erreur logcat.

### AUD-TECH-04 — Dépendances de workflow non uniformément épinglées
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `android-emulator-smoke.yml` épingle `actions/checkout` et `gradle/actions/setup-gradle` par SHA, mais `play-phone-screenshots.yml`, `android.yml`, `play-store-artwork.yml` utilisent des tags (`actions/checkout@v4`, `actions/setup-python@v5`) — voir AUD-STORE-05 pour le workflow captures.
- **Constat** : surface d'approvisionnement hétérogène ; les workflows qui écrivent dans `main`/publient des artefacts méritent le même niveau d'épinglage.
- **Impact joueur / produit** : risque de CI cassée ou compromise, pas un défaut joueur direct.
- **Correctif proposé** : épingler toutes les actions par SHA de commit, mettre à jour via Dependabot/Renovate si souhaité.
- **Effort** : S
- **Vérification après correctif** : `grep -RIn 'uses:' .github/workflows/*.yml` → aucune action tierce en tag mutable pour les workflows critiques.

### AUD-TECH-05 — Émulateur sans audio et sans GPU réel : angles morts de validation
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : options `-no-window -gpu swiftshader_indirect -no-snapshot -noaudio` dans `android-emulator-smoke.yml` ; artefacts uniquement PNG/XML/JSON.
- **Constat** : le pipeline prouve la stabilité fonctionnelle et l'absence de crash, mais pas la qualité sonore, la fluidité réelle, le rendu d'icône launcher, ni le rendu sur GPU constructeur.
- **Impact joueur / produit** : risques de mauvaise première impression (audio absent/cassé, saccades) non détectés.
- **Correctif proposé** : ajouter une passe manuelle sur appareil réel avant chaque release et, si possible, un device farm cloud avec capture vidéo.
- **Effort** : M
- **Vérification après correctif** : checklist release signée avec captures/vidéos appareil réel.

## Risques et questions ouvertes

- Le run `51211687749` (carte Managers) est `success` ; la capture `02-managers.png` a été revue (7.5/10, grand vide résiduel sous la carte de briefing).
- Les secrets de signature/AdMob ne sont pas disponibles dans l'environnement ; ne jamais afficher ni committer leurs valeurs.
- `gradle.properties` reste modifié localement par l'environnement de build ; ne pas le stager.
- Les tests unitaires existants ne remplacent pas une validation appareil ; aucune conclusion de qualité visuelle/audio ne doit être tirée uniquement de `BUILD SUCCESSFUL`.

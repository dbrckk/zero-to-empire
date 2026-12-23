# 01 — Gameplay, économie, progression

## Sources inspectées

- `app/src/main/java/com/zerotoempire/game/GameViewModel.kt`
- `app/src/main/java/com/zerotoempire/game/GameEngine.kt`
- `app/src/main/java/com/zerotoempire/game/GameEconomy.kt`
- `app/src/main/java/com/zerotoempire/game/EconomyMath.kt`
- `app/src/main/java/com/zerotoempire/game/OfflineProgress.kt`
- `app/src/main/java/com/zerotoempire/game/GameRepository.kt`
- `app/src/main/java/com/zerotoempire/game/SaveTransfer.kt`
- `app/src/main/java/com/zerotoempire/game/ProgressionSystems.kt`
- `app/src/main/java/com/zerotoempire/game/LateGame.kt`, `UpgradeProgression.kt`, `DynastyProgression.kt`, `EndgameProgression.kt`, `ContentUnlocks.kt`, `Managers.kt`, `Challenges.kt`
- `app/src/main/java/com/zerotoempire/game/PlayBillingGateway.kt`, `BillingFailurePolicy.kt`, `PrivacyConsentManager.kt`, `PrivacyPolicy.kt`, `GrowthRuntime.kt`
- Tests existants : `app/src/test/java/com/zerotoempire/game/*.kt` (30+ fichiers, dont `EconomyTest`, `NumericStabilityTest`, `PrestigeResetTest`, `OfflineAutomationTest`, `OfflineProgressLifecycleTest`, `PurchaseRecoveryTest`, `LongCampaignInvariantTest`).

## Boucle de jeu observée

- Tick de production : boucle `delay(250L)` dans `GameViewModel.kt` (init) ; calcul `gain = EconomyMath.finite(incomePerSecond * elapsedSeconds)`, ajout via `EconomyMath.safeAdd`, puis `checkEraUnlock(updated)` et `autoInvest()`.
- Auto-investissement : `GameViewModel.kt:400` — actif si managers embauchés et réglage `autoInvestEnabled` ; réserve le coût du prochain business non possédé, exige `budget >= 2 × cost`, achète le niveau suivant des business des managers embauchés, et s'arrête si `nextMilestone == level + 1`.
- Offline : `OfflineProgress.kt:12-48` — plafond `8 h + upgrade offline` (maximum 8 rangs), intégration par segments aux minuits locaux et expiration de boost, multiplicateur `boost × event × 0.75` sur `automatedBaseIncomePerSecond`.
- Sauvegarde : DataStore `zero_empire_save_v2`, debounce 350 ms, sauvegarde périodique 30 s, `exportSave()`/`importSave()` via `SaveTransfer`.
- Prestige/ascension : `GameViewModel.prestige()` remet l'état via `Progression.prestigeReset`, incrémente `prestigeCount`, conserve les méta-progressions prévues et déclenche une célébration.
- Objectifs : missions, achievements, défis hebdomadaires et daily drop avec réclamations unitaires et `claimAllMissions()`/`claimAllAchievements()`/`claimAllChallenges()`.
- Orbe doré : boucle asynchrone 46–70 s, expiration 14 s, récompenses cash/boost/gems.
- Économie : coûts géométriques via `EconomyMath.growthCost`/`geometricCost`, garde `finite()` ; achat en masse via `BulkPurchase.quote` / `buyBulk`.

## Vérifié sans anomalie bloquante

- `gradle :app:testDebugUnitTest` → `BUILD SUCCESSFUL` (cycle complet `testDebugUnitTest :app:lintDebug :app:assembleDebug`, 2 min 10 s).
- Aucun NaN/overflow non gardé détecté dans les chemins relus : `EconomyMath.finite`, `safeAdd`, `coerceAtLeast`, plafonds `Int.MAX_VALUE`/`Long.MAX_VALUE` présents.
- Le smoke fonctionnel GitHub Actions `51208555116` valide onboarding, achat, Power Core tap, manager hire, auto-invest, offline, sauvegarde/restart, boutique, orbe doré, Character Review et absence de crash/ANR.
- `autoInvest()` est intentionnellement conservateur ; le libellé et la carte de briefing Managers (commit `6420a4a7`) l'expliquent à l'utilisateur.

## Findings

### AUD-GAME-01 — Équilibrage et pacing long non mesurés sur session réelle
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : tests unitaires et smoke debug uniquement ; `GameViewModel.kt:400-427`, `OfflineProgress.kt:20-43` ; aucun run de plusieurs heures ni télémétrie de rétention/écarts de progression dans le dépôt.
- **Constat** : les formules sont gardées et testées unitairement, mais aucun playtest long instrumenté ne mesure le temps par ère, le moment d'ascension, l'effet de l'auto-invest sur la trésorerie ou le plafond offline.
- **Impact joueur / produit** : risque de mur de progression, de trivialisation par l'auto-invest ou de pacing inadapté sur appareil réel sans preuve quantitative.
- **Correctif proposé** : après publication interne, instrumenter les jalons (temps par ère, premier manager, première ascension, offline réclamé) et rejouer une session longue ; ne pas modifier l'équilibrage avant ces mesures.
- **Effort** : M
- **Vérification après correctif** : rapport de session ≥ 2 h ou event telemetry avec jalons horodatés.

### AUD-GAME-02 — `claimAllChallenges()` écrase la célébration intermédiaire
- **Sévérité** : P3
- **Confiance** : moyenne
- **Preuve** : `GameViewModel.kt:273-279` — `claimAllChallenges()` boucle sur `claimChallenge(id)` qui assigne `_celebration.value = MajorCelebration("CHALLENGE COMPLETE", ...)` à chaque itération ; seule la dernière reste visible.
- **Constat** : toutes les gemmes sont créditées, mais une seule célébration est affichée pour N défis réclamés en lot ; le son/haptique peut être déclenché pour chaque appel.
- **Impact joueur / produit** : feedback moins satisfaisant et possiblement surprenant lors d'une réclamation groupée de plusieurs défis.
- **Correctif proposé** : agréger le total de gemmes et n'afficher qu'une célébration « N défis réclamés » après la boucle, ou documenter le comportement dans le backlog UX.
- **Effort** : S
- **Vérification après correctif** : test manuel/émulateur : `claimAllChallenges()` avec 2 défis prêts → une seule célébration listant le total.

### AUD-GAME-03 — Pas de test réel du parcours d'achat Play Billing
- **Sévérité** : P2
- **Confiance** : haute
- **Preuve** : `PlayBillingGateway.kt` + tests JVM `PurchaseRecoveryTest` / `BillingFailurePolicyTest` ; preflight `NEEDS_ACTION production_signing_and_ad_ids_configured` ; aucun compte de test Play Console dans le dépôt.
- **Constat** : les états de restauration/échec sont modélisés et testés unitairement, mais aucune transaction réelle ou licence test n'est prouvée dans l'artefact CI.
- **Impact joueur / produit** : risque de régression de paiement/restauration en production non détectable par les tests actuels.
- **Correctif proposé** : configurer les identifiants de test Play Billing et exécuter un scénario licence test sur piste interne.
- **Effort** : M
- **Vérification après correctif** : capture Play Console/écran de succès + log de restauration avec produit possédé.

### AUD-GAME-04 — Sessions de jeu et rétention non instrumentées
- **Sévérité** : P3
- **Confiance** : haute
- **Preuve** : `GrowthRuntime.kt` / `GrowthTelemetry.kt` n'envoient que des événements de démarrage locaux/externes selon configuration ; aucun tableau de bord de rétention dans le dépôt.
- **Constat** : la télémétrie de croissance existe mais aucune analyse de rétention D1/D7, de conversion ou de complétion d'onboarding n'est fournie.
- **Impact joueur / produit** : impossible d'optimiser la viralité sur des données réelles.
- **Correctif proposé** : définir un petit jeu d'événements et un tableau de bord avant le lancement, dans le respect de la politique de confidentialité.
- **Effort** : M
- **Vérification après correctif** : événements visibles dans l'outil d'analytics avec test de bout en bout.

## Points à surveiller (sans finding bloquant)

- `autoInvest()` peut augmenter le niveau d'un business juste après une embauche ; les captures et tests doivent accepter `LV >= 1` et non `LV 1` (smoke mis à jour dans `tools/android/emulator_functional_smoke.sh`, run `51208555116` vert).
- Le plafond offline de base de 8 h est doublé par le rang `offline` (max 8 rangs) ; à vérifier dans le playtest long.
- `claimAllMissions()`/`claimAllAchievements()` ne déclenchent pas de célébration dédiée ; le son de récompense suffit probablement, à confirmer en jeu.

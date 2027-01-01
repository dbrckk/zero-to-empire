#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
lib="${GRADLE_HOME:?Set GRADLE_HOME to Gradle 8.13}/lib"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
cd "$root/app/src/main/java/com/zerotoempire/game"
stdlib="$lib/kotlin-stdlib-2.0.21.jar"
java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -classpath "$stdlib" -d "$out/pace.jar" \
    {GameEngine,ContentUnlocks,GameEconomy,BulkPurchase,EconomyMath,Managers,OfflineProgress,LiveOps,Retention,ProgressionSystems,LateGame,DynastyProgression,IdentitySystems,EndgameProgression,Campaign,Challenges,Journey,Investments,ObjectiveEngine}.kt \
    "$root/tools/android/CampaignPacing.kt"
java -Duser.timezone=UTC -Xmx512m -cp "$out/pace.jar:$stdlib" com.zerotoempire.game.CampaignPacingKt "$@"

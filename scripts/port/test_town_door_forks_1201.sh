#!/usr/bin/env bash
# Exact Sheppherd Valley v0.2 renderer pair: contracts and real Mixin application, no client.
set -euo pipefail
cd "$(dirname "$0")/../.."
TASK_DOOR_CLASSES="${PORT_MAIN_CLASSES:-build/classes/java/main}"
TASK_DOOR_JDK="${JAVA17_HOME:-${JAVA_HOME:-}}"
JAVAC_CMD=javac
JAVA_CMD=java
if [ -n "$TASK_DOOR_JDK" ]; then
    JAVAC_CMD="$TASK_DOOR_JDK/bin/javac"
    JAVA_CMD="$TASK_DOOR_JDK/bin/java"
fi
if [ ! -f build/port-classpath.txt ] || [ ! -f "$TASK_DOOR_CLASSES/com/stardew/craft/StardewCraft.class" ]; then
    echo "Run ./gradlew classes printCompileClasspath first." >&2
    exit 1
fi
CACHE=build/port-town-door-renderers
mkdir -p "$CACHE"
fetch() {
    local name="$1" checksum="$2" url="$3"
    if [ ! -f "$CACHE/$name" ]; then
        curl --fail --location --retry 2 "$url" --output "$CACHE/$name"
    fi
    local actual
    actual="$(shasum -a 256 "$CACHE/$name")"
    if [ "${actual%% *}" != "$checksum" ]; then
        echo "Checksum mismatch: $name (remove only this cached jar and retry)." >&2
        exit 1
    fi
}
fetch emberlens-9491651.jar 6af84e9ae694f51181c3796c1c01560e717c32825fc2f63fb463515399f444c5 'https://cursemaven.com/curse/maven/emberlens-1688083/9491651/emberlens-1688083-9491651.jar'
fetch emberbium-9491632.jar 6141d1c00118e219aebc3b89ae03f3215289abaa57a5ac8b50b7141a13831a6a 'https://cursemaven.com/curse/maven/emberbium-1679656/9491632/emberbium-1679656-9491632.jar'
OUT="$(mktemp -d build/port-town-door-forks.XXXXXX)"
trap 'rm -rf "$OUT"' EXIT
CP="$TASK_DOOR_CLASSES:$CACHE/emberbium-9491632.jar:$CACHE/emberlens-9491651.jar:$(<build/port-classpath.txt)"
"$JAVAC_CMD" --release 17 -proc:none -encoding UTF-8 -cp "$CP" -d "$OUT" scripts/port/checks/OptionalIntegrationCheck.java
"$JAVA_CMD" -cp "$OUT:$CP" OptionalIntegrationCheck town-door
bash scripts/port/test_mixin_application_1201.sh town-door

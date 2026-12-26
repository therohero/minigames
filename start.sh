#!/bin/sh
# Builds the panel when needed, then opens it.
cd "$(dirname "$0")" || exit 1
JAR=panel/build/libs/MinigamesPanel.jar
V=$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)
if [ "${V:-0}" -lt 25 ]; then echo "Java 25 or newer is required (found: ${V:-none})."; exit 1; fi
if [ ! -f "$JAR" ] || [ -n "$(find plugin/src panel/src plugin/build.gradle.kts panel/build.gradle.kts -newer "$JAR" 2>/dev/null | head -1)" ]; then
  echo "Building..."
  ./gradlew -q :panel:jar && touch "$JAR" || exit 1
fi
exec java -Dminigames.home="$PWD" -jar "$JAR"

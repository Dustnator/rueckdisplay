#!/bin/bash
# Tests der Ablauflogik auf dem PC, nach build.sh ausfuehren.
set -e
cd "$(dirname "$0")"
J=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir "$T/c" "$T/Mein Ordner #1"
javac -nowarn -encoding UTF-8 -cp "out/classes:$J" -d "$T/c" test/*.java
for t in BrainTest DimTest Pick MediaTest CardTest InkTest FontTest LangTest; do
  java -cp "$T/c:out/classes:$J" de.rueckdisplay.app.$t "$T" > "$T/log" || { cat "$T/log"; exit 1; }
  if grep FEHLER "$T/log"; then exit 1; fi
  echo "$t: $(grep -c '^ok' "$T/log") ok"
done

#!/bin/bash
# Baut Rueckdisplay.apk ohne Gradle. Pakete (Debian/Ubuntu) stehen in der README.
# "./build.sh musik" baut zusaetzlich Musikkarte und Hinweise ein (Rueckdisplay_Musik.apk). Dafuer muss die App
# Mitteilungen lesen duerfen, und solche APKs blockiert Google Play Protect oft beim Installieren.
set -e
cd "$(dirname "$0")"
J=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
KEY=${KEY_FILE:-key.jks}
[ -f "$J" ] || { echo "android.jar fehlt: $J"; exit 1; }
# Das Passwort kommt aus KEY_PASS oder key.pass, nie aus diesem Skript.
if [ -z "$KEY_PASS" ] && [ -f key.pass ]; then KEY_PASS=$(cat key.pass); fi
if [ ! -f "$KEY" ]; then
  echo "Kein Schluessel vorhanden, erzeuge einen neuen (passt nicht zu Updates der Original-APK)."
  if [ -z "$KEY_PASS" ]; then KEY_PASS=$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n'); (umask 077; echo "$KEY_PASS" > key.pass); fi
  export KEY_PASS
  keytool -genkeypair -keystore "$KEY" -storepass:env KEY_PASS -keypass:env KEY_PASS -alias k -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Rueckdisplay"
fi
[ -n "$KEY_PASS" ] || { echo "Passwort fehlt: KEY_PASS setzen oder key.pass anlegen"; exit 1; }
export KEY_PASS
rm -rf out gen && mkdir -p out/classes out/stubs gen
APK=Rueckdisplay.apk
if [ "$1" = musik ]; then APK=Rueckdisplay_Musik.apk; cp AndroidManifest.xml out/; else sed '/<!-- Musik/,/<!-- \/Musik -->/d' AndroidManifest.xml > out/AndroidManifest.xml; fi
for f in aidl/moe/shizuku/server/*.aidl; do aidl -paidl/framework.aidl -Iaidl -ogen "$f"; done
aapt package -f -m -J gen -M out/AndroidManifest.xml -S res -A assets -I "$J" -0 arsc -F out/base.apk
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$J" -d out/stubs $(find stubs -name '*.java')
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$J" -cp out/stubs -d out/classes $(find src gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=29 --output=out/classes.dex out/classes
(cd out && zip -q base.apk classes.dex)
zipalign -f -p 4 out/base.apk out/aligned.apk
apksigner sign --ks "$KEY" --ks-pass env:KEY_PASS --min-sdk-version 29 --v2-signing-enabled true --v3-signing-enabled true --out $APK out/aligned.apk
apksigner verify --min-sdk-version 29 $APK
ls -la $APK

#!/bin/sh
# Ubuntu: apt-get install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -eu
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build && mkdir -p build/classes build/gen
aapt package -f -m -M AndroidManifest.xml -S res -I "$JAR" -J build/gen
javac -nowarn -source 8 -target 8 -classpath "$JAR" -d build/classes src/de/flowwer/uebersicht/*.java build/gen/de/flowwer/uebersicht/R.java
dalvik-exchange --dex --min-sdk-version=24 --output=build/classes.dex build/classes
aapt package -f -0 arsc -M AndroidManifest.xml -S res -A assets -I "$JAR" -F build/unsigned.apk
(cd build && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f -p 4 build/unsigned.apk build/aligned.apk
KS=${KEYSTORE:-release.keystore}
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Beleg-Uebersicht
apksigner sign --ks "$KS" --ks-pass pass:android --out build/beleg-uebersicht.apk build/aligned.apk
apksigner verify build/beleg-uebersicht.apk

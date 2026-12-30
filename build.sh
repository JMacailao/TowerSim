#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-$HOME/android}
tools="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-35/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p build "$out/classes"
"$tools/aapt2" compile --dir res -o "$out/resources.zip"
"$tools/aapt2" link -I "$android" --manifest AndroidManifest.xml -o "$out/app.apk" "$out/resources.zip"
javac --release 8 -cp "$android" -d "$out/classes" src/*.java
"$tools/d8" --min-api 23 --lib "$android" --output "$out" "$out"/classes/com/jmacailao/towersim/*.class
zip -qj "$out/app.apk" "$out/classes.dex"
"$tools/zipalign" -f 4 "$out/app.apk" "$out/aligned.apk"

# Generate a local development key once so subsequent installs can upgrade in place.
key=build/debug.jks
if [[ ! -f "$key" ]]; then
    keytool -genkeypair -keystore "$key" -storepass android -keypass android \
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug"
fi
"$tools/apksigner" sign --ks "$key" --ks-pass pass:android --out build/TowerSim.apk "$out/aligned.apk"
"$tools/apksigner" verify --verbose build/TowerSim.apk

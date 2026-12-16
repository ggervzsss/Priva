#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}
export PATH="$sdk/build-tools/36.0.0:$PATH"
jar="$sdk/platforms/android-36/android.jar"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
javac --release 17 -classpath "$jar" -d "$work" Login.java
d8 --lib "$jar" --min-api 36 --output "$work" "$work"/app/priva/testlogin/*.class
aapt2 link -I "$jar" --manifest AndroidManifest.xml -o "$work/client.apk"
(cd "$work" && zip -q client.apk classes.dex)
apksigner sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --out "${1:?Specify output APK path}" "$work/client.apk"

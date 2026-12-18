#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Build a separate instrumentation APK. Nothing here is included in the IME.
set -eu
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}
android="$sdk/platforms/android-34/android.jar"
export PATH="$sdk/build-tools/${BUILD_TOOLS:-36.0.0}:$PATH"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir "$out/classes"
javac --release 11 -cp "$android" -d "$out/classes" src/*.java
jar cf "$out/lab.jar" -C "$out/classes" .
d8 --min-api 30 --lib "$android" --output "$out" "$out/lab.jar"
aapt2 link -I "$android" --manifest AndroidManifest.xml -o "$out/test.apk"
(cd "$out" && zip -q test.apk classes.dex)
zipalign -f 4 "$out/test.apk" "$out/lab.apk"
# Ephemeral certificate. Install on a disposable emulator only.
keytool -genkeypair -keyalg RSA -keystore "$out/test.p12" -storepass android \
    -dname 'CN=Local Keyboard Test' -alias lab -validity 30 >/dev/null
apksigner sign --ks "$out/test.p12" --ks-pass pass:android --out lab.apk "$out/lab.apk"
# Install these two synthetic recipients only on the throwaway integration-test guest.
mkdir -p out
aapt2 compile --dir res -o "$out/resources.zip"
for recipient in chat writer; do
    if [[ "$recipient" == chat ]]; then cp fixtures.xml "$out/AndroidManifest.xml"
    else
        sed -e 's/\.lab.chat"/.lab.writer"/' -e '/<activity .*Processor/,/<\/activity>/d' \
            -e '/<service /,/<\/service>/d' fixtures.xml >"$out/AndroidManifest.xml"
    fi
    aapt2 link -I "$android" --manifest "$out/AndroidManifest.xml" "$out/resources.zip" -o "$out/$recipient.apk"
    (cd "$out" && zip -q "$recipient.apk" classes.dex)
    zipalign -f 4 "$out/$recipient.apk" "$out/aligned.apk"
    apksigner sign --ks "$out/test.p12" --ks-pass pass:android --out "out/$recipient.apk" "$out/aligned.apk"
done

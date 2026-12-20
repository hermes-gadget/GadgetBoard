#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Build only the local provider, using the AndroidX library from the app build.
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}
android="$sdk/platforms/android-34/android.jar"
export PATH="$sdk/build-tools/${BUILD_TOOLS:-36.0.0}:$PATH"
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" ../out
unzip -p "$cache"/androidx.autofill/autofill/1.3.0/*/autofill-1.3.0.aar classes.jar > "$work/inline.jar"
javac --release 11 -cp "$android:$work/inline.jar" -d "$work/classes" Vault.java
jar cf "$work/fixture.jar" -C "$work/classes" .
d8 --min-api 30 --lib "$android" --output "$work" "$work/fixture.jar" "$work/inline.jar"
aapt2 compile --dir res -o "$work/res.zip"
aapt2 link -I "$android" --manifest AndroidManifest.xml "$work/res.zip" -o "$work/provider.apk"
(cd "$work" && zip -q provider.apk classes.dex)
zipalign -f 4 "$work/provider.apk" "$work/aligned.apk"
keytool -genkeypair -keyalg RSA -keystore "$work/test.p12" -storepass android \
    -dname 'CN=Local Autofill Test' -alias lab -validity 30 >/dev/null
apksigner sign --ks "$work/test.p12" --ks-pass pass:android --out ../out/vault.apk "$work/aligned.apk"

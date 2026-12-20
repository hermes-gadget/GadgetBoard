#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Disposable GitHub runner only. Never change the selected keyboard of a local device.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_ENVIRONMENT:-}" == github-hosted ]] || exit 2
cd "$(dirname "$0")"
mkdir -p out/device
export ANDROID_SERIAL=emulator-5556
export ANDROID_AVD_HOME="$RUNNER_TEMP/keyboard-avds"
mkdir -p "$ANDROID_AVD_HOME"
trap 'echo "Device setup failed on line $LINENO"; tail -30 out/device/boot.log 2>/dev/null || true' ERR
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/36.0.0:$PATH"
candidate="$RUNNER_TEMP/keyboard.apk"
if [[ ! -f "$candidate" ]]; then
    find ../../app/build -name '*.apk' -print
    mapfile -t apks < <(find ../../app/build -type f -iname '*nouserlib*.apk' -print)
    [[ ${#apks[@]} == 1 ]]
    cp "${apks[0]}" "$candidate"
fi
aapt dump badging "$candidate" >out/device/manifest.txt
grep "^package: name='helium314.keyboard.personal'" out/device/manifest.txt
keytool -genkeypair -keyalg RSA -keystore "$RUNNER_TEMP/candidate.p12" -storepass android \
  -dname 'CN=Disposable emulator build' -alias lab -validity 1 >/dev/null
apksigner sign --ks "$RUNNER_TEMP/candidate.p12" --ks-pass pass:android --out "$RUNNER_TEMP/new.apk" "$candidate"
image="system-images;android-34;google_apis;x86_64"
sdkmanager --install emulator "build-tools;36.0.0" "platforms;android-34" "$image" >/dev/null
echo no | avdmanager create avd -n typing -k "$image" -d pixel_5 -p "$ANDROID_AVD_HOME/typing.avd"
sed -i 's/^hw.keyboard =.*/hw.keyboard = no/' "$ANDROID_AVD_HOME/typing.avd/config.ini"
emulator -list-avds
if [[ ! -w /dev/kvm ]]; then
    sudo chgrp "$(id -gn)" /dev/kvm
    sudo chmod g+rw /dev/kvm
fi
adb start-server
emulator @typing -port 5556 -no-window -no-boot-anim -no-audio -no-snapshot -gpu swiftshader_indirect \
    -memory 2048 -cores 2 -feature -Vulkan -prop persist.sys.locale=en-GB >out/device/boot.log 2>&1 &
pid=$!
function clean_test_device {
    adb -s emulator-5556 logcat -b crash -d >out/device/crash.log || true
    adb -s emulator-5556 emu kill || true
}
trap clean_test_device EXIT
for i in {1..100}; do
    if ! kill -0 "$pid"; then tail -30 out/device/boot.log; exit 1; fi
    if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
[[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
# The image ignores -prop for non-qemu properties. Apply locale before opening any IME.
language=${LAB_LOCALE:-en-GB}
if [[ $language == en-GB ]]; then
    adb root
    adb wait-for-device
    adb shell settings put system system_locales en-GB
    adb shell setprop persist.sys.locale en-GB
    adb reboot
    adb wait-for-device
    for i in {1..90}; do
        if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then break; fi
        sleep 2
    done
    adb unroot
    adb wait-for-device
fi
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put system screen_off_timeout 1800000
adb shell svc wifi disable
adb shell svc data disable
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell cmd uimode night no
adb shell wm size 585x1266
adb shell wm density 240
adb shell am get-config | tee out/device/config.txt
adb shell ime list -s
bash build.sh
bash autofill/build.sh
adb install --no-incremental out/vault.apk
pkg=helium314.keyboard.personal
component=$pkg/helium314.keyboard.latin.LatinIME
function screenshot {
    sleep 2
    adb exec-out screencap -p >"out/device/$1.png"
}
function select_keyboard {
    for i in {1..20}; do
        if adb shell ime list -a -s | tr -d '\r' | grep -Fxq "$1"; then break; fi
        sleep 1
    done
    adb shell ime enable "$1"
    adb shell ime set "$1"
    sleep 2
    [[ "$(adb shell settings get secure default_input_method | tr -d '\r')" == "$1" ]]
}
function compare {
    select_keyboard "$2" || return 1
    adb shell dumpsys package "${2%/*}" | grep 'versionName=' | head -1
    sleep 2
    timeout 180 python3 lab.py smoke --locale "$language" --ime "${2%/*}" --install --output "out/device/$1.jsonl" &
    local job=$!
    sleep 4
    screenshot "$1"
    wait "$job"
}
function install_tag {
    curl --fail --location --retry 3 -o "$RUNNER_TEMP/base.apk" \
        https://github.com/hermes-gadget/GadgetBoard/releases/download/v5.1.4/GadgetBoard-5.1.4.apk
    echo "479b6e812085620cc8917fca9c2612d2457f3537c2ebc1a681ca4b5fb360c030  $RUNNER_TEMP/base.apk" | sha256sum --check
    adb install --no-incremental "$RUNNER_TEMP/base.apk"
    adb shell am start -W -n "$pkg/helium314.keyboard.settings.SettingsActivity"
}
function gboard_component {
    adb shell ime list -s | tr -d '\r' | grep '^com.google.android.inputmethod.latin/' | head -1
}
if [[ "${COMPARE_KEYBOARDS:-false}" == true ]]; then
    install_tag
    compare tagged "$component" || echo "::warning::Tagged keyboard did not complete"
    adb uninstall "$pkg"
    gboard=$(gboard_component || true)
    if [[ -n "$gboard" ]]; then compare gboard "$gboard" || echo "::warning::Gboard did not complete"; fi
fi
adb install --no-incremental "$RUNNER_TEMP/new.apk"
adb shell am start -W -n "$pkg/helium314.keyboard.settings.SettingsActivity"
screenshot setup
status=0
compare candidate "$component" || status=$?
adb shell am start -W -n "$pkg/helium314.keyboard.settings.SettingsActivity"
screenshot settings
adb shell cmd uimode night yes
screenshot settings-dark
adb shell cmd uimode night no
python3 editing.py --output out/device/editing.jsonl || status=1
python3 editing.py --web --output out/device/web.jsonl || status=1
python3 ui_checks.py extensions || status=1
python3 platform_checks.py grid || status=1
adb shell cmd uimode night yes
sleep 3
python3 platform_checks.py bottom-insets stability hide edge-swipes panels autofill || status=1
python3 - <<'PYCODE' || status=1
import json
rows = [json.loads(line) for line in open('out/device/candidate.jsonl')]
assert len(rows) == 18
for row in rows:
    assert row['correct'] and row.get('undo_ok', True), row
PYCODE
exit "$status"

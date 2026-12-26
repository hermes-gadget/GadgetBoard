#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Check the distributable against the fork's build metadata, permissions and update identity."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tempfile
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent
PACKAGE = "helium314.keyboard.personal"
PERMISSIONS = {PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
               *("android.permission." + name for name in ("READ_USER_DICTIONARY", "WRITE_USER_DICTIONARY",
                                                           "RECEIVE_BOOT_COMPLETED", "VIBRATE",
                                                           "INTERNET", "ACCESS_NETWORK_STATE", "RECORD_AUDIO"))}
ARCHITECTURES = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}


def require(condition, explanation):
    if not condition:
        raise ValueError(explanation)


def call(*args):
    return subprocess.check_output(args, text=True)


def metadata(sdk, apk):
    output = call(sdk / "aapt", "dump", "badging", apk)
    match = re.search(r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", output)
    require(match and match[1] == PACKAGE, "Expected the v5.0.1 update package")
    return int(match[2]), match[3], output


def signing_key(sdk, apk):
    report = call(sdk / "apksigner", "verify", "--verbose", "--print-certs", apk)
    certs = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([\da-f]+)", report)
    require(len(certs) == 1, "Expected a single signing identity")
    return certs[0]


def check_labels(sdk, apk):
    resources = call(sdk / "aapt2", "dump", "resources", apk)
    strings = set(re.findall(r"^\s*resource 0x[\da-f]+ string/([\w_]+)", resources, re.MULTILINE))
    start = re.search(r"^\s*resource 0x[\da-f]+ string/english_ime_name$", resources, re.MULTILINE)
    require(start, "Missing english_ime_name")
    assert start is not None
    block = resources[start.end():].split("    resource ", 1)[0]
    values = re.findall(r'^\s*\([^)]*\) "(.*)"$', block, re.MULTILINE)
    require(values and all("GadgetBoard" in value for value in values), "Unbranded english_ime_name")
    # These come from layouts or a spoken action label and must survive shrinking.
    required = {"label_pause_key", "label_wait_key", "spoken_description_language_switch",
                "typing_undo_delete", "personal_setup", "gif_search_title", "gif_powered_by",
                "voice_dictation_description"}
    require(required <= strings, f"Missing keyboard labels {required - strings}")
    retired = {"gesture_data_active_description", "background_gathering", "customize_icons",
               "customize_background_image", "inline_emoji_search", "suggest_emojis",
               "load_gesture_library", "settings_screen_theme", "spell_checker_service_name",
               "settings_category_clipboard_history", "personal_clipboard_detail"}
    require(not strings & retired, f"Removed features still bundled in APK {strings & retired}")


def check_contents(apk):
    count = 0
    with ZipFile(apk) as archive, tempfile.TemporaryDirectory() as work:
        require(archive.testzip() is None, "CRC check failed")
        for entry in ["dicts/main_en-US.dict", "dicts/main_en-GB.dict", "emoji-search/LICENSE",
                      "emoji-search/en.tsv", "predictions/en.tsv", "licences/GadgetBoard.txt",
                      "spelling/en-GB.txt", "licences/UK-spelling.txt",
                      "licences/GPL-3.0.txt", "licences/CC-BY-SA-4.0.txt"]:
            expected = (ROOT / "app/src/main/assets" / entry).read_bytes()
            require(archive.read("assets/" + entry) == expected, f"Missing or changed {entry}")
        require(not any(entry.startswith(("assets/ocr/", "assets/stickers/")) or "tesseract" in entry
                        or entry.endswith((".tflite", ".onnx", ".traineddata"))
                        for entry in archive.namelist()), "Unexpected content library or model")
        libraries = [f for f in archive.namelist() if f.startswith("lib/") and f.endswith(".so")]
        require({f.split("/")[1] for f in libraries} == ARCHITECTURES, "Missing or unexpected architecture")
        for abi in ARCHITECTURES:
            require(f"lib/{abi}/libjni_latinime.so" in libraries, f"Missing {abi} keyboard library")
        temp = Path(work) / "library.so"
        for entry in libraries:
            if entry.split("/")[1] not in {"arm64-v8a", "x86_64"}:
                continue
            temp.write_bytes(archive.read(entry))
            align = [int(line.split()[-1], 0) for line in call("readelf", "-lW", temp).splitlines()
                     if line.lstrip().startswith("LOAD ")]
            require(align and min(align) >= 0x4000, f"Insufficient segment alignment in {entry}")
            count += 1
    print(f"Verified assets and {count} 64-bit native libraries")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--build-tools", default="36.0.0")
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--previous", type=Path, help="Earlier signed release required for an update")
    mode.add_argument("--unsigned", action="store_true", help="CI before signing only")
    args = parser.parse_args()
    sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools" / args.build_tools
    apk = args.apk
    version, name, output = metadata(sdk, apk)
    labels = re.findall(r"^application-label[^:]*:'(.*)'$", output, re.MULTILINE)
    require(set(labels) == {"GadgetBoard"}, "Unexpected launcher name")
    config = (ROOT / "app/build.gradle.kts").read_text()
    require(name == re.search(r'versionName = "([^"]+)"', config)[1] and
            version == int(re.search(r"versionCode = (\d+)", config)[1]), "Version mismatch")
    require("application-label:'GadgetBoard'" in output, "Unexpected app label")
    actual = set(re.findall(r"^uses-permission[^:]*: name='([^']+)'", output, re.MULTILINE))
    require(actual == PERMISSIONS, f"Review permission changes {actual ^ PERMISSIONS}")
    require("application-debuggable" not in output, "Debug APK")
    call(sdk / "zipalign", "-c", "-P", "16", "4", apk)
    check_labels(sdk, apk)
    check_contents(apk)
    if args.previous:
        require(metadata(sdk, args.previous)[0] < version, "Version code did not increase")
        digest = signing_key(sdk, apk)
        require(signing_key(sdk, args.previous) == digest, "Signing identity changed")
        print(f"Update signature verified against {args.previous.name} ({digest})")
    else:
        print("Pre-signing checks only")
    print(f"{PACKAGE} {name} ({version})")
    print(hashlib.sha256(apk.read_bytes()).hexdigest(), apk.name)


if __name__ == "__main__":
    main()

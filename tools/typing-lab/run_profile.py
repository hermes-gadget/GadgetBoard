#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Collect a matched profile on one explicitly selected, disposable emulator."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parent
ENGINES = {"tagged": "helium314.keyboard.personal", "candidate": "helium314.keyboard.personal",
           "gboard": "com.google.android.inputmethod.latin"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("engine", choices=ENGINES)
    parser.add_argument("locale", choices=["en-GB", "en-US"])
    parser.add_argument("--output", type=Path, default=ROOT / "out")
    parser.add_argument("--install", action="store_true", help="Replace the disposable lab APK at the start")
    parser.add_argument("--resume", action="store_true", help="Continue a paused test on the very same guest")
    parser.add_argument("--messages-only", action="store_true", help="Use a new guest for the 500 complete sentences")
    args = parser.parse_args()
    serial = os.environ.get("ANDROID_SERIAL", "")

    def shell(*command):
        return subprocess.check_output(["adb", "-s", serial, "shell", *command], text=True, timeout=45).strip()

    if not serial.startswith("emulator-") or shell("getprop", "ro.kernel.qemu") != "1":
        raise SystemExit("Choose an isolated Android emulator")
    package = ENGINES[args.engine]
    selected = shell("settings", "get", "secure", "default_input_method")
    if selected.split("/")[0] != package:
        raise SystemExit(f"Select {package} in the disposable profile first")
    config = shell("am", "get-config").splitlines()[0]
    if args.locale.replace("-", "-r") not in config:
        raise SystemExit(f"Set Android and the keyboard to {args.locale} first ({config})")
    info = shell("dumpsys", "package", package)
    version = next(line.strip().split("=", 1)[1] for line in info.splitlines() if "versionName=" in line)
    if (args.engine == "tagged" and version != "4.3-beta2") or (args.engine == "candidate" and version == "4.3-beta2"):
        raise SystemExit("Wrong keyboard for this cohort")
    cohort = "messages" if args.messages_only else "typing"
    folder = args.output.resolve() / f"{cohort}-{args.engine}-{args.locale}"
    folder.mkdir(parents=True, exist_ok=True)
    apk = shell("pm", "path", package).splitlines()[0].removeprefix("package:")
    metadata = {
        "selected": selected, "version": version, "package_hash": shell("sha256sum", apk).split()[0],
        "subtype": shell("settings", "get", "secure", "selected_input_method_subtype"),
        "api": shell("getprop", "ro.build.version.sdk"), "build": shell("getprop", "ro.build.fingerprint"),
        "config": config, "size": shell("wm", "size"), "density": shell("wm", "density"),
        "navigation": shell("settings", "get", "secure", "navigation_mode"),
        "font_scale": shell("settings", "get", "system", "font_scale"),
        "lab_hash": hashlib.sha256((ROOT / "lab.apk").read_bytes()).hexdigest()
    }
    manifest = folder / "profile.json"
    if manifest.exists():
        if not args.resume or json.loads(manifest.read_text()) != metadata:
            raise SystemExit(f"Refusing to mix profiles at {folder}")
    else:
        manifest.write_text(json.dumps(metadata, indent=2) + "\n")
    print(args.engine, args.locale, version, config, flush=True)
    suites = ("messages",) if args.messages_only else ("smoke", "suite", "glide", "everyday", "train", "repeat")
    for name in suites:
        learn = name in ("train", "repeat")
        cmd = [sys.executable, str(ROOT / "lab.py"), "suite" if learn else name,
               "--locale", args.locale, "--ime", package, "--output", str(folder / f"{name}.jsonl")]
        if args.install and name == suites[0]:
            cmd.append("--install")
        if args.resume:
            cmd.append("--resume")
        if learn:
            cmd.extend(["--learn", "--limit", "100"])
        print(name, flush=True)
        subprocess.run(cmd, cwd=ROOT, check=True)


if __name__ == "__main__":
    main()

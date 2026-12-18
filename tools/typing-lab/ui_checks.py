#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Smoke-test the actual release UI. Only runs on the private GitHub-hosted throwaway guest."""
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

OUT = Path("out/device")
PACKAGE = "helium314.keyboard.personal"
IME = f"{PACKAGE}/helium314.keyboard.latin.LatinIME"
SETTINGS = f"{PACKAGE}/helium314.keyboard.settings.SettingsActivity"
EDITOR = "local.heliboard.lab/.Editor"


def adb(*args):
    return subprocess.check_output(["adb", "-s", "emulator-5556", *args], timeout=30)


def shell(*args):
    return adb("shell", *map(str, args)).decode().strip()


def screenshot(name):
    time.sleep(1.4)
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))


def tree():
    for _ in range(3):
        path = "/data/local/tmp/test-window.xml"
        shell("uiautomator", "dump", path)
        try:
            return ET.fromstring(shell("cat", path))
        except ET.ParseError:
            time.sleep(.4)
    raise RuntimeError("Cannot query Android UI")


def find(label, click=True):
    for attempt in range(2):
        root = tree()
        for node in root.iter("node"):
            names = (node.get("content-desc", ""), node.get("text", ""))
            if not any(label in value.splitlines() for value in names):
                continue
            if click:
                left, top, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
                shell("input", "tap", (left+right)//2, (top+bottom)//2)
                time.sleep(.5)
            return
        time.sleep(.5)
    (OUT / 'missing-control.xml').write_bytes(ET.tostring(root))
    screenshot("missing-control")
    raise AssertionError(f"Could not find {label}")


def set_us():
    shell("am", "start", "-W", "-n", SETTINGS)
    find("Languages")
    find("English (US)")
    find("English (UK)")
    shell("input", "keyevent", "KEYCODE_BACK")
    find("English (US)", click=False)
    screenshot("us")


def visuals():
    shell("am", "start", "-W", "-n", SETTINGS)
    find("English (UK)", click=False)
    find("My words & shortcuts")
    screenshot("words")
    shell("input", "keyevent", "KEYCODE_BACK")
    find("Languages")
    screenshot("languages")
    shell("input", "keyevent", "KEYCODE_BACK")
    find("Try your keyboard")
    screenshot("normal")
    find("Keyboard tools")
    screenshot("tools")
    find("Number pad")
    screenshot("numpad")
    shell("input", "keyevent", "KEYCODE_BACK")
    shell("am", "start", "-W", "-n", EDITOR)
    for width, height, scale, name in [
        (540, 1200, 1, "360"), (645, 1398, 1, "430"), (585, 1266, 1.45, "large"),
        (1266, 585, 1, "landscape"), (1200, 1728, 1, "tablet"), (585, 1266, 1, "390")
    ]:
        shell("wm", "size", f"{width}x{height}")
        shell("settings", "put", "system", "font_scale", scale)
        time.sleep(1)
        shell("input", "tap", width//2, 108)
        screenshot("keyboard-" + name)
    shell("cmd", "uimode", "night", "yes")
    shell("input", "tap", 280, 108)
    screenshot("keyboard-dark")
    shell("cmd", "uimode", "night", "no")
    shell("cmd", "overlay", "enable-exclusive", "--category", "com.android.internal.systemui.navbar.threebutton")
    time.sleep(2)
    shell("input", "tap", 280, 108)
    screenshot("buttons")


if __name__ == "__main__":
    if (os.getenv("RUNNER_ENVIRONMENT") != "github-hosted" or shell("getprop", "ro.kernel.qemu") != "1"
            or shell("settings", "get", "secure", "default_input_method") != IME):
        raise SystemExit("Use the isolated test runner")
    {"set-us": set_us, "visuals": visuals}[sys.argv[1]]()

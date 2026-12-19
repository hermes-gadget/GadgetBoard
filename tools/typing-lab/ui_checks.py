#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Smoke-test the release UI on an isolated, synthetic Android guest."""
import os
import json
from pathlib import Path
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

LOCAL = os.environ.get("HELI_LAB_LOCAL") == "HeliTest"
SERIAL = "emulator-5580" if LOCAL else "emulator-5556"
OUT = Path("out/local" if LOCAL else "out/device")
PACKAGE = "helium314.keyboard.personal"
IME = f"{PACKAGE}/helium314.keyboard.latin.LatinIME"
SETTINGS = f"{PACKAGE}/helium314.keyboard.settings.SettingsActivity"
CHAT = "local.heliboard.lab.chat"
WRITER = "local.heliboard.lab.writer"


def adb(*args):
    return subprocess.check_output(["adb", "-s", SERIAL, *args], timeout=30)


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


def keys():
    response = shell("am", "instrument", "-w", "-r", "local.heliboard.lab/.Windows")
    result = re.search(r"^INSTRUMENTATION_RESULT: keys=(.+)$", response, re.M)
    if result is None:
        raise RuntimeError(response)
    return json.loads(result[1])


def key(label, click=True, hold=False, scroll=False):
    for attempt in range(5 if scroll else 3):
        nodes = keys()
        for value, left, top, right, bottom, _, _ in nodes:
            if value != label and not value.startswith(label + " · "):
                continue
            x, y = (left + right)//2, (top + bottom)//2
            if hold:
                shell("input", "swipe", x, y, x, y, 800)
            elif click:
                shell("input", "tap", x, y)
            time.sleep(.45)
            return
        bounds = next((n[1:5] for n in nodes if n[5]), None)
        if scroll and bounds:
            l, t, r, b = bounds
            shell("input", "swipe", (l+r)//2, b-14, (l+r)//2, t+14, 450)
        time.sleep(.4)
    (OUT / "missing-key.json").write_text(json.dumps(nodes, indent=2))
    screenshot("missing-key")
    raise AssertionError(f"Missing keyboard control {label}")


def set_us():
    shell("am", "start", "-W", "-n", SETTINGS)
    find("Languages")
    find("English (US)")
    find("English (UK)")
    shell("input", "keyevent", "KEYCODE_BACK")
    find("English (US)", click=False)
    screenshot("us")


def settings():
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
    key("Keyboard tools")
    screenshot("tools")
    key("Number pad")
    screenshot("numpad")
    shell("input", "keyevent", "KEYCODE_BACK")


def screens():
    for width, height, scale, name in [
        (540, 1200, 1, "360"), (645, 1398, 1, "430"), (585, 1266, 1.45, "large"),
        (1266, 585, 1, "landscape"), (1200, 1728, 1, "tablet"), (585, 1266, 1, "390")
    ]:
        shell("wm", "size", f"{width}x{height}")
        shell("settings", "put", "system", "font_scale", scale)
        # The system can report the IME as shown after its surface disappears.
        # Require an actual visible control in another process before capture.
        time.sleep(1.3)
        open_editor()
        screenshot("keyboard-" + name)
    shell("cmd", "uimode", "night", "yes")
    open_editor()
    screenshot("keyboard-dark")
    shell("cmd", "uimode", "night", "no")
    shell("cmd", "overlay", "enable-exclusive", "--category", "com.android.internal.systemui.navbar.threebutton")
    time.sleep(2)
    open_editor()
    screenshot("buttons")


def open_editor(app=CHAT, *extras):
    shell("am", "start", "-W", "-f", "0x10008000", "-n",
          app + "/local.heliboard.lab.RichEditor", *extras)
    time.sleep(.8)
    for _ in range(4):
        if any(node[0] == "Keyboard tools" for node in keys()):
            return
        shell("input", "tap", 150, 95)
        time.sleep(.7)
    key("Keyboard tools", click=False)


def fresh_editor(app=CHAT, *extras):
    open_editor(app, *extras)
    key("Keyboard tools")


def sticker(app):
    fresh_editor(app)
    key("Favourites")
    key("Combine two emoji")
    key("😂")
    key("❤️")
    screenshot("sticker-" + app.rsplit(".", 1)[1])
    key("Make a sticker")
    find("Received image/png 512x512", click=False)


def photo(app, scan=False, cancel=False):
    fresh_editor(app)
    key("Scan text" if scan else "GIF or image", scroll=True)
    key("Choose image")
    time.sleep(1)
    if cancel:
        shell("input", "keyevent", "KEYCODE_BACK")
        time.sleep(.75)
        find("Synthetic chat", click=False)
        return
    find("Lab.png" if scan else "Lab.gif")
    time.sleep(2.4 if scan else 1)
    screenshot("scan" if scan else "gif-" + app.rsplit(".", 1)[1])
    if scan:
        key("London bridge", click=False)
    key("Insert", scroll=True)
    find("London bridge" if scan else "Received image/gif 1x1", click=False)


def translate(cancel):
    fresh_editor(CHAT, "--ez", "selection", "true")
    key("Translate", scroll=True)
    screenshot("translation-providers")
    key("Lab text reply", scroll=True)
    screenshot("translation-disclosure")
    if cancel:
        key("Cancel", scroll=True)
        find("good morning", click=False)
        return
    key("Send selection", scroll=True)
    time.sleep(.8)
    key("bonjour", click=False)
    key("Replace selection", scroll=True)
    find("bonjour", click=False)


def handwriting():
    fresh_editor()
    key("Handwrite", scroll=True)
    def stroke(x1, y1, x2, y2):
        shell("input", "swipe", x1, y1, x2, y2, 200)
    _, l, t, r, b, *_ = next(node for node in keys() if node[0] == "Draw one capital letter or digit")
    x, y = (l+r)//2, (t+b)//2
    rad = min(b-t, r-l)//3
    stroke(x-rad, y-rad, x-rad, y+rad)
    stroke(x+rad, y-rad, x+rad, y+rad)
    stroke(x-rad, y, x+rad, y)
    screenshot("handwriting")
    key("h")
    key("Back to typing")
    find("h", click=False)


def voice():
    fresh_editor()
    key("Dictate")
    screenshot("voice")
    key("Back to typing")
    find("Synthetic chat", click=False)


def extensions():
    import traceback
    for app in ("chat", "writer"):
        adb("install", "--no-incremental", "out/" + app + ".apk")
    fresh_editor(CHAT, "--ez", "seed", "true")
    results = {}
    for label, test in [
        ("handwriting", handwriting), ("voice", voice),
        ("sticker-chat", lambda: sticker(CHAT)), ("sticker-writer", lambda: sticker(WRITER)),
        ("picker-cancel", lambda: photo(CHAT, cancel=True)),
        ("ocr", lambda: photo(CHAT, scan=True)),
        ("gif-chat", lambda: photo(CHAT)), ("gif-writer", lambda: photo(WRITER)),
        ("processor-cancel", lambda: translate(True)), ("processor-return", lambda: translate(False)),
    ]:
        try:
            test()
            print("Passed", label, flush=True)
            results[label] = True
        except Exception:
            results[label] = False
            print("Failed", label, flush=True)
            traceback.print_exc()
            screenshot("failure-" + label)
            for file in OUT.glob("missing-*"):
                file.rename(file.with_name(label + "-" + file.name))
        (OUT / "tools.json").write_text(json.dumps(results, indent=2))
    assert all(results.values()), results


def visuals():
    try:
        settings()
        extensions()
    finally:
        screens()


if __name__ == "__main__":
    if LOCAL:
        if os.getenv("ANDROID_ADB_SERVER_PORT") != "5049" or adb("emu", "avd", "name").splitlines()[0] != b"HeliTest":
            raise SystemExit("Use an isolated local HeliTest AVD")
    elif os.getenv("RUNNER_ENVIRONMENT") != "github-hosted":
        raise SystemExit("Use the isolated test runner")
    if (shell("getprop", "ro.kernel.qemu") != "1"
            or shell("settings", "get", "secure", "default_input_method") != IME):
        raise SystemExit("Use the isolated test runner")
    OUT.mkdir(exist_ok=True, parents=True)
    {"set-us": set_us, "visuals": visuals, "extensions": extensions, "screens": screens}[sys.argv[1]]()

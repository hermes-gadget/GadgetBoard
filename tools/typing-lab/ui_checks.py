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
        try:
            # A configuration change can invalidate UiAutomation's descriptor.
            # Never read a previous dump or repeat the action being checked.
            shell("rm", "-f", path)
            shell("uiautomator", "dump", path)
            return ET.fromstring(shell("cat", path))
        except (ET.ParseError, subprocess.CalledProcessError):
            time.sleep(.8)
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


def toggle_us(only=False):
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
    find("Languages")
    # The current language picker lists both bundled layouts on the same screen.
    find("English (US)")
    if only:
        find("English (UK)")
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)


def set_us():
    toggle_us(only=True)
    find("English (US)", click=False)
    screenshot("us")


def settings():
    """Use the same short settings page that ships with the keyboard."""
    switches = ("Autocorrect", "Swipe to type", "Vibrate on keypress", "Private typing")

    def open_page():
        shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
        find("Try your keyboard", click=False)
        return tree()

    def read_controls(root):
        labels = {s for n in root.iter("node") for s in n.get("text", "").splitlines()}
        assert {"Languages", "My words & shortcuts", *switches} <= labels, labels
        assert labels.isdisjoint({"Number pad", "Keyboard tools", "Clipboard history"})
        return [n.get("checked") for n in root.iter("node") if n.get("checkable") == "true"]

    original = read_controls(open_page())
    assert len(original) == len(switches), original
    screenshot("settings")
    try:
        for label in switches:
            find(label)
        updated = read_controls(open_page())
        assert updated == ["false" if value == "true" else "true" for value in original], updated
        find("Try your keyboard")
        keyboard_visible()
        tap_word("hello")
        find("hello", click=False)
        screenshot("private-preview")
    finally:
        for label, before, now in zip(switches, original, read_controls(open_page()), strict=True):
            if before != now:
                find(label)
    assert read_controls(open_page()) == original


def screens(capture=screenshot, launch=None):
    if launch is None:
        def launch():
            # Compact layouts may have no separate action buttons to query.
            shell("am", "start", "-W", "-f", "0x10008000", "-n",
                  "local.heliboard.lab/.Editor", "--es", "field", "normal")
            time.sleep(1.5)
            assert "mInputShown=true" in shell("dumpsys", "input_method")
    for width, height, scale, name in [
        (540, 1200, 1, "360"), (645, 1398, 1, "430"), (585, 1266, 1.45, "large"),
        (1266, 585, 1, "landscape"), (800, 1152, 1, "tablet"), (585, 1266, 1, "390")
    ]:
        shell("input", "keyevent", "KEYCODE_HOME")
        shell("wm", "size", f"{width}x{height}")
        shell("wm", "density", 160 if name == "tablet" else 240)
        shell("settings", "put", "system", "font_scale", scale)
        # Let the new display configuration settle before launching the editor.
        time.sleep(6 if name in ("tablet", "390") else 2.5)
        launch()
        capture("keyboard-" + name)
    # Changing theme and navigation together can leave the emulator displaying
    # a blank activity. Finish each window transition on the launcher first.
    shell("input", "keyevent", "KEYCODE_HOME")
    try:
        shell("cmd", "uimode", "night", "yes")
        time.sleep(3)
        launch()
        capture("keyboard-dark")
    finally:
        shell("input", "keyevent", "KEYCODE_HOME")
        shell("cmd", "uimode", "night", "no")
        time.sleep(3)
    try:
        shell("cmd", "overlay", "enable-exclusive", "--category", "com.android.internal.systemui.navbar.threebutton")
        time.sleep(2)
        launch()
        capture("buttons")
    finally:
        shell("input", "keyevent", "KEYCODE_HOME")
        shell("cmd", "overlay", "enable-exclusive", "--category", "com.android.internal.systemui.navbar.gestural")
        time.sleep(3)


def keyboard_visible():
    for _ in range(4):
        labels = {n[0].split(" · ")[0] for n in keys()}
        if labels.intersection({"Emoji", "Dictate text", "Switch language"}):
            return
        time.sleep(.4)
    screenshot("missing-keyboard")
    raise AssertionError("The phone keyboard did not appear")


def open_editor(app=CHAT, *extras):
    shell("am", "start", "-W", "-f", "0x10008000", "-n",
          app + "/local.heliboard.lab.RichEditor", *extras)
    time.sleep(.8)
    keyboard_visible()


def tap_word(text):
    # These fixtures always use the 585 x 1266 English phone layout.
    assert "585x1266" in shell("wm", "size") and "240" in shell("wm", "density")
    keys_by_char = {" ": (293, 1116)}
    for row, letters in enumerate(("qwertyuiop", "asdfghjkl", "zxcvbnm")):
        for col, letter in enumerate(letters):
            keys_by_char[letter] = (round(292.5 + (col - (len(letters) - 1) / 2) * 56.75), 876 + row * 81)
    for letter in text:
        shell("input", "tap", *keys_by_char[letter])
    time.sleep(.4)


def emoji():
    open_editor()
    key("Emoji")
    key("Search Emoji", click=False)
    nodes = keys()
    original = next(n[2] for n in nodes if n[0] == "Search Emoji")
    assert "GIFs" not in [n[0] for n in nodes], "Plain editor advertised image input"
    screenshot("emoji")
    key("Search Emoji")
    find("Search Emoji", click=False)
    tap_word("rocket")
    find("rocket", click=False)
    screenshot("emoji-search")
    # The Done key is drawn on the same canvas as the letters.
    shell("input", "tap", 534, 1116)
    find("🚀", click=False)
    key("Recents")
    screenshot("recent")
    # Select the first result from the recent emoji canvas.
    nodes = keys()
    returned = next(n[2] for n in nodes if n[0] == "Search Emoji")
    grid = next(n for n in nodes if n[5] and not n[0] and n[4] - n[2] > 100)
    shell("input", "tap", grid[1] + 36, grid[2] + 36)
    find("🚀🚀", click=False)
    key("ABC")
    keyboard_visible()
    tap_word("x")
    screenshot("after-emoji")
    find("🚀🚀x", click=False)
    assert original == returned, f"Emoji panel moved after search from {original} to {returned}"


def gif_offline():
    """Exercise the offline state without searching for anything."""
    for name in ("wifi_on", "mobile_data"):
        assert shell("settings", "get", "global", name) == "0", "Use the offline guest"
    open_editor(CHAT, "--ez", "gif", "true")
    key("Emoji")
    key("GIFs")
    find("GIFs", click=False)
    find("Try again", click=False)
    messages = {n.get("text") for n in tree().iter("node")}
    # Open-source builds without a provider key show the configuration hint.
    assert messages.intersection({"Couldn’t load GIFs.", "GIF search isn’t configured."}), messages
    screenshot("gif-offline")
    find("Previous")
    find("Synthetic chat", click=False)
    keyboard_visible()
    tap_word("x")
    find("x", click=False)
    screenshot("gif-return")


def switch_language():
    toggle_us()
    try:
        open_editor(WRITER, "--es", "text", "have_a_")
        screenshot("bilingual")
        # Android's selected_input_method_subtype can stay fixed when the IME
        # switches dictionaries internally. Check the active keyboard instead.
        key("Switch language · English (UK)", click=False)
        key("Switch language")
        screenshot("bilingual-us")
        key("Switch language · English (US)", click=False)
        tap_word("nice ")
        key("Switch language")
        key("Switch language · English (UK)", click=False)
        tap_word("day")
        find("have a nice day", click=False)
    finally:
        toggle_us()


def browser():
    shell("am", "start", "-W", "-f", "0x10008000", "-n",
          WRITER + "/local.heliboard.lab.RichEditor", "--ez", "browser", "true")
    time.sleep(2)
    for _ in range(4):
        shell("input", "tap", 254, 84)
        time.sleep(.7)
        if "mInputShown=true" in shell("dumpsys", "input_method"):
            break
    keyboard_visible()
    tap_word("freind ")
    screenshot("browser-correction")
    find("my friend ", click=False)
    shell("input", "tap", 538, 1034)
    find("my freind", click=False)
    tap_word(" ")
    find("my freind ", click=False)
    screenshot("browser-undo")


def voice():
    """Decline the microphone prompt and verify that ordinary typing still works."""
    permission = "android.permission.RECORD_AUDIO: granted=false"
    if permission not in shell("dumpsys", "package", PACKAGE):
        raise RuntimeError("Requires a fresh guest with no microphone permission")
    # Leave Settings in the back stack to detect an incorrect return task.
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
    open_editor(WRITER, "--es", "text", "draft_")
    key("Dictate text")
    time.sleep(1)
    deny = next((n for n in tree().iter("node") if
                 n.get("resource-id", "").endswith(":id/permission_deny_button")), None)
    screenshot("dictation-permission")
    assert deny is not None, "Android did not offer a microphone permission prompt"
    l, t, r, b = map(int, re.findall(r"\d+", deny.get("bounds")))
    shell("input", "tap", (l+r)//2, (t+b)//2)
    time.sleep(.8)
    assert permission in shell("dumpsys", "package", PACKAGE)
    keyboard_visible()
    tap_word("test")
    find("draft test", click=False)


def words():
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
    find("My words & shortcuts")
    find("Add a word")
    shell("input", "text", "asterbridge")
    find("Optional shortcut")
    shell("input", "text", "abz")
    shell("input", "keyevent", "KEYCODE_BACK")
    screenshot("save-word")
    find("Save")
    find("asterbridge", click=False)
    screenshot("word-list")
    open_editor()
    tap_word("abz")
    screenshot("shortcut")
    key("asterbridge")
    find("asterbridge", click=False)
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
    find("My words & shortcuts")
    find("asterbridge")
    find("Delete")
    assert all(n.get("text") != "asterbridge" for n in tree().iter("node"))
    find("Forget learned words")
    find("Delete")


def hardware():
    open_editor(WRITER, "--es", "text", "cat_dog", "--ei", "cursor", "3")
    shell("input", "keyevent", "KEYCODE_S")
    find("cats dog", click=False)
    shell("input", "keyevent", "KEYCODE_DPAD_LEFT")
    shell("input", "keyevent", "KEYCODE_DEL")
    find("cas dog", click=False)


def extensions():
    import traceback
    for app in ("chat", "writer"):
        adb("install", "--no-incremental", "-r", "out/" + app + ".apk")
    results = {}
    for label, test in [
        ("settings", settings), ("hardware", hardware), ("words", words),
        ("switch-language", switch_language), ("browser", browser),
        ("emoji", emoji), ("gif-offline", gif_offline), ("voice", voice),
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
        (OUT / "keyboard.json").write_text(json.dumps(results, indent=2))
    assert all(results.values()), results


def visuals():
    # The personal keyboard has a single settings page and no tools menu.
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
    find("Autocorrect", click=False)
    screenshot("settings")
    switch_language()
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

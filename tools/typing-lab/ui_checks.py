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


def open_editor(app=CHAT, *extras):
    shell("am", "start", "-W", "-f", "0x10008000", "-n",
          app + "/local.heliboard.lab.RichEditor", *extras)
    time.sleep(.8)
    for _ in range(4):
        nodes = keys()
        labels = [node[0] for node in nodes]
        if any(label.split(" · ")[0] in ("Emoji", "Switch language", "Dictate text", "Keyboard tools")
               for label in labels):
            return
        if "Close clipboard history" in labels:
            key("Close clipboard history")
            continue
        if "Recents" in labels and "Emoticons" in labels:
            # An interrupted palette test can reopen on emoji in the next
            # editor. Its ABC key is drawn on the bottom-left of the canvas.
            _, left, top, _, bottom, *_ = nodes[labels.index("Recents")]
            canvas = next((n for n in nodes if n[0] == "" and n[2] == bottom and n[5]), None)
            if canvas:
                offset = (bottom - top) // 2
                shell("input", "tap", left + offset, canvas[4] + offset)
                continue
        shell("input", "tap", 150, 95)
        time.sleep(.7)
    key("Keyboard tools", click=False)


def fresh_editor(app=CHAT, *extras):
    open_editor(app, *extras)
    key("Keyboard tools")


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
    key("Recents", click=False)
    screenshot("emoji")
    # The palette draws keys onto a single canvas.
    shell("input", "tap", 130, 1142)
    find("Search emoji", click=False)
    shell("input", "text", "rocket")
    screenshot("emoji-search")
    shell("input", "tap", 34, 667)
    find("🚀", click=False)
    key("Recents")
    screenshot("recent")
    shell("input", "tap", 36, 890)
    find("🚀🚀", click=False)
    # Opening a second search must not expose or append to the old query.
    shell("input", "tap", 130, 1142)
    find("Search emoji", click=False)
    assert all(n.get("text") != "rocket" for n in tree().iter("node"))
    shell("input", "text", "rocket")
    find("rocket", click=False)
    shell("input", "tap", 34, 667)
    find("🚀🚀🚀", click=False)
    shell("input", "tap", 50, 1145)
    keyboard_visible()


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
        if any(node[0] == "Keyboard tools" for node in keys()):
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
    fresh_editor()
    key("Dictate")
    screenshot("voice")
    key("Back to typing")
    find("Synthetic chat", click=False)


def keyboard_visible():
    key("Keyboard tools", click=False)


def voice_transport():
    # Restrict provider changes to the two known synthetic runner configurations.
    # This only exercises IME handoff. It neither records audio nor simulates recognition.
    provider = "com.google.android.tts/com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService"
    test = CHAT + "/local.heliboard.lab.Voice"
    enabled = shell("ime", "list", "-s").splitlines()
    if test in enabled or IME not in enabled:
        raise RuntimeError("Unexpected initial voice setup")
    try:
        if provider in enabled:
            shell("ime", "disable", provider)
        fresh_editor()
        key("Dictate")
        screenshot("no-voice")
        key("Android keyboards", click=False)
        key("Back to typing")
        shell("ime", "enable", test)
        for action in ("Cancel", "Say test"):
            # Use separate processes for the recipient and the voice IME.
            fresh_editor(WRITER)
            key("Dictate")
            screenshot("voice-fixture")
            key("Use Lab voice")
            time.sleep(1)
            assert shell("settings", "get", "secure", "default_input_method") == test
            key(action)
            time.sleep(1)
            assert shell("settings", "get", "secure", "default_input_method") == IME
            keyboard_visible()
            shell("input", "tap", 38, 870)
            find("q" if action == "Cancel" else "Hello, world! q", click=False)
    finally:
        if shell("settings", "get", "secure", "default_input_method") == test:
            shell("ime", "set", IME)
        shell("ime", "disable", test)
        if provider in enabled:
            shell("ime", "enable", provider)


def clipboard():
    open_editor()
    fresh_editor(CHAT, "--es", "clip", "keptclip")
    key("Clipboard")
    key("keptclip", hold=True)
    screenshot("clipboard-pinned")
    key("keptclip")
    find("keptclip", click=False)
    key("Close clipboard history")
    open_editor(CHAT, "--es", "clip", "secretclip", "--ez", "sensitive", "true")
    fresh_editor(CHAT, "--es", "clip", "normalclip")
    key("Clipboard")
    key("normalclip", click=False)
    assert "secretclip" not in [n[0] for n in keys()]
    key("Clear clipboard")
    time.sleep(.5)
    screenshot("clipboard-cleared")
    key("keptclip", click=False)
    assert "normalclip" not in [n[0] for n in keys()]
    key("keptclip", hold=True)
    key("Clear clipboard")
    assert "keptclip" not in [n[0] for n in keys()]
    key("Close clipboard history")


def privacy():
    shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
    find("Private typing")
    try:
        screenshot("private-settings")
        assert all(n.get("text") != "Clipboard history" for n in tree().iter("node"))
        fresh_editor(CHAT, "--es", "clip", "privatecannotstore")
        screenshot("private-tools")
        labels = [n[0] for n in keys()]
        assert "Clipboard" not in labels and "Paste" in labels, labels
        key("Back to typing")
    finally:
        shell("am", "start", "-W", "-f", "0x10008000", "-n", SETTINGS)
        find("Private typing")
    fresh_editor()
    key("Clipboard")
    assert "privatecannotstore" not in [n[0] for n in keys()]
    key("Close clipboard history")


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


def adjust_float():
    def drag(label, dx, dy):
        def handle():
            return next(node[1:5] for node in keys() if node[0] == label)
        before = handle()
        x, y = (before[0] + before[2]) // 2, (before[1] + before[3]) // 2
        shell("input", "swipe", x, y, x + dx, y + dy, 850)
        for _ in range(3):
            time.sleep(.9)
            after = handle()
            if before != after:
                break
        return before, after

    before, after = drag("Move floating keyboard", -48, -130)
    assert after[0] < before[0] and after[1] < before[1], (before, after)
    before, after = drag("Resize floating keyboard", -95, -48)
    assert after[2] - after[0] < before[2] - before[0], (before, after)
    screenshot("float-adjusted")


def layout(title):
    fresh_editor(WRITER, "--es", "text", "cat_dog", "--ei", "cursor", "3")
    try:
        key(title, scroll=True)
        time.sleep(.6)
        screenshot(title.lower().replace(" ", "-"))
        if title == "Float":
            adjust_float()
        shell("input", "keyevent", "KEYCODE_S")
        find("cats dog", click=False)
        shell("wm", "size", "1266x585")
        time.sleep(1.6)
        find("cats dog", click=False)
        screenshot(title.lower().replace(" ", "-") + "-landscape")
        shell("input", "keyevent", "KEYCODE_X")
        find("catsx dog", click=False)
        shell("input", "keyevent", "KEYCODE_DEL")
        find("cats dog", click=False)
    finally:
        shell("wm", "size", "585x1266")
        time.sleep(1.6)
        key("Keyboard tools")
        key(title, scroll=True)
        keyboard_visible()
    shell("input", "keyevent", "KEYCODE_X")
    find("catsx dog", click=False)


def extensions():
    import traceback
    for app in ("chat", "writer"):
        adb("install", "--no-incremental", "-r", "out/" + app + ".apk")
    results = {}
    for label, test in [
        ("voice", voice), ("voice-transport", voice_transport), ("hardware", hardware),
        ("clipboard", clipboard), ("privacy", privacy), ("words", words),
        ("emoji", emoji), ("switch-language", switch_language), ("browser", browser),
        ("one-hand", lambda: layout("One hand")), ("split", lambda: layout("Split")),
        ("floating", lambda: layout("Float")),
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

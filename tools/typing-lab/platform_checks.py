#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Optional end-to-end checks on a disposable Google APIs Android 14 test image."""
import http.server
import json
import os
import re
import string
import sys
import threading
import time
import cases
import editing
import lab
import ui_checks as ui


def ensure_guest():
    if (not ui.LOCAL or os.getenv("ANDROID_ADB_SERVER_PORT") != "5049"
            or ui.adb("emu", "avd", "name").splitlines()[0] != b"HeliTest"
            or ui.shell("getprop", "ro.kernel.qemu") != "1"
            or ui.shell("settings", "get", "secure", "default_input_method") != ui.IME):
        raise SystemExit("Use the isolated HeliTest guest and select GadgetBoard")
    ui.OUT.mkdir(exist_ok=True, parents=True)


def settings():
    ui.shell("am", "start", "-W", "-f", "0x10008000", "-n", ui.SETTINGS)


def correction_switch():
    """The single switch must also turn off the extra English pass."""
    settings()
    ui.find("Autocorrect")
    try:
        ui.open_editor(ui.WRITER, "--es", "text", "my_")
        ui.tap_word("freind ")
        ui.find("my freind ", click=False)
    finally:
        settings()
        ui.find("Autocorrect")
    ui.open_editor(ui.WRITER, "--es", "text", "my_")
    ui.tap_word("freind ")
    ui.find("my friend ", click=False)


def next_word():
    """A prediction requires an explicit tap. It must not repeat the previous word."""
    ui.open_editor(ui.WRITER, "--es", "text", "thank_")
    ui.tap_word("you ")
    ui.key("for", click=False)
    ui.find("thank you ", click=False)
    ui.key("for")
    ui.tap_word(" ")
    ui.find("thank you for ", click=False)


def restart():
    """Change privacy flags and field types on the same live editor."""
    fields = [("normal", True), ("web", True), ("normal", True), ("normal", False),
              ("normal", True), ("web", False), ("web", True)]
    fields += [(mode, learn) for _ in range(6) for mode in ("normal", "web")
               for learn in (True, False, True)]
    tests = [dict(id=f"restart-{i}", exercise="delete", mode=mode, learn=learn,
                  prefix=editing.CONTENT, typed="") for i, (mode, learn) in enumerate(fields)]
    results = lab.android(tests, ui.SERIAL, False, ui.PACKAGE)
    failures = []
    with (ui.OUT / "restart.jsonl").open("w") as out:
        for test, row in zip(tests, results, strict=True):
            # Undo would retain a copy of the deleted text in the keyboard.
            exercise = "delete" if test["learn"] else "delete-private"
            assert row["id"] == test["id"]
            row["correct"] = editing.correct(exercise, row)
            print(json.dumps({**test, **row}), file=out, flush=True)
            if not row["correct"]:
                failures.append(row)
    assert not failures, failures


def repeated_words():
    """Catch stale correction or undo state between otherwise identical prompts."""
    words = [case for case in cases.cases("smoke", "en-GB") if case["kind"] == "tap"]
    tests = [dict(word, undo=undo, id=f"repeat-{i}-{word['id']}")
             for i, undo in enumerate((True, False, True, False)) for word in words]
    results = lab.android(tests, ui.SERIAL, False, ui.PACKAGE)
    failures = []
    with (ui.OUT / "repeated-words.jsonl").open("w") as out:
        for test, row in zip(tests, results, strict=True):
            assert test["id"] == row["id"]
            scored = lab.score(test, row)
            print(json.dumps(scored), file=out, flush=True)
            if not scored["correct"] or (test["undo"] and not scored["undo_ok"]):
                failures.append(scored)
    assert not failures, failures


def first_drag():
    """Check the first floating drag at a width with no saved position."""
    try:
        ui.shell("input", "keyevent", "KEYCODE_HOME")
        ui.shell("wm", "size", "600x1500")
        time.sleep(4)
        ui.fresh_editor(ui.WRITER, "--es", "text", "cat_dog", "--ei", "cursor", "3")
        ui.key("Float", scroll=True)
        time.sleep(1)
        ui.screenshot("float-first")

        def handle():
            return next(n[1:5] for n in ui.keys() if n[0] == "Move floating keyboard")

        left, top, right, bottom = handle()
        x, y = (left + right) // 2, (top + bottom) // 2
        ui.shell("input", "swipe", x, y, x - 48, y - 145, 850)
        ui.screenshot("float-moved")
        moved = handle()
        assert moved[0] < left and moved[1] < top, (left, top, moved)
        ui.key("Keyboard tools")
        ui.key("Float", scroll=True)
        ui.keyboard_visible()
        ui.shell("input", "keyevent", "KEYCODE_S")
        ui.find("cats dog", click=False)
    finally:
        ui.shell("wm", "size", "585x1266")
        time.sleep(4)


def preview():
    """Exercise the settings test field, including after clearing learning."""
    def sample(prefix, typed):
        settings()
        ui.find("Try your keyboard")
        ui.keyboard_visible()
        ui.shell("input", "text", prefix.replace(" ", "%s"))
        time.sleep(.45)
        ui.tap_word(typed)

    try:
        ui.shell("cmd", "uimode", "night", "no")
        sample("I will ", "definatly")
        ui.screenshot("example-strip")
        ui.tap_word(" ")
        ui.screenshot("example-undo")
        ui.find("I will definitely ", click=False)
        ui.shell("cmd", "uimode", "night", "yes")
        time.sleep(1.4)
        sample("See you ", "tomorr")
        ui.screenshot("example-dark")
        ui.find("See you tomorr", click=False)
    finally:
        ui.shell("cmd", "uimode", "night", "no")
    settings()
    ui.find("My words & shortcuts")
    ui.find("Forget learned words")
    ui.find("Delete")
    time.sleep(1.5)
    sample("Meeting my ", "freind")
    ui.screenshot("clean-strip")
    ui.tap_word(" ")
    ui.screenshot("clean-undo")
    ui.find("Meeting my friend ", click=False)


def check_centres(name):
    """Read the visible keycaps from the screenshot, then tap the three rows."""
    from measure import measure
    ui.screenshot(name)
    path = ui.OUT / f"{name}.png"
    rows = measure(path, width=None, colour=True)
    assert [len(row["centres"]) for row in rows[:3]] == [10, 9, 9]
    for index, row in enumerate(rows[:3]):
        xs = row["centres"] if index != 2 else row["centres"][1:-1]
        ui.shell("; ".join(f"input tap {round(x)} {round(row['y'])}" for x in xs))
    ui.find("qwertyuiopasdfghjklzxcvbnm", click=False)
    print(name, "26/26 centres", flush=True)


def grid():
    try:
        ui.screens(check_centres)
    finally:
        ui.shell("cmd", "uimode", "night", "no")
        ui.shell("wm", "size", "585x1266")
        ui.shell("wm", "density", 240)
        ui.shell("settings", "put", "system", "font_scale", 1)
        ui.shell("cmd", "overlay", "enable-exclusive", "--category",
                 "com.android.internal.systemui.navbar.gestural")
        time.sleep(2)


def placement():
    """Check key movement when suggestions arrive and the smallest navigation case."""
    def resize(size, density, navigation):
        ui.shell("input", "keyevent", "KEYCODE_HOME")
        ui.shell("cmd", "overlay", "enable-exclusive", "--category",
                 "com.android.internal.systemui.navbar." + navigation)
        ui.shell("wm", "size", size)
        ui.shell("wm", "density", density)
        time.sleep(3)
    try:
        resize("1170x2532", 480, "gestural")
        ui.open_editor()
        ui.screenshot("keyboard-390-3x")
        for x, y in [(528, 1752), (302, 1752), (699, 1914)]:
            ui.shell("input", "tap", x, y)
        ui.find("teh", click=False)
        ui.screenshot("keyboard-390-3x-typing")
        resize("540x1200", 240, "threebutton")
        ui.open_editor()
        ui.screenshot("buttons-360")
        ui.key("Full stop")
        ui.find(".", click=False)
    finally:
        resize("585x1266", 240, "gestural")


def spanish():
    """Enable another bundled dictionary, switch mid-sentence and reuse a saved shortcut."""
    def back_to_english():
        # The Spanish globe is part of the canvas, not the English accessory
        # row. As with tap_word, touch its centre in this fixed phone layout.
        assert "585x1266" in ui.shell("wm", "size") and "240" in ui.shell("wm", "density")
        ui.shell("input", "tap", 174, 1146)
        time.sleep(.8)
        ui.key("Switch language", click=False)

    def toggle():
        settings()
        ui.find("Languages")
        ui.find("Search")
        ui.shell("input", "text", "span")
        ui.find("Spanish")
        ui.shell("input", "keyevent", "KEYCODE_BACK")

    toggle()
    saved = False
    try:
        settings()
        ui.find("My words & shortcuts")
        ui.find("Add a word")
        ui.shell("input", "text", "buenavista")
        ui.find("Optional shortcut")
        ui.shell("input", "text", "pzp")
        ui.shell("input", "keyevent", "KEYCODE_BACK")
        ui.find("For all languages")
        ui.find("Spanish")
        ui.find("Save")
        ui.find("buenavista", click=False)
        saved = True
        ui.screenshot("spanish-word")
        ui.open_editor(ui.WRITER)
        ui.tap_word("today ")
        ui.key("Switch language")
        ui.tap_word("quiero ")
        ui.screenshot("spanish")
        back_to_english()
        ui.tap_word("coffee")
        ui.find("today quiero coffee", click=False)
        ui.screenshot("two-languages")
        ui.open_editor()
        ui.key("Switch language")
        ui.tap_word("pzp")
        ui.key("buenavista")
        ui.find("buenavista", click=False)
        back_to_english()
    finally:
        if saved:
            settings()
            ui.find("My words & shortcuts")
            ui.find("buenavista")
            ui.find("Delete")
        toggle()


def start_expiry():
    ui.open_editor()
    ui.fresh_editor(ui.CHAT, "--es", "clip", "permanentclip")
    ui.key("Clipboard")
    ui.key("permanentclip", hold=True)
    ui.key("Close clipboard history")
    ui.fresh_editor(ui.CHAT, "--es", "clip", "temporaryclip")
    ui.key("Clipboard")
    for name in ("permanentclip", "temporaryclip"):
        ui.key(name, click=False)
    ui.screenshot("expiry-before")
    ui.key("Close clipboard history")
    # Use the guest's clock and boot identifier to reject a fresh guest.
    (ui.OUT / "expiry.json").write_text(json.dumps({
        "boot": ui.shell("cat", "/proc/sys/kernel/random/boot_id"),
        "start": int(ui.shell("date", "+%s"))
    }))


def end_expiry():
    armed = json.loads((ui.OUT / "expiry.json").read_text())
    assert armed["boot"] == ui.shell("cat", "/proc/sys/kernel/random/boot_id")
    elapsed = int(ui.shell("date", "+%s")) - armed["start"]
    if elapsed < 600:
        raise RuntimeError(f"Wait {600 - elapsed} seconds before inspecting expiry")
    ui.fresh_editor()
    ui.key("Clipboard")
    ui.key("permanentclip", click=False)
    ui.screenshot("expiry-after")
    assert "temporaryclip" not in [n[0] for n in ui.keys()]
    ui.key("permanentclip", hold=True)
    ui.key("Clear clipboard")
    assert "permanentclip" not in [n[0] for n in ui.keys()]
    ui.key("Close clipboard history")
    print(f"Unpinned clip expired, pinned clip retained after {elapsed} seconds")


def talkback():
    service = "com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService"
    original = {key: ui.shell("settings", "get", "secure", key)
                for key in ("enabled_accessibility_services", "accessibility_enabled")}
    if original["enabled_accessibility_services"] not in ("", "null") or not ui.shell(
            "pm", "path", "com.google.android.marvin.talkback").startswith("package:"):
        raise RuntimeError("Requires a clean image with TalkBack installed")
    # A notification prompt can take focus away from the first editor. Keep
    # notifications denied on this fresh guest and restore the flag afterwards.
    package = service.split("/")[0]
    permission = "android.permission.POST_NOTIFICATIONS"
    info = ui.shell("dumpsys", "package", package)
    status = next((s for s in info.splitlines() if permission + ": granted=" in s), "")
    deny = "granted=false" in status and "USER_FIXED" not in status
    if deny:
        ui.shell("pm", "set-permission-flags", package, permission, "user-fixed")
    try:
        ui.shell("settings", "put", "secure", "enabled_accessibility_services", service)
        ui.shell("settings", "put", "secure", "accessibility_enabled", "1")
        time.sleep(5)
        info = ui.shell("dumpsys", "accessibility")
        assert "TalkBackService" in info
        ui.open_editor()
        ui.screenshot("talkback")
        response = ui.shell("am", "instrument", "-w", "-r", "-e", "exerciseKey", "true",
                            "local.heliboard.lab/.Windows")
        match = re.search(r"^INSTRUMENTATION_RESULT: keys=(.+)$", response, re.M)
        if not match:
            raise RuntimeError(response)
        keys = json.loads(match[1])
        (ui.OUT / "talkback-keys.json").write_text(json.dumps(keys, indent=2))
        labels = {k[0].lower() for k in keys}
        missing = set(string.ascii_lowercase).difference(labels)
        assert not missing, missing
        for label in ("space", "delete", "emoji", "full stop"):
            assert any(label in value for value in labels), (label, sorted(labels))
        assert "INSTRUMENTATION_RESULT: focusClick=true" in response, [
            line for line in response.splitlines() if "focus" in line]
        ui.screenshot("talkback-click")
    finally:
        for key, value in original.items():
            if value == "null":
                ui.shell("settings", "delete", "secure", key)
            else:
                ui.shell("settings", "put", "secure", key, value or "''")
        if deny:
            ui.shell("pm", "clear-permission-flags", package, permission, "user-fixed")
        time.sleep(2)
    ui.find("q", click=False)


class Fixture(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        content = b"""<!doctype html><meta name=viewport content="width=device-width,initial-scale=1">
            <title>GadgetBoard local test</title>
            <p>Local editor</p>
            <textarea aria-label="Synthetic browser text" rows=5
                      style="font-size:24px;width:95%" autocorrect=on>my </textarea>"""
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=UTF-8")
        self.send_header("Content-Length", str(len(content)))
        self.end_headers()
        self.wfile.write(content)

    def log_message(self, *args):
        pass


def chrome():
    # Use Chromium's first-run test switches on this disposable userdebug
    # image. Never interact with an account or accept a setup prompt.
    path = "/data/local/tmp/chrome-command-line"
    if (ui.shell("getprop", "ro.build.type") != "userdebug" or
            ui.shell(f"if [ -e {path} ]; then echo present; fi")):
        raise RuntimeError("Requires an unconfigured test browser on a userdebug image")
    ui.shell(f"echo '_ --disable-fre --no-first-run --disable-background-networking' >{path}")
    try:
        ui.shell("am", "force-stop", "com.android.chrome")
        chrome_editor()
    finally:
        ui.shell("am", "force-stop", "com.android.chrome")
        ui.shell("rm", path)


def chrome_editor():
    with http.server.ThreadingHTTPServer(("127.0.0.1", 0), Fixture) as server:
        port = server.server_port
        tid = threading.Thread(target=server.serve_forever, daemon=True)
        tid.start()
        guest = f"tcp:{port}"
        ui.adb("reverse", "--no-rebind", guest, guest)
        try:
            ui.shell("am", "start", "-W", "-a", "android.intent.action.VIEW",
                     "-d", f"http://127.0.0.1:{port}/", "-p", "com.android.chrome")
            time.sleep(3)
            for _ in range(7):
                root = ui.tree()
                if any("Chrome notifications" in n.get("text", "") for n in root.iter("node")):
                    ui.find("No thanks")
                    continue
                field = next((n for n in root.iter("node") if n.get("package") == "com.android.chrome"
                              and (n.get("content-desc") == "Synthetic browser text"
                                   or (n.get("class") == "android.widget.EditText"
                                       and n.get("text", "").strip() == "my"))), None)
                if field is not None:
                    ui.screenshot("chrome-start")
                    left, top, right, bottom = map(int, re.findall(r"-?\d+", field.get("bounds")))
                    ui.shell("input", "tap", (left + right)//2, min(top + 22, (top + bottom)//2))
                    break
                time.sleep(.8)
            else:
                ui.screenshot("chrome-start")
                raise RuntimeError("Expected local test page in a provisioned Chrome browser")
            ui.keyboard_visible()
            ui.tap_word("freind ")
            ui.screenshot("chrome-correction")
            ui.find("my friend ", click=False)
            ui.shell("input", "tap", 537, 1034)
            ui.find("my freind", click=False)
            ui.tap_word(" ")
            ui.find("my freind ", click=False)
            ui.screenshot("chrome-undo")
        finally:
            ui.adb("reverse", "--remove", guest)
            server.shutdown()
            tid.join(3)


if __name__ == "__main__":
    ensure_guest()
    for check in sys.argv[1:]:
        {"talkback": talkback, "chrome": chrome, "correction-switch": correction_switch, "spanish": spanish,
         "placement": placement, "grid": grid, "next-word": next_word,
         "restart": restart, "repeated-words": repeated_words, "preview": preview, "first-drag": first_drag,
         "start-expiry": start_expiry, "end-expiry": end_expiry}[check]()
        print(check, "passed", flush=True)

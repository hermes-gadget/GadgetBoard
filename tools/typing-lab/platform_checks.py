#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""End-to-end keyboard checks for isolated Google APIs test images."""
from contextlib import contextmanager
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
    local = ui.LOCAL and os.getenv("ANDROID_ADB_SERVER_PORT") == "5049"
    hosted = (not ui.LOCAL and os.getenv("GITHUB_ACTIONS") == "true"
              and os.getenv("RUNNER_ENVIRONMENT") == "github-hosted")
    if (not (local or hosted)
            or ui.adb("emu", "avd", "name").splitlines()[0] != (b"HeliTest" if local else b"typing")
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
        ui.screens(check_centres, lambda: lab_field("normal"))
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
    from measure import measure

    def rows(name):
        ui.screenshot(name)
        return measure(ui.OUT / f"{name}.png", colour=True, width=None)

    def tap(row, column):
        ui.shell("input", "tap", round(row["centres"][column]), round(row["y"]))

    def resize(size, density, navigation):
        ui.shell("input", "keyevent", "KEYCODE_HOME")
        ui.shell("cmd", "overlay", "enable-exclusive", "--category",
                 "com.android.internal.systemui.navbar." + navigation)
        ui.shell("wm", "size", size)
        ui.shell("wm", "density", density)
        time.sleep(3)
    try:
        resize("1170x2532", 480, "gestural")
        lab_field("normal")
        before = rows("keyboard-390-3x")
        for r, column in [(0, 4), (0, 2), (1, 5)]:
            tap(before[r], column)
        ui.find("teh", click=False)
        assert rows("keyboard-390-3x-typing") == before
        resize("540x1200", 240, "threebutton")
        lab_field("normal")
        tap(rows("buttons-360")[-1], 0)
        tap(rows("buttons-360-symbols")[-1], -2)
        ui.find(".", click=False)
    finally:
        resize("585x1266", 240, "gestural")


def lab_field(field, autofill=False, restart=False):
    # SINGLE_TOP exercises restartInput on the same editor, including a live change of layout.
    flags = "0x30000000" if restart else "0x10008000"
    ui.shell("am", "start", "-W", "-f", flags, "-n", "local.heliboard.lab/.Editor",
             "--es", "field", field, "--ez", "autofill", str(autofill).lower())
    if not restart:
        time.sleep(1.5)


def bottom_insets():
    """Cold and live field changes, symbol pages, and the edges of the numeric keypad."""
    import cv2
    import numpy as np
    from measure import measure
    density = int(ui.shell("wm", "density").split()[-1]) / 160
    width = int(ui.shell("wm", "size").split()[-1].split("x")[0])
    gaps = {}
    centres = {}
    numeric = {"number", "decimal", "signed", "phone", "date", "time", "datetime", "pin"}
    issues = []

    def capture(name, keypad=False):
        ui.screenshot(name)
        rows = measure(ui.OUT / f"{name}.png", colour=True, width=None, keypad=keypad)[-4:]
        assert len(rows) >= 4, name
        if keypad and len(rows[0]["centres"]) != 4:
            issues.append(f"{name} did not show a numeric keypad")
        bottom = rows[-1]
        if name == "number":
            # The digit font leaves the comma's tail flush with the key edge,
            # even on devices with plenty of room below the keypad.
            image = cv2.imread(str(ui.OUT / f"{name}.png"), cv2.IMREAD_GRAYSCALE)
            x, y = round(bottom["centres"][0]), round(bottom["y"])
            half = int(bottom["height"] / 2)
            face = image[y-half:y+half, x-half:x+half].astype(float)
            ink = np.flatnonzero((np.abs(face-np.median(face)) > 80).any(axis=1))
            if not len(ink) or len(face) - ink[-1] - 1 < 2*density:
                issues.append("Clipped or missing comma on the numeric keypad")
        gaps[name] = round((bottom["above_base"] - bottom["height"] / 2) / density, 1)
        centres[name] = round(bottom["above_base"] / density, 1)
        return rows

    def tap(row, key):
        ui.shell("input", "tap", round(row["centres"][key]), round(row["y"]))

    for field in ("normal", "password", "pin", "number"):
        lab_field(field)
        rows = capture(field, field in numeric)
        if field == "number":
            tap(rows[0], 0)
            tap(rows[-1], 1)
            ui.find("10", click=False)
    for field in ("normal", "number", "password", "decimal", "web-password", "signed", "phone",
                  "visible-password", "date", "time", "datetime", "pin", "email", "web-email",
                  "url", "name", "address", "web", "literal", "message", "normal-return"):
        lab_field("normal" if field == "normal-return" else field, restart=True)
        rows = capture("live-" + field, field in numeric)
        if field in ("normal", "password"):
            tap(rows[-1], 0)
            for page in ("-symbols", "-more-symbols"):
                rows = capture(field + page)
                bottom = rows[-1]
                if (len(bottom["centres"]) != 5 or bottom["widths"][2] < .45 * width or
                        abs(bottom["centres"][2] - width/2) > .01 * width):
                    issues.append(f"Missing wide, centred Space in {field}{page}")
                if page == "-symbols":
                    assert len(rows[1]["centres"]) == 10
                    tap(rows[-2], 0)
            tap(rows[-1], 0)
            rows = capture(field + "-letters")
            assert len(rows[1]["centres"]) == 9
        if field == "phone":
            tap(rows[-1], 0)
            rows = capture("phone-symbols", keypad=True)
            tap(rows[-1], 0)
            capture("phone-return", keypad=True)
    print("Bottom key clearance in dp", gaps, flush=True)
    (ui.OUT / "bottom.json").write_text(json.dumps(dict(clearance=gaps, centres=centres, issues=issues), indent=2))
    assert not issues, issues
    # A uniform drop of *every* row would pass the relative comparison alone.
    # These portrait phone profiles need room for both actions and system controls.
    assert min(gaps.values()) >= 64, gaps
    assert max(centres.values()) - min(centres.values()) <= 1, centres


def stability(field="normal"):
    """Catch transient height drops that a settled screenshot would miss."""
    result = ui.shell("am", "instrument", "-w", "-e", "field", field, "local.heliboard.lab/.Insets")
    print(result, flush=True)
    assert f"measurement=initial={field} " in result and "INSTRUMENTATION_CODE: -1" in result


def navigation_changes():
    """Exercise the first measurement when Android creates a new keyboard view."""
    modes = {"2": "gestural", "0": "threebutton"}

    def current():
        return ui.shell("settings", "get", "secure", "navigation_mode")

    def switch(mode):
        ui.shell("input", "keyevent", "KEYCODE_HOME")
        ui.shell("cmd", "overlay", "enable-exclusive", "--category",
                 "com.android.internal.systemui.navbar." + modes[mode])
        # System UI publishes navigation_mode asynchronously after the overlay.
        time.sleep(3)
        deadline = time.monotonic() + 9
        while current() != mode:
            if time.monotonic() >= deadline:
                raise AssertionError(f"Android did not enable {modes[mode]}")
            time.sleep(.25)

    original = current()
    other, = modes.keys() - {original}
    try:
        for field in ("number", "pin", "password"):
            for mode in (other, original):
                switch(mode)
                print(modes[mode], field, flush=True)
                stability(field)
    finally:
        if current() != original:
            switch(original)


def chevron(path, density):
    """Locate the system button, which can move when the navigation overlay changes."""
    import cv2
    import numpy as np
    frame = cv2.imread(str(path))
    h, w = frame.shape[:2]
    start = h - round(36 * density)
    area = frame[start:h-round(12 * density), :w//4].astype(float)
    base = np.median(area, axis=(0, 1))
    mask = (np.max(abs(area - base), axis=2) > 90).astype(np.uint8)
    targets = [(x + width/2, start + y + height/2)
               for x, y, width, height, _ in cv2.connectedComponentsWithStats(mask)[2][1:]
               if 7 <= width/density <= 13 and 3 <= height/density <= 9
               and abs(h - start - y - height/2 - 24*density) <= 3*density]
    assert len(targets) == 1, (path.name, targets)
    return tuple(round(float(value)) for value in targets[0])


def wait_for_dismissal(action):
    # Predictive Back can complete after the swipe returns. Observe that
    # single gesture through Android's hide transition without retrying it.
    deadline = time.monotonic() + 3
    while "mInputShown=false" not in ui.shell("dumpsys", "input_method"):
        if time.monotonic() >= deadline:
            raise AssertionError(f"Keyboard stayed open after {action}")
        time.sleep(.15)


def hide():
    """Tap Android's down-arrow where the lower left keys used to overlap it."""
    assert ui.shell("settings", "get", "secure", "navigation_mode") == "2"
    width, height = map(int, ui.shell("wm", "size").split()[-1].split("x"))
    density = int(ui.shell("wm", "density").split()[-1]) / 160
    assert width < height
    for field in ("normal", "number", "pin", "password"):
        lab_field(field)
        assert "mInputShown=true" in ui.shell("dumpsys", "input_method"), field
        ui.screenshot("arrow-" + field)
        x, y = chevron(ui.OUT / f"arrow-{field}.png", density)
        ui.shell("input", "tap", x, y)
        wait_for_dismissal(f"system arrow in {field}")
        ui.screenshot("hidden-" + field)


def edge_swipes():
    """Side gestures on Backspace, Q and P belong to the keyboard. The editor keeps Back."""
    from measure import measure
    assert ui.shell("settings", "get", "secure", "navigation_mode") == "2"
    width, height = map(int, ui.shell("wm", "size").split()[-1].split("x"))
    density = int(ui.shell("wm", "density").split()[-1]) / 160
    inset = round(12 * density)
    lab_field("normal")
    ui.shell("input", "text", editing.CONTENT.replace(" ", "%s"))
    ui.screenshot("edge")
    rows = measure(ui.OUT / "edge.png", width=None, colour=True)
    y = round(rows[2]["y"])
    # One word step leaves the space for the next word.
    # Dispatch the final MOVE explicitly. A time-based shell swipe can reach
    # the intended point only on UP when the emulator is busy.
    start = width - inset
    stop = start - round(32 * density)
    ui.shell(f"input motionevent DOWN {start} {y}; "
             f"input motionevent MOVE {start - inset} {y}; "
             f"input motionevent MOVE {stop} {y}; input motionevent UP {stop} {y}")
    ui.find("green blue gold ", click=False)
    y = round(rows[0]["y"])
    for x in (inset, width-inset):
        ui.shell("input", "swipe", x, y, width//2, y, 250)
        time.sleep(.6)
        assert "mInputShown=true" in ui.shell("dumpsys", "input_method"), x
    ui.shell("input", "swipe", width-inset, height//3, width//2, height//3, 250)
    wait_for_dismissal("Back in the editor")


def panel_changes():
    """Compare visible keyboard tops, then restart the same editor from the emoji picker."""
    import cv2
    import numpy as np
    from measure import measure
    density = int(ui.shell("wm", "density").split()[-1]) / 160
    tops = {}

    def capture(name):
        ui.screenshot(name)
        path = ui.OUT / f"{name}.png"
        frame = cv2.imread(str(path))
        height, width = frame.shape[:2]
        # The blank test editor is a flat colour between its hint and the IME.
        canvas = np.median(frame[height//4, ::16], axis=0)
        start = height//3
        ink = np.max(np.abs(frame[start:, ::16] - canvas), axis=2)
        edge = np.flatnonzero((ink > 6).mean(axis=1) > .8)
        assert len(edge), name
        tops[name] = round((start + edge[0]) / density, 1)
        return path, width

    lab_field("normal")
    for after in ("letters", "number", "password"):
        path, width = capture("before-" + after)
        bottom = measure(path, colour=True, width=None)[-1]
        y = round(bottom["y"] + bottom["height"] / 2 + 16 * density)
        ui.shell("input", "tap", round(.108 * width), y)
        picker, _ = capture("picker-" + after)
        # The picker replaces the letter rows and has an ABC key at the lower left.
        try:
            measure(picker, colour=True, width=None)
        except ValueError:
            pass
        else:
            raise AssertionError("Emoji picker did not open")
        if after == "letters":
            ui.shell("input", "tap", round(28 * density), y)
        else:
            lab_field(after, restart=True)
        path, _ = capture("after-" + after)
        rows = measure(path, colour=True, width=None, keypad=after == "number")
        assert len(rows[-4]["centres"]) == (4 if after == "number" else 10)
        if after != "letters":
            lab_field("normal", restart=True)
    print("Keyboard top in dp", tops, flush=True)
    assert max(tops.values()) - min(tops.values()) <= 2, tops


def vault_strip(name, field, memory_check=False):
    """Measure the synthetic provider surface without OCR or accessibility access to it."""
    import cv2
    import numpy as np
    from measure import measure
    if memory_check:
        # Android collects garbage when preparing meminfo. Request only counters,
        # discarding them on the guest, while the provider's views are in flight.
        from concurrent.futures import ThreadPoolExecutor
        with ThreadPoolExecutor(max_workers=1) as executor:
            job = executor.submit(ui.shell, "for i in " + " ".join(map(str, range(16))) +
                                  f"; do dumpsys meminfo {ui.PACKAGE} >/dev/null; sleep .085; done")
            lab_field(field, autofill=True)
            job.result()
    else:
        lab_field(field, autofill=True)
    ui.screenshot(name)
    path = ui.OUT / f"{name}.png"
    # Four key rows. Multiple provider surfaces can look like extra keycaps.
    rows = measure(path, colour=True, width=None, keypad=True)[-4:]
    assert len(rows) == 4
    density = int(ui.shell("wm", "density").split()[-1]) / 160
    image = cv2.imread(str(path))
    width = image.shape[1]
    top = rows[0]["y"] - (rows[1]["y"] - rows[0]["y"]) / 2
    y = round(top - 25.5 * density)
    # Exclude the optional launcher and dismiss button at opposite ends.
    side = round(51 * density)
    radius = round(18 * density)
    multiple = field in ("email", "web-email")
    for attempt in range(3):
        if attempt:
            # The provider paints its own surfaces after the IME is laid out.
            ui.screenshot(name)
            image = cv2.imread(str(path))
        full = image[y-radius:y+radius]
        inset = side * 2 if multiple else side
        band = full[:, inset:-inset]
        background = np.median(full[:, :round(3*density)], axis=(0, 1))
        visible = np.max(np.abs(band - background), axis=2) > 10
        columns = np.flatnonzero(visible.mean(axis=0) > .25)
        launcher = np.max(np.abs(full[:, :side] - background), axis=2) > 10
        pinned = (launcher.mean(axis=0) > .25).sum() >= 12 * density
        # Ignore the account navigation controls. Check for a real chip and
        # the optional launcher before tapping either.
        ready = (len(columns) > 0 and pinned == (field == "password" or multiple)
                 and (not multiple or len(columns) >= band.shape[1] * .65))
        if ready:
            break
    assert ready, (name, "Incomplete inline suggestions", len(columns), pinned)
    offset = (columns[0] + columns[-1] + 1 - band.shape[1]) / (2 * density)
    lines = np.flatnonzero(visible[:, columns].mean(axis=1) > .25)
    assert len(lines), name
    vertical = (lines[0] + lines[-1] + 1 - band.shape[0]) / (2 * density)
    print(name, "offset in dp", round(float(offset), 1), round(float(vertical), 1), flush=True)
    assert abs(offset) <= 3 and abs(vertical) <= 3, name
    return width // 2, y, round(25.5 * density)


@contextmanager
def test_provider():
    """Keep the disposable provider selected only during this test."""
    previous = ui.shell("settings", "get", "secure", "autofill_service")
    try:
        ui.shell("settings", "put", "secure", "autofill_service", "local.gadgetboard.autofill/.Vault")
        time.sleep(1)
        yield
    finally:
        if previous == "null":
            ui.shell("settings", "delete", "secure", "autofill_service")
        else:
            ui.shell("settings", "put", "secure", "autofill_service", previous)


def autofill_memory():
    """Verify that delayed Android callbacks survive collection between request and draw."""
    with test_provider():
        for attempt in range(5):
            vault_strip(f"memory-{attempt}", "email", memory_check=True)


def autofill():
    """Check centring, account navigation and clearing on the synthetic editor."""
    import cv2
    import numpy as np

    def strip(name):
        frame = cv2.imread(str(ui.OUT / f"{name}.png"))
        return frame[y-edge//2:y+edge//2, 2*edge:-2*edge].astype(float)

    def changed(a, b):
        return np.mean(np.max(np.abs(strip(a) - strip(b)), axis=2) > 10) > .02

    with test_provider():
        for name, field, value in (("autofill", "password", "synthetic"),
                                   ("single", "normal", "synthetic"),
                                   ("pinned", "password", "pinned"),
                                   ("pinned-only", "pin", "pinned")):
            x, y, edge = vault_strip(name, field)
            ui.shell("input", "tap", edge if name == "pinned" else x, y)
            time.sleep(1)
            ui.find(value, click=False)
            ui.screenshot(name + "-filled")

        # Each chip must be selectable, in the provider's original order.
        # Previous wraps from the first account to the last. The pinned
        # launcher remains independently tappable on every page.
        for name, steps, value in (("accounts", [1], "another"), ("last", [-1], "synthetic"),
                                   ("first", [1, -1], "example"), ("launcher", [1], "pinned"),
                                   ("six-choices", [-1, -1], "fourth")):
            x, y, edge = vault_strip(name, "web-email" if name == "six-choices" else "email")
            for step in steps:
                ui.shell("input", "tap", 3*edge if step < 0 else 2*x - 3*edge, y)
                time.sleep(.45)
            ui.screenshot(name + "-end")
            ui.shell("input", "tap", edge if value == "pinned" else x, y)
            time.sleep(1)
            ui.find(value, click=False)

        x, y, edge = vault_strip("dismiss", "password")
        ui.shell("input", "tap", x * 2 - edge, y)
        ui.screenshot("dismissed")
        assert changed("dismiss", "dismissed"), "Closing kept the vault visible"
        ui.shell("input", "tap", x, y)
        time.sleep(1)
        assert not any(n.get("text") == "synthetic" for n in ui.tree().iter("node"))
        vault_strip("before-switch", "password")
        lab_field("normal")
        ui.screenshot("autofill-next-field")
        assert changed("before-switch", "autofill-next-field"), "Stale vault after focus changed"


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
         "bottom-insets": bottom_insets, "stability": stability, "hide": hide, "edge-swipes": edge_swipes,
         "navigation-changes": navigation_changes,
         "autofill": autofill, "autofill-memory": autofill_memory, "panels": panel_changes,
         "restart": restart, "repeated-words": repeated_words, "preview": preview, "first-drag": first_drag,
         "start-expiry": start_expiry, "end-expiry": end_expiry}[check]()
        print(check, "passed", flush=True)

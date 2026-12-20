#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Replay real letter locations from Google's TSI study. Keep source data out of Git."""
import argparse
from collections import defaultdict
import csv
from hashlib import sha256
import json
from pathlib import Path
import re
import tempfile
import time

# https://github.com/google-research-datasets/tap-typing-with-touch-sensing-images
DIGESTS = {
    "keyboard_data.json": "642e95984ed8b04f5bb7c56bb6237c6654034c5ff0c15aef55a127c93530213d",
    "prompt_data.csv": "c0992922ff3f85440c7f3eaf2537d82df75202a9882d20757e49859ae5d13ba6",
    "touch_data.csv": "f6aaa9c79596a5d61c5d2429d722db30013fd92d333d28863adc77e54ef4d8a3",
}
FIXTURE = Path(__file__).parent / "out/touches.jsonl"


def position(layout, x, y, delay):
    # Thousandths of a key pitch from Q, independent of the intended letter.
    origin = layout["keys_info"]["q"]
    info = layout["keyboard_info"]
    return [round(1000 * (x - origin["key_center_x"]) / info["most_common_key_width"]),
            round(1000 * (y - origin["key_center_y"]) / info["most_common_key_height"]), delay]


def sequence(text, events, layout):
    """Use the first aligned tap per character. Skip incomplete and reordered trials."""
    first = {}
    for event in events:
        i = int(event["ref_char_index_in_prompt"])
        if 0 <= i < len(text) and event["ref_char"].replace("SPACE", " ") == text[i]:
            first.setdefault(i, event)
    if list(first) != list(range(len(text))):
        return None
    points = []
    previous = None
    for event in first.values():
        stamp = int(event["timestamp_ms"])
        delay = 0 if previous is None else min(450, max(85, stamp - previous))
        previous = stamp
        if event["ref_char"] == "SPACE":
            points.append([0, 0, delay])
        else:
            points.append(position(layout, float(event["first_frame_touch_x"]),
                                   float(event["first_frame_touch_y"]), delay))
    return points


def generate(source):
    for name, digest in DIGESTS.items():
        if sha256((source / name).read_bytes()).hexdigest() != digest:
            raise ValueError(f"Unexpected source version for {name}")
    layout = json.loads((source / "keyboard_data.json").read_text())

    def trial(row):
        return ":".join(row[k] for k in ("participant_id", "task_id", "trial_id"))

    with (source / "prompt_data.csv").open(newline="") as stream:
        tasks = {trial(r): r["prompt"].lower().removesuffix(".")
                 for r in csv.DictReader(stream) if r["prompt_type"] == "phrase"}
    taps = defaultdict(list)
    with (source / "touch_data.csv").open(newline="") as stream:
        for row in csv.DictReader(stream):
            if trial(row) in tasks:
                taps[trial(row)].append(row)
    choices = defaultdict(list)
    for key, text in tasks.items():
        if not re.fullmatch("[a-z]+( [a-z]+)+", text):
            raise ValueError("Expected letters and spaces only")
        points = sequence(text, taps[key], layout)
        if points:
            choices[text].append((sha256(key.encode()).digest(), points))
    if len(choices) != 80 or any(len(v) < 4 for v in choices.values()):
        raise ValueError("Incomplete touch corpus")
    cases = []
    for text, traces in choices.items():
        # No personal identifiers, heatmaps, model scores or device timestamps.
        base = dict(typed=text, expected=text, strip=False)
        selected = sorted(traces)[:4]
        # Each prompt also has a centre control at the pace of its first trace.
        centres = []
        for c, point in zip(text, selected[0][1], strict=True):
            key = layout["keys_info"]["SPACE" if c == " " else c]
            centres.append(position(layout, key["key_center_x"], key["key_center_y"], point[2]))
        cases.append(dict(base, kind="sentence-centred", points=centres))
        for _, points in selected:
            cases.append(dict(base, kind="sentence-recorded", points=points))
    return sorted(cases, key=lambda r: sha256(json.dumps(r, sort_keys=True).encode()).digest())


def cases():
    data = FIXTURE.read_bytes()
    if sha256(data).hexdigest() != "02e03ff64868cf7a054b57b531b165adab5eef9ba5b9f0e17344051fd580f9e9":
        raise ValueError("Regenerate out/touches.jsonl with touches.py")
    return [json.loads(line) for line in data.splitlines()]


def calibration(adb):
    """Read only the blank lab keyboard. Use actual letter pitch and the centre of Space."""
    from measure import measure
    adb("shell", "am", "start", "-W", "-f", "0x10008000", "-n", "local.heliboard.lab/.Editor",
        "--es", "field", "normal")
    time.sleep(2)
    with tempfile.TemporaryDirectory() as folder:
        capture = Path(folder) / "blank.png"
        capture.write_bytes(adb("exec-out", "screencap", "-p"))
        rows = measure(capture, colour=True, width=None)
    if len(rows) != 4 or [len(r["centres"]) for r in rows[:3]] != [10, 9, 9]:
        raise ValueError("Expected the full portrait QWERTY keyboard")
    space = rows[3]["widths"].index(max(rows[3]["widths"]))
    return [rows[0]["centres"][0], rows[0]["centres"][-1], rows[0]["y"], rows[2]["y"],
            rows[3]["centres"][space], rows[3]["y"]]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    rows = generate(parser.parse_args().source)
    FIXTURE.parent.mkdir(exist_ok=True, parents=True)
    FIXTURE.write_bytes("".join(json.dumps(r) + "\n" for r in rows).encode())
    print(len(rows), sha256(FIXTURE.read_bytes()).hexdigest())

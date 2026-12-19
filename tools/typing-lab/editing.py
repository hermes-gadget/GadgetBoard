#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Check changes to actual text and selection, independently of language-model scores."""
import argparse
import json
import os
from pathlib import Path
from lab import android

CONTENT = "green blue gold red"
EXERCISES = ("cursor", "trackpad", "select", "delete", "cancel-delete", "shift", "caps", "double-space",
             "accent", "symbols", "undo", "undo-chip", "completion", "completion-move", "glide-tap", "glide-delete")


def correct(exercise, result):
    text = result["committed"]
    before = result.get("intermediate")
    start, end = result["start"], result["end"]
    if exercise in ("cursor", "trackpad"):
        return text == CONTENT and 0 < start == end < len(CONTENT)
    if exercise == "select":
        return text == CONTENT and min(start, end) < max(start, end) == len(CONTENT)
    if exercise == "delete":
        return text == CONTENT and before != text and CONTENT.startswith(before) and result["clicked"]
    if exercise == "cancel-delete":
        return text == CONTENT and start == end == len(CONTENT)
    if exercise == "accent":
        return text in ("é", "è", "ê", "ë", "ē", "ę")
    if exercise == "undo":
        return before == "friend." and result["restored"] == "freind" and text == "freind "
    if exercise == "undo-chip":
        return before == "the " and text == "teh" and result["clicked"]
    if exercise == "completion":
        return before == "tomorr" and text in ("tomorrow", "tomorrow ") and result["clicked"]
    if exercise == "completion-move":
        return text == "tomorr" and start == end == 1
    if exercise == "glide-delete":
        return before == "world" and text == ""
    return text == {"shift": "Abc", "caps": "AB", "double-space": "ok. ",
                    "symbols": "1x", "glide-tap": "hello world."}[exercise]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--install", action="store_true")
    parser.add_argument("--web", action="store_true")
    parser.add_argument("--only", nargs="+", choices=EXERCISES, default=EXERCISES)
    args = parser.parse_args()
    exercises = args.only
    cases = [dict(id=e, exercise=e, mode="web" if args.web else "normal", learn=True,
                  prefix=CONTENT if e in EXERCISES[:5] else "", typed="") for e in exercises]
    serial = os.environ["ANDROID_SERIAL"]
    total = good = 0
    with args.output.open("w") as out:
        for row in android(cases, serial, args.install, "helium314.keyboard.personal"):
            name = row["id"]
            row["correct"] = correct(name, row)
            total += 1
            good += row["correct"]
            print(json.dumps(row, ensure_ascii=False), file=out, flush=True)
            print("PASS" if row["correct"] else "FAIL", name, "" if row["correct"] else row, flush=True)
    print(f"{good}/{total} editing exercises")
    if good != len(exercises):
        raise SystemExit(1)


if __name__ == "__main__":
    main()

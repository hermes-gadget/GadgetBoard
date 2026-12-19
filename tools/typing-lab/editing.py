#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Check changes to actual text and selection, independently of language-model scores."""
import argparse
import json
import os
from pathlib import Path
from lab import android

CONTENT = "green blue gold red"
WITH_TEXT = ("cursor", "trackpad", "select", "select-cross", "delete", "cancel-delete",
             "delete-move", "delete-private", "delete-after-private")
EXERCISES = WITH_TEXT + ("shift", "caps", "double-space", "accent", "symbols", "undo", "undo-chip",
                         "completion", "completion-move", "glide-tap", "glide-delete")


def correct(exercise, result):
    text = result["committed"]
    before = result.get("intermediate")
    start, end = result["start"], result["end"]
    if exercise in ("cursor", "trackpad"):
        return text == CONTENT and 0 < start == end < len(CONTENT)
    if exercise == "select":
        return text == CONTENT and min(start, end) < max(start, end) == len(CONTENT)
    if exercise == "select-cross":
        return text == CONTENT and min(start, end) == 10 < max(start, end)
    if exercise in ("delete", "delete-after-private"):
        return text == CONTENT and before == "green blue gold" and result["clicked"]
    if exercise in ("delete-move", "delete-private"):
        return (before == text == "green blue gold" and not result["clicked"]
                and start == end == (1 if exercise == "delete-move" else len(text)))
    if exercise == "cancel-delete":
        return text == CONTENT and start == end == len(CONTENT)
    if exercise == "accent":
        return text in ("é", "è", "ê", "ë", "ē", "ę")
    if exercise == "undo":
        return before == "friend." and result["restored"] == "freind." and text == "freind. "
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
    cases = [dict(id=e, exercise="delete" if e == "delete-after-private" else e,
                  mode="web" if args.web else "normal", learn=e != "delete-private",
                  prefix=CONTENT if e in WITH_TEXT else "", typed="") for e in exercises]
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

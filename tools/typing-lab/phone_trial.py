#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Summarise a local copy of the two-day phone scorecard. Never print its notes."""
import argparse
import csv
import math
from pathlib import Path
from statistics import median


TEMPLATE = Path(__file__).resolve().parents[2] / "docs" / "phone-trial.csv"
KEYS = ("day", "message", "order", "keyboard")
COUNTS = ("unintended_taps", "unwanted_replacements", "manual_repairs", "errors_left")
KEYBOARDS = ("GadgetBoard", "Gboard", "iPhone")


def load(path):
    with path.open(encoding="utf-8-sig", newline="") as handle:
        return list(csv.DictReader(handle))


def scores(rows):
    def identity(row):
        return tuple(row.get(k) for k in KEYS)

    expected = {identity(r) for r in load(TEMPLATE)}
    if len(expected) != 120 or len(rows) != 120 or {identity(r) for r in rows} != expected:
        raise ValueError("Use each of the 120 original day, message, order and keyboard combinations once.")
    for line, row in enumerate(rows, 2):
        values = [row.get(k, "") for k in ("seconds", *COUNTS)]
        if not any(values):
            continue
        try:
            duration = float(values[0])
            counts = tuple(map(int, values[1:]))
            if not math.isfinite(duration) or duration <= 0 or min(counts) < 0:
                raise ValueError
        except (TypeError, ValueError):
            raise ValueError(f"Row {line} requires a positive time and four non-negative counts.") from None
        yield row["day"], row["keyboard"], duration, counts


def summarise(rows):
    measured = list(scores(rows))
    for day in ("1", "2"):
        yield f"Day {day}   Keyboard      Done   Median   Taps  Replacements  Repairs  Errors"
        groups = {}
        for name in KEYBOARDS:
            data = [(t, c) for d, k, t, c in measured if d == day and k == name]
            if not data:
                yield f"        {name:12}  0/20"
                continue
            seconds = median(t for t, _ in data)
            taps, changes, repairs, errors = map(sum, zip(*(c for _, c in data)))
            yield (f"        {name:12} {len(data):2}/20  {seconds:5.2f}s {taps:6} {changes:13}"
                   f" {repairs:8} {errors:7}")
            if len(data) == 20 and not errors:
                groups[name] = (seconds, repairs)
        for reference in KEYBOARDS[1:]:
            if not {"GadgetBoard", reference} <= groups.keys():
                yield f"  Comparison with {reference} pending complete, corrected messages."
                continue
            seconds, repairs = groups["GadgetBoard"]
            base, base_repairs = groups[reference]
            result = "met" if seconds <= 1.1 * base and repairs <= base_repairs else "missed"
            yield (f"  Compared with {reference}, time {seconds / base - 1:+.1%}, "
                   f"repairs {repairs - base_repairs:+d}. Daily targets {result}.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scorecard", type=Path)
    try:
        print("\n".join(summarise(load(parser.parse_args().scorecard))))
    except ValueError as error:
        parser.error(str(error))

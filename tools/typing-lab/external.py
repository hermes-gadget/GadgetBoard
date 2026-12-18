# SPDX-License-Identifier: GPL-3.0-only
"""Compare alternative ranking on Roger Mitton format lists supplied separately."""
import argparse
from collections import defaultdict
import re
from pathlib import Path
import subprocess
from lab import ROOT
from cases import DEVELOPMENT


def pairs(file):
    # Only unambiguous, alphabetic non-identical errors. No personal data or
    # external corpora are redistributed. Ignore counts on the Holbrook list.
    targets = defaultdict(set)
    target = None
    for line in file.read_text(encoding='latin1').splitlines():
        if line.startswith("$"):
            target = line[1:].lower()
        elif line and target:
            w = line.split()[0].lower()
            targets[w].add(target)
    for w, options in targets.items():
        if len(options) != 1:
            continue
        correct = next(iter(options))
        if (re.fullmatch("[a-z]{2,30}", w) and re.fullmatch("[a-z]{2,30}", correct)
                and w != correct and not correct.startswith(tuple(DEVELOPMENT))):
            yield w, correct


def run(data, stock, locale):
    proc = subprocess.run([ROOT / "out/native", ROOT / f"../../app/src/main/assets/dicts/main_{locale}.dict",
                           *(["--stock"] if stock else [])],
                          input="".join(f"{word} 0 clean -\n" for word,_ in data),
                          text=True, capture_output=True, check=True)
    rows = proc.stdout.splitlines()
    assert len(rows) == len(data)
    for (_, target), row in zip(data,rows):
        us, valid, *fields = row.split("\t")
        if int(valid) >= 0:  # A real word has no unambiguous correction without context.
            continue
        ranked = [word.lower() for word in fields[::3]][::-1]
        yield ranked[:1] == [target], target in ranked[:3], int(us)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("files", type=Path, nargs="+")
    parser.add_argument("--locale", default="en-GB", choices=["en-GB","en-US"])
    args = parser.parse_args()
    for file in args.files:
        data = list(pairs(file))
        for stock in (True, False):
            rows = list(run(data, stock, args.locale))
            first, top, times = zip(*rows)
            print(file.name, args.locale, "stock" if stock else "candidate", len(rows),
                  sum(first), sum(top), f"p95 {sorted(times)[int(len(rows)*.95)] / 1000:.2f}ms", flush=True)

#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Make a local, reproducible UK test set. Never bundle or commit the source words."""
import argparse
from hashlib import sha256
from pathlib import Path

from cases import bank, cases, seed
from external import pairs
from message_cases import LEXICONS, SKIP

BIRKBECK = "ed7d8c91961a1201632351943571e77af2011cdf45d24304c4d7cad6cf77ea15"


def distance(a, b):
    """Unit edit costs, including one for an adjacent transposition."""
    prev = list(range(len(b) + 1))
    for i, c in enumerate(a, 1):
        row = [i]
        for j, d in enumerate(b, 1):
            cost = min(prev[j-1] + (c != d), prev[j] + 1, row[-1] + 1)
            if i > 1 and j > 1 and c == b[j-2] and d == a[i-2]:
                cost = min(cost, older[j-2] + 1)
            row.append(cost)
        older, prev = prev, row
    return prev[-1]


def reserved(target):
    return seed("holdout:" + target) % 2 == 0


def other_words():
    # A synthetic typo can also occur in the corpus with a different answer.
    words = set(bank("en-GB"))
    for suite in ("smoke", "suite", "messages", "regional", "context", "everyday"):
        for row in cases(suite, "en-GB"):
            for field in ("typed", "expected"):
                words.update(row[field].lstrip("^").lower().split())
    return words


def generate(corpus, uk, us):
    for path, expected in zip((corpus, uk, us), (BIRKBECK, *LEXICONS)):
        if sha256(path.read_bytes()).hexdigest() != expected:
            raise ValueError(f"Wrong source version: {path}")
    british = set(uk.read_text().splitlines())
    known = {w.lower() for w in british | set(us.read_text().splitlines())}
    excluded = other_words()
    # One entry per target. Select independently of every keyboard's dictionary and results.
    selected = {}
    for word, target in sorted(pairs(corpus), key=lambda p: seed(p[0])):
        if target in selected or target in excluded or target not in british or not reserved(target):
            continue
        if word in known or word in excluded or target in SKIP or word in SKIP:
            continue
        if not (4 <= len(word) <= 18 and 4 <= len(target) <= 18):
            continue
        edits = distance(word, target)
        if 2 <= edits <= min(4, len(target) // 2):
            selected[target] = (word, edits)
        if len(selected) == 500:
            break
    if len(selected) != 500:
        raise ValueError("Insufficient eligible targets")
    return "".join(f"{w}\t{t}\t{edits}\n" for t, (w, edits) in selected.items())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("birkbeck", "british", "american"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    print(generate(args.birkbeck, args.british, args.american), end="")

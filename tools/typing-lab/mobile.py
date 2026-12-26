#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Freeze slips from Aalto's mobile typing study. Only the aggregate report is public."""
import argparse
import csv
from hashlib import sha256
from pathlib import Path
import re

from cases import seed
from message_cases import LEXICONS

SENTENCES = "d3804cc4af2208c511870c844e6e4e389fe12f2801a70e933befd49b46a067d4"
SECTIONS = "bbb27d7f8764d40ebafc60e9b342cd55ab9fef695718da01dce6d63e0d9552ee"
TOKEN = re.compile("[a-z]{1,20}")


def slip(prompt, response):
    """One changed word with a preceding word, both replayable on a lower-case QWERTY layout."""
    source, entered = prompt.split(), response.split()
    if len(source) != len(entered):
        return None
    changes = [i for i, pair in enumerate(zip(source, entered)) if pair[0] != pair[1]]
    if len(changes) != 1 or changes[0] == 0:
        return None
    i = changes[0]
    prefix, typed, target = source[i - 1], entered[i], source[i]
    if target[-1] in ".,?!" and typed.endswith(target[-1]):
        typed, target = typed[:-1], target[:-1]
    if all(TOKEN.fullmatch(s) for s in (prefix, typed, target)):
        return prefix, typed, target


def generate(sentences, sections, uk):
    for source, digest in ((sentences, SENTENCES), (sections, SECTIONS), (uk, LEXICONS[0])):
        actual = sha256()
        with source.open("rb") as stream:
            for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                actual.update(chunk)
        if actual.hexdigest() != digest:
            raise ValueError(f"Unexpected source version for {source.name}")
    with sentences.open(encoding="latin1", newline="") as stream:
        prompts = {num: text for num, text, _ in csv.reader(stream, escapechar="\\")}
    # Choose one section per volunteer by ID hash, independent of error type or keyboard performance.
    selected = {}
    with sections.open(encoding="latin1", newline="") as stream:
        for row in csv.reader(stream, escapechar="\\"):
            if len(row) != 27 or row[20:23] != ["0", "0", "0"]:  # N_SWYP, N_PRED, N_AUTO
                continue
            section, prompt, volunteer, text = row[:4]
            error = slip(prompts[prompt], text)
            if error:
                trial = seed("section:" + section), error
                selected[volunteer] = min(trial, selected.get(volunteer, trial))
    # Label potential real-word slips only after the sample is fixed.
    words = {word.lower() for word in uk.read_text().splitlines()}
    sample = sorted(selected.items(), key=lambda item: seed("mobile:" + item[0]))[:500]
    if len(sample) != 500:
        raise ValueError("Insufficient eligible samples")
    for _, (_, (prev, typed, target)) in sample:
        yield prev, typed, target, "listed" if typed in words else "unlisted"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("sentences", "sections", "uk"):
        parser.add_argument(arg, type=Path)
    args = parser.parse_args()
    for line in generate(args.sentences, args.sections, args.uk):
        print(*line, sep="\t")

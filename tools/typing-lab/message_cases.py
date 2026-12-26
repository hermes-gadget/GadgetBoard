#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Freeze full-message trials from held-out English Tatoeba CC0 sentences."""
import argparse
import bz2
from hashlib import sha256
from pathlib import Path
import re

from cases import EXCLUDED, bank, mutations
from next_words import EXCLUDE, NO_OUTPUT, SOURCE


LEXICONS = ("7424d6682301dc86f73b0a5c8c53f0ba4c9f0a41fb2d1cb7e5fe7f8a04f15fb0",
            "9f513f1ceadb6a01c5485b7dbdfd5118dc66cd70b59cae2851292112d4066a32")
QUOTAS = {"space": 25, "sound": 95, "transpose": 95, "omit": 95, "repeat": 95, "neighbour": 95}
# Keep potentially distressing examples out of public testing screenshots.
SKIP = EXCLUDE | NO_OUTPUT | set("""
abuse abortion assault bomb bullet cancer dead death died dying fetus gun idiot
police prison rape rude sexual shots stupid trauma violence war
""".split())


def held_out(source, common):
    # Use the prediction generator's normalisation and test bucket. Requiring one
    # period and no other punctuation keeps every test on the letter keyboard.
    seen = set()
    with bz2.open(source, "rt", encoding="utf-8") as data:
        for line in data:
            number, language, text, _ = line.rstrip("\n").split("\t")
            if language != "eng" or len(text) > 44 or not re.fullmatch(r"[A-Z][a-z]*(?: [a-z]+){2,8}\.", text):
                continue
            key = text[:-1].lower()
            if key in seen or sha256(key.encode()).digest()[0] % 10 != 0:
                continue
            seen.add(key)
            words = key.split()
            if any(w in SKIP or (w not in common and w != "i") for w in words):
                continue
            yield number, text[:-1], words


def pool(source, common, known):
    previous = bank("en-GB").keys() | bank("en-US").keys()
    for number, original, words in held_out(source, common):
        for pos, word in enumerate(words):
            if word.startswith(EXCLUDED):
                continue
            if pos + 1 < len(words) and not words[pos+1].startswith(EXCLUDED):
                joined = word + words[pos+1]
                if 5 <= len(joined) <= 12 and joined not in known:
                    yield "space", word + " " + words[pos+1], number, pos, joined, original
            if len(word) < 4 or word in previous:
                continue
            for kind in QUOTAS:
                if kind == "space":
                    continue
                for typo in mutations(word, kind):
                    if typo not in known:
                        yield kind, word, number, pos, typo, original


def freeze(source, british, american):
    for path, digest in zip((source, british, american), (SOURCE, *LEXICONS)):
        if sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(f"Different source file at {path}")
    uk, us = (set(path.read_text().splitlines()) for path in (british, american))
    known = {word.lower() for word in uk | us}
    # Select without any scores, dictionary ranks or typing feedback.
    def order(row):
        return sha256(str(row).encode()).digest()

    options = sorted(pool(source, uk & us, known), key=order)
    seen, targets, typed = set(), set(), set()
    selected = []
    for error, quota in QUOTAS.items():
        for kind, target, number, pos, typo, original in options:
            if kind != error or number in seen or target in targets or typo in typed:
                continue
            seen.add(number)
            targets.add(target)
            typed.add(typo)
            selected.append((number, kind, pos, typo, original))
            quota -= 1
            if quota == 0:
                break
        if quota:
            raise ValueError(f"Missing {quota} trials for {error}")
    return "".join("\t".join(map(str, row)) + "\n" for row in sorted(selected, key=order))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cc0", type=Path)
    parser.add_argument("british", type=Path)
    parser.add_argument("american", type=Path)
    args = parser.parse_args()
    print(freeze(args.cc0, args.british, args.american), end="")

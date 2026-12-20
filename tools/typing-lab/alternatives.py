#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Optional host-only comparison of spelling engines. Print aggregates only."""
import argparse
import csv
from collections import Counter
from hashlib import sha256
from importlib.resources import files
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from zipfile import ZipFile

from british_words import OUTPUT, probabilities
from difficult import BIRKBECK, other_words
from lab import native
from message_cases import LEXICONS

ANNOTATIONS = "5c10e36886fdba25e4c78ace49c0ade6a97fe87ac1f1d9f7d50efac784eccb05"
SMS = "1587ea43e58e82b14ff1f5425c88e17f8496bfcdb67a583dbff9eefaf9963ce3"
WORD = re.compile("[a-z]{2,30}")


def validate(path, digest):
    if sha256(path.read_bytes()).hexdigest() != digest:
        raise ValueError(f"Unexpected source version for {path.name}")


def trials(annotations, sms, birkbeck):
    validate(annotations, ANNOTATIONS)
    validate(sms, SMS)
    validate(birkbeck, BIRKBECK)
    # Keep repeated naturally occurring errors. The second slice excludes
    # previously exercised spellings and gives each distinct pair one vote.
    pairs = []
    with annotations.open() as source:
        for row in csv.DictReader(source, delimiter="\t"):
            w, t = row["Misspelling"].lower(), row["Correction"].lower()
            if row["Type"] == "M" and w != t and WORD.fullmatch(w) and WORD.fullmatch(t):
                pairs.append((w, t))
    seen = other_words()
    for line in birkbeck.read_text(encoding="latin1").splitlines():
        if line.strip():
            seen.add(line.lstrip("$").split()[0].lower())
    separate = sorted({(w, t) for w, t in pairs if w not in seen and t not in seen})

    # Count only repeated lowercase words from public non-spam messages.
    # These are unlabelled. Intervention here is not proof of an error.
    frequency = Counter()
    with ZipFile(sms) as archive:
        for line in archive.read("SMSSpamCollection").decode().splitlines():
            if line.startswith("ham\t"):
                tokens = {s.strip(".,?!:;()") for s in line[4:].split()}
                frequency.update(w for w in tokens if WORD.fullmatch(w))
    chat = sorted(w for w, count in frequency.items() if count >= 4)
    return pairs, separate, chat


def ispell(words, command):
    # Pipe mode emits one response followed by a blank line per input word.
    # Use no personal dictionary or suggestions from this machine's user.
    with tempfile.TemporaryDirectory() as home:
        env = dict(os.environ, HOME=home)
        proc = subprocess.run([*command, "-a"], text=True, check=True, env=env,
                              input="\n".join(words) + "\n", capture_output=True)
    answers = [line for line in proc.stdout.splitlines()[1:] if line]
    for word, line in zip(words, answers, strict=True):
        if line[0] in "*+-":
            yield [word]
        elif line[0] == "#":
            yield []
        elif line[0] in "&?":
            yield [w.lower() for w in line.partition(": ")[2].split(", ")[:3]]
        else:
            raise ValueError("Unrecognised ispell response")


def symspell(words, british=None):
    from symspellpy import SymSpell, Verbosity
    engine = SymSpell(max_dictionary_edit_distance=2, prefix_length=7)
    if british:
        # A UK comparison using the same word list as the message generator.
        # Rank same-distance candidates with the bundled UK dictionary.
        validate(british, LEXICONS[0])
        terms = sorted({w for w in british.read_text().splitlines() if WORD.fullmatch(w)})
        for word, frequency in probabilities(terms):
            engine.create_dictionary_entry(word, max(1, frequency + 1))
    else:
        frequency = files("symspellpy").joinpath("frequency_dictionary_en_82_765.txt")
        if not engine.load_dictionary(frequency, 0, 1):
            raise RuntimeError("Missing SymSpell dictionary")
    for word in words:
        picks = engine.lookup(word, Verbosity.ALL)
        # The other checkers stop as soon as they recognise a word.
        yield [word] if picks and picks[0].distance == 0 else [s.term for s in picks[:3]]


def keyboard(words, protected=()):
    tests = [dict(id=i, typed=w) for i, w in enumerate(words)]
    for w, row in zip(words, native(tests, "en-GB"), strict=True):
        if row["probability"] >= 0 or w in protected:
            yield [w]
        else:
            yield [v.lower() for v in row["strip"]]


def measure(pairs, separate, chat, guesses):
    def accuracy(rows):
        return dict(n=len(rows), first=sum(guesses[w][:1] == [t] for w, t in rows),
                    top3=sum(t in guesses[w] for w, t in rows),
                    no_choice=sum(not guesses[w] for w, t in rows))

    def changes(words):
        return dict(n=len(words), changed=sum(bool(guesses[w]) and guesses[w][0] != w for w in words),
                    no_choice=sum(not guesses[w] for w in words))

    return dict(all_errors=accuracy(pairs), separate_pairs=accuracy(separate),
                correct_spellings=changes(sorted({t for _, t in pairs})), sms_vocabulary=changes(chat))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("engine", choices=("native", "native-preserve", "hunspell", "aspell", "symspell", "symspell-uk"))
    for name in ("annotations", "sms", "birkbeck"):
        parser.add_argument(name, type=Path)
    parser.add_argument("--hunspell-dict", default="en_GB")
    parser.add_argument("--british", type=Path, default=Path("/usr/share/dict/british-english"))
    args = parser.parse_args()
    pairs, separate, chat = trials(args.annotations, args.sms, args.birkbeck)
    words = sorted(set(chat) | {w for pair in pairs for w in pair})
    run = {
        "native": lambda: keyboard(words),
        "native-preserve": lambda: keyboard(words, set(OUTPUT.read_text(encoding="ascii").splitlines())),
        "hunspell": lambda: ispell(words, ["hunspell", "-d", args.hunspell_dict, "-i", "UTF-8", "-p", "/dev/null"]),
        "aspell": lambda: ispell(words, ["aspell", "--lang=en_GB-ise", "--personal=/dev/null",
                                       "--dont-save-repl", "--sug-mode=normal"]),
        "symspell": lambda: symspell(words),
        "symspell-uk": lambda: symspell(words, args.british),
    }[args.engine]
    guesses = dict(zip(words, run(), strict=True))
    print(json.dumps(dict(engine=args.engine, **measure(pairs, separate, chat, guesses))))


if __name__ == "__main__":
    main()

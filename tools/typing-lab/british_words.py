#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Reproduce the UK spelling supplement without reading any benchmark or typing history."""
import argparse
from hashlib import sha256
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parent
ASSETS = ROOT / "../../app/src/main/assets"
OUTPUT = ASSETS / "spelling/en-GB.txt"
DICTIONARY = ASSETS / "dicts/main_en-GB.dict"
ASPELL = ["aspell", "--lang=en_GB-ise", "--personal=/dev/null", "--dont-save-repl"]
EXPECTED = "9cabe611e087dd45ee2ff32fcc134035daa395539498b0cc98fa7555029521f0"


def probabilities(terms):
    result = subprocess.run([ROOT / "out/native", DICTIONARY], text=True, check=True,
                            input="".join(f"{w} 0 probability -\n" for w in terms), capture_output=True)
    for word, row in zip(terms, result.stdout.splitlines(), strict=True):
        yield word, int(row.split()[1])


def supplement(hunspell_dict, home):
    def run(command, data=""):
        return subprocess.run(command, input=data, capture_output=True, check=True, text=True,
                              env={**os.environ, "HOME": home, "LC_ALL": "C.UTF-8"}).stdout

    master = run([*ASPELL, "dump", "master"])
    expanded = run(["aspell", "--lang=en", "--personal=/dev/null", "expand"], master)
    # Only protect whole words. Short strings are especially ambiguous during typing.
    terms = sorted({w for w in expanded.split() if re.fullmatch("[a-z]{6,30}", w)})
    missing = {w for w, p in probabilities(terms) if p < 0}
    text = "".join(w + "\n" for w in sorted(missing))
    rejected = set(run([*ASPELL, "list"], text).splitlines())
    rejected.update(run(["hunspell", "-d", hunspell_dict, "-i", "UTF-8", "-p", "/dev/null", "-l"],
                        text).splitlines())
    return "".join(w + "\n" for w in sorted(missing - rejected)).encode("ascii")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--hunspell-dict", default="en_GB")
    parser.add_argument("--check", action="store_true", help="Check the packaged file instead of writing stdout")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as home:
        words = supplement(args.hunspell_dict, home)
    if sha256(words).hexdigest() != EXPECTED:
        raise SystemExit("Unexpected dictionary versions. See tools/typing-lab/README.md.")
    if args.check:
        if OUTPUT.read_bytes() != words:
            raise SystemExit("Bundled UK words differ from the generated file")
    else:
        sys.stdout.buffer.write(words)

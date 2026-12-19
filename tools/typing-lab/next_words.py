#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Build and evaluate the small English next-word table from Tatoeba's CC0 subset."""
import argparse
import bz2
from collections import Counter, defaultdict
from hashlib import sha256
import json
from pathlib import Path
import re
import zlib
from lab import native

SOURCE = "5f618742ccf2485934b2f56573d6b4f61bc7a6ccc6e87e0c12ddb6a47f554cfa"
LOCALES = ("en-GB", "en-US")
# Avoid unsolicited explicit or violent phrases. This only filters generated
# suggestions. The user can still type these words and add them to My words.
EXCLUDE = {"fuck", "kill", "killed", "kills", "murdered", "sex", "suicide", "racist"}
# Case-folding loses proper noun capitalisation. Keep regional variants out of
# this shared table and let the selected dictionary supply them.
NO_OUTPUT = {"america", "american", "twitter", "color"}


def phrases(source):
    """Group duplicated sentences, even when punctuation or capitalisation differs."""
    seen = set()
    with bz2.open(source, "rt", encoding="utf-8") as raw:
        for line in raw:
            _, language, text, _ = line.rstrip("\n").split("\t")
            if language != "eng":
                raise ValueError("Expected English CC0 data")
            text = text.replace("’", "'")
            key = " ".join(re.findall(r"[a-z]+(?:'[a-z]+)?", text.lower()))
            if not key or key in seen:
                continue
            seen.add(key)
            split = sha256(key.encode()).digest()[0] % 10
            for phrase in re.split("[^a-zA-Z' ]", text):
                words = []
                for word in phrase.split():
                    if not re.fullmatch("[A-Za-z]+(?:'[a-z]+)?", word) or len(word) > 22:
                        if len(words) > 1:
                            yield split, words
                        words = []
                        continue
                    words.append(word if word == "I" or word.startswith("I'") else word.lower())
                if len(words) > 1:
                    yield split, words


def count_phrases(source):
    counts = defaultdict(Counter)
    frequency = Counter()
    test = []
    for split, words in phrases(source):
        if split == 1:  # Development examples do not enter the table or the final score.
            continue
        if split != 0:
            frequency.update(words)
        for i, word in enumerate(words[1:], 1):
            context = tuple(w.lower() for w in words[max(i-2, 0):i])
            if split == 0:
                test.append((context, word))
            else:
                counts[context][word] += 1
                if len(context) == 2:
                    counts[context[-1:]][word] += 1
    return counts, frequency, test


def eligible(words, locale):
    tests = [dict(id=w, typed=w, variation="probability") for w in sorted(words)]
    return {r["id"] for r in native(tests, locale) if r["probability"] > 0}


def build(counts, frequency, valid):
    table = {}
    valid = valid - EXCLUDE
    allowed = valid | {"i", "i'm", "i'd", "i've", "i'll"}
    for context, choices in counts.items():
        if not all(w in allowed for w in context):
            continue
        ranked = sorted((-n, -frequency[w], w) for w, n in choices.items()
                        if n >= 3 and frequency[w] >= 40 and w in valid and w not in NO_OUTPUT)
        if ranked:
            table[context] = tuple(w for _, _, w in ranked[:3])
    return table


def predict(table, context, original):
    choices = list(table.get(context, ()))
    if len(context) == 2:
        choices.extend(table.get(context[-1:], ()))
    return tuple(dict.fromkeys(choices + list(original)))[:3]


def evaluate(test, table, locale):
    # Measure each existing dictionary at the same final word. The two bundled
    # English dictionaries have no next-word lookup beyond that one word.
    prompts = [dict(id=w, prefix=w, typed="a", variation="next")
               for w in sorted({context[-1] for context, _ in test})]
    base = {row["id"]: row["strip"] for row in native(prompts, locale)}
    results = {}
    for label, extra in (("dictionary", {}), ("combined", table)):
        coverage = first = three = 0
        for context, target in test:
            choices = predict(extra, context, base[context[-1]])
            coverage += bool(choices)
            first += bool(choices) and choices[0] == target
            three += target in choices
        results[label] = dict(coverage=coverage, first=first, top3=three)
    return results


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("source", type=Path)
    args.add_argument("output", type=Path)
    args.add_argument("--report", type=Path)
    opts = args.parse_args()
    if sha256(opts.source.read_bytes()).hexdigest() != SOURCE:
        args.error("Expected the 12 December 2026 CC0 snapshot. Check the source and licence before updating it.")
    counts, frequency, test = count_phrases(opts.source)
    vocabulary = set(frequency) | {w for context in counts for w in context}
    valid = set.intersection(*(eligible(vocabulary, locale) for locale in LOCALES))
    table = build(counts, frequency, valid)
    data = "".join(" ".join(key) + "\t" + " ".join(words) + "\n"
                   for key, words in sorted(table.items())).encode("ascii")
    opts.output.parent.mkdir(parents=True, exist_ok=True)
    opts.output.write_bytes(data)
    print(len(table), "contexts,", len(data), "bytes,", len(zlib.compress(data, 9)), "bytes compressed")
    if opts.report:
        report = {"source_sha256": SOURCE, "asset_sha256": sha256(data).hexdigest(),
                  "contexts": len(table), "test_positions": len(test)}
        for locale in LOCALES:
            report[locale] = evaluate(test, table, locale)
        opts.report.write_text(json.dumps(report, indent=2) + "\n")


if __name__ == "__main__":
    main()

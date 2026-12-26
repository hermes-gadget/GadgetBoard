# SPDX-License-Identifier: GPL-3.0-only
from collections import Counter
from hashlib import sha256
from pathlib import Path
import unittest

from cases import EXCLUDED, bank, cases, mutations
from lab import score
from message_cases import QUOTAS
from report import count, subsets


class MessageTests(unittest.TestCase):
    def test_frozen_sentences_and_locales(self):
        source = Path(__file__).with_name("messages.tsv")
        self.assertEqual(sha256(source.read_bytes()).hexdigest(),
                         "b3f3e33a49b1743ae38899d7fcc380ee2adf1c6d582d8af82d59ed72ce5f5ab3")
        uk, us = (cases("messages", locale) for locale in ("en-GB", "en-US"))
        self.assertEqual(len(uk), 500)
        for key in ("source_id", "typed", "expected"):
            self.assertEqual(len({row[key] for row in uk}), 500)
        self.assertEqual([dict(row, id=row["id"].replace("en-GB", "en-US")) for row in uk], us)
        self.assertEqual(Counter(row["kind"].removeprefix("sentence-") for row in uk), QUOTAS)

    def test_one_error_outside_the_development_families(self):
        previous = bank("en-GB").keys() | bank("en-US").keys()
        for case in cases("messages", "en-GB"):
            kind = case["kind"].removeprefix("sentence-")
            self.assertRegex(case["typed"], r"^\^[a-z]+(?: [a-z]+)+$")
            self.assertEqual(case["end"], ".")
            self.assertNotIn("prefix", case)
            self.assertNotIn("learn", case)
            text = case["expected"].lower()
            self.assertEqual(sha256(text.encode()).digest()[0] % 10, 0)
            words = text.split()
            raw = case["typed"][1:].split()
            pos = case["target_index"]
            self.assertFalse(words[pos].startswith(EXCLUDED))
            if kind == "space":
                self.assertFalse(words[pos+1].startswith(EXCLUDED))
                self.assertEqual(raw[pos], words[pos] + words[pos+1])
                words[pos:pos+2] = [raw[pos]]
            else:
                self.assertNotIn(words[pos], previous)
                self.assertIn(raw[pos], mutations(words[pos], kind))
                words[pos] = raw[pos]
            self.assertEqual(raw, words)

    def test_whole_editor_text_matters(self):
        case = cases("messages", "en-GB")[0]
        correct = case["expected"] + "."
        rows = [score(case, {"committed": text}) for text in
                (correct, correct.lower(), correct[1:], correct[:-1], case["typed"][1:] + ".")]
        stats = count(subsets("messages", rows)["all"])
        self.assertEqual((stats["hits"], stats["n"]), (1, 5))
        self.assertNotIn("top3", stats)
        self.assertNotIn("pre_separator_mismatches", stats)

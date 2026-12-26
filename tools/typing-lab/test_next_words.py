# SPDX-License-Identifier: GPL-3.0-only
import bz2
from collections import Counter
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from next_words import EXCLUDE, NO_OUTPUT, build, phrases, predict


class NextWordTest(unittest.TestCase):
    def test_punctuation_cannot_duplicate_a_sentence_across_splits(self):
        with tempfile.TemporaryDirectory() as folder:
            sample = Path(folder) / "tiny.tsv.bz2"
            with bz2.open(sample, "wt") as out:
                out.write("1\teng\tHi, thank you!\tuser\n2\teng\thi thank you.\tuser\n")
            self.assertEqual([words for _, words in phrases(sample)], [["thank", "you"]])

    def test_thresholds_and_dictionary_gate(self):
        counts = {("a",): Counter(new=9, big=12, nice=2, little=4, good=4)}
        totals = Counter(new=70, big=70, nice=60, little=32, good=550)
        self.assertEqual({("a",): ("new", "good")}, build(counts, totals, {"a", "new", "nice", "little", "good"}))

    def test_backoff_then_dictionary(self):
        table = {("a", "bit"): ("of",), ("bit",): ("of", "more")}
        self.assertEqual(("of", "more", "by"), predict(table, ("a", "bit"), ("by", "with")))

    def test_shipped_table_sorted_filtered_and_matches_report(self):
        root = Path(__file__).resolve().parents[2]
        data = (root / "app/src/main/assets/predictions/en.tsv").read_bytes()
        report = json.loads((root / "docs/typing-v5.0.2/next-words.json").read_text())
        self.assertEqual(report["asset_sha256"], hashlib.sha256(data).hexdigest())
        keys = []
        for line in data.decode("ascii").splitlines():
            key, outputs = line.split("\t")
            keys.append(key)
            self.assertIn(len(key.split()), (1, 2))
            self.assertEqual(key, key.lower())
            self.assertIn(len(outputs.split()), (1, 2, 3))
            self.assertFalse((EXCLUDE | NO_OUTPUT).intersection(outputs.split()))
        self.assertEqual(keys, sorted(set(keys)))
        self.assertEqual(len(keys), report["contexts"])

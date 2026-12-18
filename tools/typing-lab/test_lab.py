# SPDX-License-Identifier: GPL-3.0-only
import unittest
from collections import Counter

from cases import cases, DEVELOPMENT
from lab import interval, score


class LabTest(unittest.TestCase):
    def test_disjoint_from_development_and_deterministic(self):
        for locale in ("en-GB", "en-US"):
            batch = cases("suite", locale)
            self.assertEqual(batch, cases("suite", locale))
            self.assertEqual(len(set(c["id"] for c in batch)), 1500)
            self.assertEqual(Counter(c["group"] for c in batch), {"typo":500,"control":1000})
            for c in batch:
                if c["group"] == "typo":
                    self.assertNotEqual(c["typed"], c["expected"])
                self.assertFalse(c["expected"].startswith(tuple(DEVELOPMENT)), c)

    def test_glide_pairs_across_speeds(self):
        for locale in ("en-GB", "en-US"):
            batch = cases("glide", locale)
            for speed in (155,315,550):
                words = {c["typed"] for c in batch if c["duration"] == speed}
                self.assertIn("to", words)
                self.assertEqual(len(words), 200)

    def test_day_to_day_challenges(self):
        rows = cases("everyday", "en-GB")
        self.assertGreaterEqual(len(rows), 70)
        for row in rows:
            self.assertRegex(row["typed"], r"^\^?[a-z]+$")
            self.assertFalse(row.get("learn", False) and row["kind"] == "literal")
        self.assertIn("neighbour", {r["typed"] for r in rows})
        self.assertTrue(score({"kind": "next", "expected": "good", "offer": "morning"},
                              {"committed": "good ", "after": ["night", "morning"]})["offered"])

    def test_failures_are_counted(self):
        item = {"typed":"teh", "expected":"the", "undo":True}
        native = score(item, {"native":[], "strip":[]})
        self.assertFalse(native["correct"])
        self.assertIs(native["top3"], False)
        observed = score(item, {"committed":"the ", "restored":"the"})
        self.assertTrue(observed["correct"])
        self.assertFalse(observed["undo_ok"])
        self.assertIsNone(observed["top3"])

    def test_keeps_prefix_case_and_punctuation(self):
        item = {"typed":"teh", "expected":"the", "prefix":"On ", "end":"."}
        self.assertFalse(score(item, {"committed":"The."})["correct"])
        self.assertFalse(score(item, {"committed":"On the "})["correct"])
        self.assertTrue(score(item, {"committed":"On the."})["correct"])
        self.assertLess(interval(500,500)[0], 100)


if __name__ == "__main__":
    unittest.main()

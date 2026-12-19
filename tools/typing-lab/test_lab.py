# SPDX-License-Identifier: GPL-3.0-only
import unittest
from collections import Counter

from cases import cases, EXCLUDED, AMBIGUOUS
from lab import interval, score


class LabTest(unittest.TestCase):
    def test_disjoint_from_development_and_deterministic(self):
        for locale in ("en-GB", "en-US"):
            batch = cases("suite", locale)
            self.assertEqual(batch, cases("suite", locale))
            self.assertEqual(len(set(c["id"] for c in batch)), 1500)
            self.assertEqual(Counter(c["group"] for c in batch), {"typo":500,"control":1000})
            self.assertEqual(len(set(c["typed"] for c in batch)), len(batch))
            self.assertEqual(Counter(c["group"] for c in batch if c.get("end") == "."),
                             {"typo":100, "control":200})
            practice = {r["expected"] for r in cases("everyday", locale) if r["kind"] == "practice"}
            self.assertFalse(practice & {c["expected"] for c in batch})
            for c in batch:
                if c["group"] == "typo":
                    self.assertNotEqual(c["typed"], c["expected"])
                    self.assertNotIn(c["typed"], AMBIGUOUS)
                self.assertFalse(c["expected"].startswith(EXCLUDED), c)

    def test_regional_regressions_require_the_typed_variant_in_both_locales(self):
        for locale in ("en-GB", "en-US"):
            rows = cases("regional", locale)
            self.assertEqual(len({r["typed"] for r in rows}), 40)
            for uk, us in zip(rows[::2], rows[1::2]):
                self.assertEqual(uk["prefix"], us["prefix"])
                self.assertEqual(uk["end"], us["end"])
                for row in (uk, us):
                    self.assertEqual(row["typed"], row["expected"])
                replacement = us["prefix"] + us["typed"] + us["end"]
                self.assertFalse(score(uk, dict(committed=replacement))["correct"])

    def test_glide_ranking_is_only_available_on_native_engine(self):
        case = dict(kind="glide", expected="hello", duration=155)
        android = score(case, dict(committed="hello", strip=["there", "world"]))
        self.assertTrue(android["correct"])
        self.assertIsNone(android["top3"])
        self.assertTrue(score(case, dict(native=[], strip=["hello", "help"]))["top3"])

    def test_glide_pairs_across_speeds(self):
        for locale in ("en-GB", "en-US"):
            batch = cases("glide", locale)
            for speed in (155,315,550):
                words = {c["typed"] for c in batch if c["duration"] == speed}
                self.assertIn("to", words)
                self.assertEqual(len(words), 200)

    def test_compare_both_spellings_where_they_differ(self):
        for locale, expected in (("en-GB", "colour"), ("en-US", "color")):
            local = {r["typed"]:r["expected"] for r in cases("everyday", locale)
                     if r["kind"] == "local-spelling"}
            self.assertEqual(local["colur"], expected)

    def test_day_to_day_challenges(self):
        rows = cases("everyday", "en-GB")
        self.assertGreaterEqual(len(rows), 70)
        for row in rows:
            self.assertRegex(row["typed"], r"^\^?[a-z]+(?: [a-z]+)*$")
            if row["kind"].startswith("sentence"):
                self.assertFalse(row["strip"])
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

    def test_undo_preserves_punctuation_and_requires_a_correction(self):
        item = dict(typed="^teh", expected="The", end=".", undo=True)
        self.assertTrue(score(item, dict(committed="The.", restored="Teh."))["undo_ok"])
        self.assertFalse(score(item, dict(committed="The.", restored="Teh"))["undo_ok"])
        self.assertFalse(score(item, dict(committed="Teh.", restored="Teh."))["undo_ok"])


if __name__ == "__main__":
    unittest.main()

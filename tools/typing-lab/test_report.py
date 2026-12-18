# SPDX-License-Identifier: GPL-3.0-only
import unittest
from report import paired, count, subsets


class ReportTests(unittest.TestCase):
    def test_paired_comparison(self):
        a = [dict(id=i, correct=i < 8) for i in range(10)]
        b = [dict(id=i, correct=i < 2) for i in range(10)]
        self.assertEqual(paired(a, b), dict(wins=6, losses=0, ties=4, change_pp=60, paired_p=.03125))
        self.assertEqual(paired(a, a)["paired_p"], 1)
        self.assertRaises(ValueError, paired, a, b[::-1])

    def test_missing_suggestions_are_unknown(self):
        rows = [{"correct": True, "top3": None}, {"correct": False, "top3": False}]
        self.assertEqual(count(rows)["top3"], {"hits": 0, "n": 1})
        self.assertNotIn("top3", count(rows[:1]))

    def test_speeds_are_separate(self):
        rows = [dict(kind="glide", duration=d, variation="noise") for d in [155, 315, 550]]
        self.assertEqual(len(subsets("glide", rows)["315"]), 1)

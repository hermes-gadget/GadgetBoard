# SPDX-License-Identifier: GPL-3.0-only
from unittest import TestCase
from phone_trial import TEMPLATE, load, summarise


class PhoneTrialTest(TestCase):
    def test_empty_scorecard_is_not_a_result(self):
        blank = load(TEMPLATE)
        self.assertEqual(6, sum("0/20" in line for line in summarise(blank)))
        self.assertFalse(any("targets" in line for line in summarise(blank)))

    def test_each_day_and_reference_are_scored_separately(self):
        rows = load(TEMPLATE)
        for row in rows:
            row.update(seconds="10", unintended_taps="0", unwanted_replacements="0",
                       manual_repairs="0", errors_left="0", notes="private")
            if row["keyboard"] == "GadgetBoard":
                row["seconds"] = "11"
                if row["day"] == "2":
                    row["manual_repairs"] = "1"
        results = "\n".join(summarise(rows))
        self.assertEqual(2, results.count("targets met"))
        self.assertEqual(2, results.count("targets missed"))
        self.assertNotIn("private", results)
        rows[0]["errors_left"] = "1"
        self.assertFalse(any("targets met" in line for line in summarise(rows)))

    def test_reject_duplicates_and_unusable_measurements(self):
        for invalid in ({"seconds": "20"}, {"seconds": "nan", "manual_repairs": "0",
                         "unintended_taps": "0", "unwanted_replacements": "0", "errors_left": "0"}):
            rows = load(TEMPLATE)
            rows[0].update(invalid)
            with self.assertRaises(ValueError):
                list(summarise(rows))
        rows = load(TEMPLATE)
        rows[0] = rows[1]
        with self.assertRaises(ValueError):
            list(summarise(rows))

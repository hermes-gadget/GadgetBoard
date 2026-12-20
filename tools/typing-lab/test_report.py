# SPDX-License-Identifier: GPL-3.0-only
import unittest
from report import analyse, check_profiles, count, LOCALES, PACKAGES, paired, subsets


class ReportTests(unittest.TestCase):
    def test_touch_reports_only_descriptive_totals(self):
        from unittest.mock import Mock
        row = dict(id="trial", kind="sentence-recorded", expected="one two", committed="one tow ",
                   strip=False, correct=False, points=[[100, 270, 90]])
        writer = Mock()
        summary = analyse({k: [row] for k in PACKAGES}, "en-GB", "touches", writer)["sentence-recorded"]
        self.assertEqual(summary["candidate"], dict(n=1, hits=0, characters=8, edits=1))
        self.assertNotIn("paired_p", summary["relative_to"]["gboard"])
        writer.writerow.assert_not_called()

    def test_external_corpora_leave_no_words_in_public_misses(self):
        from unittest.mock import Mock
        row = dict(id="trial", group="typo", kind="unlisted", correct=False,
                   committed="original ", composing="original", typed="original", expected="different")
        for suite in ("difficult", "mobile"):
            writer = Mock()
            counts = analyse({k: [row] for k in PACKAGES}, "en-GB", suite, writer)
            self.assertEqual(counts["all-typo"]["candidate"]["unchanged_typos"], 1)
            writer.writerow.assert_not_called()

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

    def test_preserved_typo_is_distinct_from_a_wrong_replacement_or_separator(self):
        row = dict(typed="fone", prefix="My ", group="typo", composing="My fone", correct=False)
        rows = [dict(row, committed="My fone "), dict(row, end=".", committed="My fone."),
                dict(row, committed="My fine "), dict(row, committed="My fone"),
                dict(row, committed="My fo "), dict(row, committed="My ", end="."),
                dict(row, composing="My fne", committed="My fine "),
                dict(row, committed="My phone ", correct=True)]
        self.assertEqual(count(rows)["unchanged_typos"], 2)
        self.assertEqual(count(rows)["wrong_replacements"], 2)
        self.assertEqual(count(rows)["other_misses"], 3)

    def test_speeds_are_separate(self):
        rows = [dict(kind="glide", duration=d, variation="noise") for d in [155, 315, 550]]
        self.assertEqual(len(subsets("glide", rows)["315"]), 1)

    def test_catches_mismatched_setup_and_apk(self):
        profiles = {locale: {engine: dict(
            api=34, build="test", size=585, density=240, font_scale=1, navigation=2,
            lab_hash="probe", selected=f"{package}/IME", version="1", package_hash=engine,
            config=locale.replace("-", "-r"))
            for engine, package in PACKAGES.items()} for locale in LOCALES}
        check_profiles(profiles)
        us = profiles["en-US"]["candidate"]
        us["density"] = 160
        self.assertRaisesRegex(ValueError, "density", check_profiles, profiles)
        us.update(density=240, package_hash="tagged")
        self.assertRaisesRegex(ValueError, "package_hash", check_profiles, profiles)

    def test_audit_pre_separator_text_without_discarding_misses(self):
        rows = [dict(typed="^teh", composing="Teh", correct=True),
                dict(typed="teh", prefix="a ", composing="a th", correct=False)]
        summary = count(rows)
        self.assertEqual(summary["pre_separator_mismatches"], 1)
        self.assertEqual(summary["n"], 2)

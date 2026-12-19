# SPDX-License-Identifier: GPL-3.0-only
import unittest
from report import check_profiles, count, LOCALES, PACKAGES, paired, subsets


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

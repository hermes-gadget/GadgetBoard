# SPDX-License-Identifier: GPL-3.0-only
from copy import deepcopy
from importlib.util import find_spec
from pathlib import Path
import unittest
from unittest.mock import patch


@unittest.skipUnless(find_spec("cv2") and find_spec("numpy"), "optional OpenCV screenshot dependencies")
class LayoutTest(unittest.TestCase):
    def setUp(self):
        from measure import compare
        self.compare = compare
        self.rows = [dict(centres=[20 + x * 38 for x in range(n)],
                          widths=[34] * n, above_base=262 - r * 54, height=43)
                     for r, n in enumerate([10, 9, 9])]
        self.rows.append(dict(centres=[31, 79, 117, 212, 307, 355],
                              widths=[53, 34, 34, 148, 34, 53], above_base=100, height=43))
        self.bilingual = deepcopy(self.rows)
        self.bilingual[-1].update(centres=[31, 79, 117, 155, 231, 307, 355],
                                   widths=[53, 34, 34, 34, 110, 34, 53])

    def test_pitch_can_fail_even_if_each_centre_passes(self):
        changed = deepcopy(self.rows)
        changed[1]["above_base"] -= 2
        changed[0]["above_base"] += 2
        comparison = self.compare(self.rows, changed, 390)
        self.assertLess(comparison["percent_width"], 1)
        self.assertGreater(comparison["max_pitch_change_percent"], 5)
        self.assertFalse(comparison["in_target"])

    def test_geometry_requires_all_letters(self):
        self.assertTrue(self.compare(self.rows, self.rows, 390)["in_target"])
        broken = deepcopy(self.rows)
        broken[0]["centres"].pop()
        with self.assertRaises(ValueError):
            self.compare(self.rows, broken, 390)

    def test_space_shrinks_by_one_pitch_only_for_the_globe(self):
        self.assertTrue(self.compare(self.rows, self.bilingual, 390)["in_target"])
        self.bilingual[-1]["widths"][4] -= 8
        self.assertFalse(self.compare(self.rows, self.bilingual, 390)["in_target"])

    def test_rejects_the_old_three_key_bottom_row(self):
        old = deepcopy(self.rows)
        old[-1].update(centres=[54, 195, 336], widths=[93, 182, 93])
        with self.assertRaises(ValueError):
            self.compare(self.rows, old, 390)

    def test_larger_text_must_not_move_the_grid_even_within_reference_tolerance(self):
        from measure import compare_screens
        shifted = deepcopy(self.rows)
        for row in shifted:
            row["above_base"] += 1

        def capture(path, *args, **kwargs):
            if Path(path).stem == "bilingual":
                return self.bilingual
            return shifted if Path(path).stem == "keyboard-large" else self.rows

        with patch("measure.measure", side_effect=capture):
            report = compare_screens(".", "reference.png")
        self.assertTrue(report["standard_sizes_pass"])
        self.assertTrue(report["stationary"])
        self.assertFalse(report["large_text_stationary"])

    def test_cap_height_and_bottom_inset_are_independent(self):
        for field, delta in (("height", 3), ("above_base", 4)):
            changed = deepcopy(self.rows)
            for row in changed:
                row[field] += delta
            self.assertFalse(self.compare(self.rows, changed, 390)["in_target"])

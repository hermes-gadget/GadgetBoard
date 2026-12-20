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
                          above_base=262 - r * 54, height=43)
                     for r, n in enumerate([10, 9, 9, 3])]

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

    def test_larger_text_must_not_move_the_grid_even_within_reference_tolerance(self):
        from measure import compare_screens
        shifted = deepcopy(self.rows)
        for row in shifted:
            row["above_base"] += 1

        def capture(path, *args, **kwargs):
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

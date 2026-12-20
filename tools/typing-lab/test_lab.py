# SPDX-License-Identifier: GPL-3.0-only
import unittest
from collections import Counter
from unittest.mock import patch

from alternatives import keyboard, measure
from cases import cases, EXCLUDED, AMBIGUOUS
from difficult import distance, other_words, reserved
from lab import ROOT, interval, native, score
from mobile import slip
from touches import sequence


@unittest.skipUnless((ROOT / "out/native").is_file(), "Build the native runner with make first")
class EnglishDictionaryTest(unittest.TestCase):
    def test_phonetic_matches_are_eligible_for_correction(self):
        expected = {
            "acshually": "actually", "fone": "phone", "fizics": "physics", "noing": "knowing",
            "reseeve": "receive", "unnecesery": "unnecessary", "shudnt": "shouldn't",
            "wudnt": "wouldn't", "shouldof": "should've", "wudve": "would've",
            "volin": "violin", "ennocent": "innocent", "envited": "invited",
            "nebour": "neighbour", "naybour": "neighbour", "freit": "freight",
        }
        for result in native([dict(id=w, typed=w) for w in expected], "en-GB"):
            with self.subTest(word=result["id"]):
                self.assertEqual(result["strip"][0], expected[result["id"]])
                # Dictionary::KIND_FLAG_APPROPRIATE_FOR_AUTOCORRECTION.
                self.assertTrue(result["native"][0]["flags"] & 0x10000000)

    def test_known_words_stay_ahead_of_soundalikes(self):
        words = "rite right write knight phase debt rough though their colour organise".split()
        for result in native([dict(id=w, typed=w) for w in words], "en-GB"):
            with self.subTest(word=result["id"]):
                self.assertGreaterEqual(result["probability"], 0)
                self.assertEqual(result["strip"][0], result["id"])


class LabTest(unittest.TestCase):
    def test_touch_trace_preserves_offsets_and_requires_ordered_coverage(self):
        layout = {"keys_info": {"q": {"key_center_x": 50, "key_center_y": 25}},
                  "keyboard_info": {"most_common_key_width": 100, "most_common_key_height": 50}}
        def event(i, letter, x, y, t):
            return dict(ref_char_index_in_prompt=i, ref_char=letter, first_frame_touch_x=x,
                        first_frame_touch_y=y, timestamp_ms=t)
        events = [event(0, "q", 12, 34, 1020), event(1, "SPACE", 345, 210, 1100),
                  event(2, "a", 84, 77, 1830)]
        points = [[-380, 180, 0], [0, 0, 85], [340, 1040, 450]]
        self.assertEqual(points, sequence("q a", events + [event(0, "q", 50, 25, 1890)], layout))
        self.assertIsNone(sequence("q a", events[:2], layout))
        self.assertIsNone(sequence("q a", events[::-1], layout))

    def test_extract_one_mobile_slip_and_keep_real_word_errors(self):
        self.assertEqual(slip("the door was shut.", "the door was shot."), ("was", "shot", "shut"))
        self.assertEqual(slip("this is strange", "this is strnage"), ("is", "strnage", "strange"))
        for text in ("this is strange", "this is", "this its strnage", "thsi is strange", "this is strange!"):
            self.assertIsNone(slip("this is strange", text))

    @patch("alternatives.native")
    def test_additional_british_words_preserve_only_exact_input(self, runner):
        runner.return_value = [
            dict(probability=-1, strip=["opioid"]), dict(probability=-1, strip=["opioid"]),
            dict(probability=0, strip=["give"])]
        guesses = list(keyboard(["opioids", "opioud", "live"], {"opioids"}))
        self.assertEqual(guesses, [["opioids"], ["opioid"], ["live"]])

    def test_engine_comparison_keeps_abstentions_and_repeat_errors(self):
        guesses = dict(teh=["the"], the=["the"], beleve=[], believe=["believe"], cant=["can", "can't"])
        result = measure([("teh", "the")] * 2 + [("beleve", "believe")],
                         [("cant", "can't")], ["beleve", "cant"], guesses)
        self.assertEqual(result["all_errors"], dict(n=3, first=2, top3=2, no_choice=1))
        self.assertEqual(result["separate_pairs"], dict(n=1, first=0, top3=1, no_choice=0))
        self.assertEqual(result["correct_spellings"], dict(n=2, changed=0, no_choice=0))
        self.assertEqual(result["sms_vocabulary"], dict(n=2, changed=1, no_choice=1))

    @unittest.skipUnless((ROOT / "out/difficult.tsv").is_file(), "Generate the optional UK corpus first")
    def test_difficult_pairs_are_reserved_and_independent(self):
        rows = cases("difficult", "en-GB")
        typos = [r for r in rows if r["group"] == "typo"]
        controls = [r for r in rows if r["group"] == "control"]
        targets = {r["expected"] for r in typos}
        self.assertEqual(len(typos), 500)
        self.assertEqual(len(targets), 500)
        self.assertTrue(all(reserved(w) for w in targets))
        self.assertEqual(sorted(targets), sorted(r["typed"] for r in controls))
        self.assertFalse(other_words() & {r["typed"] for r in rows})
        for row in typos:
            self.assertEqual(row["kind"], f'{distance(row["typed"], row["expected"])}-edits')

    def test_edit_count_includes_adjacent_transpositions(self):
        self.assertEqual(0, distance("same", "same"))
        self.assertEqual(1, distance("thier", "their"))
        self.assertEqual(2, distance("fone", "phone"))
        self.assertEqual(2, distance("adresss", "address"))
        self.assertEqual(3, distance("", "cat"))

    def test_messages_have_matching_clean_controls(self):
        errors = cases("messages", "en-GB")
        clean = cases("clean-messages", "en-GB")
        self.assertEqual(500, len(clean))
        for a, b in zip(errors, clean, strict=True):
            for key in ("source_id", "expected", "end"):
                self.assertEqual(a[key], b[key])
            self.assertEqual("^" + a["expected"].lower(), b["typed"])
            self.assertNotEqual(a["typed"], b["typed"])

    def test_context_checks_distinguish_correct_words_and_contractions(self):
        rows = cases("context", "en-GB")
        for word in ("ill", "id", "lets"):
            self.assertEqual({"keep", "contract"}, {r["kind"] for r in rows if r["typed"] == word})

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

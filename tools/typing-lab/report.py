#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Validate matched synthetic cohorts and write reviewable counts and paired failures."""
import argparse
import csv
import io
import json
import math
from collections import defaultdict
from pathlib import Path
from cases import cases
from lab import interval, score
from run_profile import ENGINES as PACKAGES, UK_SUITES

LOCALES = ("en-GB", "en-US")
ENGINES = ("candidate", "tagged", "gboard")
CLEAN = ("smoke", "suite", "glide", "everyday")
PROFILES = ("train", "repeat")


def check_profiles(profiles, locales=LOCALES):
    """Keep APK versions and lab/device settings comparable between profiles."""
    reference = profiles["en-GB"]["candidate"]
    shared = ("api", "build", "size", "density", "font_scale", "navigation", "lab_hash")
    for locale in locales:
        for engine in ENGINES:
            current = profiles[locale][engine]
            if current["selected"].split("/")[0] != PACKAGES[engine]:
                raise ValueError(f"Unexpected selected keyboard for {engine} {locale}")
            if locale.replace("-", "-r") not in current["config"]:
                raise ValueError(f"Unexpected Android locale for {engine} {locale}")
            for key in shared:
                if current[key] != reference[key]:
                    raise ValueError(f"Different {key} for {engine} {locale}")
            for key in ("version", "package_hash"):
                if current[key] != profiles["en-GB"][engine][key]:
                    raise ValueError(f"Different {key} for {engine} {locale}")
        if len({profiles[locale][e]["package_hash"] for e in ENGINES}) != len(ENGINES):
            raise ValueError(f"Duplicate APK for {locale}")


def read(path, locale, suite):
    expected = cases("suite" if suite in PROFILES else suite, locale)
    if suite in PROFILES:
        expected = [dict(item, learn=True) for item in expected[:100]]
    rows = [json.loads(line) for line in path.read_text().splitlines()]
    if len(rows) != len(expected):
        raise ValueError(f"Incomplete {path}, {len(rows)} of {len(expected)}")
    for case, row in zip(expected, rows):
        if not case.items() <= row.items() or score(case, dict(row)) != row:
            raise ValueError(f"Fixture or score mismatch at {path} {case['id']}")
    return rows


def quantile(rows, key):
    data = sorted(r[key] for r in rows if key in r)
    return {"n": len(data), "p95": data[math.ceil(len(data)*.95)-1]} if data else None


def count(rows):
    n = len(rows)
    hits = sum(r["correct"] for r in rows)
    result = {"n": n, "hits": hits, "ci95": [round(v, 2) for v in interval(hits, n)]}
    # A different string before the separator may reflect a dropped tap, an early
    # replacement, or different casing. Keep such rows in the main denominator.
    taps = [r for r in rows if "composing" in r and "duration" not in r
            and not r.get("kind", "").startswith("sentence")]
    if taps:
        def expected_input(r):
            typed = r["typed"]
            return r.get("prefix", "") + (typed[1:].capitalize() if typed.startswith("^") else typed)
        result["pre_separator_mismatches"] = sum(r["composing"] != expected_input(r) for r in taps)
        if all(r.get("group") == "typo" for r in taps):
            unchanged = replaced = other = 0
            for r in taps:
                if r["correct"]:
                    continue
                prefix, end = r.get("prefix", ""), r.get("end", " ")
                actual = r["committed"]
                if actual == expected_input(r) + end:
                    unchanged += 1
                elif (r["composing"] == expected_input(r) and actual.startswith(prefix)
                      and actual.endswith(end) and actual.removeprefix(prefix).removesuffix(end).strip()):
                    replaced += 1
                else:
                    other += 1
            result.update(unchanged_typos=unchanged, wrong_replacements=replaced, other_misses=other)
    for key in ("top3", "offered", "undo_ok"):
        data = [r[key] for r in rows if r.get(key) is not None]
        if data:
            result[key] = {"hits": sum(data), "n": len(data)}
    for key in ("press_to_strip_ms", "visible_ms", "strip_read_ms", "press_to_editor_ms",
                "next_visible_ms", "release_ms", "commit_ms", "undo_ms", "elapsed", "engine_us"):
        timing = quantile(rows, key)
        if timing:
            result[key] = timing
    return result


def paired(a, b):
    if len(a) != len(b) or not all(x["id"] == y["id"] for x, y in zip(a, b)):
        raise ValueError("Unmatched cases")
    wins = sum(x["correct"] and not y["correct"] for x, y in zip(a, b))
    losses = sum(y["correct"] and not x["correct"] for x, y in zip(a, b))
    n = len(a)
    # Each matched pair contributes either -1, 0 or +1. Use an exact two-sided sign
    # test on discordant pairs. Identical samples carry no evidence of superiority.
    discordant = wins + losses
    probability = min(1, 2 * sum(math.comb(discordant, i) for i in range(min(wins, losses)+1)) /
                      (1 << discordant))
    return {"wins": wins, "losses": losses, "ties": n-wins-losses,
            "change_pp": round(100*(wins-losses)/n, 3), "paired_p": float(f"{probability:.4g}")}


def subsets(suite, rows):
    groups = defaultdict(list)
    for row in rows:
        name = row["kind"]
        if suite in ("messages", "clean-messages"):
            groups["all"].append(row)
        if suite == "glide":
            name = str(row["duration"])
            groups[name + "/" + row["variation"]].append(row)
        if "group" in row:
            groups["all-" + row["group"]].append(row)
            if "native" not in row:
                groups[row["group"] + ("/full-stop" if row.get("end") == "." else "/space")].append(row)
        groups[name].append(row)
    return groups


def observation(row):
    if "native" in row:
        return next(iter(row.get("strip", [])), "")
    return row["committed"].removeprefix(row.get("prefix", "")).rstrip()


def analyse(cohorts, locale, suite, misses):
    groups = {k: subsets(suite, v) for k, v in cohorts.items()}
    data = {}
    for name, rows in groups["candidate"].items():
        data[name] = {k: count(g[name]) for k, g in groups.items()}
        data[name]["relative_to"] = {
            k: paired(rows, g[name]) for k, g in groups.items() if k != "candidate"
        }
        if suite == "touches":
            # Repeated prompts and participants make these comparisons descriptive.
            from difficult import distance
            for k, group in groups.items():
                counts = data[name][k]
                counts.pop("ci95")
                counts["characters"] = sum(len(r["expected"]) + 1 for r in group[name])
                counts["edits"] = sum(distance(r["expected"] + " ", r["committed"]) for r in group[name])
            for comparison in data[name]["relative_to"].values():
                comparison.pop("paired_p")
    if suite in ("difficult", "mobile", "touches"):
        return data  # External words, prompts and coordinates stay in the local lab.
    for i, row in enumerate(cohorts["candidate"]):
        problem = []
        if not row["correct"]:
            problem.append("miss")
        if row.get("undo_ok") is False:
            problem.append("undo")
        if row.get("offered") is False:
            problem.append("offer")
        if row.get("group") == "typo" and row.get("top3") is False:
            problem.append("strip")
        if not problem:
            continue
        better = [k for k, v in cohorts.items() if k != "candidate" and
                  any(v[i].get(field) and not row.get(field) for field in ("correct", "offered", "undo_ok"))]
        misses.writerow([locale, suite, row["id"], row["kind"], row.get("duration", ""),
            row["typed"], row.get("offer", row["expected"]), observation(row),
            " / ".join((row.get("after", row.get("strip")) or [])[:3]), ", ".join(problem), ", ".join(better) or "none"])
    return data


def measure(folder, out, source, native, messages=False, uk_autocorrect=False, mobile=False, touches=False):
    out.mkdir(parents=True, exist_ok=True)
    scopes = ("suite", "glide") if native else CLEAN + PROFILES
    engines = ENGINES[:2] if native else ENGINES
    name = "native" if native else "android"
    cohort = "typing"
    locales = LOCALES
    if uk_autocorrect or mobile or touches:
        cohort = name = "touches" if touches else "mobile" if mobile else "autocorrect"
        scopes = UK_SUITES if uk_autocorrect else (cohort,)
        locales = ("en-GB",)
    if messages:
        scopes = ("messages",)
        cohort = name = "messages"
    report = {"source": source, "engine": name, "locales": {}}
    if not native:
        profiles = {locale: {engine: json.loads(
            (folder / f"{cohort}-{engine}-{locale}" / "profile.json").read_text())
            for engine in engines} for locale in locales}
        check_profiles(profiles, locales)
        report["profiles"] = profiles
    with (io.StringIO() if mobile or touches else (out / f"{name}-misses.tsv").open("w", newline="")) as fp:
        misses = csv.writer(fp, delimiter="\t", lineterminator="\n")
        misses.writerow(["locale", "set", "id", "kind", "target_ms", "typed", "target", "observed",
                         "suggestions", "missed", "ahead_on_commit_or_offer_or_undo"])
        for locale in locales:
            result = {}
            report["locales"][locale] = result
            for suite in scopes:
                cohorts = {}
                for engine in engines:
                    if native:
                        path = folder / f"{engine}-{suite}-{locale}.jsonl"
                    else:
                        path = folder / f"{cohort}-{engine}-{locale}" / f"{suite}.jsonl"
                    rows = read(path, locale, suite)
                    if not native:
                        package = PACKAGES[engine]
                        if any(row.get("ime") != package for row in rows):
                            raise ValueError(f"Unexpected input method in {path}")
                    cohorts[engine] = rows
                result[suite] = analyse(cohorts, locale, suite, misses)
    (out / f"{name}-counts.json").write_text(json.dumps(report, indent=2, sort_keys=True) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("artifacts", type=Path)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--source", required=True, help="tested code revision or run URL")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--native", action="store_true")
    mode.add_argument("--messages-only", action="store_true")
    mode.add_argument("--uk-autocorrect", action="store_true")
    mode.add_argument("--mobile", action="store_true")
    mode.add_argument("--touches", action="store_true")
    args = parser.parse_args()
    measure(args.artifacts, args.destination, args.source, args.native, args.messages_only, args.uk_autocorrect,
            args.mobile, args.touches)

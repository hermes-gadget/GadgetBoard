#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Replay a fixed corpus on a disposable Android emulator or the host native engine."""
import argparse
import json
import math
import os
from pathlib import Path
import subprocess
import sys
from collections import defaultdict
from cases import cases

ROOT = Path(__file__).resolve().parent
LAB = "local.heliboard.lab"


def native(tests, locale):
    """Engine-only measurements. Does not exercise the IME's Kotlin commit/undo policy."""
    dictionary = ROOT / f"../../app/src/main/assets/dicts/main_{locale}.dict"
    prompts = []
    for t in tests:
        prev = (t.get("prefix", "").lower().split() or ["-"])[-1]
        prompts.append(f"{t['typed'].lstrip('^')} {t.get('duration', 0)} {t.get('variation', '-')} {prev}\n")
    r = subprocess.run([ROOT / "out/native", dictionary], input="".join(prompts), text=True,
                       capture_output=True, check=True)
    lines = r.stdout.splitlines()
    assert len(lines) == len(tests)
    for test, line in zip(tests, lines):
        us, valid, *fields = line.split("\t")
        assert len(fields) % 3 == 0
        ranked = [dict(word=w, score=int(s), flags=int(f))
                  for w,s,f in zip(fields[::3], fields[1::3], fields[2::3])]
        ranked.sort(key=lambda item: -item["score"])
        yield dict(id=test["id"], engine_us=int(us), probability=int(valid),
                   native=ranked, strip=[item["word"] for item in ranked[:3]])


def android(tests, serial, install, ime):
    def cmd(*args):
        return ["adb", "-s", serial, *args]

    def adb(*args, data=None):
        return subprocess.check_output(cmd(*args), input=data, text=True, timeout=90).strip()

    if not serial.startswith("emulator-") or adb("shell", "getprop", "ro.kernel.qemu") != "1":
        raise ValueError("Use a dedicated, disposable Android emulator")
    actual = adb("shell", "settings", "get", "secure", "default_input_method")
    if ime != actual.split("/")[0]:
        raise ValueError(f"Select {ime} on the test emulator first (found {actual})")
    if install:
        if f"package:{LAB}" in adb("shell", "pm", "list", "packages", LAB).splitlines():
            adb("uninstall", LAB)
        adb("install", "--no-incremental", str(ROOT / "lab.apk"))
    if tests and "points" in tests[0]:
        from touches import calibration
        grid = calibration(lambda *args: subprocess.check_output(cmd(*args), timeout=45))
        tests = [dict(t, grid=grid) for t in tests]
    payload = "".join(json.dumps(t) + "\n" for t in tests)
    adb("shell", f"run-as {LAB} sh -c 'mkdir -p files && cat >files/cases.jsonl'", data=payload)
    marker = "INSTRUMENTATION_STATUS: sample="
    with subprocess.Popen(cmd("shell", "am", "instrument", "-w", "-r", "-e", "ime", actual,
                              LAB + "/.Replay"), stdout=subprocess.PIPE, text=True) as proc:
        ok = False
        for line in proc.stdout:
            if line.startswith(marker):
                yield json.loads(line[len(marker):])
            elif line.startswith("INSTRUMENTATION_CODE: -1"):
                ok = True
            elif "STATUS_CODE:" not in line:
                print(line.rstrip(), file=sys.stderr)
        if proc.wait() or not ok:
            raise RuntimeError("Replay stopped. Check editor focus and the instrumentation output.")


def score(case, result):
    expected = case["expected"]
    if "native" in result:
        guess = next(iter(result["strip"]), "")
        right = guess.casefold() == expected.casefold()
    else:
        actual = result["committed"]
        end = case.get("end", "" if case.get("duration") else " ")
        right = actual == case.get("prefix", "") + expected + end
        if case.get("undo"):
            original = case["typed"].replace("^", "").capitalize() if "^" in case["typed"] else case["typed"]
            # A separator space can become pending. A full stop is intentional text.
            target = case.get("prefix", "") + original + ("" if end == " " else end)
            result["undo_ok"] = right and result.get("restored") == target
    strip = result.get("strip", [])
    result["correct"] = right
    # Android can replace glide choices with next-word predictions immediately.
    # A post-release strip cannot tell us the original swipe ranking.
    can_rank = "native" in result or (strip and "duration" not in case)
    result["top3"] = expected.casefold() in [w.casefold() for w in strip[:3]] if can_rank else None
    if "offer" in case:
        offered = result.get("after", []) if case["kind"] == "next" else strip
        result["offered"] = case["offer"].lower() in [w.lower() for w in offered[:3]] if offered else None
    return {**case, **result}


def interval(n, size):
    """95% Wilson interval. Replayed speeds are correlated, so report them separately."""
    p = n / size
    z = 1.96
    centre = p + z*z / (2*size)
    half = z * math.sqrt((p*(1-p)+z*z/(4*size))/size)
    return tuple(100 * (centre + sign*half)/(1+z*z/size) for sign in (-1,1))


def summary(data):
    groups = defaultdict(list)
    for row in data:
        name = row.get("group", row["kind"])
        if "duration" in row:
            name = f"glide-{row['duration']}"
        groups[name].append(row)
        if name != row["kind"] and "duration" not in row and row["kind"] != "control":
            groups["  "+row["kind"]].append(row)
    for name, rows in sorted(groups.items()):
        hits = sum(r["correct"] for r in rows)
        size = len(rows)
        lo, hi = interval(hits, size)
        strip = [r["top3"] for r in rows if r["top3"] is not None]
        cost = sorted(r["engine_us"] for r in rows if "engine_us" in r)
        timing = f" p95 {cost[math.ceil(.95*size)-1]/1000:.2f}ms" if cost else ""
        for metric in ("visible_ms", "release_ms"):
            samples = sorted(r[metric] for r in rows if metric in r)
            if samples:
                timing += f" {metric} p95 {samples[math.ceil(.95*len(samples))-1]} ({len(samples)}/{size})"
        offer = [r["offered"] for r in rows if r.get("offered") is not None]
        if offer:
            timing += f" offered {sum(offer)}/{len(offer)}"
        print(f"{name:14} {hits:4}/{size:<4} {hits/size:.1%} [{lo:.1f}–{hi:.1f}] "
              f"top3 {sum(strip)}/{len(strip)}{timing}")
    undo = [r["undo_ok"] for r in data if "undo_ok" in r]
    if undo:
        print(f"undo {sum(undo)}/{len(undo)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("suite", choices=["smoke", "suite", "glide", "everyday", "messages", "regional",
                                          "clean-messages", "context", "difficult", "mobile", "touches"])
    parser.add_argument("--locale", default="en-GB", choices=["en-GB", "en-US"])
    parser.add_argument("--serial", default=os.environ.get("ANDROID_SERIAL", ""))
    parser.add_argument("--ime", choices=["helium314.keyboard.personal", "com.google.android.inputmethod.latin"],
                        default="helium314.keyboard.personal")
    parser.add_argument("--native", action="store_true")
    parser.add_argument("--install", action="store_true", help="replace only the disposable test app")
    parser.add_argument("--learn", action="store_true", help="allow synthetic feedback on this disposable profile")
    parser.add_argument("--limit", type=int)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--resume", action="store_true")
    args = parser.parse_args()
    if args.native and (args.learn or args.suite not in ("smoke", "suite", "glide", "difficult")):
        parser.error("Learning, regional and full-message challenges require a real editor")
    tests = cases(args.suite, args.locale)[:args.limit]
    if args.learn:
        tests = [dict(case, learn=True) for case in tests]
    data = []
    if args.resume and args.output.exists():
        data = [json.loads(line) for line in args.output.read_text().splitlines()]
        for i, row in enumerate(data):
            if not tests[i].items() <= row.items() or ("native" in row) != args.native or row["ime"] != args.ime:
                raise ValueError("Mismatched existing results")
    tests = tests[len(data):]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    if tests:
        stream = native(tests, args.locale) if args.native else android(tests, args.serial, args.install, args.ime)
        with args.output.open("a" if args.resume else "x") as out:
            count = 0
            for result in stream:
                test = tests[count]
                assert test["id"] == result["id"]
                row = score(test, result)
                row["ime"] = args.ime
                data.append(row)
                print(json.dumps(row, ensure_ascii=False), file=out, flush=True)
                count += 1
                if count % 100 == 0:
                    print(f"{count}/{len(tests)} cases completed", flush=True)
            assert count == len(tests)
    summary(data)


if __name__ == "__main__":
    main()

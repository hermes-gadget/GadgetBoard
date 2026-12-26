#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Measure keycaps from a full-screen capture, in 390-wide units.

Reads images locally. Excludes blank areas, glyph holes and the suggestion strip.
"""
from argparse import ArgumentParser
import json
from math import hypot
from pathlib import Path
import cv2
import numpy as np


def measure(path, threshold=249, width=390, colour=False, keypad=False):
    image = cv2.imread(str(path), cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError("Cannot read capture")
    h, w = image.shape[:2]
    # The tap check needs pixel coordinates on the actual display.
    scale = 1 if width is None else width / w
    height_unit = min(w, h)
    y0 = max(0, h - round(height_unit * 1.1))
    if colour:
        # Solid Android key wells. Include tinted Shift, Backspace and Return.
        bg = np.median(image[-int(.7 * height_unit):, 0], axis=0)
        keys = (np.max(np.abs(image[y0:] - bg), axis=2) >= 9).astype(np.uint8)
    else:
        keys = (image[y0:,:,1] >= threshold).astype(np.uint8)
    stats = cv2.connectedComponentsWithStats(keys, connectivity=4)[2]
    rows = {}
    for x, y, dx, dy, area in sorted(stats.tolist(), key=lambda rect: rect[1]):
        if not 0.05*w < dx < .58*w or not .071*height_unit < dy < .154*height_unit or area < .48*dx*dy:
            continue
        centre = (y0+y+dy/2)
        row = next((r for r in rows if abs(r-centre) < .012*w), centre)
        rows.setdefault(row, []).append((x, y+y0, dx, dy))
    result = []
    for r, caps in rows.items():
        if len(caps) < 3:
            continue
        caps.sort()
        result.append(dict(
            y=round(r*scale,1), above_base=round((h-r)*scale,1),
            centres=[round((x+dx/2)*scale,1) for x,y,dx,dy in caps],
            widths=[round(dx*scale,1) for x,y,dx,dy in caps],
            height=round(float(np.median([dy for _,_,_,dy in caps]))*scale,1)))
    if not result or (not keypad and len(result[0]['centres']) != 10):
        raise ValueError("No matching first row. Check orientation and threshold.")
    return result


def compare(reference, measured, width):
    def shape(rows):
        return [len(row["centres"]) for row in rows]

    if shape(reference) != [10, 9, 9, 6] or shape(measured) not in ([10, 9, 9, 6], [10, 9, 9, 7]):
        raise ValueError("Expected a full phone grid with Shift, Delete and the bottom row")

    def grid(rows):
        for row in rows:
            for x, face_width in zip(row["centres"], row["widths"], strict=True):
                yield x, row["above_base"], face_width

    expected = list(grid(reference))
    if len(measured[-1]["centres"]) == 7:
        # In bilingual mode the globe takes the old emoji position. Emoji moves
        # one letter pitch right and Space keeps its right edge.
        pitch = expected[1][0] - expected[0][0]
        x, y, w = expected[-3]
        expected[-3] = (x + pitch/2, y, w - pitch)
        x, y, w = expected[-4]
        expected.insert(-3, (x + pitch, y, w))
    pairs = list(zip(expected, grid(measured), strict=True))
    maximum = max(hypot(x-a, y-b) for (x,y,_),(a,b,_) in pairs)
    max_width_delta = max(abs(w-v) for (_,_,w),(_,_,v) in pairs)
    heights = max(abs(a["height"]/b["height"] - 1) for a,b in zip(measured,reference))
    def pitches(rows):
        return [a["above_base"] - b["above_base"] for a, b in zip(rows[:3], rows[1:4])]
    pitch = max(abs(a/b - 1) for a, b in zip(pitches(measured), pitches(reference)))
    return dict(max_centre_distance=round(maximum, 2), percent_width=round(maximum * 100 / width, 2),
                max_width_delta=round(max_width_delta, 2),
                max_height_change_percent=round(float(heights) * 100, 2),
                max_pitch_change_percent=round(pitch * 100, 2),
                in_target=bool(max(maximum, max_width_delta) <= .01*width and max(heights, pitch) <= .05))


def compare_screens(folder, reference):
    """Measure the same four rows in the captures from visuals, grid and placement."""
    ref = measure(reference, colour=True)
    output = {"reference": ref}
    for name in ("keyboard-360", "keyboard-390", "keyboard-430", "keyboard-large",
                 "keyboard-390-3x", "keyboard-390-3x-typing", "buttons", "buttons-360", "bilingual"):
        rows = measure(Path(folder) / f"{name}.png", colour=True)
        if len(rows) != 4 or len(rows[3]["centres"]) != (7 if name == "bilingual" else 6):
            raise ValueError(f"Incomplete phone grid in {name}")
        output[name] = {"rows": rows, "comparison": compare(ref, rows, 390)}
    output["standard_sizes_pass"] = all(v["comparison"]["in_target"] for k, v in output.items()
                                        if k != "reference")
    output["stationary"] = output["keyboard-390-3x"]["rows"] == output["keyboard-390-3x-typing"]["rows"]
    output["large_text_stationary"] = output["keyboard-390"]["rows"] == output["keyboard-large"]["rows"]
    return output


if __name__ == "__main__":
    p = ArgumentParser(description=__doc__)
    p.add_argument("path")
    p.add_argument("--threshold", type=int, default=249, help="minimum green channel of key faces")
    p.add_argument("--width", default=390, type=int, help="normalised display width")
    p.add_argument("--colour", action="store_true", help="include tinted Android keycaps")
    p.add_argument("--reference", help="compare all four rows with an Android QWERTY reference capture")
    p.add_argument("--json", action="store_true", help="write row dimensions and differences as JSON")
    p.add_argument("--batch", action="store_true", help="compare a full directory of phone captures at width 390")
    args = p.parse_args()
    if args.batch:
        if not args.reference:
            p.error("Supply an Android keyboard screenshot with --reference")
        report = compare_screens(args.path, args.reference)
        print(json.dumps(report, indent=2))
        passed = report["stationary"] and report["large_text_stationary"] and report["standard_sizes_pass"]
        raise SystemExit(0 if passed else 1)
    rows = measure(args.path, args.threshold, args.width, args.colour or bool(args.reference))
    comparison = compare(measure(args.reference, width=args.width, colour=True), rows, args.width) if args.reference else None
    if args.json:
        print(json.dumps(dict(width=args.width, rows=rows, comparison=comparison), indent=2))
        raise SystemExit(0)
    if comparison:
        print(comparison)
    for row in rows:
        print(f"Above base {row['above_base']:5.1f} height {row['height']:4.1f} "
              f"centres {row['centres']} widths {row['widths']}")

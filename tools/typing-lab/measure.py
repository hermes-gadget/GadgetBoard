#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Measure keycaps from a full-screen capture, in 390-wide units.

Reads images locally. Excludes blank areas, glyph holes and the suggestion strip.
"""
from argparse import ArgumentParser
import json
from math import hypot
import cv2
import numpy as np


def measure(path, threshold=249, width=390, colour=False):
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
    if not result or len(result[0]['centres']) != 10:
        raise ValueError("No 10-key first row. Check orientation and threshold.")
    return result


def compare(reference, measured, width):
    def grid(rows):
        letters = []
        for row, count in zip(rows[:3], (10, 9, 7)):
            positions = row["centres"]
            if count == 7 and len(positions) == 9:
                positions = positions[1:-1]
            if len(positions) != count:
                raise ValueError("Expected three full rows of letters")
            letters.extend((x, row["above_base"]) for x in positions)
        if len(letters) != 26:
            raise ValueError("Incomplete keyboard")
        return letters

    pairs = list(zip(grid(reference), grid(measured)))
    maximum = max(hypot(x-a, y-b) for (x,y),(a,b) in pairs)
    heights = max(abs(a["height"]/b["height"] - 1) for a,b in zip(measured[:3],reference[:3]))
    return dict(max_centre_distance=round(maximum, 2), percent_width=round(maximum * 100 / width, 2),
                max_height_change_percent=round(float(heights) * 100, 2), in_target=bool(maximum <= .01*width and heights <= .05))


if __name__ == "__main__":
    p = ArgumentParser(description=__doc__)
    p.add_argument("path")
    p.add_argument("--threshold", type=int, default=249, help="minimum green channel of key faces")
    p.add_argument("--width", default=390, type=int, help="normalised display width")
    p.add_argument("--colour", action="store_true", help="include tinted Android keycaps")
    p.add_argument("--reference", help="compare all 26 letters with an iPhone reference capture")
    p.add_argument("--json", action="store_true", help="write row dimensions and differences as JSON")
    args = p.parse_args()
    rows = measure(args.path, args.threshold, args.width, args.colour)
    comparison = compare(measure(args.reference, 240, args.width), rows, args.width) if args.reference else None
    if args.json:
        print(json.dumps(dict(width=args.width, rows=rows, comparison=comparison), indent=2))
        raise SystemExit(0)
    if comparison:
        print(comparison)
    for row in rows:
        print(f"Above base {row['above_base']:5.1f} height {row['height']:4.1f} "
              f"centres {row['centres']} widths {row['widths']}")

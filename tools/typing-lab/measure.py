#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Measure light keycaps from a full-screen portrait capture, in 390-wide units.

Reads images locally. Excludes blank areas, glyph holes and the suggestion strip.
"""
from argparse import ArgumentParser
import cv2
import numpy as np


def measure(path, threshold=240, width=390):
    image = cv2.imread(str(path), cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError("Cannot read capture")
    h, w = image.shape[:2]
    scale = width / w
    y0 = max(0, h - round(w*1.1))
    keys = (image[y0:,:,1] >= threshold).astype(np.uint8)
    stats = cv2.connectedComponentsWithStats(keys, connectivity=4)[2]
    rows = {}
    for x, y, dx, dy, area in sorted(stats.tolist(), key=lambda rect: rect[1]):
        if not 0.05*w < dx < .58*w or not .071*w < dy < .154*w or area < .48*dx*dy:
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
            height=round(np.median([dy for _,_,_,dy in caps])*scale,1)))
    if not result or len(result[0]['centres']) != 10:
        raise ValueError("No 10-key first row. Check orientation and threshold.")
    return result


if __name__ == "__main__":
    p = ArgumentParser(description=__doc__)
    p.add_argument("path")
    p.add_argument("--threshold", type=int, default=240, help="minimum green channel of key faces")
    p.add_argument("--width", default=390, type=int, help="normalised display width")
    args = p.parse_args()
    for row in measure(args.path, args.threshold, args.width):
        print(f"Above base {row['above_base']:5.1f} height {row['height']:4.1f} "
              f"centres {row['centres']} widths {row['widths']}")

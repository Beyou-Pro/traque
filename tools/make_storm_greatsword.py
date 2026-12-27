"""Builds the storm greatsword: a fork of dark steel wound with copper, and arcs jumping between its two prongs. Needs Pillow and numpy.

Usage: python tools/make_storm_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

# Texture zones, in pixels: x, y, width, height.
STEEL, ARCS, EDGE = (0, 0, 28, 44), (28, 0, 12, 40), (40, 0, 8, 44)
COIL, WRAP, CAP = (0, 44, 28, 20), (28, 44, 12, 20), (40, 44, 16, 20)

# name, from, to, zone.
PARTS = [
    ("pommel", (6.2, -16, 6.2), (9.8, -13.6, 9.8), CAP),
    ("grip", (6.9, -13.6, 6.9), (9.1, -3, 9.1), WRAP),
    ("guard", (4.6, -3.2, 6), (11.4, -1.4, 10), CAP),
    ("yoke", (2.6, -1.4, 6.4), (13.8, 2.2, 9.6), STEEL),
    ("low coil", (2, 2.2, 6), (6.6, 4.4, 10), COIL),
    ("high coil", (9.4, 2.2, 6), (14.2, 4.4, 10), COIL),
    ("long prong", (2.6, 4.4, 6.7), (6.2, 17, 9.3), STEEL),
    ("long prong end", (2.6, 17, 7), (5, 19.2, 9), STEEL),
    ("long tip", (2.6, 19.2, 7.3), (3.9, 21, 8.7), CAP),
    ("short prong", (9.8, 4.4, 6.7), (13.4, 13.4, 9.3), STEEL),
    ("short prong end", (11, 13.4, 7), (13.4, 15.6, 9), STEEL),
    ("short tip", (12.1, 15.6, 7.3), (13.4, 17.4, 8.7), CAP),
    ("middle coil", (2.1, 10.4, 6.3), (6.6, 12, 9.7), COIL),
    ("edge", (1.4, 4.4, 7.3), (2.6, 18.4, 8.7), EDGE),
]
GAP = ((6.2, 2.2), (9.8, 17))  # where the arcs jump


def arcs():
    """Pixels of the arcs, 1 in their middle. Each one zigzags from one prong to the other."""
    heat = {}
    for start, steps in ((24, (0, 2, 3, -2, -4, 2, 1, 0)), (14, (1, -3, -2, 4, 1, -3, -2, 0)), (4, (0, 2, -3, -1, 3, 2, -1, 0))):
        y = start
        for x, step in enumerate(steps):
            y += step
            for row in range(min(y - step, y), max(y - step, y) + 1):
                heat[x, row] = 1 if row == y else .45
    return heat


def paint():
    rng = random.Random(8)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill, heat = painter(img, rng), arcs()
    # Brushed along its length, with a few straight engraved lines.
    fill(STEEL, lambda x, y: (112, 126, 160) if x in (4, 23) else lerp((40, 46, 70), (72, 82, 112), rng.random() * .4 + (.5 if x % 3 == 0 else .1)))
    fill(ARCS, lambda x, y: lerp((255, 206, 40), (255, 255, 206), heat[x, y]) if (x, y) in heat else None)
    fill(EDGE, lambda x, y: lerp((168, 180, 206), (226, 232, 246), rng.random()))
    fill(COIL, lambda x, y: lerp((112, 54, 30), (236, 142, 84), (.1, .9, .5)[y % 3] + rng.uniform(-.08, .08)))
    fill(WRAP, lambda x, y: lerp((30, 30, 38), (66, 66, 80), (0, .6, 1, .3)[(y + x) % 4]))
    fill(CAP, lambda x, y: lerp((176, 126, 34), (255, 220, 104), rng.random() * .5 + (.4 if (x + y) % 6 < 2 else 0)))
    return img


def main():
    elements = [box(name, lo, hi, zone, x0=1, y1=21 if zone in (STEEL, EDGE) else 12 if zone == COIL else 21 if lo[1] > 0 else -1)
                for name, lo, hi, zone in PARTS]
    (left, bottom), (right, top) = GAP
    for name, z in (("arcs", 7.2), ("far arcs", 8.8)):
        elements.append(box(name, (left, bottom, z - .05), (right, top, z + .05), ARCS, light=15, x0=left, y1=top))
        # Seen from the front and from the back only.
        elements[-1]["faces"] = {side: elements[-1]["faces"][side] for side in ("north", "south")}
    write_models(assets_folder(), "storm_greatsword", paint(), elements)


if __name__ == "__main__":
    main()

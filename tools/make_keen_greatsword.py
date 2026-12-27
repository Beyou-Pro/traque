"""Builds the keen greatsword: a long polished leaf of steel, narrow, with a curved point. Needs Pillow and numpy.

Usage: python tools/make_keen_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

# Texture zones, in pixels: x, y, width, height.
STEEL, EDGE, INLAY = (0, 0, 24, 44), (24, 0, 8, 44), (32, 0, 8, 44)
BRASS, WRAP = (0, 44, 24, 20), (24, 44, 12, 20)

FITTINGS = [
    ("pommel", (6.6, -16, 6.6), (9.4, -14.6, 9.4), BRASS),
    ("pommel ring", (6.2, -14.6, 6.2), (9.8, -13.4, 9.8), BRASS),
    ("grip", (6.9, -13.4, 6.9), (9.1, -3, 9.1), WRAP),
    ("guard", (3.6, -3, 6.2), (12.2, -1.8, 9.8), BRASS),
    ("low quillon", (2, -2.2, 7), (3.8, 0.4, 9), BRASS),
    ("high quillon", (12, -4.4, 7), (13.8, -2, 9), BRASS),
    ("collar", (5.6, -1.8, 6.8), (10.6, -0.4, 9.2), BRASS),
]
# Bottom of each piece of the blade, its edge and its spine along x. Few steps: each one shows as a dark notch.
BLADE = [(-0.4, 5.4, 9.8), (1.4, 4.2, 9.8), (14, 4.2, 9.3), (16, 4.7, 8.8), (17.8, 5.4, 8.4), (19.2, 6.2, 8), (20.2, 7, 7.8)]
TOP, EDGE_WIDTH = 21, 1.1


def paint():
    rng = random.Random(3)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill = painter(img, rng)

    def steel(x, y):
        # Mirror polish: broad slanted reflections, and the waves left by the quenching next to the edge.
        shine = .5 + .5 * math.sin((y + x * 1.6) * .23)
        c = lerp((104, 118, 146), (206, 218, 234), shine ** 1.6)
        return lerp(c, (230, 238, 246), .6) if x < 6 + 1.4 * math.sin(y * .8) else c

    fill(STEEL, steel)
    fill(EDGE, lambda x, y: lerp((226, 240, 250), (255, 255, 255), rng.random()))
    fill(INLAY, lambda x, y: lerp((24, 74, 104), (56, 142, 168), .5 + .5 * math.sin(y * .9)))
    fill(BRASS, lambda x, y: lerp((150, 112, 50), (232, 196, 112), rng.random() * .35 + (.5 if (x + y) % 5 < 2 else .15)))
    fill(WRAP, lambda x, y: (222, 214, 196) if (x + y) % 6 == 0 or (x - y) % 6 == 0 else lerp((34, 40, 78), (54, 62, 112), rng.random()))
    return img


def main():
    elements = [box(name, lo, hi, zone, y1=-1 if zone == BRASS else -3) for name, lo, hi, zone in FITTINGS]
    tops = [piece[0] for piece in BLADE[1:]] + [TOP]
    for (bottom, front, back), top in zip(BLADE, tops):
        middle = min(front + EDGE_WIDTH, back)
        # Polished steel still catches a little light at night.
        elements.append(box("edge", (front, bottom, 7.65), (middle, top, 8.35), EDGE, light=6))
        if back > middle:
            elements.append(box("blade", (middle, bottom, 7.1), (back, top, 8.9), STEEL))
        if bottom == 1.4:
            elements.append(box("inlay", (back - 2.1, bottom, 7), (back - 1.3, top, 9), INLAY))
    write_models(assets_folder(), "keen_greatsword", paint(), elements)


if __name__ == "__main__":
    main()

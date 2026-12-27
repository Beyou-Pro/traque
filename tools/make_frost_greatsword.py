"""Builds the frost greatsword: jagged pale ice that grew around a bar of dark metal. Needs Pillow and numpy.

Usage: python tools/make_frost_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

# Texture zones, in pixels: x, y, width, height.
ICE, METAL, RIME = (0, 0, 28, 44), (28, 0, 12, 44), (40, 0, 12, 44)
FITTING, WRAP = (0, 44, 28, 20), (28, 44, 12, 20)

FITTINGS = [
    ("pommel", (6.4, -16, 6.4), (9.6, -13.8, 9.6), FITTING),
    ("grip", (6.9, -13.8, 6.9), (9.1, -3, 9.1), WRAP),
    ("guard", (3.4, -3, 6), (12.6, -1.2, 10), FITTING),
    ("low claw", (2.4, -2.4, 6.6), (3.8, 1, 9.4), FITTING),
    ("high claw", (12.2, -2.4, 6.6), (13.6, 1, 9.4), FITTING),
    ("bar", (6.6, -1.2, 6.5), (9.4, 15, 9.5), METAL),
]
# Crystals: from, to, angle around the point where they leave the bar. They all lean towards the tip.
CRYSTALS = [
    ((3.6, -1, 6.8), (7, 9, 9.2), 0), ((9, -1, 6.8), (12.2, 5.4, 9.2), 0),
    ((3.2, 7, 7), (6.8, 15.4, 9), 0), ((9, 5.4, 7), (11.4, 11.6, 9), 0),
    ((5.2, 13, 7.1), (8.8, 19, 8.9), 0), ((8.4, 11.6, 7.2), (10.4, 16, 8.8), 0),
    ((3.4, 1, 7.2), (5.4, 7, 8.8), 22.5), ((3.6, 7.6, 7.3), (5.6, 13.4, 8.7), 22.5), ((5, 13, 7.3), (6.8, 19, 8.7), 22.5),
    ((10.6, 1.6, 7.2), (12.4, 7.6, 8.8), -22.5), ((9.8, 8, 7.3), (11.6, 13.6, 8.7), -22.5),
    ((6, 16.6, 7.4), (7.8, 21, 8.6), 0),
]
GLOW = 7  # ice keeps a little light at night


def paint():
    rng = random.Random(33)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill = painter(img, rng)

    def ice(x, y):
        # Flat facets cut by slanted cracks.
        facet = ((x + y // 2) // 5 * 7 + (y - x // 3) // 7 * 3) % 5 / 4
        c = lerp((138, 196, 226), (226, 246, 255), facet)
        return (250, 254, 255) if (2 * x + y) % 17 == 0 or (y - x) % 23 == 0 else c

    fill(ICE, ice)
    fill(RIME, lambda x, y: lerp((226, 242, 250), (255, 255, 255), rng.random()))
    # Frost creeps over the metal.
    fill(METAL, lambda x, y: (186, 214, 230) if rng.random() < .12 else lerp((30, 34, 46), (62, 70, 88), rng.random() * .5 + (.4 if x in (0, 5) else 0)))
    fill(FITTING, lambda x, y: (206, 228, 240) if rng.random() < .1 else lerp((34, 38, 52), (74, 84, 106), rng.random() * .6 + (.3 if (x + y) % 7 == 0 else 0)))
    fill(WRAP, lambda x, y: lerp((58, 74, 96), (134, 156, 176), (0, .6, 1, .6)[(y - x // 2) % 4] + rng.uniform(-.1, .1)))
    return img


def main():
    elements = [box(name, lo, hi, zone, x0=6.6 if zone == METAL else 2.4, y1=1 if zone == FITTING else -3 if zone == WRAP else 21)
                for name, lo, hi, zone in FITTINGS]
    for lo, hi, angle in CRYSTALS:
        crystal = box("crystal", lo, hi, ICE, RIME, light=GLOW, x0=1)
        if angle:
            crystal["rotation"] = {"origin": [hi[0] if angle > 0 else lo[0], lo[1], 8], "axis": "z", "angle": angle}
        elements.append(crystal)
    write_models(assets_folder(), "frost_greatsword", paint(), elements)


if __name__ == "__main__":
    main()

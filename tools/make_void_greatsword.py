"""Builds the void greatsword: a near black blade in pieces, held together by the rift that eats it. Needs Pillow and numpy.

Usage: python tools/make_void_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

# Texture zones, in pixels: x, y, width, height. The veins are the same drawing as the blade, kept apart to glow.
DARK, VEINS, RIFT = (0, 0, 28, 44), (28, 0, 28, 44), (56, 0, 8, 44)
FITTING, WRAP = (0, 44, 28, 20), (28, 44, 12, 20)

FITTINGS = [
    ("pommel", (6.4, -15.4, 6.4), (9.6, -13.4, 9.6), FITTING),
    ("pommel shard", (7.2, -16, 7.2), (8.8, -15.4, 8.8), FITTING),
    ("grip", (6.9, -13.4, 6.9), (9.1, -3, 9.1), WRAP),
    ("guard", (4.4, -3, 6.2), (10.8, -1.4, 9.8), FITTING),
    ("low spike", (2.6, -4.6, 6.8), (4.4, -1.8, 9.2), FITTING),
    ("lost spike", (12, -3, 6.8), (13.8, -1.2, 9.2), FITTING),
]
# What is left of the blade. The gaps between the pieces go right through.
PIECES = [
    ((3, -1.4, 6.5), (12.6, 3.6, 9.5)), ((2.2, 3.6, 6.5), (8, 6.2, 9.5)), ((9.6, 4.4, 6.7), (12.8, 7.4, 9.3)),
    ((1.8, 7, 6.6), (6.4, 12.6, 9.4)), ((8.6, 8.4, 6.6), (12.2, 12, 9.4)), ((13.2, 9.4, 7.2), (14.4, 11, 8.8)),
    ((2.4, 13.4, 6.7), (9.6, 16, 9.3)), ((10.6, 13, 7), (12.2, 14.8, 9)),
    ((3, 16, 6.8), (6.2, 18.4, 9.2)), ((7.4, 17, 7.1), (9.2, 18.8, 8.9)), ((3.8, 19, 7.1), (6, 21, 8.9)),
]
# The rift, seen in the gaps: from, to.
RIFTS = [((7.2, 3, 7.5), (8.8, 9.4, 8.5)), ((6, 8, 7.5), (7.6, 14, 8.5)), ((6.8, 15.6, 7.5), (8, 17.6, 8.5)), ((4.4, 18, 7.6), (5.6, 19.4, 8.4)),
         ((8.4, 6.6, 7.6), (10.6, 7.6, 8.4)), ((9, 11.6, 7.6), (11, 13.4, 8.4))]
VEIN_GAP = 0.04


def veins(rng):
    """Pixels of the veins, 1 at their heart. They wander along the blade, from the guard to the tip."""
    heat = {}
    for x, drift in ((13, 0), (6, .15), (20, -.15)):
        for y in range(43, -1, -1):
            x = max(1, min(26, x + drift + rng.choice((-1, 0, 0, 1))))
            if rng.random() < .8:
                heat[round(x), y] = rng.uniform(.4, 1)
    return heat


def paint():
    rng = random.Random(66)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill, heat = painter(img, rng), veins(rng)

    def dark(x, y):
        c = lerp((14, 11, 22), (44, 36, 62), .5 + .5 * math.sin(x * .5 - y * .3) * math.cos(y * .4) + rng.uniform(-.1, .1))
        near = any((x + i, y + j) in heat for i, j in ((-1, 0), (1, 0), (0, -1), (0, 1)))
        return lerp(c, (74, 30, 112), .5) if near else c

    def glow(amount):
        return lerp((112, 32, 196), (238, 176, 255), amount)

    fill(DARK, dark)
    fill(VEINS, lambda x, y: glow(heat[x, y] * .8) if (x, y) in heat else None)
    fill(RIFT, lambda x, y: glow(.5 + .5 * math.sin(y * .9 + x * 1.1 + 2 * math.sin(y * .3))))
    fill(FITTING, lambda x, y: lerp((34, 28, 46), (92, 80, 116), rng.random() * .5 + (.4 if (x - y) % 6 == 0 else 0)))
    fill(WRAP, lambda x, y: lerp((40, 22, 58), (98, 62, 128), (0, .6, 1, .4)[(y + x // 2) % 4] + rng.uniform(-.1, .1)))
    return img


def main():
    elements = [box(name, lo, hi, zone, y1=-1 if zone == FITTING else -3) for name, lo, hi, zone in FITTINGS]
    for lo, hi in PIECES:
        elements.append(box("piece", lo, hi, DARK, x0=1))
        glowing = box("veins", [v - VEIN_GAP for v in lo], [v + VEIN_GAP for v in hi], VEINS, light=15, x0=1)
        glowing["faces"] = {side: glowing["faces"][side] for side in ("north", "south")}
        elements.append(glowing)
    elements += [box("rift", lo, hi, RIFT, light=15, x0=lo[0]) for lo, hi in RIFTS]
    write_models(assets_folder(), "void_greatsword", paint(), elements)


if __name__ == "__main__":
    main()

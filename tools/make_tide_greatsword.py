"""Builds the tide greatsword: a wave of worn sea stone about to break, with a current running through it. Needs Pillow and numpy.

Usage: python tools/make_tide_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

# Texture zones, in pixels: x, y, width, height.
STONE, CURRENT, PEARL = (0, 0, 28, 44), (28, 0, 8, 44), (36, 0, 8, 44)
SHELL, WRAP = (0, 44, 28, 20), (28, 44, 12, 20)

FITTINGS = [
    ("pommel", (6, -16, 6), (10, -14.4, 10), SHELL),
    ("pommel whorl", (6.8, -14.4, 6.6), (9.6, -13, 9.4), SHELL),
    ("grip", (6.9, -13, 6.9), (9.1, -3, 9.1), WRAP),
    # A scallop: ribs that get shorter on both sides.
    ("fan", (5.8, -4.2, 6), (10.4, 1.6, 10), SHELL),
    ("fan low rib", (3.8, -3.6, 6.3), (5.8, 0.8, 9.7), SHELL),
    ("fan high rib", (10.4, -3.6, 6.3), (12.4, 0.8, 9.7), SHELL),
    ("fan low end", (2.2, -2.6, 6.6), (3.8, -0.2, 9.4), SHELL),
    ("fan high end", (12.4, -2.6, 6.6), (14, -0.2, 9.4), SHELL),
]
# Bottom of each piece of the blade, its edge and its spine along x, middle of the current. The crest leans over the edge.
BLADE = [(0, 4.4, 11.2, 8), (3, 3.6, 12, 8.4), (6, 3, 12.6, 9), (9, 2.6, 12.6, 9.2), (12, 2.4, 12, 8.8), (14.4, 2.2, 11, 7.8),
         (16.6, 1.9, 9.6, 6.4), (18.4, 1.6, 7.8, 4.8), (19.8, 1.3, 5.4, 3.4)]
TOP, EDGE_WIDTH = 21, 1.2


def paint():
    rng = random.Random(21)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill = painter(img, rng)

    def stone(x, y):
        # Layers left by the water, and holes made by whatever lived there.
        layer = .5 + .5 * math.sin((y + 3 * math.sin(x * .22)) * .75)
        c = lerp((86, 122, 124), (158, 184, 172), layer * .8 + rng.uniform(-.1, .1))
        return (52, 78, 86) if (x * 7 + y * 13) % 61 == 0 else c

    fill(STONE, stone)
    fill(CURRENT, lambda x, y: lerp((18, 128, 148), (142, 255, 226), .5 + .5 * math.sin(y * .7 + 1.6 * math.sin(x * 1.3 + y * .2))))
    fill(PEARL, lambda x, y: lerp((206, 226, 218), (246, 238, 232), .5 + .5 * math.sin(y * .5 + x)))
    fill(SHELL, lambda x, y: lerp((176, 116, 104), (246, 212, 188), (.1, .55, .9, .55)[x % 4] + rng.uniform(-.08, .08)))
    fill(WRAP, lambda x, y: lerp((22, 62, 70), (62, 122, 118), (0, .5, 1, .5)[(y + x // 2) % 4] + rng.uniform(-.1, .1)))
    return img


def main():
    elements = [box(name, lo, hi, zone, y1=2 if zone == SHELL else -3) for name, lo, hi, zone in FITTINGS]
    tops = [piece[0] for piece in BLADE[1:]] + [TOP]
    for (bottom, front, back, middle), top in zip(BLADE, tops):
        elements.append(box("edge", (front, bottom, 7.3), (front + EDGE_WIDTH, top, 8.7), PEARL))
        elements.append(box("stone", (front + EDGE_WIDTH, bottom, 6.4), (back, top, 9.6), STONE, x0=1))
        # Overlaps the next piece, so that the current is not cut at each bend.
        elements.append(box("current", (middle - .9, bottom, 6.3), (middle + .9, min(top + .6, 20.6), 9.7), CURRENT, light=15, x0=middle - .9))
    write_models(assets_folder(), "tide_greatsword", paint(), elements)


if __name__ == "__main__":
    main()

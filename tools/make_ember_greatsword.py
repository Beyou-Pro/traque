"""Builds the ember greatsword: two charred plates around a core that still burns. Needs Pillow and numpy.

Usage: python tools/make_ember_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

# Texture zones, in pixels: x, y, width, height. The cracks are the same drawing as the plates, kept apart to glow.
CHAR, CRACKS, CORE = (0, 0, 24, 44), (24, 0, 24, 44), (48, 0, 8, 44)
IRON, WRAP, ASH = (0, 44, 24, 20), (24, 44, 12, 20), (56, 0, 8, 44)

# name, from, to, zone. Broad along x, the working edge faces -x. A row of teeth like broken slag along the spine.
PARTS = [
    ("pommel", (5.8, -16, 6), (10.2, -13.2, 10), IRON),
    ("grip", (6.8, -13.2, 6.8), (9.2, -3, 9.2), WRAP),
    ("guard", (2, -3.2, 5.6), (13.4, -1, 10.4), IRON),
    ("low horn", (0.8, -2.2, 6.2), (3, 1.4, 9.8), IRON),
    ("high horn", (12.4, -2.2, 6.2), (14.6, 3, 9.8), IRON),
    ("edge plate", (2.5, -1, 6.4), (7, 15.5, 9.6), CHAR),
    ("edge prong", (3.4, 15.5, 6.7), (7, 21, 9.3), CHAR),
    ("spine plate", (8.8, -1, 6.4), (13, 13.4, 9.6), CHAR),
    ("spine prong", (8.8, 13.4, 6.7), (11.4, 17, 9.3), CHAR),
    ("low tooth", (13, 4.6, 6.9), (14.6, 6.8, 9.1), CHAR),
    ("tooth", (13, 8, 6.9), (14.2, 9.8, 9.1), CHAR),
    ("high tooth", (13, 11, 6.9), (14.6, 13.4, 9.1), CHAR),
    ("edge", (1.2, 0.8, 7.2), (2.5, 14.6, 8.8), ASH),
    ("edge tip", (2.2, 14.6, 7.2), (3.4, 20, 8.8), ASH),
]
GLOWING = [
    ("core", (7, -1, 6.6), (8.8, 18.2, 9.4), CORE),
    ("pommel ember", (7, -14.9, 5.7), (9, -13.9, 10.3), CORE),
]
CRACKED = ("edge plate", "edge prong", "spine plate")
CRACK_GAP = 0.04


def cracks(rng):
    """Pixels of the cracks, from 1 in the middle of a crack to 0. They run from the core outwards."""
    heat = {}
    for y0, side in ((4, -1), (13, -1), (20, -1), (28, -1), (37, -1), (18, 1), (26, 1), (33, 1), (40, 1)):
        x, y = 8.5 if side < 0 else 13, y0
        for step in range(rng.randint(6, 9)):
            heat[int(x), int(y)] = max(heat.get((int(x), int(y)), 0), 1 - step * .08)
            if rng.random() < .55:
                y += rng.choice((-1, 1, 1))
                heat[int(x), int(y)] = max(heat.get((int(x), int(y)), 0), .9 - step * .08)
            x += side
    return heat


def paint():
    rng = random.Random(11)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill, heat = painter(img, rng), cracks(rng)

    def hot(amount):
        return lerp((196, 44, 14), (255, 206, 92), amount)

    def char(x, y):
        c = lerp((34, 30, 32), (62, 56, 58), .5 + .35 * math.sin(x * .9 + y * .35) * math.cos(y * .6) + rng.uniform(-.15, .15))
        # Burnt brown around the cracks.
        near = max((h for (cx, cy), h in heat.items() if abs(cx - x) + abs(cy - y) == 1), default=0)
        return lerp(c, (112, 38, 22), .7 * near)

    fill(CHAR, char)
    fill(CRACKS, lambda x, y: hot(heat[x, y] * .8) if (x, y) in heat else None)
    fill(CORE, lambda x, y: hot(.55 + .45 * math.sin(y * .8 + x * .9 + 2 * math.sin(y * .23))))
    fill(ASH, lambda x, y: lerp((120, 108, 104), (168, 152, 144), rng.random() * .7 + (.3 if (y + x) % 5 else -.5)))
    fill(IRON, lambda x, y: lerp((58, 48, 48), (98, 80, 74), rng.random() * .5 + (.4 if (x // 3 + y // 3) % 2 else 0)))
    fill(WRAP, lambda x, y: lerp((58, 26, 22), (122, 58, 42), (0, .6, 1, .6)[(y - x // 2) % 4] + rng.uniform(-.1, .1)))
    return img


def main():
    elements = [box(name, lo, hi, zone, y1=21 if zone in (CHAR, ASH) else -1 if zone == IRON else -3) for name, lo, hi, zone in PARTS]
    for name, lo, hi, _ in PARTS:
        if name in CRACKED:
            wider = box(name + " cracks", [v - CRACK_GAP for v in lo], [v + CRACK_GAP for v in hi], CRACKS, light=15)
            wider["faces"] = {side: wider["faces"][side] for side in ("north", "south")}
            elements.append(wider)
    elements += [box(name, lo, hi, zone, light=15) for name, lo, hi, zone in GLOWING]
    write_models(assets_folder(), "ember_greatsword", paint(), elements)


if __name__ == "__main__":
    main()

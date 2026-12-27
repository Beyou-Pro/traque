"""Paints the sparring dummy: entity texture, the cloth band of each program, its red eyes, inventory icon and item model. Needs Pillow.

Usage: python tools/make_sparring_dummy.py [assets/wyverncraft folder]
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

import make_dummy
from make_dummy import LIGHT, clamp, faces, lerp, rope, stone, wood

SIZE = 128
# name: texture corner (u, v), box size (w, h, d), material. Must match SparringDummyModel.
BOXES = {
    "post": ((0, 0), (5, 27, 5), "wood"), "beam": ((22, 86), (26, 5, 5), "wood"),
    "upper arm": ((110, 0), (4, 16, 4), "wood"), "forearm": ((110, 20), (4, 14, 4), "wood"),
    "head": ((48, 44), (9, 8, 8), "trunk"), "maul": ((20, 0), (8, 8, 15), "log"),
    "base": ((20, 23), (16, 5, 16), "basalt"), "boulder": ((66, 0), (11, 11, 11), "basalt"),
    "low stone": ((84, 38), (11, 6, 10), "ochre"), "belly stone": ((0, 44), (13, 9, 11), "river"),
    "cap stone": ((84, 95), (8, 3, 7), "moss"),
    "neck rope": ((0, 96), (7, 3, 7), "rope"), "lashing": ((96, 54), (7, 7, 7), "rope"), "strap": ((0, 64), (11, 3, 11), "rope"),
    "collar": ((44, 74), (9, 3, 9), "iron"), "beam band": ((84, 22), (3, 6, 6), "iron"), "brow": ((80, 74), (10, 2, 9), "iron"),
    "maul band": ((0, 78), (8, 8, 3), "iron"), "elbow": ((0, 32), (5, 4, 5), "iron"),
}
# Cloth and mark of each program, in the order of SparringProgram. Must match SparringBand. Each has its own mark and its
# own brightness, for who cannot tell the colours apart: arrows going round, a line, a full diamond, big crosses.
BAND = (13, 5, 11)
BANDS = [((232, 196, 104), (74, 44, 24), ("#..", ".#.", "..#", ".#.", "#..")),
         ((38, 54, 104), (170, 196, 232), ("", "", "#", "", "")),
         ((62, 138, 62), (240, 244, 220), (".....#.....", "....###....", "...#####...", "....###....", ".....#.....")),
         ((176, 30, 26), (255, 226, 178), ("##...##", ".##.##.", "..###..", ".##.##.", "##...##"))]
HEAD_FRONT = (56, 52)
GLOW = (84, 85, 18, 10)
# Eye pixels on the front of the head, under the iron brow.
EYES = [(1, 4), (2, 4), (2, 5), (3, 5), (7, 4), (6, 4), (6, 5), (5, 5)]
rng = random.Random(23)


def iron(x, y, w, h, face):
    c = lerp((58, 60, 68), (104, 106, 114), .4 + .25 * math.sin(x * .8 + y * 1.7) + rng.uniform(-.15, .15))
    if rng.random() < .1:
        c = lerp(c, (128, 78, 46), .6)  # rust
    if face not in ("top", "bottom") and x % 4 == 1 and y == h // 2:
        c = (158, 160, 166)  # rivets
    return tuple(v * .8 for v in c) if y == h - 1 else c


def log(x, y, w, h, face):
    """A trunk lying from front to back: rings at both ends, bark along the sides."""
    if face in ("front", "back"):
        ring = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return lerp((186, 160, 118), (112, 86, 58), .5 + .5 * math.sin(ring * 2.4)) if ring < 4.4 else (84, 66, 48)
    across = x if face in ("top", "bottom") else y
    return lerp((74, 58, 44), (122, 98, 74), .5 + .4 * math.sin(across * 2.3) + rng.uniform(-.2, .2))


def trunk(x, y, w, h, face):
    return log(x, y, w, h, "front") if face in ("left", "right") else wood(x, y, w, h, face)


def paint():
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for name, (corner, size, material) in BOXES.items():
        colour = {"wood": wood, "rope": rope, "iron": iron, "log": log, "trunk": trunk}.get(material) or stone(material)
        for face, (x0, y0, w, h) in faces(corner, size).items():
            for y in range(h):
                for x in range(w):
                    img.putpixel((x0 + x, y0 + y), clamp(tuple(v * LIGHT[face] for v in colour(x, y, w, h, face))))
    for x, y in EYES:
        img.putpixel((HEAD_FRONT[0] + x, HEAD_FRONT[1] + y), (24, 18, 16, 255))
    return img


def bands():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    weave = random.Random(5)
    for i, (ground, ink, mark) in enumerate(BANDS):
        def dyed(c, y):
            return clamp(tuple(v * (1.04 - .05 * abs(y - 2)) + weave.uniform(-7, 7) for v in c))
        for face, (x0, y0, w, h) in faces((0, i * 16), BAND).items():
            if face in ("top", "bottom"):
                continue  # an open band
            for y in range(h):
                for x in range(w):
                    row = mark[y]
                    if i == 0:
                        inked = (row + ".")[(x0 + x) % 4] == "#"
                    elif i == 1:
                        inked = row == "#"
                    else:
                        at = x - (w - len(row)) // 2
                        inked = 0 <= at < len(row) and row[at] == "#"
                    img.putpixel((x0 + x, y0 + y), dyed(ink if inked else ground, y))
        for side in (0, 3):
            for x in range(3):
                for y in range((6, 4, 5)[x if side == 0 else 2 - x]):
                    img.putpixel((48 + side + x, i * 16 + y), dyed(ground, y))
    return img


def eyes():
    """The lit eyes, and a halo on a flat piece in front of the head that the other texture leaves empty."""
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for x, y in EYES:
        img.putpixel((HEAD_FRONT[0] + x, HEAD_FRONT[1] + y), (255, 70, 30, 255))
    u, v, w, h = GLOW
    for x in range(w):
        for y in range(h):
            near = min(math.hypot(x + .5 - cx, (y + .5 - 5.4) * 1.2) for cx in (6.8, 11.2))
            light = max(0, 1 - near / 4.8) ** 1.6
            img.putpixel((u + x, v + y), clamp((235 * light, 30 * light, 14 * light)))
    return img


ICON = """
.oo...mMm...wWw.
oOOo.wwwww..iIi.
oOOO.iIIIi..wWw.
rRrR.wewew..iIi.
oOOo..www...wWw.
.oWw..rRr....W..
..wWwwRrRwwwwW..
...wwwrRrwwwww..
.....sSSSs......
.....sSSSSs.....
....cCpCpCc.....
....sSCSSSs.....
.....tTTTt......
.....iIIIi......
...bbBBBBBbb....
...bBBBBBBBb....
"""
INK = dict(make_dummy.INK, i=(58, 60, 68), I=(112, 114, 122), e=(28, 20, 18), t=(116, 94, 70), T=(166, 142, 108),
           o=(66, 68, 72), O=(102, 104, 108))


def icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ICON.split()):
        for x, ink in enumerate(row):
            if ink != ".":
                img.putpixel((x, y), clamp(tuple(v + rng.uniform(-7, 7) for v in INK[ink])))
    return img


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    for folder in ("textures/entity", "textures/item", "models/item"):
        (assets / folder).mkdir(parents=True, exist_ok=True)
    paint().save(assets / "textures/entity/sparring_dummy.png")
    bands().save(assets / "textures/entity/sparring_dummy_bands.png")
    eyes().save(assets / "textures/entity/sparring_dummy_eyes.png")
    icon().save(assets / "textures/item/sparring_dummy.png")
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": "wyverncraft:item/sparring_dummy"}}
    (assets / "models/item/sparring_dummy.json").write_text(json.dumps(model, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    main()

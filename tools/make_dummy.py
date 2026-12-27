"""Paints the training dummy: entity texture, inventory icon and item model. Needs Pillow.

Usage: python tools/make_dummy.py [assets/wyverncraft folder]
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

SIZE = 64
# name: texture corner (u, v), box size (w, h, d), material. Must match TrainingDummyModel.
BOXES = {
    "base": ((0, 0), (12, 5, 10), "basalt"), "pebble": ((36, 57), (4, 3, 4), "ochre"),
    "low stone": ((0, 16), (9, 5, 8), "ochre"), "belly stone": ((0, 29), (10, 7, 8), "river"),
    "cap stone": ((36, 29), (7, 4, 6), "moss"), "post": ((52, 0), (3, 26, 3), "wood"),
    "long branch": ((0, 44), (20, 2, 2), "wood"), "short branch": ((0, 60), (9, 2, 2), "wood"),
    "neck rope": ((36, 42), (5, 2, 5), "rope"), "lashing": ((34, 16), (4, 4, 5), "rope"),
    "cloth": ((0, 48), (10, 3, 8), "cloth"),
}
STONES = {  # dark, light, speckle
    "basalt": ((70, 72, 76), (104, 106, 108), (132, 132, 128)),
    "ochre": ((122, 100, 76), (164, 140, 108), (92, 74, 58)),
    "river": ((104, 118, 120), (150, 162, 160), (182, 190, 184)),
    "moss": ((88, 92, 90), (128, 132, 124), (104, 122, 72)),
}
rng = random.Random(11)


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def clamp(c):
    return tuple(max(0, min(255, round(v))) for v in c) + (255,)


def faces(corner, size):
    """Zones of the standard box unwrap: x, y, width, height."""
    (u, v), (w, h, d) = corner, size
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h)}


LIGHT = {"top": 1.1, "bottom": .62, "front": 1, "back": .94, "left": .88, "right": .88}


def stone(name):
    dark, light, speckle = STONES[name]
    phase = rng.uniform(0, 6)

    def colour(x, y, w, h, face):
        t = .55 + .25 * math.sin(x * .7 + y * 1.1 + phase) + rng.uniform(-.2, .2)
        c = lerp(dark, light, t)
        if name == "moss" and face != "bottom" and (face == "top" and rng.random() < .55 or y == 0 and rng.random() < .6):
            c = lerp(c, speckle, .85)
        elif rng.random() < .07:
            c = lerp(c, speckle, .8)
        if name == "river" and (y + x // 4) % 5 == 3 and face not in ("top", "bottom"):
            c = lerp(c, (214, 216, 206), .45)  # a pale vein around the stone
        # Worn, darker corners make a plain box read as a rounded stone.
        corner = (x in (0, w - 1)) + (y in (0, h - 1))
        return tuple(v * (1, .9, .74)[corner] for v in c)
    return colour


def wood(x, y, w, h, face):
    along, across = (y, x) if h > w else (x, y)
    if w == h:
        ring = max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2))
        return lerp((176, 160, 134), (112, 96, 76), ring * .7)
    grain = math.sin(across * 2.4 + math.sin(along * .45) * 1.3)
    c = lerp((120, 106, 88), (178, 166, 144), .5 + .3 * grain + rng.uniform(-.12, .12))
    return lerp(c, (74, 62, 50), .7) if along % 9 == 4 and across == along // 9 % 2 else c


def rope(x, y, w, h, face):
    strand = (x + 2 * y) % 4
    return lerp((104, 80, 50), (190, 158, 104), (0, .55, 1, .6)[strand] + rng.uniform(-.06, .06))


def cloth(x, y, w, h, face):
    c = lerp((150, 62, 40), (190, 92, 52), .5 + .3 * math.sin(x * 1.3) + rng.uniform(-.2, .2))
    if y == 1 and x % 3 != 2:
        c = (226, 200, 150)  # a line of pale stitches to aim at
    return tuple(v * .8 for v in c) if y == h - 1 else c


def paint():
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for name, (corner, size, material) in BOXES.items():
        colour = {"wood": wood, "rope": rope, "cloth": cloth}.get(material) or stone(material)
        for face, (x0, y0, w, h) in faces(corner, size).items():
            if material == "cloth" and face in ("top", "bottom"):
                continue  # an open band
            for y in range(h):
                for x in range(w):
                    c = tuple(v * LIGHT[face] for v in colour(x, y, w, h, face))
                    img.putpixel((x0 + x, y0 + y), clamp(c))
                    if material == "cloth" and y == h - 1 and rng.random() < .3:
                        img.putpixel((x0 + x, y0 + y), (0, 0, 0, 0))
    # Two loose ends, front and back of a flat piece, with uneven threads at the bottom.
    for u, length in ((36, (6, 4, 5)), (43, (3, 5, 4))):
        for side in (0, 3):
            for x in range(3):
                for y in range(length[x if side == 0 else 2 - x]):
                    img.putpixel((u + side + x, 50 + y), clamp(tuple(v * (1 - y * .05) for v in cloth(x, y + 3, 3, 99, "front"))))
    return img


ICON = """
.......ww.......
.....mmmmm......
....mMMMMMm.....
....mMMMMmm...w.
.....mwwmm...wW.
w.....rrR.wwwW..
WWWWWwRrRWWW....
.wwwwWrRrw......
.....sSSSSs.....
....sSSSSSSs....
....cCpCpCpc....
....cCCCCCCc....
....sSSCsSss....
.....oOOCOo.....
...bbBBBBBBb.oo.
...bBBBBBBBb.Oo.
"""
INK = dict(w=(116, 100, 80), W=(176, 162, 138), m=(82, 90, 76), M=(130, 136, 120), r=(120, 92, 58), R=(192, 160, 106),
           s=(92, 106, 108), S=(148, 162, 160), c=(132, 54, 36), C=(188, 88, 50), p=(228, 204, 154),
           o=(116, 94, 70), O=(166, 142, 108), b=(62, 64, 68), B=(100, 102, 106))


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
    paint().save(assets / "textures/entity/training_dummy.png")
    icon().save(assets / "textures/item/training_dummy.png")
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": "wyverncraft:item/training_dummy"}}
    (assets / "models/item/training_dummy.json").write_text(json.dumps(model, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    main()

"""Builds the hunter's greatsword: item models and texture. Needs Pillow and numpy.
The other great swords share its size, its grip and `write_models`.

Usage: python tools/make_greatsword.py [assets/traque folder]
"""
import json
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

SIZE = 64          # texture side in pixels
DENSITY = 2        # pixels per model unit
GRIP = (8, -10, 8)  # centre of the grip, in model units
CENTRE = (8, 2.2, 8)

# Texture zones, in pixels: x, y, width, height.
FACE, EDGE = (0, 0, 24, 48), (24, 0, 8, 48)
COPPER, ROPE, HONED = (32, 0, 32, 32), (32, 32, 12, 24), (44, 32, 8, 32)

# name, from, to, material. The blade is broad along x and the working edge faces -x.
PARTS = [
    ("pommel", (5.5, -16, 6), (10.5, -13, 10), "copper"),
    ("grip", (6.8, -13, 6.8), (9.2, -3, 9.2), "rope"),
    ("collar", (1.2, -3.2, 5.4), (12.6, -0.7, 10.6), "copper"),
    ("slab", (2.5, -0.7, 6.4), (14, 13, 9.6), "slate"),
    ("neck", (2.5, 13, 6.4), (9.8, 15.5, 9.6), "slate"),      # the notch is on the spine side
    ("head", (2.5, 15.5, 6.4), (14, 19, 9.6), "slate"),
    ("tip", (2.5, 19, 6.4), (8.5, 21, 9.6), "slate"),
    ("edge", (1.2, 0.6, 7.3), (2.5, 20, 8.7), "honed"),
    ("low band", (1.9, 2.5, 5.9), (14.6, 4.5, 10.1), "copper"),
    ("high band", (1.9, 9.7, 5.9), (14.6, 11.7, 10.1), "copper"),
]


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def paint():
    rng = random.Random(7)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    px = img.load()

    def fill(zone, colour):
        x0, y0, w, h = zone
        for y in range(h):
            for x in range(w):
                c = colour(x, y)
                px[x0 + x, y0 + y] = tuple(max(0, min(255, round(v))) for v in c) + (255,)

    # Slate: slanted strata of uneven thickness, a few of them chipped to a lighter tone.
    layers, tone = [], 0.0
    while len(layers) < 90:
        tone = rng.uniform(0, 1)
        layers += [tone] * rng.choice((2, 3, 3, 4, 5))

    def slate(x, y):
        depth = int(y + x * 0.45 + 0.8 * math.sin(x * 0.4))
        c = lerp((66, 80, 92), (112, 130, 138), layers[depth])
        if layers[depth] != layers[depth + 1]:
            c = lerp(c, (38, 47, 58), 0.6)
        return tuple(v + rng.uniform(-4, 4) for v in c)

    fill(FACE, slate)
    fill(EDGE, lambda x, y: tuple(v * 0.8 for v in slate(x, y)))
    fill(HONED, lambda x, y: lerp((122, 138, 142), (160, 174, 174), rng.random() * 0.8 + (0.2 if y % 7 else -0.6)))

    # Copper: hammered, with patina gathering in the lower part of each band and in blotches.
    blots = [(rng.uniform(0, 32), rng.uniform(0, 32), rng.uniform(1.5, 4)) for _ in range(16)]

    def copper(x, y):
        c = lerp((126, 70, 44), (186, 112, 68), rng.random() * 0.5 + (0.45 if (x // 3 + y // 2) % 2 else 0.1))
        near = max(1 - math.hypot(x - bx, y - by) / r for bx, by, r in blots)
        return lerp(c, (78, 146, 124), 0.85 if near > 0 else 0.5 if near > -0.35 and rng.random() < 0.4 else 0)

    fill(COPPER, copper)

    def rope(x, y):
        strand = (x + y * 2) % 6
        return lerp((92, 70, 46), (172, 142, 96), (0.05, 0.45, 0.8, 1.0, 0.75, 0.4)[strand] + rng.uniform(-.08, .08))

    fill(ROPE, rope)

    # Rivets on the bands' part of the copper sheet.
    for x in (4, 12, 20):
        for y in (1, 17):
            px[32 + x, y + 1] = (226, 160, 108, 255)
            px[33 + x, y + 2] = (84, 46, 32, 255)
    return img


def uv(zone, x, y, w, h):
    """Pixels inside a zone, kept within it, to the 0..16 range of the model format."""
    zx, zy, zw, zh = zone
    w, h = min(w, zw), min(h, zh)
    x, y = min(max(x, 0), zw - w), min(max(y, 0), zh - h)
    return [round(v * 16 / SIZE, 3) for v in (zx + x, zy + y, zx + x + w, zy + y + h)]


def element(index, name, lo, hi, material):
    w, h, d = ((hi[i] - lo[i]) * DENSITY for i in range(3))
    x, y = (lo[0] - 2.5) * DENSITY, (21 - hi[1]) * DENSITY
    if material == "slate":
        front, side, cap = uv(FACE, x, y, w, h), uv(EDGE, 1, y, d, h), uv(EDGE, 0, y, d, w)
    elif material == "honed":
        front = side = uv(HONED, index % 3, 0, w, h)
        cap = uv(HONED, 0, 0, w, d)
    elif material == "rope":
        front = side = cap = uv(ROPE, 0, 0, w, h)
        cap = uv(ROPE, 0, 0, w, d)
    else:
        row = {"low band": 0, "high band": 16}.get(name, 6)
        front, side, cap = uv(COPPER, 0, row, w, h), uv(COPPER, 22, row, d, h), uv(COPPER, 0, row + 6, w, d)
    faces = {}
    for side_name, area in (("north", front), ("south", front), ("east", side), ("west", side), ("up", cap), ("down", cap)):
        area = list(area)
        if side_name == "north":  # seen from behind: mirror it so the strata go through the slab
            area[0], area[2] = area[2], area[0]
        faces[side_name] = {"uv": area, "texture": "#blade"}
        if material == "slate" and side_name in ("up", "down"):
            faces[side_name]["rotation"] = 90
    return {"name": name, "from": list(lo), "to": list(hi), "faces": faces}


def rot(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m = np.eye(3)
    m[i, i] = m[j, j] = c
    m[j, i], m[i, j] = s, -s
    return m


def transform(rotation, scale, anchor, target=(0, 0, 0)):
    """Display transform that brings a model point to a chosen place."""
    r = rot("x", rotation[0]) @ rot("y", rotation[1]) @ rot("z", rotation[2])
    move = np.array(target) - r @ ((np.array(anchor) - 8) * scale)
    return {"rotation": list(rotation), "translation": [round(float(v), 2) for v in move], "scale": [scale] * 3}


DISPLAY = {
    # The hand holds the middle of the grip, with the edge away from the arm.
    "thirdperson_righthand": transform((0, 90, 0), 1.0, GRIP),
    "thirdperson_lefthand": transform((0, 90, 0), 1.0, GRIP),
    "firstperson_righthand": transform((-24, 38, 10), 0.62, GRIP, (0.5, -1.5, -3)),
    "firstperson_lefthand": transform((-24, 38, 10), 0.62, GRIP, (0.5, -1.5, -3)),
    "gui": transform((20, -28, -45), 0.56, CENTRE),
    "ground": transform((90, 0, 40), 0.55, CENTRE, (0, 0, 0)),
    "fixed": transform((0, 180, -45), 0.62, CENTRE),
    "head": transform((0, 0, 0), 1.0, CENTRE, (0, 14, 0)),
}


def write_models(assets, name, texture, elements):
    """The weapon, and the version for a weapon on the back: nothing in the hands, still whole in the inventory."""
    for folder in ("textures/item", "models/item"):
        (assets / folder).mkdir(parents=True, exist_ok=True)
    texture.save(assets / f"textures/item/{name}.png")

    def write(file, model):
        (assets / f"models/item/{file}.json").write_text(json.dumps(model, indent=2) + "\n", newline="\n")

    path = f"traque:item/{name}"
    write(name, {
        "gui_light": "front",
        "textures": {"blade": path, "particle": path},
        "elements": elements,
        "display": DISPLAY,
        "overrides": [{"predicate": {"traque:on_back": 1}, "model": path + "_on_back"}],
    })
    empty = {"textures": {"particle": path}, "elements": []}
    hands = ("thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand", "firstperson_lefthand")
    write(name + "_on_back", {
        "loader": "neoforge:separate_transforms",
        "gui_light": "front",
        "textures": {"particle": path},
        "base": {"parent": path},
        "perspectives": {hand: empty for hand in hands},
    })


def assets_folder():
    return Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/traque")


def painter(img, rng):
    """Fills a zone of the texture from a function of the pixel, which returns None to leave a hole."""
    def fill(zone, colour):
        for y in range(zone[3]):
            for x in range(zone[2]):
                c = colour(x, y)
                if c is not None:
                    img.putpixel((zone[0] + x, zone[1] + y), tuple(max(0, min(255, round(v + rng.uniform(-3, 3)))) for v in c) + (255,))
    return fill


def box(name, lo, hi, front, side=None, light=0, x0=2.5, y1=21):
    """A box painted by the zone of the texture under it. light: how bright it stays in the dark, up to 15."""
    w, h, d = ((hi[i] - lo[i]) * DENSITY for i in range(3))
    x, y = (lo[0] - x0) * DENSITY, (y1 - hi[1]) * DENSITY
    side = side or front
    areas = {"south": uv(front, x, y, w, h), "east": uv(side, 0, y, d, h), "up": uv(side, 0, y, w, d)}
    areas["north"] = [areas["south"][i] for i in (2, 1, 0, 3)]
    areas["west"], areas["down"] = areas["east"], areas["up"]
    out = {"name": name, "from": list(lo), "to": list(hi), "faces": {k: {"uv": v, "texture": "#blade"} for k, v in areas.items()}}
    if light:
        out["neoforge_data"] = {"block_light": light, "sky_light": light}
    return out


def main():
    write_models(assets_folder(), "hunters_greatsword", paint(), [element(i, *part) for i, part in enumerate(PARTS)])


if __name__ == "__main__":
    main()

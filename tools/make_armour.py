"""Builds the armour: the boxes that every set shares, the texture of each set and the icons of its pieces. Needs Pillow.

The boxes are written to geometry/armour.json, which ArmourModel reads: this script is the only place that knows them.
Units are pixels of the player model, x to the left of the player, y down, z backwards, from the joint of each limb.
A new set only needs a line in SETS, with its own colours. Boxes that it must not have can be left transparent.

Usage: python tools/make_armour.py [assets/wyverncraft folder]
"""
import json
import random
import sys
from pathlib import Path

from PIL import Image

from make_dummy import LIGHT, clamp, faces, lerp

SIZE = 128

# Three tones each, from the shadow to the light.
SETS = {
    "wayfarer": {
        "leather": ((74, 46, 30), (118, 76, 48), (158, 108, 70)),
        "cloth": ((38, 58, 50), (60, 88, 74), (88, 120, 100)),
        "metal": ((86, 90, 98), (142, 148, 156), (204, 208, 212)),
        "strap": ((46, 30, 24), (70, 46, 34), (96, 64, 46)),
        "gold": ((122, 84, 34), (184, 136, 58), (232, 194, 104)),
    },
}

BONES = {}


def box(bone, at, size, material, grow=0.0, hide=()):
    """grow: how far each side is pushed out, without changing the texture. hide: faces left transparent."""
    BONES.setdefault(bone, []).append({"from": at, "size": size, "material": material, "grow": grow, "hide": hide})


def build():
    # Open hood, a brow plate, and a ridge from the front to the nape.
    box("helmet_head", (-4, -8, -4), (8, 8, 8), "hood", 1.1, hide=("bottom",))
    box("helmet_head", (-4, -8, -5), (8, 3, 1), "brow", .65)
    box("helmet_head", (-1, -10, -5), (2, 2, 10), "ridge", .1)
    for x in (-6, 4):
        box("helmet_head", (x, -5, -3), (2, 4, 4), "plate", -.1)

    box("chest_body", (-4, 0, -2), (8, 10, 4), "coat", 1.05, hide=("bottom",))
    box("chest_body", (-3, 1, -4), (6, 5, 1), "plate", .3)
    box("chest_body", (-4, -1, -3), (8, 2, 6), "collar", .3, hide=("bottom",))
    for name, x in (("right_arm", -3), ("left_arm", -1)):
        out = -1 if x == -3 else 0
        box(f"chest_{name}", (x, -2, -2), (4, 7, 4), "sleeve", .5)
        box(f"chest_{name}", (x + out, -3, -3), (5, 3, 6), "shoulder", .35)
        box(f"chest_{name}", (x + out, 0, -3), (5, 2, 6), "lame", .05, hide=("top",))

        # Nobody makes gloves any more, but those of the first versions are still worn.
        box(f"gloves_{name}", (x, 5, -2), (4, 5, 4), "glove", .85, hide=("top",))
        box(f"gloves_{name}", (x, 4, -2), (4, 1, 4), "cuff", 1.12)
        box(f"gloves_{name}", (x if out else x + 3, 5, -2), (1, 3, 4), "plate", 1.0)

    box("belt_body", (-4, 9, -2), (8, 2, 4), "belt", 1.35)
    box("belt_body", (-4, 11, -2), (8, 2, 4), "skirt", 1.2, hide=("top", "bottom"))
    box("belt_body", (-2, 9, -4), (4, 2, 1), "buckle", .5)
    box("belt_body", (3, 10, -3), (3, 3, 3), "pouch", .2)
    box("belt_body", (-6, 10, -1), (2, 3, 3), "pouch", .2)

    for name in ("right_leg", "left_leg"):
        box(f"leggings_{name}", (-2, 0, -2), (4, 10, 4), "trousers", .55, hide=("bottom",))
        box(f"leggings_{name}", (-1, 3, -4), (2, 3, 1), "plate", .55)
        box(f"boots_{name}", (-2, 7, -2), (4, 5, 4), "boot", .95)
        box(f"boots_{name}", (-2, 6, -2), (4, 1, 4), "cuff", 1.05)
        box(f"boots_{name}", (-1, 10, -4), (2, 2, 1), "plate", .7)


def pack():
    """Shelves, the tallest boxes first. Boxes of one size and material share their place."""
    places, x, y, shelf = {}, 0, 0, 0
    boxes = [b for bone in BONES.values() for b in bone]
    for b in sorted(boxes, key=lambda b: -(b["size"][1] + b["size"][2])):
        key = b["size"], b["material"]
        if key not in places:
            w, h, d = b["size"]
            if x + 2 * (w + d) > SIZE:
                x, y, shelf = 0, y + shelf, 0
            places[key] = (x, y), b
            x, shelf = x + 2 * (w + d), max(shelf, h + d)
        b["uv"] = places[key][0]
    assert y + shelf <= SIZE, f"texture too small: {y + shelf}"
    return [b for _, b in places.values()]


def shade(tones, t):
    t = max(0, min(1, t))
    return lerp(tones[0], tones[1], t * 2) if t < .5 else lerp(tones[1], tones[2], t * 2 - 1)


def paint(tones, material, x, y, w, h, face, rng):
    """Colour of one pixel, or None where the piece is open."""
    noise = rng.uniform(-.09, .09)
    edge = x in (0, w - 1) or y in (0, h - 1)
    side = face not in ("top", "bottom")
    leather = shade(tones["leather"], .5 + noise)
    strap = shade(tones["strap"], .5 + noise)
    cloth = shade(tones["cloth"], .5 + noise + (.12 if (x + y) % 2 else -.05))
    if material == "hood":
        if face == "front" and y >= 3 and 1 <= x <= w - 2:
            return None  # the face
        if face in ("left", "right") and y >= 6:
            fore = x if face == "left" else w - 1 - x
            return None if fore <= 1 else strap
        return strap if side and y == h - 1 else cloth
    if material == "collar":
        return strap if side and y == h - 1 else shade(tones["cloth"], .72 + noise)
    if material == "coat":
        if side and y >= h - 2:
            return strap if y == h - 2 else leather
        if face == "front" and x in (1, w - 2) or face == "back" and (x - y + 9) % 9 in (0, 1):
            return strap
        return leather if face in ("left", "right") else cloth
    if material in ("sleeve", "trousers"):
        if material == "trousers" and side and y == h - 1:
            return strap
        return cloth if material == "sleeve" else shade(tones["leather"], .3 + noise + (.1 if y % 3 == 0 else 0))
    if material in ("plate", "brow", "shoulder", "lame", "ridge", "buckle"):
        metal = tones["gold" if material in ("ridge", "buckle") else "metal"]
        if material == "buckle" and side and not edge:
            return shade(tones["strap"], .2)
        if material == "shoulder" and side and y == h - 1 or material == "brow" and face == "front" and y == h - 1:
            return shade(tones["gold"], .5 + noise)
        if material == "plate" and face == "front" and w >= 6 and (x, y) in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            return shade(tones["gold"], .8)
        fall = .72 - .4 * y / max(1, h - 1) if side else .7
        return shade(metal, fall + noise + (.18 if y == 0 and side else 0) - (.16 if edge and y else 0))
    if material == "cuff":
        return shade(tones["leather"], .8 + noise)
    if material == "belt":
        return shade(tones["leather"], .9) if side and y == 0 and x % 2 else strap
    if material == "skirt":
        return None if y == h - 1 and x % 3 == 2 else leather
    if material == "pouch":
        return strap if y == 1 and side or edge and y == 0 else shade(tones["leather"], .68 + noise)
    if material == "boot":
        return strap if y == h - 1 or face == "bottom" else shade(tones["leather"], .42 + noise - (.15 if y == 1 else 0))
    if material == "glove":
        return strap if side and y == 3 else shade(tones["leather"], .58 + noise)
    raise ValueError(material)


def texture(tones, places):
    rng = random.Random(23)
    image = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for b in places:
        for face, (x0, y0, w, h) in faces(b["uv"], b["size"]).items():
            for y in range(h):
                for x in range(w):
                    c = None if face in b["hide"] else paint(tones, b["material"], x, y, w, h, face, rng)
                    if c:
                        image.putpixel((x0 + x, y0 + y), clamp(tuple(v * LIGHT[face] for v in c)))
    return image


# l, L, k: leather, light and dark. c, C, d: cloth. m, M, n: metal. g: gold. s: strap.
ICONS = {
    "helmet": """
................
................
.....sggggs.....
....sdCggCds....
...sdCCggCCds...
...sCcCggCcCs...
..sdMMMMMMMMds..
..sdmmmmmmmmds..
..sdgnnnnnngds..
..sCs......sCs..
..mmn......nmm..
..mmn......nmm..
..mns......snm..
...ss......ss...
................
................
""",
    "chestplate": """
................
..sss......sss..
.sMMmsCCCCsmMMs.
.smmmnscCsnmmms.
.sggggscCsggggs.
.sdcssMMMMsscds.
..sssdmMMmdsss..
....sgmmmmgs....
....scmmmmcs....
....sdgnngds....
....sdccccds....
....ssssssss....
....slLllLls....
....skllllks....
.....ssssss.....
................
""",
    "gloves": """
................
................
.sssss....sssss.
.sLlls....sllLs.
.sssss....sssss.
.sMmls....slmMs.
.smmls....slmms.
.snnlss..sslnns.
.sLllsls.slsllLs
.sllllls.sllllls
.skllls...sllks.
.ssssss..ssssss.
.sklkls..slklks.
..ssss....ssss..
................
................
""",
    "belt": """
................
................
................
.ssssssssssssss.
sLkLkLggggLkLkLs
sllllgssssgllkls
sksksgssssgskkks
.ssssssggggsssss
.sLllssllsslLls.
.ssssslkkllssss.
.sllls.ss.sllls.
.sklks....sklks.
..sss......sss..
................
................
................
""",
    "leggings": """
................
...ssssssssss...
...slklkkllks...
...skllllllks...
...sklllsllks...
...slMms.mMls...
...slmms.mmls...
...slnns.nnls...
...sklks.klks...
...sklks.klks...
...sklks.klks...
...sklks.klks...
...skkks.kkks...
...sssss.ssss...
................
................
""",
    "boots": """
................
................
.sssss....sssss.
.sLLLs....sLLLs.
.sssss....sssss.
.sllks....sklls.
.sllks....sklls.
.sLlks....sklLs.
.ggggs....sgggg.
.sllks....skllss
sslllss..sslllls
sMmllls..slllmMs
smmllls..slllmms
snnkkks..skkknns
sssssss..sssssss
................
""",
}
KEY = {"l": ("leather", .5), "L": ("leather", .95), "k": ("leather", .15), "c": ("cloth", .5), "C": ("cloth", .9), "d": ("cloth", .15),
       "m": ("metal", .5), "M": ("metal", .95), "n": ("metal", .1), "g": ("gold", .65), "s": ("strap", .1)}


def icon(tones, rows):
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows.split()):
        assert len(row) == 16, row
        for x, pixel in enumerate(row):
            if pixel != ".":
                name, t = KEY[pixel]
                image.putpixel((x, y), clamp(shade(tones[name], t)))
    return image


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    build()
    places = pack()
    (assets / "textures/entity/armour").mkdir(parents=True, exist_ok=True)
    for name, tones in SETS.items():
        texture(tones, places).save(assets / f"textures/entity/armour/{name}.png")
        for piece, rows in ICONS.items():
            icon(tones, rows).save(assets / f"textures/item/{name}_{piece}.png")
    bones = [{"name": name, "at": (0, 0, 0), "turn": (0, 0, 0), "boxes": [
        {key: b[key] for key in ("from", "size", "uv", "grow")} for b in boxes]} for name, boxes in BONES.items()]
    lines = ",\n    ".join(json.dumps(bone) for bone in bones)
    (assets / "geometry/armour.json").write_text(f'{{\n  "texture": {SIZE},\n  "bones": [\n    {lines}\n  ]\n}}\n', newline="\n")


if __name__ == "__main__":
    main()

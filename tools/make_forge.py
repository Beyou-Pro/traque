"""Builds the forge: a hearth of rough stone, embers behind its mouth, an iron plate with an anvil and a short flue. Needs Pillow.

Usage: python tools/make_forge.py [assets/wyverncraft folder]
"""
import json
import random

from PIL import Image

from make_greatsword import assets_folder, lerp

SIZE = 16


def grain(rng, low, high):
    return lerp(low, high, rng.random())


def stone(rng):
    """Blocks of three heights, never aligned, with dark joints."""
    img = Image.new("RGBA", (SIZE, SIZE))
    rows = [(0, 5, 3), (5, 10, 8), (10, 16, 1)]
    for top, bottom, shift in rows:
        for x in range(SIZE):
            block = (x + shift) // 6
            tone = random.Random(top * 31 + block).random() * 0.35
            for y in range(top, bottom):
                joint = y == bottom - 1 or (x + shift) % 6 == 5
                light = y == top or (x + shift) % 6 == 0
                color = grain(rng, (44, 41, 42), (54, 50, 50)) if joint else lerp(
                    (92, 88, 88), (138, 131, 126), min(1, tone + 0.3 * rng.random() + (0.3 if light else 0)))
                img.putpixel((x, y), (*map(round, color), 255))
    return img


def iron(rng):
    """Hammered plate: soft hollows, a lighter rim."""
    img = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            hollow = 0.35 if (x * 5 + y * 3) % 11 < 3 else 0.6
            rim = 0.3 if x in (0, 15) or y in (0, 15) else 0
            img.putpixel((x, y), (*map(round, lerp((38, 40, 48), (112, 116, 126), min(1, hollow + rim + 0.12 * rng.random() - 0.2))), 255))
    return img


def embers(rng):
    img = Image.new("RGBA", (SIZE, SIZE))
    heat = [[rng.random() for _ in range(SIZE)] for _ in range(SIZE)]
    for y in range(SIZE):
        for x in range(SIZE):
            near = [heat[(y + j) % SIZE][(x + i) % SIZE] for i in (-1, 0, 1) for j in (-1, 0, 1)]
            hot = max(0, min(1, (sum(near) / 9 - 0.33) * 3))
            color = lerp((58, 18, 12), (226, 84, 20), hot * 2) if hot < 0.5 else lerp((226, 84, 20), (255, 214, 96), hot * 2 - 1)
            img.putpixel((x, y), (*map(round, color), 255))
    return img


def face(texture, uv, cull=None):
    made = {"uv": uv, "texture": texture}
    return made | ({"cullface": cull} if cull else {})


def box(name, lo, hi, texture, glows=False):
    """Every face shows the part of the texture that is in front of it, so that neighbours go on into each other."""
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    views = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
             "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    edge = {"north": z0 == 0, "south": z1 == 16, "west": x0 == 0, "east": x1 == 16, "up": y1 == 16, "down": y0 == 0}
    made = {"name": name, "from": lo, "to": hi, "faces": {side: face(texture, uv, side if edge[side] else None) for side, uv in views.items()}}
    return made | ({"neoforge_data": {"block_light": 15}, "shade": False} if glows else {})


# The mouth looks north.
PARTS = [
    box("floor", [0, 0, 0], [16, 2, 16], "#stone"),
    box("west wall", [0, 2, 0], [3, 10, 16], "#stone"),
    box("east wall", [13, 2, 0], [16, 10, 16], "#stone"),
    box("back wall", [3, 2, 12], [13, 10, 16], "#stone"),
    box("lintel", [3, 8, 0], [13, 10, 3], "#stone"),
    box("embers", [3, 2, 1], [13, 4, 12], "#embers", glows=True),
    box("log of embers", [5, 4, 3], [11, 5.5, 9], "#embers", glows=True),
    box("plate", [0, 10, 0], [16, 11, 16], "#iron"),
    box("foot", [4, 11, 4], [12, 12, 9], "#iron"),
    box("waist", [6, 12, 5], [10, 13, 8], "#iron"),
    box("anvil", [4, 13, 4], [13, 15.5, 9], "#iron"),
    box("horn", [2, 13.5, 5], [4, 15, 8], "#iron"),
    box("flue", [4, 11, 11.5], [12, 16, 15.5], "#stone"),
]


def main():
    assets = assets_folder()
    rng = random.Random(11)
    folder = assets / "textures/block"
    folder.mkdir(parents=True, exist_ok=True)
    for name, paint in (("stone", stone), ("iron", iron), ("embers", embers)):
        paint(rng).save(folder / f"forge_{name}.png")
    write = lambda path, data: ((assets / path).parent.mkdir(parents=True, exist_ok=True),
                                (assets / path).write_text(json.dumps(data, indent=2) + "\n", newline="\n"))
    write("models/block/forge.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": "#stone"} | {name: f"wyverncraft:block/forge_{name}" for name in ("stone", "iron", "embers")},
        "elements": PARTS,
    })
    write("models/item/forge.json", {"parent": "wyverncraft:block/forge"})
    write("blockstates/forge.json", {"variants": {f"facing={side}": {"model": "wyverncraft:block/forge"} | ({"y": turn} if turn else {})
                                                  for side, turn in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})


if __name__ == "__main__":
    main()

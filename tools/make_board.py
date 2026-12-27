"""Builds the hunting board: two posts, a framed panel of planks, and hunting notices pinned on both sides. Needs Pillow.

Usage: python tools/make_board.py [assets/wyverncraft folder]
"""
import json
import random

from PIL import Image

from make_forge import SIZE, box
from make_greatsword import assets_folder, lerp


def wood(rng, dark, light, plank):
    """Boards that lie, with their grain along them."""
    img = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        vein = random.Random(y * 7 + plank).random()
        for x in range(SIZE):
            joint = plank and y % plank == plank - 1
            tone = 0.05 if joint else 0.35 + 0.35 * vein + 0.2 * rng.random() + (0.12 if plank and y % plank == 0 else 0)
            img.putpixel((x, y), (*map(round, lerp(dark, light, min(1, tone))), 255))
    return img


def notice(rng):
    """Old paper: a red seal, the shape of a beast with a crest, then lines of writing."""
    img = Image.new("RGBA", (SIZE, SIZE))
    beast = {(5, 3), (6, 2), (7, 2), (7, 1), (8, 3), (9, 4), (10, 4), (6, 3), (7, 3), (7, 4), (8, 4), (7, 5), (6, 5), (6, 6), (8, 5), (9, 5), (11, 5), (4, 3), (8, 6)}
    for y in range(SIZE):
        for x in range(SIZE):
            worn = x in (0, 15) or y in (0, 15)
            color = lerp((204, 184, 142), (232, 217, 180), rng.random() * (0.5 if worn else 1))
            if (x, y) in beast:
                color = (74, 58, 92)
            elif y in (9, 11, 13) and 2 <= x <= (13 if y != 13 else 8) and (x * 3 + y) % 7:
                color = (120, 98, 72)
            elif 11 <= x <= 13 and 12 <= y <= 14:
                color = (160, 46, 38) if (x, y) != (12, 13) else (204, 86, 70)
            img.putpixel((x, y), (*map(round, color), 255))
    return img


def sheet(name, x, y, width, height, front):
    """One notice against the panel. It shows its whole picture. The front looks north."""
    z0, z1, side = (6.25, 6.75, "north") if front else (9.25, 9.75, "south")
    return {"name": name, "from": [x, y, z0], "to": [x + width, y + height, z1],
            "faces": {side: {"uv": [0, 0, 16, 16], "texture": "#notice"}, "up": {"uv": [0, 0, 16, 1], "texture": "#notice"},
                      "down": {"uv": [0, 15, 16, 16], "texture": "#notice"}, "west": {"uv": [0, 0, 1, 16], "texture": "#notice"},
                      "east": {"uv": [15, 0, 16, 16], "texture": "#notice"}}}


PARTS = [
    box("west post", [0, 0, 6], [2, 16, 10], "#post"),
    box("east post", [14, 0, 6], [16, 16, 10], "#post"),
    box("panel", [2, 4, 7], [14, 14, 9], "#panel"),
    box("lower rail", [2, 3, 6.5], [14, 4, 9.5], "#post"),
    box("roof", [0, 14, 5], [16, 16, 11], "#post"),
    sheet("large notice", 8, 5.5, 5, 7.5, True), sheet("small notice", 3, 8.5, 4, 4.5, True), sheet("low notice", 3.5, 4.5, 3, 3.5, True),
    sheet("large notice behind", 3, 5.5, 5, 7.5, False), sheet("small notice behind", 9, 7, 4, 4.5, False),
]


def main():
    assets = assets_folder()
    rng = random.Random(23)
    folder = assets / "textures/block"
    for name, img in (("post", wood(rng, (48, 32, 22), (96, 68, 44), 0)), ("panel", wood(rng, (78, 54, 34), (156, 116, 74), 5)), ("notice", notice(rng))):
        img.save(folder / f"hunting_board_{name}.png")
    write = lambda path, data: (assets / path).write_text(json.dumps(data, indent=2) + "\n", newline="\n")
    write("models/block/hunting_board.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": "#panel"} | {name: f"wyverncraft:block/hunting_board_{name}" for name in ("post", "panel", "notice")},
        "elements": PARTS,
    })
    write("models/item/hunting_board.json", {"parent": "wyverncraft:block/hunting_board"})
    write("blockstates/hunting_board.json", {"variants": {f"facing={side}": {"model": "wyverncraft:block/hunting_board"} | ({"y": turn} if turn else {})
                                                          for side, turn in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})


if __name__ == "__main__":
    main()

"""Builds the arm wrestling barrel, the stool and the bench: textures, models and block states. Needs Pillow.

Usage: python tools/make_social.py [assets/wyverncraft folder]
"""
import json
import random

from PIL import Image

from make_board import wood
from make_forge import SIZE, box
from make_greatsword import assets_folder, lerp


def staves(rng):
    """The side of a barrel: narrow boards that stand, each with its own tone and a dark joint."""
    img = Image.new("RGBA", (SIZE, SIZE))
    edges = [0, 3, 6, 10, 13, 16]
    for left, right in zip(edges, edges[1:]):
        tone = 0.3 + 0.35 * rng.random()
        for x in range(left, right):
            for y in range(SIZE):
                vein = 0.12 if (y * 5 + x * 7 + left) % 13 < 3 else 0
                shade = 0.04 if x == right - 1 else tone + vein + 0.14 * rng.random() + (0.1 if x == left else 0)
                img.putpixel((x, y), (*map(round, lerp((62, 40, 24), (150, 104, 62), min(1, shade))), 255))
    return img


def hoop(rng):
    """Dark iron with a lighter edge and a rivet now and then."""
    img = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            tone = 0.25 + 0.2 * rng.random() + (0.3 if x % 5 == 2 and y % 2 else 0)
            img.putpixel((x, y), (*map(round, lerp((40, 40, 46), (124, 126, 134), tone)), 255))
    return img


def table(rng):
    """Boards worn pale where the elbows rest, a ring burnt in the wood and a red line that both fists start from."""
    img = wood(rng, (104, 72, 42), (190, 146, 94), 4)
    for y in range(SIZE):
        for x in range(SIZE):
            far = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            under = img.getpixel((x, y))[:3]
            if x in (0, 15) or y in (0, 15):
                under = lerp(under, (58, 38, 24), 0.6)
            elif 5.4 <= far < 6.4:
                under = lerp(under, (70, 34, 24), 0.65)
            elif far < 1.6:
                under = lerp(under, (170, 44, 34), 0.8)
            elif far < 5.4:
                under = lerp(under, (222, 184, 130), 0.35)
            img.putpixel((x, y), (*map(round, under), 255))
    return img


BARREL = [
    box("foot", [2, 0, 2], [14, 3, 14], "#staves"),
    box("low hoop", [1.5, 3, 1.5], [14.5, 4.5, 14.5], "#hoop"),
    box("belly", [1, 4.5, 1], [15, 9.5, 15], "#staves"),
    box("high hoop", [1.5, 9.5, 1.5], [14.5, 11, 14.5], "#hoop"),
    box("neck", [2, 11, 2], [14, 14, 14], "#staves"),
    box("table", [0, 14, 0], [16, 16, 16], "#table"),
]

STOOL = [
    *[box("leg", [x, 0, z], [x + 2, 8, z + 2], "#leg") for x in (3, 11) for z in (3, 11)],
    box("north rung", [5, 3, 3.5], [11, 4.5, 4.5], "#leg"), box("south rung", [5, 3, 11.5], [11, 4.5, 12.5], "#leg"),
    box("west rung", [3.5, 4.5, 5], [4.5, 6, 11], "#leg"), box("east rung", [11.5, 4.5, 5], [12.5, 6, 11], "#leg"),
    box("seat", [2, 8, 2], [14, 10, 14], "#seat"),
]

# Along x. The legs are only at the ends of a row.
BENCH = [box("seat", [0, 8, 3], [16, 10, 13], "#seat"), box("rail", [0, 5.5, 7], [16, 7.5, 9], "#leg")]
BENCH_LOW = [box("legs", [1, 0, 4], [3, 8, 6], "#leg"), box("legs", [1, 0, 10], [3, 8, 12], "#leg"), box("rung", [1, 3, 6], [3, 5, 10], "#leg")]
BENCH_HIGH = [box("legs", [13, 0, 4], [15, 8, 6], "#leg"), box("legs", [13, 0, 10], [15, 8, 12], "#leg"), box("rung", [13, 3, 6], [15, 5, 10], "#leg")]


def main():
    assets = assets_folder()
    rng = random.Random(31)
    folder = assets / "textures/block"
    paintings = {"barrel_staves": staves(rng), "barrel_hoop": hoop(rng), "barrel_table": table(rng),
                 "stool_leg": wood(rng, (56, 38, 25), (112, 80, 50), 0), "stool_seat": wood(rng, (92, 62, 36), (176, 130, 82), 4)}
    for name, img in paintings.items():
        img.save(folder / f"{name}.png")
    write = lambda path, data: (assets / path).write_text(json.dumps(data, indent=2) + "\n", newline="\n")

    def model(name, parts, kind, textures, particle):
        write(f"models/block/{name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": particle} | {texture: f"wyverncraft:block/{kind}_{texture}" for texture in textures},
            "elements": parts,
        })

    model("arm_wrestling_barrel", BARREL, "barrel", ("staves", "hoop", "table"), "#staves")
    model("stool", STOOL, "stool", ("leg", "seat"), "#seat")
    model("bench_seat", BENCH, "stool", ("leg", "seat"), "#seat")
    model("bench_low", BENCH_LOW, "stool", ("leg",), "#leg")
    model("bench_high", BENCH_HIGH, "stool", ("leg",), "#leg")
    model("bench", BENCH + BENCH_LOW + BENCH_HIGH, "stool", ("leg", "seat"), "#seat")
    for name in ("arm_wrestling_barrel", "stool", "bench"):
        write(f"models/item/{name}.json", {"parent": f"wyverncraft:block/{name}"})
    for name in ("arm_wrestling_barrel", "stool"):
        write(f"blockstates/{name}.json", {"variants": {"": {"model": f"wyverncraft:block/{name}"}}})
    parts = []
    for axis, turn in (("x", {}), ("z", {"y": 90})):
        for part, joined in (("seat", {}), ("low", {"joined_low": "false"}), ("high", {"joined_high": "false"})):
            parts.append({"when": {"axis": axis} | joined, "apply": {"model": f"wyverncraft:block/bench_{part}"} | turn})
    write("blockstates/bench.json", {"multipart": parts})


if __name__ == "__main__":
    main()

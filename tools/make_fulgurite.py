"""Builds the fulgurite that a Galevolt leaves on the sand: three textures of blue glass shards, from the smallest to the tallest, their models and the block
state. Needs Pillow.

Usage: python tools/make_fulgurite.py [assets/wyverncraft folder]
"""
import json

from PIL import Image

from make_greatsword import assets_folder

SIZE = 16
EDGE, LIGHT, GLASS, DEEP = (190, 246, 255, 235), (112, 214, 255, 205), (52, 146, 240, 185), (28, 78, 190, 200)
SAND, BURNT = (196, 170, 116, 255), (92, 78, 84, 255)
# Each shard: where its foot is, how wide, where its tip is.
SHARDS = {
    1: [(4, 4, (2, 10)), (8, 5, (8, 7)), (12, 4, (13, 10))],
    2: [(4, 4, (1, 9)), (7, 5, (6, 4)), (10, 4, (11, 7)), (12, 3, (14, 11))],
    3: [(3, 4, (1, 7)), (6, 4, (4, 3)), (8, 5, (9, 0)), (11, 4, (13, 5)), (13, 3, (15, 10))],
}


def shards(size):
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for foot, width, (tip, top) in SHARDS[size]:
        for y in range(top, SIZE):
            along = (y - top) / (SIZE - 1 - top)
            middle = tip + (foot - tip) * along
            half = width / 2 * min(1, 0.4 + along)
            left, right = round(middle - half), round(middle + half)
            for x in range(max(0, left), min(SIZE, max(right, left + 1))):
                colour = EDGE if x == left or y == top else DEEP if x == right - 1 else LIGHT if (x + y * 2) % 7 == 0 else GLASS
                img.putpixel((x, y), colour)
    # Melted sand around the feet.
    for x in range(3, 14):
        img.putpixel((x, 15), BURNT if x % 3 else SAND)
        if x % 4 == 1:
            img.putpixel((x, 14), BURNT)
    return img


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", newline="\n")


def main():
    assets = assets_folder()
    for size in SHARDS:
        name = f"fulgurite_{size}"
        shards(size).save(assets / f"textures/block/{name}.png")
        write(assets / f"models/block/{name}.json",
              {"parent": "minecraft:block/cross", "render_type": "minecraft:translucent", "textures": {"cross": f"wyverncraft:block/{name}"}})
    write(assets / "blockstates/fulgurite.json", {"variants": {f"size={size}": {"model": f"wyverncraft:block/fulgurite_{size}"} for size in SHARDS}})


if __name__ == "__main__":
    main()

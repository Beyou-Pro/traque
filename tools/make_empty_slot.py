"""Builds the outline shown in the empty weapon slot, in the grey of the vanilla outlines. Needs Pillow.

Usage: python tools/make_empty_slot.py [assets/wyverncraft folder]
"""
import sys
from pathlib import Path

from PIL import Image

# Broad blade with a square tip, wide guard, big pommel.
OUTLINE = """
...........####.
..........#...#.
.........#....#.
........#.....#.
.......#......#.
......#.......#.
..#..#.......#..
.#.##.......#...
..#........#....
...#......#.....
....#....#......
...#.#..#.......
.##.#.#.#.......
#..#...#.#......
#..#....#.......
###.............
"""


def main():
    rows = OUTLINE.split()
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, pixel in enumerate(row):
            if pixel == "#":
                image.putpixel((x, y), (0x55, 0x55, 0x55, 255))
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    image.save(assets / "textures/item/empty_slot_greatsword.png")


if __name__ == "__main__":
    main()

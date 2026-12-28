"""Draws the baton that directs the beasts: a dark stick with golden rings and an eye of crystal at its end. Needs Pillow.

Usage: python tools/make_beast_baton.py [assets/wyverncraft folder]
"""
import sys
from pathlib import Path

from PIL import Image

COLOURS = {"o": (28, 24, 34), "d": (58, 46, 66), "l": (96, 80, 108), "g": (152, 134, 70), "G": (220, 205, 132),
           "p": (84, 58, 160), "P": (150, 118, 226), "w": (232, 255, 255), "c": (110, 210, 255)}
PICTURE = """
...........ooo..
..........oPPPo.
.........oPcwcPo
.........oPwowPo
.........opcwcPo
.........gopppo.
........gGGooo..
.......olGg.....
......oldo......
.....oldo.......
....gGdo........
....oGg.........
..oldog.........
.oldo...........
.odo............
..o.............
"""


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(PICTURE.split()):
        assert len(row) == 16, row
        for x, pixel in enumerate(row):
            if pixel != ".":
                image.putpixel((x, y), (*COLOURS[pixel], 255))
    image.save(assets / "textures/item/beast_baton.png")


if __name__ == "__main__":
    main()

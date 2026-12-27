"""Builds the whetstone: a worn bar of fine grit with a hollow in the middle, tied with a cord. Needs Pillow and numpy.

Usage: python tools/make_whetstone.py [assets/wyverncraft folder]
"""
import json
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter

# Texture zones, in pixels: x, y, width, height. Units of the model are drawn with two pixels each.
GRIT, COARSE, CORD = (0, 0, 28, 14), (0, 14, 28, 14), (0, 28, 28, 14)

# name, from, to, zone. It lies along x, the fine side up. The middle is lower, worn by years of blades.
PARTS = [
    ("coarse side", (2, 5, 5.6), (14, 7, 10.4), COARSE),
    ("fine side", (2, 7, 5.6), (14, 8.4, 10.4), GRIT),
    ("low end", (2, 8.4, 5.6), (5, 9.4, 10.4), GRIT),
    ("high end", (11, 8.4, 5.6), (14, 9.4, 10.4), GRIT),
    ("cord", (3, 4.8, 5.4), (4.2, 9.6, 10.6), CORD),
    ("cord end", (3.2, 3.2, 10.6), (4, 6.4, 11.2), CORD),
]
DISPLAY = {
    "gui": {"rotation": [30, 215, 0], "translation": [0, 1, 0], "scale": [1.05, 1.05, 1.05]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [-90, 0, 0], "translation": [0, 0, -3], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 2.4, 0.5], "scale": [0.5, 0.5, 0.5]},
    "firstperson_righthand": {"rotation": [10, 60, 10], "translation": [1, 3, 0], "scale": [0.55, 0.55, 0.55]},
}


def paint():
    rng = random.Random(5)
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fill = painter(img, rng)
    # Thin scratches of steel where the blades passed.
    fill(GRIT, lambda x, y: (206, 206, 204) if (x + 3 * y) % 19 == 0 else lerp((150, 142, 130), (186, 178, 162), rng.random()))
    fill(COARSE, lambda x, y: lerp((86, 84, 92), (132, 128, 134), rng.random()))
    fill(CORD, lambda x, y: lerp((112, 62, 38), (178, 112, 70), (0, 1, .5)[(x + y) % 3]))
    return img


def main():
    assets = assets_folder()
    paint().save(assets / "textures/item/whetstone.png")
    model = {
        "gui_light": "side",
        "textures": {"blade": "wyverncraft:item/whetstone", "particle": "wyverncraft:item/whetstone"},
        "elements": [box(name, lo, hi, zone, x0=2, y1=10) for name, lo, hi, zone in PARTS],
        "display": DISPLAY,
    }
    (assets / "models/item/whetstone.json").write_text(json.dumps(model, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    main()

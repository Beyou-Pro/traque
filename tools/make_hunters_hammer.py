"""Builds the hunter's hammer: item models and texture, and the star of the stunned creatures. Needs Pillow and numpy.
It shares the grip of the great swords, their size and the stuff of the hunter's greatsword.

Usage: python tools/make_hunters_hammer.py [assets/wyverncraft folder]
"""
import json
import math

import numpy as np
from PIL import Image

from make_greatsword import COPPER, FACE, HONED, ROPE, assets_folder, box, paint, write_models

SLATE = FACE
# name, from, to, the zone of the front, the zone of the sides. Both ends of the head strike, along x.
PARTS = [
    ("pommel", (6, -16, 6), (10, -13, 10), COPPER, None),
    ("grip", (6.8, -13, 6.8), (9.2, -3, 9.2), ROPE, None),
    ("collar", (6.2, -3.2, 6.2), (9.8, -1.6, 9.8), COPPER, None),
    ("shaft", (6.9, -1.6, 6.9), (9.1, 9, 9.1), ROPE, None),
    ("socket", (5.8, 7, 5.6), (10.2, 9, 10.4), COPPER, None),
    ("head", (2, 9, 3.6), (14, 18, 12.4), SLATE, SLATE),
    ("left face", (-.6, 8.4, 3), (2, 18.6, 13), HONED, HONED),
    ("right face", (14, 8.4, 3), (16.6, 18.6, 13), HONED, HONED),
    ("left band", (3.4, 8.6, 3.2), (5, 18.4, 12.8), COPPER, None),
    ("right band", (11, 8.6, 3.2), (12.6, 18.4, 12.8), COPPER, None),
    ("cap", (6, 18, 6), (10, 20, 10), COPPER, None),
]


def elements(light=0):
    return [box(name, lo, hi, front, side, light=light, x0=-.6) for name, lo, hi, front, side in PARTS]


def shining(texture):
    """The same with the power of the hunter in it: nearly white."""
    pixels = np.array(texture).astype(float)
    pixels[..., :3] += (255 - pixels[..., :3]) * .72
    return Image.fromarray(pixels.round().astype(np.uint8))


def star():
    """Five branches, yellow with a pale heart."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 8
            angle = (math.atan2(dx, -dy) % (2 * math.pi / 5)) / (2 * math.pi / 5)
            edge = 3.2 + 4.2 * abs(1 - 2 * angle) ** 1.3
            far = math.hypot(dx, dy)
            if far <= edge:
                heart = 1 - far / edge
                img.putpixel((x, y), (255, round(196 + 50 * heart), round(40 + 170 * heart), 255))
    return img


def main():
    assets = assets_folder()
    texture = paint()
    write_models(assets, "hunters_hammer_power", shining(texture), elements(light=15))
    write_models(assets, "hunters_hammer", texture, elements())
    model = assets / "models/item/hunters_hammer.json"
    shown = json.loads(model.read_text())
    shown["overrides"] = [{"predicate": {"wyverncraft:power": 1}, "model": "wyverncraft:item/hunters_hammer_power"}]
    model.write_text(json.dumps(shown, indent=2) + "\n", newline="\n")

    for folder in ("particles", "textures/particle"):
        (assets / folder).mkdir(parents=True, exist_ok=True)
    star().save(assets / "textures/particle/stun_star.png")
    (assets / "particles/stun_star.json").write_text(json.dumps({"textures": ["wyverncraft:stun_star"]}, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    main()

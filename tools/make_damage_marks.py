"""Paints the marks of damage numbers: a jagged burst behind critical ones, chevrons pointing down beside feeble ones.
Needs Pillow.

Usage: python tools/make_damage_marks.py [assets/wyverncraft folder]
"""
import math
import sys
from pathlib import Path

from PIL import Image

# Texture zones, in pixels: width, height. Must match DamageNumbers.
SIZE, BURST, CHEVRONS = (64, 32), (52, 28), (9, 11)
SPIKES = 13


def burst(x, y):
    dx, dy = (x + .5) / BURST[0] * 2 - 1, (y + .5) / BURST[1] * 2 - 1
    turn = (math.atan2(dy, dx) / (2 * math.pi) * SPIKES) % 1
    # Every other spike is shorter.
    longest = 1 if int(math.atan2(dy, dx) / (2 * math.pi) * SPIKES + SPIKES) % 2 else .86
    edge = .6 + (longest - .6) * abs(turn * 2 - 1)
    depth = edge - math.hypot(dx, dy)
    return None if depth < 0 else (255, 236, 150) if depth < .11 else (206, 44, 26) if depth < .3 else (150, 20, 20)


def chevrons(x, y):
    fold = y - (4 - abs(x - 4))
    return (178, 180, 186) if fold in (0, 1) or fold in (5, 6) else (44, 46, 52) if fold in (2, 7) else None


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    img = Image.new("RGBA", SIZE, (0, 0, 0, 0))
    for (w, h), left, colour in ((BURST, 0, burst), (CHEVRONS, BURST[0] + 2, chevrons)):
        for y in range(h):
            for x in range(w):
                if colour(x, y):
                    img.putpixel((left + x, y), colour(x, y) + (255,))
    (assets / "textures/entity").mkdir(parents=True, exist_ok=True)
    img.save(assets / "textures/entity/damage_marks.png")


if __name__ == "__main__":
    main()

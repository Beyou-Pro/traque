"""Draws the soft round sprite of the charge aura. Needs Pillow and numpy.

Usage: python tools/make_aura.py [assets/wyverncraft folder]
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

SIZE = 32


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft") / "textures/entity"
    folder.mkdir(parents=True, exist_ok=True)
    axis = (np.arange(SIZE) + 0.5) / SIZE * 2 - 1
    # The outer pixels are fully transparent.
    distance = np.hypot(*np.meshgrid(axis, axis)) * SIZE / (SIZE - 2)
    alpha = np.clip(1 - distance ** 2, 0, 1) ** 1.6
    pixels = np.full((SIZE, SIZE, 4), 255, np.uint8)
    pixels[..., 3] = np.round(alpha * 255)
    Image.fromarray(pixels, "RGBA").save(folder / "charge_aura.png")


if __name__ == "__main__":
    main()

"""Builds the tide hammer: an octopus of coral, sitting on a block of sea stone that it holds in its arms. Needs Pillow and numpy.

Usage: python tools/make_tide_hammer.py [assets/wyverncraft folder]
"""
import math

from hammer_parts import both, limb, part, shaft, write_hammer
from make_greatsword import assets_folder
from make_tide_greatsword import CURRENT, PEARL, SHELL, STONE, WRAP, paint

# Joints of the two arms of one side: direction, length, width, half depth. Those of the other side mirror them.
ARMS = [
    (5.4, 17.6, [(112.5, 3, 2, .9), (157.5, 3.4, 1.7, .8), (180, 3, 1.4, .7), (135, 2, 1.1, .6), (90, 1.4, .8, .5)]),
    (7, 17, [(180, 3.4, 1.9, .85), (157.5, 3.2, 1.6, .75), (180, 2.4, 1.3, .65), (-157.5, 1.8, 1, .55)]),
]


def arm(x, y, joints, flank):
    """Holds the block by one flank (-1 or 1), with a sucker of pearl at each bend."""
    z = 8 + flank * 4.1
    out = limb("arm", x, y, joints, SHELL, z=z)
    for direction, long, _, _ in joints[:3]:
        r = math.radians(direction)
        x, y = x - math.sin(r) * long * .93, y + math.cos(r) * long * .93
        middle = z + flank * .75
        out.append(part("sucker", (x - .4, y, middle - .35), (x + .4, y + .8, middle + .35), PEARL, row=0))
    return out


def hammer():
    out = shaft(STONE, WRAP, 6, pommel=2) + [part("socket", (5.6, 5.4, 5.6), (10.4, 8, 10.4), SHELL)]
    out += [part("stone", (.4, 9.4, 4.4), (15.6, 17, 11.6), STONE), part("under stone", (5.2, 7.8, 5.2), (10.8, 9.5, 10.8), STONE)]
    out += both("block", (-1.6, 8.6, 3.6), (1.6, 17.8, 12.4), STONE) + both("face", (-2.6, 9.6, 4.6), (-1.6, 16.8, 11.4), PEARL)
    out += [part("body", (4.8, 16.6, 4.8), (11.2, 21, 11.2), SHELL), part("mantle", (5.6, 21, 5.4), (10.4, 23, 10.6), SHELL)]
    for z in (4.4, 11):
        out += both("eye", (5.6, 18.2, z), (7, 19.8, z + .6), CURRENT, light=15)
    for flank in (-1, 1):
        for x, y, joints in ARMS:
            out += arm(x, y, joints, flank) + arm(16 - x, y, [(-direction, *size) for direction, *size in joints], flank)
    return out


def main():
    write_hammer(assets_folder(), "tide_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

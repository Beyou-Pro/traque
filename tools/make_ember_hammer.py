"""Builds the ember hammer: a furnace that burns between two charred blocks. Needs Pillow and numpy.

Usage: python tools/make_ember_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import ENDS, FLANKS, both, part, shaft, write_hammer
from make_ember_greatsword import ASH, CHAR, CORE, CRACKS, IRON, WRAP, paint
from make_greatsword import assets_folder

CRACK_GAP = .04
BLOCK = (-1, 8, 3), (4.6, 18.8, 13)


def hammer():
    out = shaft(IRON, WRAP, 7) + [part("pommel ember", (7, -14.9, 5.9), (9, -13.9, 10.1), CORE, light=15)]
    out += [part("socket", (5.4, 6.6, 5.2), (10.6, 8.4, 10.8), IRON), part("fire", (4.4, 9.2, 4.6), (11.6, 17.4, 11.4), CORE, light=15),
            part("hearth", (4.62, 8.2, 3.8), (11.38, 9.6, 12.2), IRON), part("lid", (4.62, 17, 3.8), (11.38, 18.6, 12.2), IRON)]
    out += [part("bar", (x, 9.4, 3.9), (x + .8, 17.2, 12.1), IRON) for x in (5.6, 7.6, 9.6)]
    out += both("block", *BLOCK, CHAR)
    out += both("cracks", [v - CRACK_GAP for v in BLOCK[0]], [v + CRACK_GAP for v in BLOCK[1]], CRACKS, light=15, only=(*FLANKS, *ENDS, "up"))
    out += both("face", (-2.4, 9, 4), (-1, 17.8, 12), ASH)
    # Two chimneys, still lit.
    for lo, hi in (((6.2, 18.6, 6.2), (7.8, 22, 7.8)), ((8.6, 18.6, 8), (10.2, 20.8, 9.6))):
        out += [part("chimney", lo, hi, IRON), part("ember", (lo[0] + .3, hi[1], lo[2] + .3), (hi[0] - .3, hi[1] + .6, hi[2] - .3), CORE, light=15)]
    return out


def main():
    write_hammer(assets_folder(), "ember_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

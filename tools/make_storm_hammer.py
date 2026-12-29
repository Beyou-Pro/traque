"""Builds the storm hammer: two anvils that face away from each other, and the storm caught between them. Needs Pillow and numpy.

Usage: python tools/make_storm_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import FLANKS, both, part, shaft, write_hammer
from make_greatsword import assets_folder, uv
from make_storm_greatsword import ARCS, CAP, COIL, EDGE, STEEL, WRAP, paint


def arcs(z):
    """Seen from the front and from the back only: the whole drawing, over the whole gap."""
    sheet = part("arcs", (4.4, 9.6, z - .05), (11.6, 20.6, z + .05), ARCS, light=15, only=FLANKS)
    left, top, right, bottom = uv(ARCS, 0, 0, 8, 30)
    sheet["faces"]["south"]["uv"], sheet["faces"]["north"]["uv"] = [left, top, right, bottom], [right, top, left, bottom]
    return sheet


def hammer():
    out = shaft(CAP, WRAP, 6) + [part("socket", (5, 5.4, 5.6), (11, 7, 10.4), CAP), part("yoke", (2, 7, 5.4), (14, 10, 10.6), STEEL)]
    out += both("anvil", (-1, 8, 3.4), (4.4, 19, 12.6), STEEL) + both("face", (-2.4, 9, 4.2), (-1, 18, 11.8), EDGE)
    for y in (10.4, 15.4):
        out += both("coil", (-1.3, y, 3), (4.8, y + 1.6, 13), COIL)
    out += both("prong", (1, 19, 6.4), (3.6, 21, 9.6), STEEL) + both("prong tip", (1.6, 21, 7.2), (3, 23, 8.8), CAP)
    return out + [arcs(z) for z in (6, 8, 10)]


def main():
    write_hammer(assets_folder(), "storm_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

"""Builds the storm hammer: a great copper coil between two plates of dark steel, and arcs around the rod on its top. Needs Pillow and numpy.

Usage: python tools/make_storm_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import FLANKS, both, part, shaft, write_hammer
from make_greatsword import assets_folder, uv
from make_storm_greatsword import ARCS, CAP, COIL, EDGE, STEEL, WRAP, paint


def arcs(left, right):
    """From the top of a plate to the rod. Seen from the front and from the back only."""
    sheet = part("arcs", (left, 18.6, 7.95), (right, 24.6, 8.05), ARCS, light=15, only=FLANKS)
    x0, y0, x1, y1 = uv(ARCS, 0, 2, 8, 16)
    sheet["faces"]["south"]["uv"], sheet["faces"]["north"]["uv"] = [x0, y0, x1, y1], [x1, y0, x0, y1]
    return sheet


def hammer():
    out = shaft(CAP, WRAP, 7) + [part("socket", (5.8, 6.6, 5.8), (10.2, 9, 10.2), CAP), part("core", (1, 10, 5), (15, 17, 11), STEEL)]
    out += [part("coil", (x - .9, 8.8, 3.8), (x + .9, 18.2, 12.2), COIL) for x in (3.2, 5.6, 8, 10.4, 12.8)]
    out += both("plate", (-1.4, 8.2, 3.2), (1.4, 18.8, 12.8), STEEL) + both("face", (-2.4, 9.4, 4.4), (-1.4, 17.6, 11.6), EDGE)
    out += both("contact", (-.6, 18.8, 7), (1.4, 20.6, 9), CAP)
    out += [part("rod end", (7.2, 17, 7.2), (8.8, 23, 8.8), STEEL), part("rod coil", (6.4, 19.4, 6.4), (9.6, 20.4, 9.6), COIL), part("rod cap", (6.8, 23, 6.8), (9.2, 25.2, 9.2), CAP)]
    return out + [arcs(1.4, 7.2), arcs(8.8, 14.6)]


def main():
    write_hammer(assets_folder(), "storm_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

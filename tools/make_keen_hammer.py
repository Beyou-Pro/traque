"""Builds the keen hammer: a polished war hammer, with a curved beak behind its face. Needs Pillow and numpy.

Usage: python tools/make_keen_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import limb, part, shaft, write_hammer
from make_greatsword import assets_folder
from make_keen_greatsword import BRASS, EDGE, INLAY, STEEL, WRAP, paint

# The beak, from the head to its point: left end of each piece, bottom, top, half depth.
BEAK = [(10.6, 10, 15.8, 2.2), (12.6, 10.2, 15.6, 1.8), (14.4, 9.8, 15, 1.5), (16.2, 8.8, 14, 1.2), (17.8, 7.4, 12.6, 1), (19.2, 5.8, 10.6, .8), (20.2, 4.4, 8.2, .6)]
POINT = 20.8
GLOW = 6  # polished steel still catches a little light at night


def hammer():
    out = shaft(BRASS, WRAP, 8, pommel=1.6) + [part("ring", (6.8, 2.2, 6.8), (9.2, 3.2, 9.2), BRASS), part("socket", (6, 7, 6), (10, 9.4, 10), BRASS)]
    out += [part("head", (5.2, 9.4, 5), (10.6, 16, 11), STEEL), part("cap", (5.6, 16, 5.6), (10.2, 17.2, 10.4), BRASS),
            part("jewel", (6.2, 11, 4.9), (9.6, 14.4, 11.1), INLAY), part("jewel heart", (6.8, 11.6, 4.7), (9, 13.8, 11.3), BRASS)]
    out += [part("neck", (2.6, 10.4, 5.8), (5.2, 15, 10.2), STEEL), part("neck ring", (2.2, 9.8, 5.2), (3, 15.6, 10.8), BRASS),
            part("block", (-1, 9, 4.4), (2.2, 16.4, 11.6), STEEL), part("face", (-1.6, 9.6, 5), (-1, 15.8, 11), EDGE, light=GLOW)]
    rights = [piece[0] for piece in BEAK[1:]] + [POINT]
    for (left, bottom, top, deep), right in zip(BEAK, rights):
        out += [part("beak", (left, bottom, 8 - deep), (right, top - 1, 8 + deep), STEEL), part("high edge", (left, top - 1, 7.6), (right, top + .2, 8.4), EDGE, light=GLOW),
                part("low edge", (left, bottom - .8, 7.6), (right, bottom, 8.4), EDGE, light=GLOW)]
    out.append(part("inlay", (11, 12, 6.1), (16.2, 12.8, 9.9), INLAY))
    return out + limb("point", 7.9, 17, [(0, 3, 1.8, 1), (0, 2.4, 1, .6)], STEEL, tip=EDGE)


def main():
    write_hammer(assets_folder(), "keen_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

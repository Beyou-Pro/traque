"""Builds the frost hammer: a block of ice held by claws of dark metal. Needs Pillow and numpy.

Usage: python tools/make_frost_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import limb, part, shaft, write_hammer
from make_frost_greatsword import FITTING, GLOW, ICE, METAL, RIME, WRAP, paint
from make_greatsword import assets_folder


def hammer():
    out = shaft(FITTING, WRAP, 6, rod=METAL) + [part("socket", (5.4, 5.8, 5.4), (10.6, 7.6, 10.6), FITTING)]
    out += [part("ice", (-.6, 8.4, 3.4), (16.6, 18.4, 12.6), ICE, light=GLOW), part("faces", (-1.8, 9.6, 4.4), (17.8, 17.2, 11.6), ICE, side=RIME, light=GLOW)]
    out += [part("cradle", (3, 7.4, 2.6), (13, 8.6, 13.4), FITTING), part("strap", (6.6, 8, 2.8), (9.4, 19.2, 13.2), METAL), part("clasp", (6.2, 18.2, 3), (9.8, 19.8, 13), FITTING)]
    for x in (3, 11.4):
        for z in (2.6, 12.4):
            out += [part("claw", (x, 8.4, z), (x + 1.6, 14.4, z + 1), METAL), part("claw end", (x + .4, 14.4, z + .2), (x + 1.2, 16.4, z + .8), FITTING)]
    for x, y, angle, long, wide, deep, zone in ((4, 18, 22.5, 3.6, 2, 1.3, ICE), (2, 18, 45, 2.4, 1.5, 1, ICE), (12, 18, -22.5, 2.8, 1.8, 1.2, ICE), (8.2, 19.4, 0, 2.4, 1.6, 1.2, RIME)):
        out += limb("crystal", x, y, [(angle, long, wide, deep)], zone, light=GLOW)
    out += [part("icicle", (x - .6, 8.5 - long, 7.2), (x + .6, 8.6, 8.8), RIME, light=GLOW) for x, long in ((1, 2.6), (14.4, 2.4))]
    return out


def main():
    write_hammer(assets_folder(), "frost_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

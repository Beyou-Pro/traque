"""Builds the hammer made from a BloodClaw: its skull, whose muzzle strikes, and its red mane behind. Needs Pillow and numpy.

Usage: python tools/make_bloodclaw_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import limb, part, write_hammer
from make_bloodclaw_greatsword import BLADE, EDGE, FLESH, HORN, IRON, WRAP, handle, paint
from make_greatsword import assets_folder


def teeth(out, near):
    """Those of one flank. near: z of their middle."""
    lo, hi = near - .55, near + .55
    out += [part("fang", (x, 10.8 - long, lo), (x + 1, 10.9, hi), HORN, row=0) for x, long in ((-1.4, 2.8), (.6, 1.6), (2.4, 2), (4, 1.4))]
    out += [part("low fang", (x, 8.4, lo + .2), (x + .8, 8.6 + long, hi - .2), HORN, row=0) for x, long in ((-.4, 1.6), (1.5, 1.2))]


def hammer():
    out = handle(bow=False) + [part("rod", (7.1, -3, 7.1), (8.9, 7, 8.9), WRAP), part("ring", (6.6, 1.4, 6.6), (9.4, 2.4, 9.4), IRON), part("neck", (5.6, 6, 5), (12.6, 9.4, 11), FLESH)]
    out += [part("skull", (4.4, 9.4, 3.6), (12.4, 18, 12.4), BLADE), part("muzzle", (-.4, 10.6, 4.4), (4.4, 16.2, 11.6), BLADE), part("nose", (-2.4, 11, 5), (-.4, 15.2, 11), BLADE, side=EDGE),
            part("ridge", (-.6, 16.2, 5.6), (5, 17, 10.4), BLADE), part("brow", (3.4, 16.4, 4.2), (6.4, 18.8, 11.8), EDGE),
            part("jaw", (-1.6, 6.6, 5), (6.4, 8.6, 11), BLADE), part("chin", (-2.2, 6.8, 5.8), (-1.4, 9, 10.2), BLADE)]
    out += [part("nostril", (-2.5, 13.4, z), (-2.3, 14.4, z + 1.2), WRAP, row=2) for z in (6, 8.8)]
    for way in (-1, 1):
        flank = 8 + way * 4.4
        teeth(out, 8 + way * 3.2)
        out += [part("socket", (5.2, 12.8, flank - .15), (8, 15, flank + .15), WRAP, row=2), part("eye", (5.9, 13.4, flank - .25), (7.1, 14.4, flank + .25), FLESH, light=15, row=0)]
        out += limb("horn", 7.4, 17.4, [(-22.5, 3.6, 1.8, .9), (-45, 3, 1.3, .7), (-22.5, 2.4, .8, .5)], HORN, z=8 + way * 3.8)
    # The mane streams from the back.
    for y, way, long in ((17, -45, 3.4), (15.4, -67.5, 4), (13.4, -90, 4.4), (11.4, -90, 4), (9.6, -112.5, 3.4)):
        for z, size in ((5.4, .9), (8, 1.1), (10.6, .9)):
            out += limb("mane", 12, y, [(way, long * size, 2.2, 1.4), (way + 22.5, long * .7 * size, 1.5, 1), (way + 45 if way < -45 else way, 1.8 * size, .9, .7)], FLESH, tip=HORN, z=z)
    return out


def main():
    write_hammer(assets_folder(), "bloodclaw_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

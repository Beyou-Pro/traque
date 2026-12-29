"""Builds the hammer made from a BloodClaw: a block of its bone, in the grip of its red flesh. Needs Pillow and numpy.

Usage: python tools/make_bloodclaw_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import both, limb, part, write_hammer
from make_bloodclaw_greatsword import BLADE, EDGE, FLESH, HORN, IRON, WRAP, handle, paint
from make_greatsword import assets_folder


def flame(x, y, joints, z=8):
    return limb("flame", x, y, joints, FLESH, tip=HORN, z=z)


def fingers(z):
    """Four of them close on one flank."""
    out = []
    for x, turn in ((4.6, 22.5), (11.4, -22.5)):
        out += flame(x, 9, [(turn, 3, 1.9, .7), (0, 2.5, 1.6, .62), (-turn, 1.8, 1, .54)], z)
    for x in (6.8, 9.2):
        out += flame(x, 9, [(0, 6.6, 1.9, .7), (0, 2, 1.1, .6)], z)
    return out


def hammer():
    out = handle(bow=False) + [part("rod", (7.1, -3, 7.1), (8.9, 7, 8.9), WRAP), part("ring", (6.6, 1.4, 6.6), (9.4, 2.4, 9.4), IRON)]
    out += [part("bone", (2.6, 9, 3.8), (13.4, 17.6, 12.2), BLADE)] + both("block", (-1, 8.2, 3.2), (3, 18.2, 12.8), BLADE) + both("face", (-2, 9.2, 4), (-1, 17.4, 12), EDGE)
    out += both("high knuckle", (-1.4, 18, 5), (1.6, 19, 11), BLADE) + both("low knuckle", (-1.2, 7.4, 5.4), (1.4, 8.4, 10.6), BLADE)
    # The flesh climbs from the handle.
    out += [part("palm", (4.6, 5.4, 5), (11.4, 9.4, 11), FLESH), part("high palm", (4, 8, 3.4), (12, 11, 12.6), FLESH)]
    out += fingers(3.3) + fingers(12.7)
    for x, way in ((4.8, 1), (11.2, -1)):
        out += flame(x, 6.4, [(way * 45, 3, 2.2, 1.8), (way * 22.5, 2.4, 1.4, 1.3), (0, 1.6, .9, .9)])
        out += flame(x + way * .6, 5.4, [(way * 67.5, 3, 2.2, 1.7), (way * 45, 2.4, 1.4, 1.2), (0, 1.6, .9, .8)])
    # It comes out again on the top.
    for x, turn, long in ((4.6, 22.5, 2.1), (8, 0, 2.8), (11.4, -22.5, 2.1)):
        out += flame(x, 17.2, [(turn, long, 2, 1.5), (0, long, 1.2, .9)])
    return out


def main():
    write_hammer(assets_folder(), "bloodclaw_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

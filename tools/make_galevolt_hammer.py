"""Builds the hammer made from a Galevolt: two purple faces in a sheath of golden scales, with its iron medal and its cords. Needs Pillow and numpy.

Usage: python tools/make_galevolt_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import both, limb, part, write_hammer
from make_galevolt_greatsword import EDGE, IRON, SCALE, STEEL, STONE, TIP, WRAP, paint
from make_greatsword import assets_folder


def thorn(x, y, joints):
    return limb("thorn", x, y, joints, SCALE, tip=TIP)


def scales(start, way):
    """Rows of scales that grow towards one face. Their ends stand off, up and down."""
    out = []
    for k in range(4):
        near, far, more = start + way * 1.1 * k, start + way * (1.1 * k + 1.6), .28 * k
        left, right = min(near, far), max(near, far)
        out.append(part("scale", (left, 9.6 - more, 4.6 - more), (right, 17 + more, 11.4 + more), SCALE, light=k % 2 * 2))
        for y, turn in ((16.7 + more, 45), (9.9 - more, 135)):
            # The end of each one bends back along the head.
            out += thorn((left + right) / 2, y, [(-way * turn, 1.6, 1.4, 1), (-way * (turn + (-22.5 if turn < 90 else 22.5)), 1.5, .8, .6)])
    return out


def cord(x):
    z = 11.2
    return [part("cord", (x - .4, 4.4, z - .4), (x + .4, 9, z + .4), WRAP), part("knot", (x - .8, 6.7, z - .6), (x + .8, 8.6, z + .6), WRAP),
            part("stone", (x - .6, 2.4, z - .6), (x + .6, 4.4, z + .6), STONE, light=6), part("stone end", (x - .3, 1.6, z - .3), (x + .3, 2.4, z + .3), STONE, light=6)]


def hammer():
    out = [part("grip", (7, -13.4, 7), (9, -2.6, 9), WRAP), part("ring", (6.6, -13.9, 6.6), (9.4, -12.5, 9.4), IRON), part("collar", (6.4, -3.4, 6.4), (9.6, -2, 9.6), IRON),
           part("pommel", (7.1, -15, 7.1), (8.9, -13.8, 8.9), SCALE), part("pommel end", (7.5, -16, 7.5), (8.5, -14.9, 8.5), TIP), part("rod", (7, -2, 7), (9, 7, 9), WRAP),
           part("socket", (5.6, 5.6, 5.6), (10.4, 8.4, 10.4), SCALE), part("heart", (5.4, 8.6, 4), (10.6, 18, 12), SCALE)]
    out += both("block", (-1.6, 9, 4), (2.6, 17.8, 12), STEEL, light=2) + both("face", (-2.6, 10, 5), (-1.6, 16.8, 11), EDGE, light=4)
    out += scales(5.6, -1) + scales(10.4, 1)
    for lo, hi in ((2.6, 4), (12, 13.4)):
        out += [part("medal", (5.4, 11.2, lo + .3), (10.6, 15.4, hi - .3), IRON), part("medal rim", (5.9, 10.7, lo + .35), (10.1, 15.9, hi - .35), IRON),
                part("medal stone", (6.8, 12.1, lo), (9.2, 14.5, hi), STONE, light=6)]
    for x, turn, long in ((6.2, 22.5, 2.8), (8, 0, 3.6), (9.8, -22.5, 2.8)):
        out += thorn(x, 17.8, [(turn, long, 1.9, 1.4), (0, 2.4, 1, .8)])
    for x, way in ((5.8, 1), (10.2, -1)):
        out += thorn(x, 6.8, [(way * 67.5, 2.6, 1.8, 1.4), (way * 45, 2, 1, .8)])
    return out + cord(4.2) + cord(11.8)


def main():
    write_hammer(assets_folder(), "galevolt_hammer", paint(), hammer())


if __name__ == "__main__":
    main()

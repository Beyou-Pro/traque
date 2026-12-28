"""Builds the great sword made from a Galevolt: a purple edge in a back of golden scales, and a smaller blade beside it. Needs Pillow and numpy.

Usage: python tools/make_galevolt_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

STEEL, EDGE, SCALE = (0, 0, 20, 48), (20, 0, 6, 48), (26, 0, 20, 30)
TIP, IRON, WRAP, STONE = (46, 0, 18, 30), (26, 30, 16, 16), (0, 48, 12, 16), (42, 30, 10, 16)
MIDDLE = 8.0


def paint():
    rng = random.Random(77); img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0)); fill = painter(img, rng)
    big = [[rng.random() for _ in range(32)] for _ in range(32)]

    def steel(x, y):
        # Purple metal in long waves, bluer towards the point, with thin faults where the lightning runs.
        wave = math.sin(x * .55 + 1.7 * math.sin(y * .16) + y * .08)
        c = lerp(lerp((84, 78, 168), (104, 72, 158), y / 47), (178, 164, 232), .3 + .25 * wave + .25 * (big[y // 4][x // 2] - .5))
        fault = 9 + 4 * math.sin(y * .31) + 2 * math.sin(y * .83)
        return lerp(c, (150, 232, 255), .85) if abs(x - fault) < .6 and y % 11 < 7 else c

    fill(STEEL, steel)
    fill(EDGE, lambda x, y: lerp((150, 140, 214), (232, 226, 255), .9 - .25 * (y % 5 == 0) - .06 * x))

    def scale(x, y):
        # Pointed scales, a pale ridge in the middle of each one.
        row = y // 5; u, v = (x + row % 2 * 3) % 6, y % 5
        t = .55 + .3 * (big[row][x // 6] - .5) + (.3 if u in (2, 3) and v < 4 else 0) - (.5 if v == 4 or v == 3 and u in (0, 5) else 0)
        return lerp((84, 68, 30), (222, 204, 122), max(0, min(1, t)))

    fill(SCALE, scale)
    fill(TIP, lambda x, y: lerp(lerp((226, 206, 126), (166, 92, 62), max(0, 1 - y / 13)), (70, 48, 26), .5 if x % 5 == 4 else .15 * big[y // 2][x // 2]))
    fill(IRON, lambda x, y: lerp((52, 50, 50), (142, 136, 126), .3 + .4 * big[y // 2][x // 3] + (.3 if (x * x + y * 3) % 11 < 2 else 0)))
    fill(WRAP, lambda x, y: lerp((58, 40, 104), (150, 122, 210), (.95, .7, .5, .1)[(y + x // 2) % 4]))
    fill(STONE, lambda x, y: lerp((96, 66, 178), (206, 188, 255), .5 + .5 * math.sin(x * 1.3 + y * .7)))
    return img


def part(name, lo, hi, zone, angle=0, origin=None, axis="z", light=0):
    e = box(name, [round(v, 3) for v in lo], [round(v, 3) for v in hi], zone, None, light=light, x0=min(lo[0], -3) if zone is STEEL else lo[0],
            y1=24 if zone in (STEEL, EDGE) else hi[1])
    if angle:
        e["rotation"] = {"origin": [round(v, 3) for v in origin], "axis": axis, "angle": angle}
    return e


def at(points, y):
    """Where a border is at this height, between its (height, x) points."""
    for (y0, v0), (y1, v1) in zip(points, points[1:]):
        if y <= y1:
            return v0 + (v1 - v0) * (y - y0) / (y1 - y0)
    return points[-1][1]


def thorn(x, y, parts, z=MIDDLE, pale=True):
    """Grows from there. parts: angle, length, width and half depth of each one, from the end of the last one."""
    out = []
    for i, (angle, long, wide, deep) in enumerate(parts):
        last = i == len(parts) - 1
        out.append(part("thorn", (x - wide / 2, y - wide * .2, z - deep), (x + wide / 2, y + long, z + deep), TIP if last and pale else SCALE, angle, (x, y, z), light=2 * i))
        r = math.radians(angle); x, y = x - math.sin(r) * long * .92, y + math.cos(r) * long * .92
    return out


def blade():
    """The purple blade, curved towards its back at the end."""
    front = [(-1, 3.4), (3, 1.8), (9, .6), (15, .9), (20, 3), (24, 6.4), (25.5, 8.6)]
    back = [(-1, 8), (9, 7.4), (15, 7.6), (20, 8.4), (24, 9.2), (25.5, 9.6)]
    out, y, step = [], 0, 1
    while y < 25.5:
        top = min(25.5, y + step); a, b = at(front, (y + top) / 2), at(back, (y + top) / 2)
        edge = min(1.3, (b - a) * .5)
        out.append(part("edge", (a, y, 7.6), (a + edge, top, 8.4), EDGE, light=4))
        out.append(part("blade", (a + edge, y, 7.1), (b, top, 8.9), STEEL, light=2))
        y = top
    return out


def back():
    """Golden scales hold the blade from behind, up to its last third. Their ends stand off."""
    out = []
    for k in range(9):
        y = -.6 + 2 * k; wide = 4.4 - .28 * k; x = 6.4 + .1 * k; deep = 1.9 - .1 * k
        out.append(part("scale", (x, y, MIDDLE - deep), (x + wide, y + 2.3, MIDDLE + deep), SCALE, light=k % 2 * 2))
        # On the flanks: a scale that covers the purple metal, longer towards the edge.
        for z0, z1 in ((MIDDLE - deep - .3, MIDDLE - deep + .5), (MIDDLE + deep - .5, MIDDLE + deep + .3)):
            out.append(part("flank", (x - 1.6 + .1 * k, y + .2, z0), (x + 1.4, y + 2.6, z1), SCALE, 22.5, (x, y, MIDDLE)))
        out += thorn(x + wide - .5, y + .8, [(-45, 2.2 - .1 * k, 1.5 - .06 * k, .9 - .04 * k), (-22.5, 1.7 - .08 * k, .9 - .03 * k, .5)])
        if k < 5:
            out += thorn(3.6 - .42 * k, y + .6, [(45, 1.7 - .12 * k, 1.5, 1.2), (22.5, 1.5 - .1 * k, .8, .7)])
    return out


def second():
    """The wing blade of the beast: scales on both sides of a long thorn that stands beside the great one."""
    out = []; x, y = 13.4, -1.2
    for k in range(10):
        wide = 3 - .22 * k; lean = 1.0 if k < 3 else .35 if k < 7 else 0
        cx = 13.4 + .28 * k - .012 * k * k; cy = y + 1.55 * k; deep = 1.1 - .07 * k
        out.append(part("wing", (cx - wide / 2, cy, MIDDLE - deep), (cx + wide / 2, cy + 1.8, MIDDLE + deep), SCALE, light=k % 2 * 2))
        for way in (-1, 1):
            out += thorn(cx + way * wide * .4, cy + .3, [(-22.5 * way, 2 - .1 * k, 1.1 - .05 * k, .6 - .03 * k)])
    out += thorn(cx, cy + 1.5, [(0, 2.4, .9, .45), (22.5, 1.6, .5, .3)])
    # Its root ends in a point as well, and iron ties it to the guard.
    out += thorn(13.2, -.6, [(0, .6, 2.6, 1.2)], pale=False)
    out += [part("root", (12.2, -3, 7.2), (14.2, -1, 8.8), SCALE), part("root end", (12.6, -4.6, 7.5), (13.8, -2.9, 8.5), TIP), part("tie", (10, -1.6, 7), (13, .2, 9), IRON), part("tie high", (9.8, 5, 7.3), (13.6, 6, 8.7), IRON)]
    return out


def handle():
    out = [part("grip", (7, -13.4, 7), (9, -2.6, 9), WRAP), part("ring", (6.6, -13.9, 6.6), (9.4, -12.5, 9.4), IRON), part("collar", (6.2, -4, 6.3), (9.8, -2.4, 9.7), IRON),
           part("guard", (3.4, -2.6, 5.9), (11.6, -.4, 10.1), SCALE), part("guard high", (4, -.5, 6.1), (10.8, 1.2, 9.9), SCALE), part("pommel", (7.1, -15, 7.1), (8.9, -13.8, 8.9), SCALE),
           part("pommel end", (7.5, -16, 7.5), (8.5, -14.9, 8.5), TIP)]
    out += thorn(3.8, -1.8, [(45, 2.2, 1.8, 1.4), (22.5, 2, 1.1, .9)]) + thorn(4.4, -2.2, [(45, 1.2, 1.2, 1.7)])
    # A cord of the same purple, tied over the guard, and the stone at its end.
    out += [part("knot", (6.8, -3.2, 5.4), (9.2, -1.2, 10.6), WRAP), part("cord", (9, -7.6, 9), (9.8, -2.6, 9.8), WRAP, 22.5, (9.4, -2.6, 9.4)),
            part("stone", (10.6, -9.6, 8.9), (11.8, -7.4, 10), STONE, light=6)]
    return out


def main():
    write_models(assets_folder(), "galevolt_greatsword", paint(), handle() + blade() + back() + second())


if __name__ == "__main__":
    main()

"""Builds the great sword made from a BloodClaw: a cleaver of its bone, gripped by its red flesh. Needs Pillow and numpy.

Usage: python tools/make_bloodclaw_greatsword.py [assets/wyverncraft folder]
"""
import math
import random

from PIL import Image

from make_greatsword import SIZE, assets_folder, box, lerp, painter, write_models

BLADE, FLESH, EDGE = (0, 0, 26, 46), (26, 0, 18, 46), (44, 0, 6, 46)
HORN, IRON, WRAP, MARK = (50, 0, 14, 24), (50, 24, 14, 22), (0, 46, 12, 18), (12, 46, 8, 12)


def at(points, y):
    """Where a border is at this height, between its (height, x) points."""
    for (y0, v0), (y1, v1) in zip(points, points[1:]):
        if y <= y1:
            return v0 + (v1 - v0) * (y - y0) / (y1 - y0)
    return points[-1][1]


def paint():
    rng = random.Random(41); img = Image.new("RGBA", (SIZE, SIZE), (0,0,0,0)); fill = painter(img, rng)
    big = [[rng.random() for _ in range(30)] for _ in range(30)]
    def blade(x, y):
        # old bone: fibres along the blade, browner towards the back
        t = .62 - .018 * x + .28 * (big[y // 7][x // 2] - .5)
        if (x + y // 9) % 5 == 0: t -= .2
        return lerp((122, 86, 56), (240, 214, 172), t)
    fill(BLADE, blade)
    def flesh(x, y):
        # muscles that flow upwards, with pale sinews
        f = (x + 1.6 * math.sin(y * .33 + x * .2)) % 5
        return lerp((66, 12, 26), (190, 62, 74), .95 if f < 1 else .62 if f < 2.2 else .4 if f < 3.6 else .08)
    fill(FLESH, flesh)
    fill(EDGE, lambda x, y: lerp((150, 112, 74), (244, 226, 190), .85 if y % 3 else .3))
    fill(HORN, lambda x, y: lerp((112, 88, 74), (240, 224, 196), max(0, 1 - y / 26) - (.2 if x % 4 == 3 else 0)))
    fill(IRON, lambda x, y: lerp((58, 60, 64), (138, 142, 146), .35 + .4 * big[y // 3][x // 4] + (.25 if y % 7 == 0 else 0)))
    fill(WRAP, lambda x, y: (112, 28, 40) if y % 6 in (0, 1) and y // 6 % 2 else lerp((24, 20, 24), (62, 52, 56), .8 if (x + y) % 4 == 0 else .25))
    claw = lambda x, y: any(abs(x - (a - (y - 6) * .35)) < .6 and 2 <= y <= 9 for a in (1.6, 3.8, 6))
    fill(MARK, lambda x, y: (206, 208, 206) if claw(x, y) else (44, 40, 46))
    return img

def part(name, lo, hi, zone, side=None, angle=0, origin=None, axis="z", light=0):
    e = box(name, [round(v,3) for v in lo], [round(v,3) for v in hi], zone, side, light=light, x0=min(lo[0], -6 if zone is BLADE else lo[0]) if zone in (BLADE, FLESH) else lo[0],
            y1=22.8 if zone in (BLADE, EDGE, FLESH) else hi[1])
    if angle: e["rotation"] = {"origin": [round(v,3) for v in origin], "axis": axis, "angle": angle}
    return e

def flame(x, y, parts, z=8, zone=FLESH, horn=True):
    """A tongue of flesh: parts are (angle, length, width, half depth), each from the end of the last one. The last one is of horn."""
    out = []
    for i, (a, l, w, d) in enumerate(parts):
        last = i == len(parts) - 1
        out.append(part("horn" if last and horn else "flame", (x - w/2, y - w * .25, z - d), (x + w/2, y + l, z + d), HORN if last and horn else zone, angle=a, origin=(x, y, z), light=2 * i))
        r = math.radians(a); x, y = x - math.sin(r) * l * .93, y + math.cos(r) * l * .93
    return out

def handle(bow=True):
    out = [part("grip", (7, -13.4, 7), (9, -2.6, 9), WRAP), part("collar", (6.5, -4.2, 6.5), (9.5, -2.8, 9.5), IRON), part("ring", (6.6, -13.8, 6.6), (9.4, -12.4, 9.4), IRON),
           part("spur", (7.2, -15, 7.2), (8.8, -13.6, 8.8), HORN), part("spur end", (7.6, -16, 7.6), (8.4, -14.9, 8.4), HORN)]
    if bow:
        out += [part("bow", (3.4, -12.6, 7.4), (4.6, -4, 8.6), IRON), part("bow low", (4, -13.6, 7.4), (7, -12.4, 8.6), IRON), part("bow high", (3.6, -4.4, 7.4), (7, -3.2, 8.6), IRON)]
        out += [part("rivet", (3, y, 7.1), (3.6, y + .8, 8.9), IRON) for y in (-6.4, -9, -11.4)]
    return out

def blade(front, back, y0, y1, z=.85, step=1.1, notch=.35, edge=1.3, ridge=True):
    out, y, i = [], y0, 0
    while y < y1 - .01:
        t = min(y1, y + step); m = (y + t) / 2; a, b = at(front, m), at(back, m)
        a -= notch * (i % 3 == 1); e = min(a + edge, b)
        out.append(part("edge", (a, y, 7.65), (e, t, 8.35), EDGE, light=4))
        if b > e: out.append(part("blade", (e, y, 8 - z), (b, t, 8 + z), BLADE))
        if ridge and b - e > 3: out.append(part("ridge", (b - 2.4, y, 8 - z - .35), (b - 1.2, t, 8 + z + .35), BLADE, light=4))
        y, i = t, i + 1
    return out

def plaque(x, y, w=3.4, h=5):
    out = []
    for z0, z1 in ((4.9, 5.7), (10.3, 11.1)):
        out += [part("plaque", (x - w/2, y, z0), (x + w/2, y + h, z1), IRON), part("plaque tip", (x - w/4, y - .9, z0 + .1), (x + w/4, y + .1, z1 - .1), IRON)]
        d = -.15 if z0 < 8 else .15
        out.append(part("mark", (x - w/2 + .5, y + .5, z0 + d), (x + w/2 - .5, y + h - .5, z1 + d), MARK))
    return out

def heart(x0=3.4, x1=12.6, top=3.4):
    return [part("heart", (x0, -3, 6), (x1, -.4, 10), FLESH), part("heart high", (x0 + .8, -.4, 5.8), (x1 - .6, top, 10.2), FLESH)]

def fendoir():
    f = [(-1, 4.6), (4, 3.2), (10, 1), (16, -2), (20.5, -4.6), (22, -4.8)]; b = [(-1, 11.6), (4, 11.8), (10, 11), (16, 9.2), (20.5, 6.4), (22, 5.6)]
    out = handle() + blade(f, b, 0, 22) + heart(3, 12.8, 3) + plaque(8, -2.4)
    for x, y, p in ((4.4, 1, [(45, 2.2, 2.4, 1.9), (22.5, 2.4, 1.7, 1.5), (0, 1.8, 1, .9)]), (5.6, 2.6, [(22.5, 3, 2, 1.7), (0, 2.8, 1.4, 1.4), (-22.5, 1.8, .8, 1.1)]),
                    (8, 3, [(0, 3.6, 2.4, 1.8), (22.5, 3, 1.6, 1.5), (0, 2.2, .9, 1.1)]), (10.8, 2.6, [(0, 4, 2.2, 1.9), (-22.5, 3, 1.5, 1.5), (0, 2.4, .9, 1)]),
                    (12, .6, [(-45, 2.4, 2.4, 1.8), (-22.5, 2.6, 1.6, 1.4), (0, 2, .9, .9)]), (3.6, -1.6, [(45, 2.6, 1.8, 1.5), (22.5, 1.6, 1, .9)]), (12.4, -1.8, [(-45, 2.8, 1.8, 1.5), (-22.5, 1.6, 1, .9)])):
        out += flame(x, y, p)
    for y, l in ((21, 4.4), (18.6, 3.6), (16.2, 2.8), (13.9, 2)):
        x = at(b, y) - .8
        out += flame(x, y, [(-45, l * .6, 1.6, .9), (-22.5, l * .55, 1, .6)], zone=HORN)
    return out


def main():
    write_models(assets_folder(), "bloodclaw_greatsword", paint(), fendoir())


if __name__ == "__main__":
    main()

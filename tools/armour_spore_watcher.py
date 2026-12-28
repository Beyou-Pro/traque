"""Gathers in the damp caves: a large hood, a lamp on the brow, two sample drawers. See make_trade_armours.py."""
import math

from trade_armour import CUT, Set, buckle, on, patch, rows, stitches, stuff, tone

# The outline of the hood from the front, on the left side, and its smaller end at the back.
FRONT = (5.2, -9.97), (7.4, -2.8), (3.6, 1.83)
BACK = (3.7, -8.6), (5.3, -3.2), (1.9, 1)
MIDDLE = 0, -4.5, 0


def cross(a, b):
    return [a[i - 2] * b[i - 1] - a[i - 1] * b[i - 2] for i in range(3)]


def dot(a, b):
    return sum(v * w for v, w in zip(a, b))


def tilted(s, start, end, towards):
    """A new bone that starts at a corner of the hood: x goes to the next corner, y inwards, square to the direction given. Returns its axes too."""
    x = [(v - w) / math.dist(start, end) for v, w in zip(end, start)]
    y = cross(x, towards)
    inwards = math.copysign(1 / math.hypot(*y), dot(y, [m - v for m, v in zip(MIDDLE, start)]))
    y = [v * inwards for v in y]
    z = cross(x, y)
    name = f"helmet_hood_{len(s.bones)}"
    s.bone(name, "helmet_head", start, [round(math.degrees(a), 2) for a in (math.atan2(y[2], z[2]), -math.asin(x[2]), math.atan2(x[1], x[0]))])
    return name, x, y, z


def facet(s, *corners):
    """A flat piece of cloth, given by its corners in the order of its outline: a thin box, cut along the edges."""
    rays = [[v - w for v, w in zip(c, corners[0])] for c in corners]
    name, x, y, z = tilted(s, corners[0], corners[1], rays[2])
    flat = [(dot(ray, x), dot(ray, z)) for ray in rays]
    w, d = (math.ceil(2 * (max(axis) - min(axis)) - .1) / 2 for axis in zip(*flat))
    left, near = min(flat)[0], 0 if flat[2][1] > 0 else -d

    def cloth(p):
        px, pz = left + (p.x + .5) / 2, near + d - (p.y + .5) / 2
        gaps = [((bx - ax) * (pz - az) - (bz - az) * (px - ax)) / math.dist((ax, az), (bx, bz)) for (ax, az), (bx, bz) in zip(flat, flat[1:] + flat[:1])]
        if p.side or min(gaps) < .05 and max(gaps) > -.05:
            return CUT
        return tone("cream", .1 + p.noise if p.face == "bottom" else .52 + .15 * y[1] + p.noise)

    s.box(name, (round(left, 3), 0, round(near, 3)), (w, .5, d), cloth)


def seam(s, start, end):
    """Covers the edge between two facets."""
    name, *_ = tilted(s, start, end, cross([v - w for v, w in zip(end, start)], [v + w - 2 * m for v, w, m in zip(start, end, MIDDLE)]))
    s.box(name, (0, -.1, -.25), (round(2 * math.dist(start, end)) / 2, .5, .5), stuff("cream", .7, 0, 0))


def hood(s):
    s.bone("helmet_head")
    front, middle, back = ([(x, y, z) for x, y in line] for line, z in ((FRONT, -4.6), (FRONT, 4.4), (BACK, 7.4)))
    top, ridge, nape = (0, -12.97, -2.1), (0, -12.97, 4.4), (0, -10.76, 7.4)
    mirror = lambda corners: [(-x, y, z) for x, y, z in corners]
    facet(s, front[0], *mirror(front[:1]), top)
    facet(s, *mirror(back[2:]), *back[::-1], nape, *mirror(back[:2]))
    facet(s, middle[2], *mirror(middle[2:]), *mirror(back[2:]), back[2])
    seam(s, ridge, nape)
    seam(s, back[2], *mirror(back[2:]))
    for side in list, mirror:
        facet(s, *side((middle[0], ridge, top, front[0])))
        facet(s, *side((middle[0], ridge, nape, back[0])))
        seam(s, *side((front[0], top)))
        seam(s, *side((back[0], nape)))
        for i in range(3):
            seam(s, *side((middle[i], back[i])))
        for i in range(2):
            facet(s, *side((front[i], front[i + 1], middle[i + 1], middle[i])))
            facet(s, *side((middle[i], middle[i + 1], back[i + 1], back[i])))
            seam(s, *side((back[i], back[i + 1])))
    # The thick rim around the face, closed under the chin.
    half = (5.5, -10.4), (8, -2.8), (3.5, 2.56)
    rim = [(-x, y) for x, y in half[::-1]] + list(half)
    for i, ((ax, ay), (bx, by)) in enumerate(zip(rim, rim[1:])):
        name, brow = f"helmet_rim_{i}", i == 2
        s.bone(name, "helmet_head", (ax, ay, 0), (0, 0, round(math.degrees(math.atan2(by - ay, bx - ax)), 2)))
        s.box(name, (0, 0, -6.1 if brow else -5.6 - i % 2 * .06), (round(2 * math.dist((ax, ay), (bx, by))) / 2, 3 if brow else 1.5, 1.5),
              stuff("cream", .78, .1), on("front", rows(0, 0, "cream", .95), rows(-1, -1, "cream", .3)))
    for x in (2, -3.5):
        s.box("helmet_head", (x, 1.4, -5.75), (1.5, 2, 1.5), stuff("cream", .8))


def build():
    s = Set("spore_watcher")
    hood(s)
    s.box("helmet_head", (-2, -11.2, -7.3), (4, 4, 1.5), stuff("dark", .5), lambda p: tone("dark", .9) if p.side and p.y == 0 else None)
    for x in (2, -3.5):
        s.box("helmet_head", (x, -10.4, -6.6), (1.5, 1.5, 1), stuff("dark", .5))
    s.bone("helmet_glow", "helmet_head")
    s.box("helmet_glow", (-1.25, -10.45, -7.6), (2.5, 2.5, .5), stuff("amber", .5, 0, 0), on("front", patch(1, 1, 3, 3, "amber", .95)))

    quilt = lambda p: tone("plum", .26 + p.noise) if p.side and (p.x % 5 == 4 or p.y % 6 == 5) else None
    shut = lambda p: tone("dark", .1) if p.face == "front" and p.x in (9, 10) else None
    s.body("chest", (-4.75, -.25, -2.75), (9.5, 12, 5.5), stuff("dark", .5))
    s.body("chest", (-5, -.4, -3), (10, 8.5, 6), stuff("plum", .55), quilt, shut, rows(-1, -1, "plum", .1))
    for x in (-6.5, 2.5):
        s.body("chest", (x, -1.25, -3.3), (4, 2.5, 6.5), stuff("plum", .7), rows(-1, -1, "plum", .1))
    for x in (-4.75, .75):
        s.body("chest", (x, 4.6, -3.5), (4, 3, .5), stuff("plum", .68), quilt, rows(0, 0, "plum", .95), rows(-1, -1, "plum", .15))
    for y in (1.9, 4.9):
        s.body("chest", (-.75, y, -3.5), (1.5, 1.5, .5), stuff("cream", .75))
    s.both("chest", "arm", (-1.5, -2.5, -2.5), (5, 7, 5), stuff("ecru", .55))
    s.both("chest", "arm", (-1.75, 3, -2.75), (5.5, 2.5, 5.5), stuff("ecru", .75), rows(-1, -1, "ecru", .15), rows(1, 1, "ecru", .4))
    s.both("chest", "arm", (-1.45, 5, -2.45), (5, 3, 5), stuff("dark", .7), rows(2, 2, "dark", .2), rows(5, 5, "dark", .2))

    s.body("leggings", (-4.5, 10, -2.5), (9, 2.5, 5), stuff("earth", .4))
    s.both("leggings", "leg", (-2.3, 0, -2.5), (5, 10, 5), stuff("earth", .5), rows(-1, -1, "earth", .05))
    s.both("leggings", "leg", (-2.4, 5.5, -2.65), (5.5, 1.5, 5.5), stuff("dusk", .3))
    s.both("leggings", "leg", (-1.4, 4.25, -3.4), (4, 4, 1), stuff("dusk", .55), on("front", stitches("cream")))

    s.both("boots", "leg", (-2.5, 8.95, -2.75), (5.5, 3.5, 5.5), stuff("leather", .45), rows(0, 0, "leather", .8), rows(-1, -1, "dark", .05))
    s.both("boots", "leg", (-1.9, 10.4, -4), (4.5, 2, 1.5), stuff("leather", .6), rows(-1, -1, "dark", .05))

    s.body("belt", (-5.25, 9.25, -3.25), (10.5, 2.5, 6.5), stuff("leather", .55), rows(-1, -1, "dark", .4))
    s.body("belt", (-3.4, 9, -3.75), (3, 3, .5), buckle())
    s.panel("belt", "front", "right", (3.5, 11, -3.75), (1.5, 4, .5), stuff("leather", .5), rows(-1, -1, "dark", .4))
    # Two drawers: a box with a dark frame, a lid that sticks out, a handle.
    for y in (9.75, 12.85):
        s.panel("belt", "front", "left", (2, y + .75, -6), (4.5, 2.5, 3), stuff("pale", .5), on("front", lambda p: tone("pale", .12) if p.edge else None))
        s.panel("belt", "front", "left", (1.75, y, -6.25), (5, 1, 3.5), stuff("pale", .8), rows(-1, -1, "pale", .2))
        s.panel("belt", "front", "left", (3.25, y + 1.6, -6.5), (2, .5, .5), stuff("leather", .9))
    return s


# A letter for each tone, then 16 rows of 16 for each piece: helmet, chestplate, belt, leggings, boots.
KEY = {"o": ("dark", 0), "k": ("dark", .3), "C": ("cream", .95), "c": ("cream", .6), "d": ("cream", .2), "a": ("amber", .5), "A": ("amber", .95),
       "P": ("plum", .95), "p": ("plum", .6), "q": ("plum", .25), "E": ("ecru", .85), "e": ("ecru", .5), "f": ("ecru", .15), "g": ("gold", .7),
       "L": ("leather", .95), "l": ("leather", .6), "n": ("leather", .25), "V": ("pale", .95), "v": ("pale", .55), "x": ("pale", .1),
       "B": ("earth", .85), "b": ("earth", .5), "m": ("earth", .15), "U": ("dusk", .85), "u": ("dusk", .5)}
ICONS = {
    "helmet": """
.......oo.......
.....ooCCoo.....
....oCooooCo....
...oCCoAaoCdo...
..oCCcoaaoccdo..
..oCccoooocddo..
..oCCCCCccccdo..
.oCcokkkkkkocdo.
.oCcokkkkkkocdo.
oCcokkkkkkkkocdo
oCcokkkkkkkkocdo
.occokkkkkkocdo.
..occokkkkocdo..
...occokkocdo...
....occoocdo....
.....ooooooo....
""",
    "chestplate": """
................
..oooo.oo.oooo..
.oPPPPoqqoPPPPo.
.oqpppqkkqpppqo.
.oeqppqCCqppqeo.
oEeopqpkkpqpoeEo
oEeoqqqkkqqqoeEo
oEeopqpCCpqpoeEo
oEeoPPPkkPPPoeEo
oEfopqpkkpqpofEo
offoqqqkkqqqoffo
okkokkkkkkkkokko
okkooooooooookko
.oo..........oo.
................
................
""",
    "belt": """
................
................
........oooooooo
oooooooooVVVVVVo
oLggggLLoxxxxxxo
olgoogllovvvvvvo
olgoogllovllllvo
onggggnnovvvvvvo
oooooooooVVVVVVo
.olo....oxxxxxxo
.olo....ovvvvvvo
.olo....ovllllvo
.ono....ovvvvvvo
..o.....oooooooo
................
................
""",
    "leggings": """
................
...oooooooooo...
...oBBBBBBBBo...
...obbbmmbbbo...
...obbbmmbbbo...
.oooooommoooooo.
.oCuuCo..oCuuCo.
.ouUUuo..ouUUuo.
.ouUUuo..ouUUuo.
.oCuuCo..oCuuCo.
.oooooo..oooooo.
..obbmo..ombbo..
..obbmo..ombbo..
..ommmo..ommmo..
..ooooo..ooooo..
................
""",
    "boots": """
................
................
................
..ooooo..ooooo..
..oLLLo..oLLLo..
..onnno..onnno..
..ollno..onllo..
.oollno..onlloo.
oLLllno..onllLLo
ollllno..onllllo
olllnno..onnlllo
okkkkko..okkkkko
ooooooo..ooooooo
................
................
................
""",
}

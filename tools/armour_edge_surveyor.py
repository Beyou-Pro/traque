"""Scout of the forest's edge: a cape on one shoulder, a map in a satchel. See make_trade_armours.py."""
from trade_armour import CUT, Set, buckle, on, patch, rows, stitches, stuff, tone, without, worn

MAP = """
.........
.####....
.#..#..##
##..#.##.
....###..
......#..
.........
"""

# Stains of the trousers, in squares of two pixels.
BLOTS = {"left": ((3, 1), (3, 2), (1, 4), (2, 4), (2, 5)), "right": ((1, 2), (1, 3), (2, 3), (2, 4), (3, 5))}


def drape(hem, top=0, **starts):
    """The cape is one cloth on several boxes. starts: how far along the cloth each face begins, in pixels; negative on a face seen from
    behind. hem: the last row of the cloth there, counted from its top; top: the row where this box begins."""
    def paint(p):
        if p.face not in starts:
            return None
        along = abs(starts[p.face] + p.x)
        up = hem(along) - top - p.y
        if up < 0:
            return CUT
        if up in (2, 3) and along % 4 < 2 and p.w > 1:
            return tone("paper", .55 + p.noise)
        return tone("sage", .12 if up == 0 else .66 - .014 * (top + p.y) + p.noise - .14 * (along % 12 in (8, 9)))
    return paint


def stains(blots):
    return lambda p: tone("leather", .85 + p.noise) if p.side and (p.x // 2, p.y // 2) in blots else None


def build():
    s = Set("edge_surveyor")
    # Only a headband, open above. The hair goes on over it.
    s.box("helmet_head", (-4.75, -7.1, -4.75), (9.5, 2.5, 9.5), stuff("rust", .55), rows(0, 0, "rust", .85), rows(-1, -1, "rust", .15),
          lambda p: CUT if not p.side and p.at(2, 2, p.w - 3, p.h - 3) else None)
    s.box("helmet_head", (4.4, -7.3, 1), (1.5, 2.5, 2), stuff("rust", .5))
    for name, turn, long in (("helmet_knot_high", (0, -38, 12), 3.5), ("helmet_knot_low", (0, -30, 52), 4.5)):
        s.bone(name, "helmet_head", (5.4, -6, 2), turn)
        s.box(name, (0, -.75, -.25), (long, 1.5, .5), stuff("rust", .6), lambda p: tone("rust", .15) if p.side and p.y == p.h - 1 else None)

    lacing = on("front", patch(8, 0, 10, 23, "ecru", .2), patch(9, 0, 9, 23, "leather", .3), *(patch(8, y, 10, y, "leather", .8) for y in (8, 11, 14, 17)))
    s.body("chest", (-4.75, -.25, -2.75), (9.5, 12, 5.5), stuff("ecru"), lacing, rows(0, 0, "ecru", .85))
    s.both("chest", "arm", (-1.5, -2.5, -2.5), (5, 6.5, 5), stuff("ecru"))
    s.both("chest", "arm", (-1.75, 3.5, -2.75), (5.5, 2, 5.5), stuff("ecru", .72), rows(-1, -1, "ecru", .2))
    s.both("chest", "arm", (-1.5, 5.5, -2.5), (5, 3.5, 5), stuff("leather", .55), rows(0, 0, "ecru", .15), rows(1, 1, "leather", .95), rows(4, 4, "dark", .3),
           rows(-1, -1, "dark", .4))

    # The cape: from the buckle over the left shoulder, then around the arm, which carries its part along.
    front = lambda along: 9 + along // 2 if along < 24 else 20 + (along - 23) // 8
    s.body("chest", (-2.5, -1.4, -3.4), (8, 8.5, .5), stuff("sage"), drape(front, front=0, right=0),
           lambda p: CUT if p.face == "front" and p.x + p.y < 7 or p.face == "right" and p.y < 7 else None, without("top", "back", "left", "bottom"))
    s.body("chest", (.05, -1.35, -3.3), (5.5, 1, 7), stuff("sage", .6))
    s.box("chest_left_arm", (-2, -2.9, -3.35), (6, 11, 7), stuff("sage", .6), drape(front, 1, front=11, left=23, back=37), without("right", "bottom"))
    s.bone("chest_cape", "chest_body", (0, -1, 3.3), (6, 0, 0))
    s.box("chest_cape", (-4.75, 0, 0), (10.5, 13.5, .5), stuff("sage", .6), drape(lambda along: 26 - along // 2 * 2, back=0, front=-20, left=0, right=20), without("bottom"))
    s.bone("chest_strap", "chest_body", (-4.6, -.4, -3.3), (0, 0, 38))
    s.box("chest_strap", (0, -.5, 0), (4, 1.5, .5), stuff("leather", .55), rows(-1, -1, "dark", .4))
    s.body("chest", (-2.6, 1, -3.9), (2.5, 2.5, .5), buckle())

    s.body("leggings", (-4.5, 10, -2.5), (9, 2.5, 5), stuff("ochre", .4))
    for side, x, grow in (("left", -2.3, .055), ("right", -2.7, .04)):
        s.box(f"leggings_{side}_leg", (x, 0, -2.5), (5, 7, 5), stuff("ochre", .55), stains(BLOTS[side]), outside=side, grow=grow)
    s.both("leggings", "leg", (-2.35, 5.5, -2.75), (5.5, 2, 5.5), stuff("ochre", .7), rows(-1, -1, "ochre", .1), worn("leather", 1, "knee", .85))
    s.both("leggings", "leg", (-2.2, 7, -2.4), (5, 2.5, 5), stuff("ochre", .35), worn("leather", 2, "shin", .7, 1))
    # The cloth on the sides stops above the knee.
    s.both("leggings", "leg", (2.37, -.5, -1.65), (.5, 5.5, 4.5), stuff("dark", .8), rows(-1, -1, "dark", .1))

    s.both("boots", "leg", (-2.3, 9.45, -2.75), (5, 3, 5.5), stuff("dark", .75), rows(-1, -1, "dark", .05))
    s.both("boots", "leg", (-2.4, 8.5, -3), (5.5, 1.5, 6), stuff("leather", .72), rows(-1, -1, "dark", .4))
    s.both("boots", "leg", (-2.2, 10.4, -4), (4.5, 2, 1.5), stuff("dark", .85), rows(-1, -1, "dark", .05))

    s.body("belt", (-5.25, 9.4, -3.25), (10.5, 2.5, 6.5), stuff("leather", .5), rows(0, 0, "leather", .8), rows(-1, -1, "dark", .3))
    s.body("belt", (-3.4, 9.15, -3.75), (3, 3, .5), buckle())
    # From the back to the front: the bag, the map, the flap.
    s.bone("belt_satchel", s.hanging("belt", "front", "left"), (-1.6, -2.6, -3.4), (0, -10, 7))
    s.box("belt_satchel", (0, -1.3, -1), (6.5, 7, 1), stuff("dark", .85), rows(0, 0, "leather", .6))
    s.box("belt_satchel", (-.25, 1.7, -2), (7, 3.5, 1.5), stuff("leather", .6), on("front", stitches("rope")), rows(-1, -1, "dark", .4))
    s.box("belt_satchel", (2.5, 4, -2.5), (1.5, 1.5, .5), buckle())
    lines = MAP.split()
    s.bone("belt_map", "belt_satchel", (2.9, 2.3, -1.4), (0, 0, 10))
    s.box("belt_map", (-2, -3.5, 0), (4.5, 3.5, .5), stuff("paper", .7), lambda p: tone("rope", .3) if p.face == "front" and lines[p.y][p.x] == "#" else None)
    return s


# A letter for each tone, then 16 rows of 16 for each piece: helmet, chestplate, belt, leggings, boots.
KEY = {"o": ("dark", 0), "R": ("rust", .9), "r": ("rust", .55), "q": ("rust", .15), "E": ("ecru", .9), "e": ("ecru", .6), "f": ("ecru", .15),
       "G": ("sage", .75), "g": ("sage", .5), "h": ("sage", .1), "p": ("paper", .65), "P": ("paper", .9), "m": ("rope", .3), "y": ("gold", .7), "t": ("rope", .7),
       "L": ("leather", .95), "l": ("leather", .6), "k": ("leather", .2), "C": ("ochre", .85), "c": ("ochre", .55), "d": ("ochre", .2),
       "B": ("dark", 1), "b": ("dark", .65), "n": ("dark", .3)}
ICONS = {
    "helmet": """
................
................
................
..oooooooo......
ooqqqqqqqqoo....
oRRooooooRRoo...
orRRRRRRRRroRo..
orrrRRRRrrroRRoo
oqrrrrrrrrqorrRo
ooqqqqqqqqoorooo
..ooooooooorRoo.
..........orooRo
.........oRroorR
.........oroooqo
.........ooo..oo
................
""",
    "chestplate": """
................
...ooo..oooo....
.ooEEkooGGGGooo.
oEEeEkkGGGGGGGGo
oEeeekyyGGGgGGGo
oeeoeeyygGggGgGo
oeeoeeepgggGgggo
offoeeeehpgggGgo
olloeeekehhpgggo
okkoeeeeeefhhpgo
oooofeekeefoohho
...ofeeeeefo.oo.
...offfffffo....
...ooooooooo....
................
................
""",
    "belt": """
................
.........oooooo.
.ooooo...oPPPPo.
oyyyyyoooPmmPPoo
oyoooyLLoPPmmPoL
oyoooyllopPPmpol
oyyyyykooooooooo
.ooooooLLLLLLLLo
......otllllllto
......ollllllllo
......otllyyllto
......okttyyttko
......obbbbbbbbo
......onnnnnnnno
......oooooooooo
................
""",
    "leggings": """
................
..oooooooooooo..
..obCCCCCCCCbo..
..obccccccccbo..
.obbcCcddcccbbo.
.obbcccoocccbbo.
.obbcccooLccbbo.
.obbcLcooLLcbbo.
.obocLLoocccobo.
.oooCCCooCCCooo.
..occcLoocLcco..
..oddddooddddo..
...oLldoodlLo...
...oooooooooo...
................
................
""",
    "boots": """
................
................
................
..oooooooooooo..
..oLLLLooLLLLo..
..olllloollllo..
..okkkkookkkko..
..ooBbboobbBoo..
...oBbboobbBo...
.oooBbboobbBooo.
oBBBbbboobbbBBBo
oBbbbbboobbbbbBo
onnnnnnoonnnnnno
oooooooooooooooo
................
................
""",
}

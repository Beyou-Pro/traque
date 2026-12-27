"""Works at the kilns: a short jacket, tiles on one shoulder, an apron split in two. See make_trade_armours.py."""
import random

from trade_armour import CUT, Set, buckle, on, patch, rows, stitches, stuff, tone, without

BURNT_COAT = ("ember", .05), ("ember", .3), ("leather", .5), ("leather", .8), ("charcoal", .2)
BURNT_APRON = ("tile", .05), ("earth", .7), ("ember", .3), ("garnet", .1)


def scorched(salt, holes, high, burns):
    """An uneven hem, and burns that climb from it."""
    def paint(p):
        if not p.side:
            return None
        rag = random.Random(f"{salt}{p.face}{p.x // 3}").randint(0, holes)
        dice = random.Random(f"{salt}{p.face}{p.x}/{p.y // 2}")
        if p.low < rag:
            return CUT
        return tone(*dice.choice(burns)) if dice.random() < .85 - (p.low - rag) / high else None
    return paint


def tiles(s, bone, at, widths, depths, height, level, *shadow):
    """A row of plates, every other one hanging a little lower."""
    x = at[0]
    for i, width in enumerate(widths):
        z = at[2]
        for j, depth in enumerate(depths):
            low = (i + j) % 2 / 2
            s.box(bone, (x, at[1], z), (width, height + low, depth), stuff("tile", level, 0, 0), *shadow, rows(-1, -1, "tile", level + .2),
                  lambda p: tone("tile", .1 + p.noise) if p.side and p.x == p.w - 1 else None,
                  scorched(f"{at}{i}{j}", 0, 1.5, (("ember", .3), ("tile", .2), *[("tile", level)] * 4)))
            z += depth
        x += width


def build():
    s = Set("ember_tiler")
    s.box("helmet_head", (-4.75, -8.75, -4.75), (9.5, 3.5, 9.5), stuff("night", .55), rows(-2, -1, "night", .95), without("bottom"))
    s.box("helmet_head", (-4.6, -5.3, 1), (9, 3, 3.5), stuff("night", .4), without("front", "top"))
    # The visor is raised on two arms, that turn on the pivots.
    for x in (4.65, -5.65):
        s.box("helmet_head", (x, -7.6, -2.9), (1, 2.5, 1.5), stuff("gold", .65), rows(2, 2, "gold", .1))
    s.bone("helmet_visor", "helmet_head", (0, -6.4, -2.2), (-24, 0, 0))
    for x in (4.85, -5.35):
        s.box("helmet_visor", (x, -1, -3), (.5, 1.5, 3), stuff("charcoal", .5))
    glass = lambda p: None if not p.at(2, 2, p.w - 3, p.h - 3) else tone("night", 0) if not p.at(3, 3, p.w - 3, p.h - 3) else \
        tone("dark", .3 + (.35 if (p.x + p.y) % 9 < 2 else 0) + p.noise)
    s.box("helmet_visor", (-5.5, -3.25, -4.25), (11, 4, 2), stuff("night", .75), rows(0, 0, "charcoal", .9), on("front", glass))

    s.body("chest", (-4.75, -.25, -2.75), (9.5, 12, 5.5), stuff("dark", .5), lambda p: tone("dark", .15 + p.noise) if p.side and p.x % 5 == 4 else None)
    # Open at the front, more so at the bottom.
    parted = lambda p: CUT if p.face == "bottom" or p.face == "front" and p.y > 1 and (p.x in (9, 10) or p.low < 4 and p.x in (8, 11)) else None
    s.body("chest", (-5, -.4, -3), (10, 7.5, 6), stuff("charcoal", .6), scorched("jacket", 1, 3, BURNT_COAT), parted)
    s.body("chest", (-5.1, -1.25, -3.25), (10, 2, 6.5), stuff("charcoal", .85), rows(-1, -1, "charcoal", .2),
           lambda p: CUT if p.face == "front" and p.at(7, 0, 12, 9) or p.face in ("top", "bottom") else None)
    for y in (1.5, 4):
        s.body("chest", (-1, y, -3.5), (2, 1, 1), stuff("gold", .7))
    s.both("chest", "arm", (-1.5, 2, -2.5), (5, 6, 5), stuff("dark", .6))
    s.both("chest", "arm", (-1.75, -2.75, -2.75), (5.5, 6.5, 5.5), stuff("charcoal", .6), scorched("arm", 1, 3, BURNT_COAT))
    s.both("chest", "arm", (-1.85, 3, -3.15), (6, 4.5, 6.5), stuff("charcoal", .55), scorched("cuff", 1, 3, BURNT_COAT))
    # Each row of tiles comes out from under the one above. They stay clear of the head when the arm swings.
    s.bone("chest_tiles", "chest_left_arm", (0, -3, 0), (0, 0, 10))
    tiles(s, "chest_tiles", (.6, 3.4, -3.5), (2.5, 2.5), (2, 3, 2), 2.5, .55, rows(0, 1, "tile", .15))
    tiles(s, "chest_tiles", (.2, 1.4, -3.65), (1.5, 3.5), (3.5, 4), 2.5, .65, rows(0, 1, "tile", .15))
    tiles(s, "chest_tiles", (-.1, -.6, -3.9), (2, 2.5), (2.5, 3, 2.5), 2.5, .75)
    s.bone("chest_tile", "chest_body", (3.3, 1.1, 0), (0, 0, -24))
    for z in (-4, 3):
        s.box("chest_tile", (-1, -.5, z), (2.5, 3, 1), stuff("tile", .7, 0, .3))

    s.body("leggings", (-4.5, 10, -2.5), (9, 2.5, 5), stuff("charcoal", .4))
    s.both("leggings", "leg", (-2.3, 0, -2.5), (5, 10, 5), stuff("charcoal", .5), rows(-1, -1, "charcoal", .1))
    s.both("leggings", "leg", (-1.4, 3.5, -3), (3.5, 3.5, 1), stuff("dark", .85), on("front", stitches("charcoal", 1, .95)))

    s.both("boots", "leg", (-2.4, 8.95, -2.75), (5.5, 3.5, 5.5), stuff("dark", .8), rows(0, 1, "leather", .6), rows(-1, -1, "night", .1))
    s.both("boots", "leg", (-1.6, 9.9, -4.75), (5, 2.5, 3), stuff("dark", .95), rows(0, 0, "leather", .75), rows(-1, -1, "night", .1))

    s.body("belt", (-5.25, 9, -3.25), (10.5, 3, 6.5), stuff("leather", .5), lambda p: tone("dark", .1) if p.side and p.y == 2 and p.x % 4 == 1 else None, rows(-1, -1, "dark", .3))
    s.body("belt", (-2, 8.75, -4), (4, 3.5, 1), buckle("steel"), on("front", patch(4, 3, 6, 3, "steel", .4)))
    folds = lambda p: tone("garnet", .2 + p.noise) if p.side and p.x % 5 == 4 else None
    for side, length in (("left", 5), ("right", 6)):
        # Open in the middle, more so at the bottom. The back ones only cover the edge of the seat.
        split = lambda p, inner=side == "left": CUT if p.face == "front" and (p.x if inner else p.w - 1 - p.x) < p.y // 5 else None
        inside = lambda p: CUT if p.face in ("left", "right") and not p.outside else None
        s.panel("belt", "front", side, (.5, 11.75, -3.5), (5, 9, 4), stuff("garnet", .55), folds, scorched(f"apron{side}", 2, 6, BURNT_APRON),
                without("top", "back", "bottom"), inside, split)
        s.panel("belt", "back", side, (2.9, 11.75, 0), (2.5, 8, 3.5), stuff("garnet", .45), folds, scorched(f"seat{side}", 2, 5, BURNT_APRON),
                without("top", "front", "bottom"), inside)
        # A strap over the belt, and its end over the apron.
        s.body("belt", (3.3 if side == "left" else -5.3, 8.8, -3.8), (2, 3.5, 1), stuff("leather", .7))
        s.panel("belt", "front", side, (3.55, 11.5, -4.1), (1.5, length, 1), stuff("leather", .6), patch(1, 2 * length - 3, 1, 2 * length - 3, "gold", .8), rows(-1, -1, "dark", .3))
        s.panel("belt", "back", side, (.2, 11, 3.2), (1.5, length, .5), stuff("garnet", .6), rows(-1, -1, "garnet", .1))
    s.body("belt", (-1.5, 9.25, 2.9), (3, 2.5, 1.5), stuff("garnet", .65), lambda p: tone("garnet", .1) if p.side and p.x in (2, 3) else None)
    return s


# A letter for each tone, then 16 rows of 16 for each piece: helmet, chestplate, belt, leggings, boots.
KEY = {"s": ("night", 0), "n": ("night", .55), "N": ("charcoal", .95), "v": ("dark", .3), "V": ("leather", .7), "c": ("charcoal", .5), "C": ("charcoal", .8),
       "k": ("charcoal", .1), "d": ("dark", .4), "D": ("dark", .9), "l": ("leather", .5), "L": ("leather", .95), "g": ("gold", .4), "G": ("gold", .85),
       "t": ("tile", .5), "T": ("tile", .95), "u": ("tile", .05), "e": ("ember", .5), "m": ("steel", .5), "M": ("steel", .95),
       "r": ("garnet", .5), "R": ("garnet", .85), "q": ("garnet", .1), "a": ("earth", .8)}
ICONS = {
    "helmet": """
................
.ssssssssssssss.
.sNNNNNNNNNNNNs.
.sNsssssssssscs.
.sNsvvVvvvvVscs.
.sNsvVvvvvVvscs.
.sNsssssssssscs.
.scccccccccccks.
.ssssssssssssss.
.sGgsnnnnnnsGgs.
.sGgsnnnnnnsGgs.
.sggsNNNNNNsggs.
..ssssssssssss..
..snks....skns..
...sss....sss...
................
""",
    "chestplate": """
................
...sss....ssss..
..sCCCssssTTTTs.
.sCCcckkkkuuuuus
.sCcccGGccTTtTTs
.scccckkccuuuuus
.sccscGGcsTTtTTs
.scksckkcssuuuss
sCCcsckkccsccscs
sCcksccdceseckcs
seecsecddcescees
.sss.sdddddsseks
.....sdDddDs.ss.
.....sdDddDs....
.....sssssss....
................
""",
    "belt": """
................
.....ssssss.....
sssssMMMMMmsssss
sLlLsMssssmsLlLs
slllsMsmmmmslsls
sddlsMssssmslldd
sssssmmmmmmsssss
.sLlsRrssRrsLls.
.sllsrrssrrslls.
.sLlqrrssrRqLls.
.sllqrqssrrqsGs.
.sGsRrq..sRrrss.
.ssrrrs..srqrrs.
.srRaqs..serars.
.saesas..sasaes.
..ss.s....s.ss..
""",
    "leggings": """
................
...ssssssssss...
...sCCccccCCs...
...scccccccks...
...scccsscccs...
...sccks.ccks...
..sDDDDs.sDDDDs.
..sDNNds.sDNNds.
..sDNNds.sDNNds.
..sdddds.sdddds.
...sccks.scks...
...sCcks.scCks..
...sccks.sccks..
...skkks.skkks..
...sssss.sssss..
................
""",
    "boots": """
................
................
................
................
..sssss..sssss..
..sLLls..slLLs..
..sssss..sssss..
..sDDds..sdDDs..
..sDDds..sdDDs..
sssDDds..sdDDsss
sLLLlds..sdlLLLs
sDDDDds..sdDDDDs
sDDDdds..sddDDDs
sssssss..sssssss
snnnnns..snnnnns
sssssss..sssssss
""",
}

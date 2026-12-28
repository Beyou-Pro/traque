"""Patrols the banks and the marshes: a waxed coat, a low copper hat, two floats. See make_trade_armours.py."""
import math
import random

from make_dummy import lerp
from trade_armour import CUT, Set, buckle, rows, stuff, tone, without

ROUND = "front", "left", "back", "right"


def drift(salt, x, y=0.0):
    """Soft noise from 0 to 1, a random value for each whole x and y."""
    i, j = math.floor(x), math.floor(y)
    value = lambda a, b: random.Random(f"{salt}{a},{b}").random()
    ease = lambda t: t * t * (3 - 2 * t)
    top, bottom = (value(i, b) + (value(i + 1, b) - value(i, b)) * ease(x - i) for b in (j, j + 1))
    return top + (bottom - top) * ease(y - j)


def around(p):
    """Goes round the box from the middle of each side, so that boxes on one another agree."""
    return p.x - p.w / 2 + 40 * ROUND.index(p.face) if p.side else p.x - p.w / 2 + 200


def patina(top, share, salt="hat"):
    """Tall patches that run down the copper, dull at their border. top: height of the box in pixels."""
    def paint(p):
        t = drift(salt, around(p) / 3, (p.y + top) / 6) + p.noise * .5 - 1 + share
        return tone("patina", .55 + p.noise) if t > .07 else lerp(tone("copper", .3), tone("patina", .3), .5) if t > 0 else None
    return paint


def washed(salt, most=5):
    """The border that water has bleached, higher in places, with a few notches."""
    def paint(p):
        if not p.side:
            return None
        high = 1 + most * drift(salt, around(p) / 1.8) ** 2
        if p.low == 0 < p.x < p.w - 1 and drift(salt + "notch", around(p) / 1.7) > .72:
            return CUT
        if p.low < high and drift(salt + "hole", around(p) / 1.5, p.low / 1.5) < .7:
            return tone("faded", .5 - .1 * p.low + p.noise)
        return tone("indigo", .9 + p.noise) if p.low < high + 1 else None
    return paint


def silt(top):
    """The water line, at one height on all that covers the boot, and what the water left under it. top: top of the box, from the hip."""
    def paint(p):
        x, y = around(p), p.y - round(2 * (7.5 - top)) if p.side else 99
        drip = drift("drip", x / 1.6)
        if y == (drift("line", x / 3) > .55) or 0 < y < 5 * drip - 2.4:
            return tone("mud", .85 - .12 * y + p.noise)
        return tone("mud", .3 + p.noise) if drift("silt", x / 1.7, (p.y + 2 * top) / 1.3) > .78 and y > 3 else None
    return paint


def build():
    s = Set("flood_warden")
    rivets = lambda p: tone("steel", .85) if p.side and p.y == 1 and p.x in (2, p.w - 3) else tone("dark", .5) if p.side and p.y == 2 and p.x in (2, p.w - 3) else None
    shine = rows(0, 0, "copper", .95)
    under = lambda p: tone("copper", .05) if p.face == "bottom" else None
    s.box("helmet_head", (-4.5, -10.5, -4.5), (9, 1, 9), stuff("copper", .7), patina(0, .36))
    s.box("helmet_head", (-4.75, -9.75, -4.75), (9.5, 2.5, 9.5), stuff("copper", .58), patina(1, .38), rivets)
    s.box("helmet_head", (-5.25, -7.5, -5.25), (10.5, 1, 10.5), stuff("copper", .62), patina(6, .46))
    s.box("helmet_head", (-5.75, -6.75, -5.75), (11.5, 1, 11.5), stuff("copper", .66), shine, patina(8, .44))
    s.box("helmet_head", (-6.25, -6, -6.25), (12.5, 1, 12.5), stuff("copper", .6), shine, patina(10, .36), under)

    fold = lambda p: tone("indigo", .32 + p.noise) if p.side and around(p) % 6 == 3 else tone("indigo", .66 + p.noise) if p.side and around(p) % 6 == 4 else None
    closing = lambda p: tone("indigo", .0) if p.side and p.x == p.w // 2 and p.face in ("front", "back") else None
    neck = lambda p: tone("night", .25 + p.noise) if p.face == "front" and p.y < 5 - abs(p.x - 9.5) * .5 or p.face == "top" else None
    s.body("chest", (-5, -.25, -3), (10, 12, 6), stuff("indigo"), fold, closing, neck)
    for y in (3.9, 6.6):
        s.body("chest", (-1.25, y, -3.5), (2.5, 1, 1), stuff("cream", .75), lambda p: tone("cream", .1) if p.face == "front" and p.x == 2 else None)
    # The collar: a tall back, two sides that slope down to the front, and two flaps that meet in a V under the chin.
    collar = stuff("indigo", .8, .4), rows(-1, -1, "indigo", .15)
    s.body("chest", (-5.5, -2.75, 3.25), (11, 3.5, 2), *collar)
    for side, x in (("left", 1), ("right", -1)):
        s.bone(f"chest_collar_{side}", "chest_body", (5.1 * x, .4, 0), (11, 0, 0))
        s.box(f"chest_collar_{side}", (-.75, -1.6, -4.6), (1.5, 3, 9), *collar)
        s.bone(f"chest_flap_{side}", "chest_body", (0, 1.4, -4.1 - .06 * (x > 0)), (0, 0, -19 * x))
        s.box(f"chest_flap_{side}", (-.4 if x > 0 else -5.6, -.2, -.75), (6, 2.5, 1.5), *collar)

    s.both("chest", "arm", (-1.5, -2.5, -2.5), (5, 3, 5), stuff("indigo", .62), fold)
    s.both("chest", "arm", (-1.5, 0, -2.75), (5.5, 3, 5.5), stuff("indigo", .55), fold)
    s.both("chest", "arm", (-1.5, 2.5, -3.1), (6, 3, 6), stuff("indigo", .55), fold, washed("sleeve", 4))
    s.both("chest", "arm", (-1.4, 5, -2.5), (5, 3, 5), stuff("night", .6), rows(-1, -1, "night", .1))
    # The bottom of the coat, in four parts that follow the legs, flared, and shorter than the top of the boots.
    for side, x in (("left", 1), ("right", -1)):
        for end, z in (("front", -1), ("back", 1)):
            name = f"chest_skirt_{end}_{side}"
            s.bone(name, s.hanging("chest", end, side), (0, -.5, 0), (3 * z, 0, -4 * x))
            hem = without("top", "back" if end == "front" else "front")
            s.box(name, (-1.9 if x > 0 else -3.1, 0, -3 if z < 0 else -.5), (5, 5, 3.5), stuff("indigo", .55), fold, washed(f"hem{side}"), hem,
                  outside=side, grow=.02 + .015 * x + .06 * (z > 0))

    s.body("leggings", (-4.5, 10, -2.5), (9, 2.5, 5), stuff("night", .5))
    s.both("leggings", "leg", (-2.3, 0, -2.5), (5, 10, 5), stuff("night", .6), rows(12, 12, "night", .1))
    # Strips of cloth round the thigh, narrower than the coat.
    s.both("leggings", "leg", (-2.1, 3, -2.75), (5, 3, 5.5), stuff("earth", .3), rows(2, 2, "dark", .1))

    # Wide enough for the trousers of the other sets, and one a little wider as they cross at the back. The cuffs and the toes leave a gap between the two boots.
    frame = lambda p: tone("olive", .1) if p.face == "front" and (p.low == 0 or p.x in (0, p.w - 1)) else None
    sole = rows(-1, -1, "olive", .0)
    for side, x, grow in (("left", -2.33, .11), ("right", -3.17, .05)):
        s.box(f"boots_{side}_leg", (x, 5.9, -2.95), (5.5, 6.5, 6), stuff("olive", .4), silt(6), sole, outside=side, grow=grow)
    s.both("boots", "leg", (-2, 5.25, -3.2), (5.5, 1.5, 6.5), stuff("olive", .85), rows(-1, -1, "olive", .1))
    s.both("boots", "leg", (-1.2, 7, -3.5), (3.5, 2.5, 1), stuff("olive", .95), frame, silt(7))
    s.both("boots", "leg", (-1.7, 9.4, -4.75), (5, 3, 2), stuff("olive", .8), silt(9.5), rows(1, 1, "olive", .35), sole)

    s.body("belt", (-5.25, 9.25, -3.25), (10.5, 2.5, 6.5), stuff("leather", .5), patina(0, .36, "belt"), rows(0, 0, "leather", .85), rows(-1, -1, "dark", .3))
    s.body("belt", (-1.75, 9, -4), (3.5, 3, 1), buckle("copper"), lambda p: tone("copper", .75) if p.face == "front" and p.y == 3 and p.x > 2 else None)
    hung = s.hanging("belt", "front", "left")
    # Barrels made of three boxes across one another, on ropes of two lengths.
    for name, x, rope, turn in (("belt_float_right", .5, 2, 4), ("belt_float_left", 2.9, 3, -6)):
        s.bone(name, hung, (x, -2.9, -4.6), (0, 0, turn))
        s.box(name, (-.25, 0, -.25), (.5, rope, .5), stuff("rope", .6))
        s.box(name, (-.5, rope - .5, -.5), (1, 1, 1), stuff("rope", .8))
        s.box(name, (-.75, rope, -.75), (1.5, 4, 1.5), stuff("cream", .45))
        for width, depth, light, grow in ((2.5, 1.5, .7, 0), (2, 2, .5, .03), (1.5, 2.5, .75, .06)):
            s.box(name, (-width / 2, rope + .5, -depth / 2), (width, 3, depth), stuff("cream", light), rows(2, 3, "rust", light - .4), grow=grow)
    return s


# A letter for each tone, then 16 rows of 16 for each piece: helmet, chestplate, belt, leggings, boots.
KEY = {
    "x": ("night", 0), "i": ("indigo", .3), "I": ("indigo", .6), "J": ("indigo", 1), "f": ("faded", .55), "c": ("copper", .35), "C": ("copper", .65), "O": ("copper", 1),
    "t": ("patina", .35), "T": ("patina", .75), "s": ("steel", .9), "r": ("cream", .3), "R": ("cream", .9), "b": ("rust", .4), "p": ("rope", .7), "l": ("leather", .35),
    "L": ("leather", .8), "d": ("dark", 0), "n": ("night", .55), "N": ("night", 1), "e": ("earth", .3), "E": ("earth", .75), "o": ("olive", .3), "V": ("olive", .65),
    "W": ("olive", 1), "m": ("mud", .8), "k": ("olive", 0),
}
ICONS = {
    "helmet": """
................
................
................
....dddddddd....
...dOOTTOOOCd...
...dOsTTCCsCd...
..dOCCTtCCCTcd..
..dCCTTCCCtTcd..
..dCCtTCCCCtcd..
.dOOOtTOOOOTtCd.
.dCCCCtCCCCCtcd.
dOOOOOOOTTOOOOCd
dcccccccttcccccd
.dddddddddddddd.
................
................
""",
    "chestplate": """
................
...xxx....xxx...
..xJJJxxxxJJJx..
.xxIJJJxxJJJixx.
xJIxiJJJJJJixIix
xIIxIiiJJiiixIix
xIIxIIRRRRIixIix
xIIxIIIxiIIixIix
xIfxIIRRRRIixfix
xffxIIIxiIIixffx
xnnxIIIxiIIixnnx
xnnxIIIxiIfixnnx
.xxxfIIxifIfxxx.
...xffIxifffx...
...xxfxxxxfxx...
................
""",
    "belt": """
................
................
..ddddddddddddd.
.dLLOOOOLpLTTpLd
dLLLOddOLpLLtpLd
dlTlOdOOlpltlpld
dltlCddClpdllpdd
.dddCCCCdppdlpd.
...ddddrRRRdppd.
......dRRRrrRRRd
......dbbbdRRRrd
......dbbbdbbbbd
......dRRrdbbbbd
.......dddrRRRrd
..........dRRrd.
...........ddd..
""",
    "leggings": """
................
...xxxxxxxxxx...
...xNnnnnnnnx...
...xNnnxnnnnx...
...xNnnxxnnnx...
...xNnnxxNnnx...
...xEEexxEEex...
...xeeexxeeex...
...xEEexxEEex...
...xeeexxeeex...
...xNnnxxNnnx...
...xNnnxxNnnx...
...xNnnxxNnnx...
...xnnnxxnnnx...
...xxxxxxxxxx...
................
""",
    "boots": """
................
..kkkkk..kkkkk..
.kWWWWVkkWWWWVk.
.kVVVVokkVVVVok.
..kkkkk..kkkkk..
..kVVok..kVVok..
..kmmmk..kmmmk..
..kWmok..kWmok..
..kWVok..kWVmk..
..kVVok..kVVok..
.kkVVok.kkVVok..
kWWWVokkWWWVok..
kVVmVokkVVVmok..
kooooookooooook.
kkkkkkkkkkkkkk..
................
""",
}

"""Made from a Corvalith: a hood with its beak over the brow, and a long cloak of its feathers. See make_trade_armours.py.

The cloak is in two bones that ArmourModel moves: chest_cloak from the neck, and chest_cloak_low, on it, from the waist.
"""
from trade_armour import CUT, Set, buckle, on, patch, rows, stitches, stuff, tone, without


def plume(name="raven", level=.5, tip=None, long=0):
    """One feather that hangs: a light shaft, dark edges, a round end. long: height of the coloured tip, in pixels."""
    def paint(p):
        if p.face in ("front", "back"):
            if p.low == 0 and p.x in (0, p.w - 1):
                return CUT
            shaft, edge = p.x == p.w // 2 - (p.w > 3), p.x in (0, p.w - 1)
        else:
            shaft, edge = False, True
        light = level + p.noise * .7 + (.14 if shaft else -.14 if edge else 0) - .16 * (1 - p.y / max(1, p.h - 1) if p.side else 1)
        # The colour climbs higher along the shaft.
        coloured = tip and p.side and p.low < long + (1 if shaft else -1 if edge else 0)
        return tone(tip, light + .1) if coloured else tone(name, light)
    return paint


def turned(p):
    """The same on a feather seen from the side of the arm: its wide faces are left and right."""
    class Side:
        pass
    q = Side()
    q.__dict__.update(p.__dict__)
    q.face = {"left": "front", "right": "back", "front": "left", "back": "right"}.get(p.face, p.face)
    return q


def scales(level=.42, wide=4, high=6):
    """Small feathers lying flat on one another."""
    def paint(p):
        if not p.side:
            return tone("raven", level - .05 + p.noise)
        row = p.y // high
        x, y = (p.x + row % 2 * wide // 2) % wide, p.y % high
        end = y == high - 1 or y == high - 2 and x in (0, wide - 1)
        return tone("raven", level + p.noise * .8 + (-.24 if end else .1 if x == wide // 2 else 0) - .03 * (high - y))
    return paint


def build():
    s = Set("corvalith")
    count = [0]

    def feather(parent, at, size, turn, *look, thin="z", **more):
        """A box that hangs from its middle. thin: the way it faces."""
        count[0] += 1
        name = f"{parent}_feather_{count[0]}"
        s.bone(name, parent, at, turn)
        wide, long = size
        if thin == "z":
            s.box(name, (-wide / 2, 0, -.25), (wide, long, .5), plume(*look, **more))
        else:
            paint = plume(*look, **more)
            s.box(name, (-.25, 0, -wide / 2), (.5, long, wide), lambda p: paint(turned(p)))

    # The hood: one box open in front, and its thick border.
    face = lambda p: CUT if p.face == "front" and p.y >= 4 and 1 <= p.x <= p.w - 2 or p.face == "bottom" else None
    s.box("helmet_head", (-5, -9.25, -4.75), (10, 9.5, 10), stuff("raven", .55), scales(.6, 5, 7), face)
    s.box("helmet_head", (-5.25, -9.5, -5.5), (10.5, 2.5, 1.5), stuff("raven", .36), rows(-1, -1, "raven", .1))
    for x in (-5.25, 3.75):
        s.box("helmet_head", (x, -7, -5.25), (1.5, 7, 1.5), stuff("raven", .6), rows(-1, -1, "raven", .2))
    # The beak: broad at its root, then the hook.
    ridge = lambda p: tone("talon", .95 + p.noise) if p.face == "top" and p.x in (p.w // 2 - 1, p.w // 2) else None
    s.bone("helmet_beak", "helmet_head", (0, -9.5, -5), (9, 0, 0))
    s.box("helmet_beak", (-2, -.25, -3.5), (4, 2.5, 4.5), stuff("talon", .6), ridge, on("left", patch(4, 2, 5, 2, "talon", 0)), on("right", patch(3, 2, 4, 2, "talon", 0)))
    s.bone("helmet_hook", "helmet_beak", (0, 0, -3), (27, 0, 0))
    s.box("helmet_hook", (-1.5, -.1, -3), (3, 2, 3.5), stuff("talon", .38), ridge)
    s.bone("helmet_point", "helmet_hook", (0, .2, -2.6), (32, 0, 0))
    s.box("helmet_point", (-.75, -.1, -1.75), (1.5, 1.5, 2), stuff("talon", .15))
    s.bone("helmet_glow", "helmet_head")
    for x in (-5.5, 5):
        s.box("helmet_glow", (x, -8.1, -3.6), (.5, 1.5, 2), stuff("amber", .5), lambda p: tone("talon", 0) if p.w == 4 and p.x in (1, 2) and p.y == 1 else None)
    # The crest lies backwards, fanned out, in two layers.
    for side in (1, -1):
        for i in range(4):
            feather("helmet_head", ((.9 + 1.15 * i) * side, -9.1 + .1 * i, -1.6 + .7 * i), (2, 6 - .5 * i), (142 - 6 * i, 9 * side * (i + .5), 0),
                    "raven", .8 - .12 * (i % 2), "violet", 3)
        for i in range(3):
            feather("helmet_head", ((.6 + 1.3 * i) * side, -9 + .1 * i, 1.4 + .6 * i), (2, 5.5 - .5 * i), (122 - 5 * i, 10 * side * (i + .4), 0),
                    "raven", .55 + .1 * (i % 2), "violet", 2)

    # The coat, open on a band of bone-coloured leather held by three clasps.
    s.body("chest", (-5, -.25, -3), (10, 11.5, 6), stuff("raven"), scales(.5), lambda p: tone("raven", .1) if p.face == "top" else None)
    s.body("chest", (-2, .25, -3.5), (4, 10.5, 1), stuff("bone", .5), lambda p: tone("bone", .15 + p.noise) if p.edge and p.side else None)
    for y in (1.6, 4.5, 7.4):
        s.body("chest", (-1.5, y, -4), (3, 1, 1), stuff("gold", .6), rows(-1, -1, "gold", .15))
    # A raised collar, higher behind.
    s.body("chest", (-5.5, -2.25, 3.25), (11, 3, 1), stuff("raven", .72), rows(0, 0, "raven", .95))
    for side, x in (("left", 1), ("right", -1)):
        s.bone(f"chest_collar_{side}", "chest_body", (5.1 * x, .4, 0), (10, 0, 0))
        s.box(f"chest_collar_{side}", (-.75, -1.5, -4), (1.5, 2.5, 8), stuff("raven", .72), rows(0, 0, "raven", .95))
        # What covers the top of the chest, on both sides of the band.
        for i in range(3):
            feather("chest_body", ((2.4 + 1.25 * i) * x, .3 + .1 * i, -3.5 - .12 * (i % 2)), (2, 5.5 - i), (-6, 0, -9 * x * (i + 1)), "raven", .75 - .12 * (i % 2))

    # The sleeves, under feathers on three sides.
    s.both("chest", "arm", (-1.5, -2.5, -2.5), (5, 8.5, 5), stuff("raven", .3), scales(.3))
    s.both("chest", "arm", (-1.5, 5, -2.75), (5.5, 3, 5.5), stuff("leather", .5), rows(0, 0, "leather", .85), rows(-1, -1, "dark", .3))
    for side, x in (("left", 1), ("right", -1)):
        arm = f"chest_{side}_arm"
        for row in range(3):
            tip = {"tip": "violet", "long": 4} if row == 2 else {}
            for i in range(3):
                level = .45 + .13 * ((i + row) % 3)
                feather(arm, ((3.45 + .04 * (i % 2)) * x, -2.6 + 2.5 * row, (i - 1) * 1.75), (2, 5.5), ((1 - i) * -5, 0, (-15 + 2 * row) * x), "raven", level, thin="x", **tip)
                if row < 2:
                    for z in (-1, 1):
                        feather(arm, ((-.1 + 1.5 * i) * x, -2.4 + 2.5 * row, (2.6 + .05 * (i % 2)) * z), (2, 5), (9 * z, 0, -3 * x * i), "raven", level)

    # The cloak: rows of feathers, each over the root of the next one.
    s.bone("chest_cloak", "chest_body", (0, 0, 3.4), (3, 0, 0))
    s.bone("chest_cloak_low", "chest_cloak", (0, 9.5, 0), (5, 0, 0))
    for row, (y, long, spread, fan) in enumerate(((-.6, 6, 1.5, 0), (2.8, 6, 1.55, 1), (6.2, 6, 1.6, 1.5), (.2, 6.5, 1.7, 2), (3.8, 8, 1.9, 2.5))):
        low = row > 2
        for i in range(-3, 4):
            bone, tip = ("chest_cloak_low" if low else "chest_cloak"), {"tip": "violet", "long": (3, 6)[row - 3]} if low else {}
            feather(bone, (i * spread, y, .2 + .13 * (i % 2)), (2, long - (.5 * abs(i) if row == 4 else 0)), (8, 0, -fan * i),
                    "raven", .42 + .15 * ((2 * i + row) % 3), **tip)

    s.body("belt", (-5.25, 9.25, -3.25), (10.5, 2.5, 6.5), stuff("leather", .4), rows(0, 0, "leather", .75), rows(-1, -1, "dark", .3))
    s.body("belt", (-1.75, 8.9, -4), (3.5, 3, 1), stuff("dark", .2), buckle("gold"))
    # Trophies on the left hip: a talon and two feathers.
    hung = s.hanging("belt", "front", "left")
    feather(hung, (2.2, -.6, -3.5), (1.5, 4.5), (-3, 0, 4), "raven", .75, tip="violet", long=2)
    feather(hung, (3.1, -.6, -3.6), (1.5, 3.5), (-4, 0, -7), "raven", .55, tip="violet", long=2)
    s.bone("belt_talon", hung, (1.2, -.6, -3.9), (6, 0, 6))
    s.box("belt_talon", (-.5, 0, -.5), (1, 1, 1), stuff("gold", .6))
    s.box("belt_talon", (-.5, 1, -.5), (1, 2, 1), stuff("bone", .6), rows(-1, -1, "talon", .4))

    s.body("leggings", (-4.5, 10, -2.5), (9, 2.5, 5), stuff("raven", .16))
    s.both("leggings", "leg", (-2.3, 0, -2.5), (5, 10, 5), stuff("raven", .2), scales(.2, 5, 5))
    hole = lambda p: tone("talon", .1) if p.face == "front" and p.at(3, 2, 4, 3) else None
    s.both("leggings", "leg", (-1.6, 2.9, -3), (3.5, 3, 1), stuff("bone", .65), lambda p: tone("bone", .2 + p.noise) if p.edge and p.side else None, hole)

    sole = rows(-1, -1, "talon", .0)
    for side, x, grow in (("left", -2.33, .11), ("right", -3.17, .05)):
        s.box(f"boots_{side}_leg", (x, 6.4, -2.95), (5.5, 6, 6), stuff("talon", .55), rows(4, 4, "talon", .25), rows(8, 8, "talon", .25), sole, outside=side, grow=grow)
    s.both("boots", "leg", (-2, 6, -3.2), (5.5, 1.5, 6.5), stuff("bone", .55), rows(-1, -1, "bone", .1))
    s.both("boots", "leg", (-1.7, 9.6, -4.5), (5, 2.5, 2), stuff("talon", .8), sole)
    # Three talons on each foot, spread.
    for side, x in (("left", 1), ("right", -1)):
        for i in range(3):
            name = f"boots_talon_{side}_{i}"
            s.bone(name, f"boots_{side}_leg", ((.8 + (i - 1) * 1.6) * x, 10.4, -4.2), (12, -9 * x * (i - 1), 0))
            s.box(name, (-.5, -.4, -2.25), (1, 1.5, 2.5), stuff("talon", .15), lambda p: tone("talon", .7) if p.face == "top" and p.y > 2 else None)
    return s


# A letter for each tone, then 16 rows of 16 for each piece: helmet, chestplate, belt, leggings, boots.
KEY = {
    "x": ("raven", 0), "n": ("raven", .3), "N": ("raven", .6), "M": ("raven", .95), "v": ("violet", .3), "V": ("violet", .65), "W": ("violet", 1),
    "t": ("talon", .1), "T": ("talon", .5), "U": ("talon", 1), "b": ("bone", .15), "B": ("bone", .55), "C": ("bone", 1), "g": ("gold", .3), "G": ("gold", .85),
    "l": ("leather", .3), "L": ("leather", .75), "d": ("dark", 0), "e": ("amber", .5), "k": ("raven", .0),
}
ICONS = {
    "helmet": """
..........xxxx..
.......xxxWVVVx.
.....xxMMMMVVvx.
...xxxNMMNNNMVx.
..xUUxNNMMNNNxx.
.xUUTxxNNNMNNNx.
xUTTxeexNNNNMNx.
xTtxxeexnNNNNNx.
xtx.xnnnnnNNNNx.
.x..xkkkkxnNNNx.
....xkkkkkxNNnx.
....xkkkkkxNNnx.
....xnkkkkxNnnx.
....xxnkkxnnnx..
.....xxxxxxxx...
................
""",
    "chestplate": """
................
...xxMxxxxMxx...
..xMNMMBBMMNMx..
.xNMNxMGGMxNMNx.
xNMNxNnBBnNxNMNx
xMNNxnNGGNnxNNMx
xNnNxNnBBnNxNnNx
xnNnxnNGGNnxnNnx
xVnVxNnBBnNxVnVx
xvVvxnNBBNnxvVvx
xLLLxNnBBnNxLLLx
.xxxNnxxxxnNxxx.
..xNnNx..xNnNx..
..xVnVx..xVnVx..
..xvxvx..xvxvx..
...x.x....x.x...
""",
    "belt": """
................
................
................
................
.dddddddddddddd.
dLLLLGGGGGLLLLLd
dLlllGddgGllllLd
dlLllGddgGlllLld
dlllgGgggGglllld
.dddddGGGddgdddd
.....ddddxNxGxd.
.........xNxCxNx
.........xMxBxMx
.........xVxTxVx
..........x.x.x.
................
""",
    "leggings": """
................
...xxxxxxxxxx...
...xNnnnnnnnx...
...xNnnxnnnnx...
...xNnnxxnnnx...
...xnNnxxnNnx...
...xBBBxxBBBx...
...xBtBxxBtBx...
...xbbbxxbbbx...
...xNnnxxNnnx...
...xnNnxxnNnx...
...xNnnxxNnnx...
...xnNnxxnNnx...
...xnnnxxnnnx...
...xxxxxxxxxx...
................
""",
    "boots": """
................
................
..ddddd..ddddd..
.dCBBBbddCBBBbd.
.dbbbbbddbbbbbd.
..tUTTt..tUTTt..
..tTTTt..tTTTt..
..tUTTt..tUTTt..
..tTTTt..tTTTt..
.ttUTTt.ttUTTt..
tUUUTTttUUUTTt..
tTTTTTttTTTTTt..
tUtUtTttUtUtTt..
tCtCtttCtCttt...
.t.t.t.t.t.t....
................
""",
}

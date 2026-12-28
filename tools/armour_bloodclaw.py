"""Made from a BloodClaw: its red muzzle as a mask under a white mane, claws on the shoulders, a rope belt. See make_trade_armours.py."""
import math

from trade_armour import CUT, Set, on, patch, rows, stuff, tone


def scales(name="scarlet", level=.45, wide=4, high=4):
    """Plates over one another, each lit at its top and dark where it ends."""
    def paint(p):
        if not p.side:
            return tone(name, level + .15 + p.noise)
        row = p.y // high
        x, y = (p.x + row % 2 * wide // 2) % wide, p.y % high
        end = y == high - 1 or y == high - 2 and x == 0
        return tone(name, level + p.noise + (-.34 if end else .24 if y == 0 and x else .06 * (high - y) - .08))
    return paint


def cloth(level=.4, red=0):
    """Black folds that fall. red: height, in pixels, of the colour that climbs from the bottom."""
    def paint(p):
        fold = (p.x * 5 + p.y // 5 * 3) % 7
        light = level + p.noise * .6 + (.2 if fold == 1 else -.2 if fold == 4 else 0)
        return tone("garnet" if red and p.side and p.low + (p.x * 7 % 5) < red else "night", light)
    return paint


def braid(level=.6):
    """A thick rope: strands that slant, and a dark line between the turns."""
    def paint(p):
        strand = (p.x + p.y * 2 if p.side else p.x + p.y) % 5
        return tone("cream", level + p.noise + (-.5 if strand == 0 else .25 if strand == 2 else 0) - (.15 if p.low == 0 and p.side else 0))
    return paint


def hair(level=.6):
    """Long locks, darker at their root and between them. The bottom is uneven."""
    def paint(p):
        lock = p.x * 7 % 4
        if p.side and p.low < (p.x * 5 + 1) % 4 - 1:
            return CUT
        return tone("mane", level + p.noise + (-.3 if lock == 0 else .18 if lock == 2 else 0))
    return paint


def curls(p):
    """Two carved whirls that face each other, as wide as the chest."""
    across = abs(p.x - (p.w - 1) / 2) - p.w * .27
    down = p.y - p.h * .46
    wave = math.sin(math.atan2(down, across) + math.hypot(across, down) * 1.55)
    return tone("scarlet", .92 + p.noise if wave > .35 else .05 + p.noise if wave < -.45 else .42 + p.noise)


def build():
    s = Set("bloodclaw")
    count = [0]

    def spike(parent, at, turn, *parts, name="cream", bend=0, level=.6):
        """Grows upwards from its middle. parts: width and length of each part, thinner and thinner. bend: angle from one to the next."""
        for i, (wide, long) in enumerate(parts):
            count[0] += 1
            bone = f"{parent.split('_')[0]}_spike_{count[0]}"
            s.bone(bone, parent, at, turn)
            s.box(bone, (-wide / 2, -long, -wide / 2), (wide, long, wide), stuff(name, level + .18 * i), rows(-1, -1, name, level - .3))
            parent, at, turn = bone, (0, .3 - long, 0), (0, 0, bend) if isinstance(bend, (int, float)) else bend

    def blade(parent, at, turn, *parts, bend=0, level=.5):
        """A flat plate that rises to a point, along z. parts: width and length of each part. The last one is of horn."""
        for i, (wide, long) in enumerate(parts):
            count[0] += 1
            bone = f"{parent.split('_')[0]}_blade_{count[0]}"
            last = i == len(parts) - 1
            s.bone(bone, parent, at, turn)
            s.box(bone, (-.75 + .25 * last, -long, -wide / 2), (1.5 - .5 * last, long, wide), stuff("cream" if last else "scarlet", .6 if last else level + .14 * i, .5),
                  lambda p, last=last: tone("garnet", .3) if not last and p.side and p.x in (0, p.w - 1) and p.w > 3 else None)
            parent, at, turn = bone, (0, .3 - long, 0), (-6, 0, bend)

    def lock(parent, at, size, turn, level=.6):
        """A lock of the mane, that hangs from its middle."""
        count[0] += 1
        bone = f"{parent.split('_')[0]}_lock_{count[0]}"
        s.bone(bone, parent, at, turn)
        s.box(bone, (-size[0] / 2, 0, -size[2] / 2), size, hair(level))

    sides = ("left", 1), ("right", -1)

    # The mane, over the top and the back of the head: the mask leaves the mouth free.
    s.box("helmet_head", (-4.75, -9, -4), (9.5, 7, 9), hair(.55))
    for i, (x, z, lean, turn) in enumerate(((0, -2.6, -28, 0), (-2, -1.6, -34, -12), (2, -1.6, -34, 12), (0, .4, -48, 0), (-3, .6, -46, -22), (3, .6, -46, 22), (-1.4, 2.6, -66, -8), (1.4, 2.6, -66, 8))):
        lock("helmet_head", (x, -8.6, z), (2.5, 3.5, 1.5), (180 + lean, 0, -turn), .7 - .1 * (i % 3))
    for x in (-3.4, -1.1, 1.2, 3.5):
        lock("helmet_head", (x, -4, 4.7), (2.5, 8 - abs(x) * .4 // .5 * .5, 1.5), (9, 0, -x * 2), .5 + .06 * (x % 2))
    for _, x in sides:
        lock("helmet_head", (5.3 * x, -7.6, -3), (2, 8, 2), (-5, 0, -9 * x), .8)
        lock("helmet_head", (5.5 * x, -7.8, -.8), (2, 9.5, 2.5), (0, 0, -14 * x), .62)
        lock("helmet_head", (5.2 * x, -7.8, 1.6), (2, 9.5, 2.5), (5, 0, -11 * x), .72)
        lock("helmet_head", (4.8 * x, -7, 3.6), (2, 9, 2), (9, 0, -8 * x), .58)
    # The mask: brow, cheeks and muzzle of the beast.
    socket = lambda p: tone("night", 0) if p.y in (5, 6) and (3 <= p.x <= 6 or p.w - 7 <= p.x <= p.w - 4) else None
    s.box("helmet_head", (-4.5, -7.5, -5.25), (9, 4.5, 1), scales(level=.5, wide=5), on("front", socket))
    s.box("helmet_head", (-5.25, -8.75, -5.75), (10.5, 2, 3), scales(level=.62, wide=5), rows(-1, -1, "gold", .4))
    s.bone("helmet_muzzle", "helmet_head", (0, -6.75, -5), (12, 0, 0))
    s.box("helmet_muzzle", (-1.75, -.25, -2.5), (3.5, 3, 3), scales(level=.68, wide=3), on("front", patch(1, 2, 1, 3, "night", 0), patch(5, 2, 5, 3, "night", 0)))
    s.box("helmet_muzzle", (-1.25, -.75, -1.75), (2.5, 1, 2.5), stuff("scarlet", .9))
    for side, x in sides:
        s.box("helmet_head", (4.5 if x > 0 else -5.5, -6.5, -5), (1, 4.5, 3.5), scales(level=.4))
        spike("helmet_muzzle", (1.4 * x, 2.4, -2), (180, 0, 0), (1, 1.5), (.5, 1))
        spike("helmet_head", (3.6 * x, -3.2, -4.9), (180, 0, 6 * x), (1, 1.5), (.5, 1))
        # Two horns that sweep backwards, and spurs along the jaw.
        spike("helmet_head", (3.4 * x, -8.3, -4.2), (-34, 0, 24 * x), (2, 2.5), (1.5, 2.5), (1, 2), bend=(-20, 0, 6 * x), level=.45)
        spike("helmet_head", (1.2 * x, -8.4, -5), (-14, 0, 8 * x), (1, 1.5), (.5, 1), name="scarlet")
        spike("helmet_head", (5.4 * x, -5, -4.4), (-30, 0, 62 * x), (1.5, 1.5), (1, 1.5), (.5, 1), name="scarlet", bend=(-10, 0, 0))
    s.bone("helmet_glow", "helmet_head")
    for x in (-2.9, 1.4):
        s.box("helmet_glow", (x, -5, -5.35), (1.5, .5, .5), stuff("amber", .7, rim=0))

    # Black cloth crossed on the torso, under the carved plate.
    lamellar = lambda p: tone("charcoal", .75 + p.noise) if p.side and p.y > 11 and p.y % 4 == 0 and p.x % 3 else None
    s.body("chest", (-5, -.25, -3), (10, 11.5, 6), cloth(.45), lamellar)
    s.body("chest", (-4.5, .25, -4), (9, 5, 1.5), stuff("scarlet"), on("front", curls), rows(-1, -1, "garnet", .1))
    for side, x in sides:
        name = f"chest_plate_{side}"
        s.bone(name, "chest_body", (2.4 * x, 4.6, -3.5), (-10, 0, 20 * x))
        s.box(name, (-2, 0, -.5), (4, 2, 1), stuff("scarlet", .6), rows(-1, -1, "garnet", 0))
        # The lapels go up around the neck.
        name = f"chest_collar_{side}"
        s.bone(name, "chest_body", (4 * x, .4, -.5), (0, 0, 14 * x))
        s.box(name, (-.75, -2, -3), (1.5, 2.5, 6), scales(level=.4), rows(0, 0, "gold", .5))
    # The back of the beast: red plates, a line of spines, and some of its mane over the shoulders.
    s.body("chest", (-4, 0, 2.5), (8, 8, 1.5), scales(level=.42, wide=5, high=5), rows(-1, -1, "garnet", 0))
    for i, y in enumerate((2.4, 4.8, 7.2)):
        spike("chest_body", (0, y, 3.6), (-118, 0, 0), (2 - .5 * (i // 2), 1.5), (1, 1.5 - .5 * (i // 2)), bend=(16, 0, 0))
    for x in (-3.2, -1.1, 1.1, 3.2):
        lock("chest_body", (x, -.6, 3.6), (2.5, 4 - abs(x) // 2, 1.5), (12, 0, -x * 4), .6)

    s.both("chest", "arm", (-1.5, -2.5, -2.5), (5, 8, 5), cloth(.35))
    # Dark scales on the forearm, that end in a point over the hand.
    s.both("chest", "arm", (-1.5, 5, -2.75), (5.5, 4, 5.5), scales("charcoal", .5), rows(0, 0, "cream", .5), rows(-1, -1, "garnet", .6))
    s.both("chest", "arm", (3, 5.5, -1.75), (1.5, 3, 3.5), scales(level=.5), rows(-1, -1, "garnet", 0))
    # The shoulders: two shells, the claws come out from under them.
    s.both("chest", "arm", (-1.5, -4, -3.5), (5.5, 3, 7), scales(level=.62, wide=5), rows(-1, -1, "garnet", 0))
    s.both("chest", "arm", (.5, -1.5, -3.25), (4.5, 3, 6.5), scales(level=.46, wide=5), rows(-1, -1, "cream", .5))
    s.both("chest", "arm", (1.5, 1, -3), (3, 2.5, 6), scales(level=.34, wide=5), rows(-1, -1, "cream", .4))
    for side, x in sides:
        arm = f"chest_{side}_arm"
        # Three plates that rise from under the shell, the highest one outside.
        blade(arm, (1.2 * x, -3.4, .4), (-8, 0, 22 * x), (4, 1.5), (3, 1.5), (1.5, 1.5), bend=-10 * x, level=.4)
        blade(arm, (3.4 * x, -3.2, 0), (0, 0, 40 * x), (6, 2.5), (4.5, 2), (3, 1.5), (1.5, 2), bend=-13 * x)
        blade(arm, (4.6 * x, -.6, 0), (4, 0, 62 * x), (5, 1.5), (3.5, 1.5), (1.5, 1.5), bend=-14 * x, level=.4)
        spike(arm, (3.9 * x, 4.8, 0), (0, 0, 28 * x), (2, 1.5), (1, 1.5), bend=(0, 0, -10 * x))

    # A rope around the waist, its knot, its loops, and the tassels that swing with the legs.
    s.body("belt", (-5.25, 9, -3.25), (10.5, 2, 6.5), braid())
    s.body("belt", (-5.5, 10.5, -3.5), (11, 1.5, 7), braid(.45))
    s.body("belt", (-1.5, 8.5, -4.75), (3, 3.5, 1.5), braid(.7))
    for side, x in sides:
        name = f"belt_loop_{side}"
        s.bone(name, "belt_body", (1 * x, 9.8, -4.1), (0, 0, -52 * x))
        s.box(name, (-.75, 0, -.5), (1.5, 3.5, 1), braid(.6))
        hung = s.hanging("belt", "front", side)
        name = f"belt_tassel_{side}"
        s.bone(name, hung, (-1 * x, -.6, -3.9), (-3, 0, -5 * x))
        s.box(name, (-.5, 0, -.5), (1, 4 + (x > 0), 1), braid(.6))
        s.box(name, (-.75, 4 + (x > 0), -.75), (1.5, 1, 1.5), stuff("scarlet", .5))
        s.box(name, (-.75, 5 + (x > 0), -.75), (1.5, 2.5, 1.5), hair(.55))
    # A cage of fireflies on the left hip, and a claw on the right one.
    hung = s.hanging("belt", "front", "left")
    s.box(hung, (1.9, -.5, -4.5), (2, .5, 2), stuff("gold", .6))
    s.box(hung, (2.15, 0, -4.25), (1.5, 2, 1.5), stuff("firefly", .75, rim=0), lambda p: tone("gold", .3) if p.side and p.x in (0, p.w - 1) and p.y % 2 else None)
    spike(s.hanging("belt", "front", "right"), (-2.6, -.6, -3.9), (176, 0, 4), (1.5, 1.5), (1, 1.5), (.5, 1), name="talon", bend=(0, 0, 12))

    # Wide trousers, black then red towards the knee, under scales on the hips.
    s.body("leggings", (-4.5, 9.5, -2.5), (9, 3, 5), cloth(.4))
    s.both("leggings", "leg", (-2.3, 0, -2.5), (5, 10, 5), cloth(.38, 8))
    s.both("leggings", "leg", (-2.25, 1.5, -3), (5.5, 6.5, 6), cloth(.42, 6), rows(-1, -1, "garnet", 0))
    s.both("leggings", "leg", (2, -1, -3.25), (2, 4, 6.5), scales(level=.58, wide=5), rows(-1, -1, "cream", .45))
    s.both("leggings", "leg", (2.25, 2.5, -2.75), (1.5, 3, 5.5), scales(level=.44, wide=5), rows(-1, -1, "cream", .35))
    for side, x in sides:
        for y, z in ((.4, -1.6), (.8, 1.6), (3.4, 0)):
            spike(f"leggings_{side}_leg", (3.4 * x, y, z), (0, 0, 58 * x), (1.5, 1.5), (1, 1.5), name="scarlet", bend=(0, 0, -16 * x))

    # Greaves of scales, a spur at the knee, and claws for toes.
    s.both("boots", "leg", (-2.35, 6.5, -2.9), (5.5, 6, 6), scales(level=.4), rows(-1, -1, "talon", 0))
    s.both("boots", "leg", (-1.75, 6, -3.5), (4, 4.5, 1.5), scales(level=.62), rows(-1, -1, "cream", .4))
    s.both("boots", "leg", (-2, 10, -4.25), (5, 2.5, 2.5), scales(level=.55), rows(-1, -1, "talon", 0))
    for side, x in sides:
        leg = f"boots_{side}_leg"
        spike(leg, (.25 * x, 6.8, -3), (16, 0, 0), (2, 1.5), (1, 1.5), name="scarlet", bend=(-14, 0, 0))
        spike(leg, (2.4 * x, 7.6, .4), (-24, 0, 34 * x), (1.5, 1.5), (1, 1.5), bend=(0, 0, -14 * x))
        for i in range(3):
            spike(leg, ((.5 + (i - 1) * 1.6) * x, 11.4, -3.9), (100, 0, 8 * (i - 1) * x), (1.5, 1), (1, 1.5), name="talon", bend=(14, 0, 0), level=.35)
    return s


# A letter for each tone, then 16 rows of 16 for each piece: helmet, chestplate, belt, leggings, boots.
KEY = {
    "x": ("night", 0), "n": ("night", .5), "N": ("night", 1), "r": ("scarlet", .0), "R": ("scarlet", .5), "S": ("scarlet", 1), "q": ("garnet", .1),
    "m": ("mane", .1), "M": ("mane", .55), "W": ("mane", 1), "c": ("cream", .1), "C": ("cream", .6), "D": ("cream", 1), "g": ("gold", .5), "a": ("amber", .7),
    "f": ("firefly", .6), "F": ("firefly", 1), "t": ("talon", .2), "T": ("talon", .9), "k": ("charcoal", .5),
}
ICONS = {
    "helmet": """
.c............c.
.cCc..mWMm..cCc.
.cDCcmWWMWmcCDc.
..cDCrrWMrrCDc..
..mcCSSrrSSCcm..
.mMqSSRSSRSSqMm.
.mWrRRRSSRRRrWm.
.mWrxxaSSaxxrWm.
.mMrRxxSSxxRrMm.
.mWqRRRSSRRRqWm.
.mWmqRqrrqRqmWm.
.mMmCqxqqxqCmMm.
.mWm.cCqqCc.mWm.
.mMm..c..c..mMm.
..m..........m..
................
""",
    "chestplate": """
.r....q..q....r.
rSr..qRqqRq..rSr
rSRrqRnnnnRqrRSr
qRSRrSSqqSSrRSRq
.qRRrSrRRrSrRRq.
qCRRSrSrrSrSRRCq
cCqrSrRrrRrSrqCc
.cxrRSSqqSSRrxc.
.xnxqRRqqRRqxnx.
.xnxxqqnnqqxxnx.
.xkx.xnNNnx.xkx.
.qkq.xkkkkx.qkq.
.qkq.xnNNnx.qkq.
..q..xkkkkx..q..
.....xnnnnx.....
......xxxx......
""",
    "belt": """
................
................
................
.cccccccccccccc.
cCDcCDcCDcCDcCDc
cDcCDcCDCcCDcCDc
cCCcCcCDDCcCCcCc
.ccccqCDDCqccccc
...cCDcCCcDCcgg.
..cCc.cCcC.cgFfg
..cc..cCcC..gfFg
......qRqR...gg.
......cDcC......
......mWmW......
......mMmM......
.......m.m......
""",
    "leggings": """
................
...xxxxxxxxxx...
.rqnnnnnnnnnnqr.
rSRqnNnxxnNnqRSr
qRSRqnnxxnnqRSRq
rRRqnNnxxnNnqRRr
.cCxnnNxxNnnxCc.
..cxNnnxxnnNxc..
..xnnNnxxnNnnx..
..xnNnnxxnnNnx..
..xqnnqxxqnnqx..
..xqRnqxxqnRqx..
..xqRqRxxRqRqx..
...xqqx..xqqx...
................
................
""",
    "boots": """
................
...q......q.....
..qSq....qSq....
..rSRq...rSRq...
.qRSRrq.qRSRrq..
.rRSRRr.rRSRRr..
.qSRSrq.qSRSrq..
.rRSRRr.rRSRRr..
.qSRSrq.qSRSrq..
.rCDCRr.rCDCRr..
.qRSRrq.qRSRrq..
rSSRRRrrSSRRRr..
rRSSRRqrRSSRRq..
TqTqTqtTqTqTqt..
TtTtTt.TtTtTt...
.t.t.t..t.t.t...
""",
}

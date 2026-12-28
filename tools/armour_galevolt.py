"""Made from a Galevolt: its pale scales that rise to a point, a purple mask at the belt, braids of the same colour. See make_trade_armours.py."""
from trade_armour import CUT, Set, on, patch, rows, stuff, tone


def scales(level=.5, wide=4, high=4, name="galvan"):
    """Pointed scales over one another: a ridge in the middle of each one, dark around it."""
    def paint(p):
        if not p.side:
            return tone(name, level + .12 + p.noise)
        row = p.y // high
        x, y = (p.x + row % 2 * (wide // 2)) % wide, p.y % high
        gap = y >= high - 2 and x in (0, wide - 1) or y == high - 1 and x != wide // 2
        return tone(name, level + p.noise + (-.42 if gap else .26 if x == wide // 2 else .04 * (high - y)))
    return paint


def flushed(rows_=2, level=.55):
    """The ends of what grew the longest are pink, unevenly."""
    return lambda p: tone("flush", level + p.noise - .1 * p.low) if p.side and p.low < rows_ + (p.x * 7 % 3 == 0) else None


def mail(level=.32):
    """Dark steel, with whirls in relief."""
    def paint(p):
        line = (p.x * p.x + p.y * 3) % 11 in (0, 1) or (p.x + 2 * p.y) % 13 == 0
        return tone("steel" if line else "charcoal", (.12 if line else level) + p.noise)
    return paint


def net(p):
    """Scales sewn on a net: diamonds, and what is behind them."""
    if not p.side:
        return tone("galvan", .2 + p.noise)
    a, b = (p.x + p.y) % 4, (p.x - p.y) % 4
    if p.low < 1 + (p.x * 5 % 4 > 1) * 2 - (p.x % 4 == 0):
        return CUT
    if p.low < 4:
        return tone("flush", .4 + p.noise)
    return tone("galvan", .28 + p.noise + (.45 if a == 0 or b == 0 else 0)) if a == 0 or b == 0 or a == b else tone("night", .1 + p.noise)


def braid(level=.55):
    """Purple scales one after the other along a cord."""
    def paint(p):
        y = p.y % 4
        return tone("amethyst", level + p.noise + (-.45 if y == 3 else .3 if y == 0 else .05) - (.12 if p.side and p.edge and p.w > 2 else 0))
    return paint


def build():
    s = Set("galevolt")
    count = [0]

    def horn(parent, at, turn, *parts, bend=(0, 0, 0), flat=0, level=.45, name="galvan"):
        """Grows upwards from its middle, thinner and thinner, pink at its end. parts: width and length of each part. flat: depth of a plate, along z it is wide."""
        for i, (wide, long) in enumerate(parts):
            count[0] += 1
            bone = f"{parent.split('_')[0]}_horn_{count[0]}"
            last = i == len(parts) - 1
            thick = max(.5, flat - .5 * last) if flat else wide
            s.bone(bone, parent, at, turn)
            s.box(bone, (-thick / 2, -long, -wide / 2), (thick, long, wide), stuff("flush" if last and name == "galvan" else name, level + (.2 if last else .1 * i), .35),
                  lambda p, last=last: tone(name, .12 + p.noise) if not last and p.side and (p.low == 0 or p.w > 3 and p.x in (0, p.w - 1)) else None)
            parent, at, turn = bone, (0, .35 - long, 0), bend

    def cord(parent, at, turn, lengths, wide=1, end=True):
        """A purple braid that hangs, a stone at its end."""
        count[0] += 1
        bone = f"{parent.split('_')[0]}_cord_{count[0]}"
        s.bone(bone, parent, at, turn)
        y = 0
        s.box(bone, (-wide / 2, 0, -wide / 2), (wide, lengths, wide), braid())
        if end:
            s.box(bone, (-wide / 2 - .25, lengths - .25, -wide / 2 - .25), (wide + .5, 1, wide + .5), stuff("steel", .4))
            s.box(bone, (-wide / 2, lengths + .75, -wide / 2), (wide, 1.5, wide), stuff("amethyst", .75))
            s.box(bone, (-.25, lengths + 2.25, -.25), (.5, 1, .5), stuff("amethyst", 1))
        return bone

    sides = ("left", 1), ("right", -1)

    # The helmet: a crown of scales, open on the face.
    s.box("helmet_head", (-4.75, -8.75, -4.75), (9.5, 3, 9.5), scales(.5, 4, 4))
    s.box("helmet_head", (-4.75, -5.75, -1), (9.5, 4.5, 6), scales(.42, 4, 4), lambda p: CUT if p.face in ("front", "top") else None)
    s.box("helmet_head", (-1, -9.25, -5.25), (2, 1.5, 9.5), scales(.68, 4, 5), rows(-1, -1, "flush", .4))
    # The brow comes down between the eyes, like the beak of the beast.
    s.bone("helmet_brow", "helmet_head", (0, -7.4, -4.8), (-14, 0, 0))
    s.box("helmet_brow", (-1.25, 0, -.75), (2.5, 2.5, 1), scales(.65, 5, 5), flushed(1))
    s.box("helmet_brow", (-.5, 2.25, -.75), (1, 1.5, 1), stuff("flush", .6))
    for side, x in sides:
        name = f"helmet_brow_{side}"
        s.bone(name, "helmet_head", (.6 * x, -5.4, -5), (0, 0, -20 * x))
        s.box(name, (0 if x > 0 else -4.5, -1.5, -.5), (4.5, 1.5, 1), scales(.6, 4, 3), rows(-1, -1, "galvan", 0))
        # Guards along the cheeks, that end in a point under the jaw.
        s.box("helmet_head", (4.5 if x > 0 else -5.5, -6, -4.75), (1, 4, 4.5), scales(.48, 4, 4))
        name = f"helmet_cheek_{side}"
        s.bone(name, "helmet_head", (4.9 * x, -3, -3), (-24, 0, 6 * x))
        s.box(name, (-.5, 0, -1.25), (1, 2.5, 2.5), scales(.55, 5, 5))
        s.box(name, (-.5, 2.25, -.75), (1, 1.5, 1.5), stuff("flush", .55))
        # Fins behind the temples.
        for y, z, lean, out, parts in ((-6.6, -1.4, -58, 26, ((2.5, 2), (2, 1.5), (1, 1.5))), (-4.8, -.6, -76, 30, ((2.5, 2), (2, 1.5), (1, 1.5))), (-3, .4, -96, 26, ((2, 1.5), (1, 1.5)))):
            horn("helmet_head", (5 * x, y, z), (lean, 0, out * x), *parts, flat=1, bend=(-9, 0, 0))
    # Two great horns, the left one higher.
    horn("helmet_head", (2.7, -8.3, -2.2), (-8, 0, 20), (2.5, 2.5), (2, 2.5), (2, 2.5), (1.5, 2), (1, 2), (.5, 1.5), bend=(-5, 0, -8))
    horn("helmet_head", (-2.7, -8.3, -2.2), (-8, 0, -20), (2.5, 2), (2, 2), (1.5, 2), (1, 2), (.5, 1), bend=(-5, 0, 9))
    for i, z in enumerate((-3.6, -.6, 2.2)):
        horn("helmet_head", (0, -9, z), (-34 - 12 * i, 0, 0), (1.5, 1.5), (1, 1.5), bend=(-10, 0, 0))
    cord("helmet_head", (3.2, -2.4, 5), (10, 0, -4), 6)

    # Dark mail, under plates that go down to a point.
    s.body("chest", (-5, -.25, -3), (10, 11.5, 6), mail())
    s.body("chest", (-4.5, 0, -3.75), (9, 3, 1.5), scales(.5, 5, 6))
    for side, x in sides:
        name = f"chest_plate_{side}"
        s.bone(name, "chest_body", (2.3 * x, 1.2, -3.7), (-7, 0, 13 * x))
        s.box(name, (-2.25, 0, -.75), (4.5, 4, 1.5), scales(.62, 9, 8), rows(-1, -1, "flush", .45))
        s.box(name, (-1.25, 3.75, -.5), (2.5, 1.5, 1), scales(.5, 5, 5), flushed(1))
        # Ribs that slant towards the belt.
        for i, y in enumerate((5.4, 7.4)):
            name = f"chest_rib_{side}_{i}"
            s.bone(name, "chest_body", (.2 * x, y, -3.3), (0, 0, -16 * x))
            s.box(name, (0 if x > 0 else -4.5, 0, -.5 + .1 * i), (4.5, 1.5, 1), scales(.5 - .06 * i, 5, 4), rows(-1, -1, "galvan", 0))
        name = f"chest_collar_{side}"
        s.bone(name, "chest_body", (4 * x, .5, -.4), (0, 0, 18 * x))
        s.box(name, (-.5, -2.5, -3), (1, 3, 6), scales(.45, 4, 4), rows(0, 0, "steel", .5))
    s.body("chest", (-1, 5, -4), (2, 4, 1), scales(.68, 4, 4), flushed(1))
    s.body("chest", (-4.25, 0, 2.5), (8.5, 9, 1.5), scales(.45, 6, 6), rows(-1, -1, "flush", .3))
    for i, y in enumerate((1.6, 4, 6.4)):
        horn("chest_body", (0, y, 3.6), (-122, 0, 0), (2, 1.5), (1, 1.5), bend=(12, 0, 0))
        for _, x in sides:
            horn("chest_body", (2.7 * x, y + .8, 3.6), (-128, 0, 0), (1.5, 1.5), (1, 1), bend=(10, 0, 0))
    # A braid around the neck, then over the left shoulder.
    s.bone("chest_braid", "chest_body", (1.2, 1.4, -4.6), (0, 0, 66))
    s.box("chest_braid", (-.75, -4.5, -.25), (1.5, 4.5, 1), braid(.6))
    s.body("chest", (-3.5, -.75, -3.5), (7, 1.5, 1), lambda p: tone("amethyst", .55 + p.noise + (-.4 if p.x % 4 == 3 else .25 if p.x % 4 == 0 else 0)))

    s.both("chest", "arm", (-1.5, -2.5, -2.5), (5, 9, 5), mail(.3))
    s.both("chest", "arm", (-1.5, -4, -3.5), (5.5, 3, 7), scales(.6, 5, 5))
    s.both("chest", "arm", (.5, -1.5, -3.25), (4.5, 3, 6.5), scales(.48, 5, 5), rows(-1, -1, "flush", .4))
    s.both("chest", "arm", (1.5, 1, -3), (3, 2.5, 6), scales(.38, 5, 5), rows(-1, -1, "flush", .35))
    # The forearm: a shell that opens towards the elbow, and claws on the hand.
    s.both("chest", "arm", (-1.75, 4.5, -2.75), (5.5, 4.5, 5.5), scales(.45, 5, 5), rows(-1, -1, "galvan", .05))
    s.both("chest", "arm", (2.75, 4, -2.25), (1.5, 5, 4.5), scales(.6, 5, 5), rows(0, 0, "flush", .6))
    for side, x in sides:
        arm = f"chest_{side}_arm"
        # Thorns that rise from the shoulder, the highest one in the middle, then one lower down that points outwards.
        horn(arm, (1 * x, -3.6, -1.6), (18, 0, 16 * x), (3, 1.5), (2, 1.5), (1, 1.5), flat=1.5, bend=(4, 0, -6 * x))
        horn(arm, (2 * x, -3.6, .2), (0, 0, 24 * x), (4.5, 2.5), (3.5, 2), (2.5, 2), (1, 2), flat=1.5, bend=(-3, 0, -9 * x))
        horn(arm, (1.2 * x, -3.6, 2), (-22, 0, 16 * x), (3, 1.5), (2, 1.5), (1, 1.5), flat=1.5, bend=(-4, 0, -6 * x))
        horn(arm, (4.2 * x, -1.8, 0), (0, 0, 58 * x), (4.5, 2), (3, 1.5), (1.5, 1.5), flat=1.5, bend=(0, 0, -14 * x))
        horn(arm, (4 * x, 1, 0), (0, 0, 66 * x), (3.5, 1.5), (2, 1.5), flat=1, bend=(0, 0, -14 * x))
        horn(arm, (3.7 * x, 4.6, 1), (-26, 0, 26 * x), (2.5, 1.5), (2, 1.5), (1, 1.5), flat=1, bend=(-8, 0, -8 * x))
        for z in (-1.6, 0, 1.6):
            horn(arm, (3 * x, 8.6, z), (180, 0, 6 * x), (1, 1), (.5, 1))

    # The belt: a purple mask that laughs, between dark straps.
    s.body("belt", (-5.25, 9, -3.25), (10.5, 2, 6.5), mail(.2), rows(0, 0, "steel", .3), rows(-1, -1, "steel", .1))
    for side, x in sides:
        s.box("belt_body", (3.25 if x > 0 else -5.75, 8.5, -3.75), (2.5, 3, 7.5), scales(.5, 5, 6), rows(-1, -1, "flush", .4))
        horn("belt_body", (5.4 * x, 9.6, -.8), (0, 0, 74 * x), (3, 1.5), (1.5, 1.5), flat=1, bend=(0, 0, -20 * x))
    s.bone("belt_mask", "belt_body", (0, 7.75, -3.9), (6, 0, 0))
    face = ("nnnnnnnnnn", "nlldnndlln", "lllldd llll".replace(" ", ""), "dkkeddekkd", "lkeelleekl", "lldlnnlddl", "ndlkllkldn", "nkwkwkwkwn", ".dkwkwkwd.", "..dlnnld..")
    mask = {"n": ("amethyst", .5), "l": ("amethyst", .85), "d": ("amethyst", .15), "k": ("night", 0), "e": ("arc", .6), "w": ("bone", .8)}

    def features(p):
        letter = face[min(p.y, 9)][min(p.x, 9)]
        return CUT if letter == "." else tone(mask[letter][0], mask[letter][1] + p.noise * .7)

    s.box("belt_mask", (-2.5, -.5, -1.5), (5, 5, 2), stuff("amethyst", .4), on("front", features), lambda p: CUT if p.face == "bottom" else None)
    s.box("belt_mask", (-.5, 1.5, -2.25), (1, 1.5, 1), stuff("amethyst", .8))
    for side, x in sides:
        name = f"belt_brow_{side}"
        s.bone(name, "belt_mask", (.2 * x, 1.1, -1.7), (0, 0, -24 * x))
        s.box(name, (0 if x > 0 else -2.5, -.5, -.5), (2.5, 1, .5), stuff("amethyst", .95))
        horn("belt_mask", (1.9 * x, -.2, -.6), (-8, 0, 28 * x), (1.5, 1.5), (1, 1.5), (.5, 1), name="amethyst", bend=(0, 0, -16 * x), level=.55)
        horn("belt_mask", (2.4 * x, 2.6, -.6), (0, 0, 76 * x), (1.5, 1), (1, 1.5), name="amethyst", bend=(0, 0, -18 * x), level=.5)
    horn("belt_mask", (0, -.2, -.8), (0, 0, 0), (1, 1), (.5, 1), name="amethyst", level=.6)
    # Long braids on both hips and behind, that swing with the legs.
    cord(s.hanging("belt", "front", "left"), (3.3, -1, -3.6), (-3, 0, -4), 8)
    cord(s.hanging("belt", "back", "left"), (2.6, -1, 3.9), (4, 0, -3), 10)
    cord(s.hanging("belt", "back", "right"), (-2.6, -1, 3.9), (4, 0, 3), 9)
    cord(s.hanging("belt", "back", "right"), (-3.6, -1, 2.6), (3, 0, 6), 7)

    # A skirt of scales on a net, open in front of each leg, over dark trousers.
    s.body("leggings", (-4.5, 9.5, -2.5), (9, 3, 5), mail(.25))
    s.both("leggings", "leg", (-2.3, 0, -2.5), (5, 10, 5), mail(.25))
    for side, x in sides:
        for end, z in (("front", -3.25), ("back", 2.25)):
            hung = s.hanging("leggings", end, side)
            name = f"leggings_skirt_{end}_{side}"
            s.bone(name, hung, (.3 * x, -1.6, z + .5), (-7 if end == "front" else 7, 0, -4 * x))
            s.box(name, (-2.25, 0, -.5), (5, 8.5, 1), net, lambda p: CUT if p.face in ("top", "bottom") else None)
    s.both("leggings", "leg", (2, -1.5, -3), (2, 9, 6), net, lambda p: CUT if p.face in ("top", "bottom") else None)
    s.both("leggings", "leg", (2.25, -1.75, -2.5), (2.5, 3.5, 5), scales(.55, 5, 5), rows(-1, -1, "flush", .4))

    # Greaves that rise to a point at the knee, and claws for toes.
    s.both("boots", "leg", (-2.35, 6, -2.9), (5.5, 6.5, 6), scales(.42, 5, 5), rows(-1, -1, "talon", 0))
    s.both("boots", "leg", (-1.75, 5.5, -3.5), (4, 5, 1.5), scales(.62, 8, 5), rows(0, 0, "flush", .6))
    s.both("boots", "leg", (-2, 10, -4.25), (5, 2.5, 2.5), scales(.52, 5, 3), rows(-1, -1, "talon", 0))
    for side, x in sides:
        leg = f"boots_{side}_leg"
        horn(leg, (.25 * x, 6, -3), (12, 0, 0), (2.5, 1.5), (1.5, 1.5), (1, 1), bend=(-12, 0, 0))
        horn(leg, (2.6 * x, 7, .6), (-18, 0, 24 * x), (2.5, 2), (2, 1.5), (1, 1.5), flat=1, bend=(-4, 0, -8 * x))
        horn(leg, (2.7 * x, 9.6, 1), (-26, 0, 30 * x), (2, 1.5), (1, 1.5), flat=1, bend=(-4, 0, -8 * x))
        for i in range(3):
            horn(leg, ((.5 + (i - 1) * 1.6) * x, 11.4, -3.9), (100, 0, 8 * (i - 1) * x), (1.5, 1), (1, 1), bend=(14, 0, 0))
    return s


# A letter for each tone, then 16 rows of 16 for each piece.
KEY = {
    "x": ("night", 0), "k": ("charcoal", .3), "K": ("charcoal", 1), "s": ("steel", .4), "g": ("galvan", 0), "G": ("galvan", .5), "Y": ("galvan", 1),
    "f": ("flush", .2), "F": ("flush", .8), "a": ("amethyst", .1), "A": ("amethyst", .55), "V": ("amethyst", 1), "e": ("arc", .8), "w": ("bone", .9),
}
ICONS = {
    "helmet": """
............F...
..F........fF...
..Ff.......GF...
..fG......gYf...
..gYg.....gYg...
...GYg...gGYg...
.F.gGYgggGYGg.F.
.FfgGYYGGYYGgfF.
.fGGYGYYYYGYGGf.
.gGYgGYggYGgYGg.
.fGgxxgFFgxxgGf.
.FGGxxxffxxxGGF.
.fgGgxxxxxxgGgV.
..gYg......gYgA.
..fFg......gFfV.
...f........f.a.
""",
    "chestplate": """
F...f......f...F
Ff..gGkkkkGg..fF
fGf.gGYkkYGg.fGf
gYGgkVAVAVAkgGYg
GYYGgGYYYYVAGYYG
gGYGgYYGGYYgVYGg
fGGgGYYGGYYGgAGf
.fg.gFfGGfFg.gf.
.kKg.gGYYGg.gKk.
.gGg.kgGGgk.gGg.
.GYg.gGffGg.gYG.
.GYG.kgGGgk.GYG.
.gGg.kKffKk.gGg.
.fFf.kkKKkk.fFf.
..f...kkkk...f..
................
""",
    "belt": """
................
....V......V....
....A.a..a.A....
....VAaVVaAV....
ssskAVVAAVVAksss
kGYgVaaVVaaVgYGk
gYGgAeeAAeeAgGYg
fFfkVaAVVAaVkfFf
.fskAAxaaxAAksf.
...aAwxwxwxAa...
..V.aAwxwxAa.V..
..A..aVAAVa..A..
..V...aAAa...V..
..a....aa....a..
..V..........V..
................
""",
    "leggings": """
................
...kksskksskk...
..gGYGgkkgGYGg..
.fGYGYGkkGYGYGf.
.FgGxGxggxGxGgF.
.fGxGxGggGxGxGf.
.gxGxGxggxGxGxg.
.GGxGxGggGxGxGG.
.gxGxGxkkxGxGxg.
.fGfGfGkkGfGfGf.
.F.F.FkkkkF.F.F.
....kKkkkkKk....
....kkk..kkk....
....kKk..kKk....
....kkk..kkk....
................
""",
    "boots": """
................
..F.......F.....
..Ff......Ff....
.fGYg....fGYg...
F.gYGg..F.gYGg..
fGGYYG..fGGYYG..
.gGYGg...gGYGg..
.GYYGg...GYYGg..
F.gYGg..F.gYGg..
fGGYYG..fGGYYG..
.gGYGg...gGYGg..
.GYYYGg..GYYYGg.
gGYYGGG.gGYYGGG.
gGGYGgGggGGYGgGg
fFfFfkkkfFfFfkk.
.f.f.f...f.f.f..
""",
}

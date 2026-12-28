"""Builds the Galevolt: its geometry, its skin and the light of its charge. Needs Pillow and numpy.

Units are pixels of the model, x to the left of the creature, y down (ground at 24), z backwards. Angles in degrees.
Its wings are also its front legs: at rest they are folded, the knuckles on the ground. GalevoltPoses opens them.
Usage: python tools/make_galevolt.py [assets/wyverncraft folder] [file.bbmodel]
The second file is a project to look at it in Blockbench. What is changed there does not come back here.
"""
import json, math, sys, zlib
from pathlib import Path
import numpy as np
from PIL import Image
import make_bloodclaw as kit
from make_bloodclaw import BONES, BY, Bone, faces, hexa, smooth

SIZE = kit.SIZE = 512
SIDES = ((-1, "right"), (1, "left"))
FANS = 5


# ------------------------------------------------------------------ shapes
def count(prefix):
    return sum(b.name.startswith(prefix) for b in BONES)


def lump(parent, at, turn, w, h, d, material="scale", grow=0):
    """A mass that turns on its own, centred on its point."""
    n = count("mass_")
    # Never flush with a neighbour: two faces in one plane would flicker in the game.
    return Bone(f"mass_{n}", parent, at, turn).box(-w / 2, -h / 2, -d / 2, w, h, d, material, grow or .05 + .04 * (n % 4))


def plate(parent, at, turn, w, d, h=2, material="plate", point=True):
    """A grown plate of armour: its front goes under the one before it, its back is free, and often ends in a point."""
    n = count("plate_")
    b = Bone(f"plate_{n}", parent, at, turn).box(-w / 2, -h, 0, w, h, d, material, .04 + .04 * (n % 5))
    if point:
        b.mid(0, -h + .5, d - .3, max(2, w - 3), 1, 2, material, .1)
    return b


def spike(parent, at, turn, size, material="horn"):
    """Points up (-y), curved backwards."""
    n = f"spike_{count('spike_')}"
    b = Bone(n, parent, at, turn)
    if size >= 6:
        b.box(-1.5, -size * .5, -2, 3, math.ceil(size * .5) + 1, 4, material)
        t = Bone(n + "_t", n, (0, -size * .5 + .5, 0), (-18, 0, 0)).box(-1, -3, -1.5, 2, 3, 3, material)
        Bone(n + "_u", t.name, (0, -2.6, 0), (-16, 0, 0)).box(-.5, -3, -1, 1, 3, 2, material)
    elif size >= 3:
        b.box(-1, -2, -1.5, 2, 3, 3, material)
        Bone(n + "_t", n, (0, -1.7, 0), (-20, 0, 0)).box(-.5, 1 - size, -.8, 1, size - 1, 2, material)
    else:
        b.box(-.5, -2, -1, 1, 3, 2, material)
    return b


def quill(parent, at, turn, long, w=3, h=1, end="quill_tip"):
    """A long scale that stands off the skin. It points backwards (+z) and gets thinner towards its tip."""
    n = f"quill_{count('quill_')}"
    k, base, tip = count("quill_") % 4, math.ceil(long * .5), max(2, round(long * .3))
    # Never flush with a neighbour, see lump.
    b = Bone(n, parent, at, turn).box(-w / 2, -h / 2, 0, w, h, base, "quill", .03 * k)
    if w > 2:
        b.box(-w / 2 + .5, -h / 2 + .1, base - .4, w - 1, h, tip, end, .02)
        base += tip - 1
    b.box(-.5, -h / 2 + .2, base - .4, 1, max(1, h - 1), tip, end, .04)
    return b


def mane(on, z, rx, ry, cy, turns, lift, long, w=3, h=1, end="quill_pale"):
    """A row of quills around the top of a length of the body, at these degrees from its middle."""
    for i, a in enumerate(turns):
        r = math.radians(a)
        quill(on, (rx * math.sin(r), cy - ry * math.cos(r), z + .5 * (i % 2)), (lift + 5 * (i % 3 - 1), 0, a), long + (i * 5 % 3) - 1, w, h, end)


def feathered(bone, s, begin, end, step, half, long, w=3):
    """The edges of a blade that points outwards: scales that lie on each other and stand off on both sides."""
    steps = round((end - begin) / step)
    for k in range(steps):
        t = k / steps
        for edge in (-1, 1):
            quill(bone, (s * (begin + step * (k + .5 * (edge > 0))), -.3 * edge, edge * (half * (1 - .75 * t) - .6)), (0, s * (90 - edge * (25 - 6 * t)), 0), long * (1 - .45 * t), w if t < .6 else 2, 2 if t < .5 else 1)


def claw(parent, name, at, turn, long, thick=2):
    """Points forward (-z), its tip down."""
    b = Bone(name, parent, at, turn).box(-thick / 2, -thick / 2, -long * .5, thick, thick, math.ceil(long * .5) + 1, "claw")
    Bone(name + "_tip", name, (0, -.3, -long * .5 + .4), (24, 0, 0)).box(-thick / 2 + .5, -thick / 2 + .3, -long * .5, max(1, thick - 1), max(1, thick - 1), math.ceil(long * .5), "claw")
    return b


def crystals(name, parent, at, turn, pieces):
    """Fulgurite: hidden until it is charged."""
    f = Bone(name, parent, at, turn, hidden=True)
    for k, (x, z, lean, side, long, thick) in enumerate(pieces):
        Bone(f"{name}_{k}", name, (x, 0, z), (lean, k * 37 % 90, side)).box(-thick / 2, -long, -thick / 2, thick, long + 1, thick, "crystal", .02 * k)
    return f


# ------------------------------------------------------------------ directions of the wings at rest
def rotation(turn):
    x, y, z = (math.radians(a) for a in turn)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def angles(m):
    return [round(math.degrees(a), 4) for a in (math.atan2(m[2, 1], m[2, 2]), math.asin(-m[2, 0]), math.atan2(m[1, 0], m[0, 0]))]


def placed(name):
    """Where a bone is, and how it is turned."""
    turn, at = np.eye(3), np.zeros(3)
    if name:
        b = BY[name]
        turn, at = placed(b.parent)
        at = at + turn @ np.array(b.at, float)
        turn = turn @ rotation(b.turn)
    return turn, at


def frame(side, along, back):
    """Turned so that x goes along the bone, outwards, and z towards the back of its membrane."""
    x = np.array(along, float); x /= np.linalg.norm(x)
    z = np.array(back, float); z -= x * (x @ z); z /= np.linalg.norm(z)
    x = x * side
    return np.stack([x, np.cross(z, x), z], 1)


def aimed(name, parent, at, side, along, back):
    return Bone(name, parent, at, angles(placed(parent)[0].T @ frame(side, along, back)))


def out(bone, side, x, y, z, w, h, d, material, grow=0):
    """A box whose x goes outwards on both sides."""
    return bone.box(x if side > 0 else -x - w, y, z, w, h, d, material, grow)


# ------------------------------------------------------------------ the beast
def web(name, parent, s, x, y, long, deep):
    """The membrane behind a bone of the arm, in three strips that fold on each other like a fan of paper."""
    f = Bone(name, parent, (s * x, y, 2.4))
    out(f, s, 0, -.5, 0, long, 1, deep, f"web_{name[0]}0")
    f = Bone(name + "_mid", name, (0, .4, deep - .3), (175, 0, 0))
    out(f, s, .2, -.5, 0, long, 1, deep, f"web_{name[0]}1")
    out(Bone(name + "_end", f.name, (0, -.4, deep - .3), (-175, 0, 0)), s, 0, -.5, 0, long, 1, deep, f"web_{name[0]}2")


def wing(s, side):
    shoulder = np.array((s * 7.6, -4, -13.))
    turn, chest = placed("chest")
    top = chest + turn @ shoulder
    wrist = np.array((s * 15.5, 18.6, -32.))
    upper, fore = 21, 27
    # The elbow goes out and backwards.
    way = wrist - top; far = np.linalg.norm(way); way /= far
    along = (upper ** 2 + far ** 2 - fore ** 2) / (2 * far)
    pole = np.array((s * .4, -.1, .9)); pole -= way * (way @ pole); pole /= np.linalg.norm(pole)
    elbow = top + way * along + pole * math.sqrt(upper ** 2 - along ** 2)

    a = aimed(f"{side}_shoulder", "chest", tuple(shoulder), s, elbow - top, (s * -.1, .25, 1))
    out(a, s, -2, -4.5, -4.5, 13, 9, 9, "scale"); out(a, s, 9, -3.5, -3.5, 13, 7, 7, "scale")
    lump(a.name, (s * 4, -.5, -.5), (0, s * -8, s * 5), 13, 11, 11, "scale")                    # deltoid
    lump(a.name, (s * 12, .5, 1.8), (0, s * 6, 0), 12, 7, 8, "scale")
    # Long scales lie along the arm, towards the hand.
    for k in range(5):
        quill(a.name, (s * (3.6 * k), -5 + .35 * k, -2.6), (0, s * 84, s * 6), 7, 5, 2); quill(a.name, (s * (3.6 * k + 1.6), -4.9 + .35 * k, 1.6), (0, s * 74, s * 6), 7, 4, 2)
        quill(a.name, (s * (3.6 * k + 1), -2, -5.6 + .3 * k), (0, s * 96, s * 4), 7, 2, 4)
    web(f"{side}_web_upper", a.name, s, -4, .1, 27, 13)

    e = aimed(f"{side}_elbow", a.name, (s * upper, 0, 0), s, wrist - elbow, (s * -.9, -.35, .5))
    out(e, s, -3, -3.5, -3.5, 14, 7, 7, "scale"); out(e, s, 10, -3, -3, 18, 6, 6, "scale")
    lump(e.name, (s * 6, 0, .8), (0, s * 5, 0), 14, 8, 9, "scale"); lump(e.name, (s * -.5, -.4, 1.4), (0, s * 40, 0), 7, 7, 7, "plate")
    for k in range(7):
        quill(e.name, (s * (3.7 * k - 1), -4.1 + .12 * k, -2), (0, s * 86, s * 6), 7, 5, 2); quill(e.name, (s * (3.7 * k + 1), -3.9 + .12 * k, 1.7), (0, s * 72, s * 7), 6, 4, 1)
        quill(e.name, (s * (3.7 * k), -1, -4), (0, s * 98, s * 4), 6, 2, 4)
    spike(e.name, (s * -2, -2.4, 3), (-74, 0, s * -20), 6)
    web(f"{side}_web_fore", e.name, s, -4, .9, 26, 13)
    crystals(f"{side}_fulgurite_fore", e.name, (s * 12, -4, 0), (0, 0, 0), ((s * -4, 1, -20, s * -14, 5, 2), (s * -1, -1, -6, s * 8, 8, 3), (s * 3, 1, -24, s * 26, 6, 2), (s * 6, 0, 4, s * 12, 4, 2), (s * 8, 1.5, -30, s * 30, 5, 1)))

    w = aimed(f"{side}_wrist", e.name, (s * fore, 0, 0), s, (s * .2, -.66, .72), (s * -.12, .8, .7))
    out(w, s, -3.5, -3.5, -3.5, 8, 7, 7, "scale"); lump(w.name, (0, -.6, 0), (0, 45, 0), 7, 7, 7, "plate")
    # The blade: it stands apart from the wing, in front of it, and its root ends in a point as well.
    t = Bone(f"{side}_talon", w.name, (s * 6, -2.6, -4), (0, s * 17, s * -15))
    out(t, s, -5, -2, -4, 12, 4, 8, "plate"); out(t, s, 6, -2, -3.5, 13, 4, 7, "quill"); out(t, s, 18, -1.5, -3, 12, 3, 6, "quill")
    out(t, s, -10, -1.5, -3.2, 6, 3, 5, "plate"); out(t, s, -14, -1, -2.4, 5, 2, 3, "blade"); out(t, s, -16, -.5, -1.6, 3, 1, 1, "blade")
    p = Bone(f"{side}_talon_tip", t.name, (s * 29.6, 0, 0), (0, s * -7, 0))
    out(p, s, -.5, -1, -1.5, 7, 2, 3, "quill_tip"); out(p, s, 6, -.5, -1, 6, 1, 2, "quill_tip"); out(p, s, 11, -.5, -.5, 2, 1, 1, "blade")
    feathered(t.name, s, -5, 31, 4, 4.6, 8, 4)
    for k in range(9):   # the ridge along its middle, over and under
        for up in (-1, 1):
            quill(t.name, (s * (-5 + 4.1 * k), up * (1.9 - .09 * k), 0), (up * 7, s * 90, 0), 7 - .25 * k, 4 if k < 6 else 3)
    crystals(f"{side}_fulgurite_blade", t.name, (s * 17, -1.6, 0), (0, 0, 0), ((s * -4, 0, -12, s * 10, 5, 2), (0, .5, 10, s * 24, 7, 2), (s * 4, 0, -18, s * 34, 5, 2), (s * 9, 0, 6, s * 40, 4, 1)))
    out(w, s, 2, .4, .5, 11, 1, 6, f"web_{side[0]}0")
    # The membrane: long strips that slide over each other as they open. Folded, they are further out, above the ground.
    for k in range(FANS):
        long, deep = (45, 43, 41, 39, 37)[k], (13, 14, 15, 16, 15)[k]
        f = Bone(f"{side}_fan_{k}", w.name, (s * (7 + k), .7 + .32 * k, 0), (0, s * -(1 + 1.2 * k), 0))
        # Its end is cut in steps, longest along its rib.
        out(f, s, 2, -.5, 0, long - 9, 1, deep, f"fan_{side[0]}0"); out(f, s, long - 7.2, -.5, 0, 5, 1, deep - 5, f"fan_{side[0]}1"); out(f, s, long - 2.4, -.5, 0, 5, 1, deep - 10, f"fan_{side[0]}1")
        if k:
            out(f, s, 1, -.9, -.4, long - 8, 2, 1, "rib")
            continue
        # The finger in front goes further than the skin.
        out(f, s, -4, -1.6, -2.4, 24, 3, 4, "scale"); out(f, s, 19.5, -1.1, -1.9, 16, 2, 3, "quill"); out(f, s, 35, -.9, -1.4, 11, 2, 2, "quill_tip"); out(f, s, 45.5, -.5, -.9, 7, 1, 1, "quill_tip")
        for j in range(12):
            quill(f.name, (s * (3.5 * j - 3), -1.5 + .06 * j, -1), (4, s * 90, 0), 6, 4 if j < 8 else 3); quill(f.name, (s * (3.7 * j - 1), -.6, -2.2 + .1 * j), (0, s * 104, 0), 5, 2, 2)
    k = Bone(f"{side}_knuckle", w.name, (0, 0, 0), angles(placed(w.name)[0].T @ rotation((0, s * 10, 0))))
    k.box(-4, -3, -5, 8, 6, 9, "scale").box(-3.5, 2.4, -5.5, 7, 3, 9, "pad")
    plate(k.name, (0, -2.6, -4.6), (16, 0, 0), 8, 7, 2)
    for i, (x, yaw) in enumerate(((-3, 16), (0, 0), (3, -16))):
        claw(k.name, f"{side}_nail_{i}", (x, 2.6, -5), (8, yaw, 0), 6 + (i == 1), 2)


def leg(s, side):
    h = Bone(f"{side}_hip", "pelvis", (s * 6, 1, 1), (-34, 0, s * -4))
    h.box(-4, -3, -5, 8, 18, 10, "scale")
    lump(h.name, (s * 1.2, 4.5, .6), (6, 0, s * 4), 10, 15, 14, "scale"); lump(h.name, (s * .4, 9, 4), (10, 0, 0), 7, 10, 6, "scale")
    # Three rows of long scales hang over the thigh, and stand off at the bottom.
    for row, (z, first) in enumerate(((-4, -3), (.4, -4.4), (4.8, -2.4))):
        for k in range(5):
            quill(h.name, (s * (5.8 + .25 * k - .4 * abs(row - 1)), first + 3.4 * k, z), (-90, 0, s * (-13 - 2 * k)), 8 + (k > 3) * 2, 4, 2)
    k = Bone(f"{side}_knee", h.name, (0, 14.5, 0), (76, 0, 0))
    k.box(-3, -2, -3.5, 6, 17, 7, "scale"); lump(k.name, (0, 4, 2), (6, 0, 0), 7, 9, 7, "scale")
    lump(k.name, (0, -1, -3), (-16, 0, 0), 6, 6, 4, "scale")
    for i in (-1, 0, 1):   # points at the knee, towards the ground
        quill(k.name, (2.2 * i, -3, -4.2), (-76, 0, -14 * i), 9 - abs(i), 3, 2)
    a = Bone(f"{side}_ankle", k.name, (0, 14.6, 0), (-50, 0, 0))
    a.box(-2.5, -2, -2.5, 5, 11, 5, "scale"); lump(a.name, (0, -.6, 2.4), (30, 0, 0), 3, 5, 4, "scale")
    f = Bone(f"{side}_foot", a.name, (0, 9.2, 0), (5, 0, 0))
    f.box(-4, -2, -5, 8, 4, 8, "scale").box(-3.5, 1.4, -5, 7, 1, 7, "pad")
    for i, (x, yaw, reach) in enumerate(((-3.2, 24, 0), (0, 0, 1.4), (3.2, -24, 0))):
        t = Bone(f"{side}_toe_{i}", f.name, (x, 0, -4 - reach), (0, yaw, 0)).box(-1.5, -1.5, -4, 3, 3, 5, "scale").box(-1.5, 1.2, -4, 3, 1, 4, "pad", .1)
        claw(t.name, f"{side}_toe_claw_{i}", (0, -.4, -3.6), (6, 0, 0), 8, 2)
    claw(f.name, f"{side}_spur", (0, 0, 3.4), (10, 180, 0), 6, 2)


def head():
    h = Bone("head", "neck_1", (0, -1, -12), (24, 0, 0))
    h.box(-5.5, -4.5, -8, 11, 9, 9, "scale").box(-4.5, -3.5, -14, 9, 6, 7, "scale").box(-3.5, -2.8, -16.4, 7, 5, 3, "scale").box(-2.5, -2.4, -18.4, 5, 4, 3, "scale")
    h.box(-3, 1.5, -17.4, 6, 1, 13, "mouth")
    # A beak: golden from the brow to the hook in front.
    Bone("beak", "head", (0, -3.6, -10), (9, 0, 0)).box(-2.5, -1.2, -9, 5, 2, 11, "plate").box(-1.5, -1.6, -8.5, 3, 1, 10, "quill", .05)
    Bone("beak_tip", "beak", (0, 0, -8.4), (38, 0, 0)).box(-2, -1, -2.6, 4, 2, 4, "plate").box(-1, -.8, -4.4, 2, 2, 2, "horn")
    for s, _ in SIDES:
        lump("head", (s * 5, .8, -4), (0, s * -8, s * 5), 4, 8, 9, "scale")                          # cheek
        # The brow comes down towards the beak, over a small deep eye.
        quill("head", (s * 1.8, -4.4, -13.4), (12, s * 26, s * 14), 10, 3, 2); quill("head", (s * 3.4, -3.6, -12.4), (6, s * 24, s * 30), 10, 3, 2)
        quill("head", (s * 4.6, 1, -12.6), (-4, s * 12, s * 80), 8, 2, 1)
        h.box(s * 4.5 - 1, -2.6, -11.6, 2, 3, 4, "socket"); h.box(s * 5.2 - .5, -2, -11, 1, 1, 2, "eye_" + _[0])
        h.box(s * 2.1 - .5, -1.7, -18.6, 1, 1, 2, "socket")
        # The great horn: a dark stem, then a long thin blade of scales. It points outwards, and turns forward around its root.
        r = Bone(f"horn_{_}", "head", (s * 4.6, -2.6, -2.4), (0, s * -4, s * -9))
        out(r, s, -1, -1.5, -1.5, 8, 3, 3, "scale"); out(r, s, 5, -1.5, -3, 9, 3, 6, "quill"); out(r, s, 2.6, -1, -2.2, 3, 2, 2, "quill_tip"); out(r, s, 2.2, -1, .6, 3, 2, 2, "quill_tip")
        e = Bone(f"horn_{_}_end", r.name, (s * 13, 0, 0), (0, s * 6, s * -5))
        out(e, s, -.5, -1.5, -2.5, 9, 3, 5, "quill"); out(e, s, 8, -1, -2, 9, 2, 4, "quill"); out(e, s, 16.5, -.9, -1.5, 7, 2, 3, "quill"); out(e, s, 23, -.5, -1, 6, 1, 2, "quill_tip"); out(e, s, 28.6, -.5, -.5, 4, 1, 1, "blade")
        feathered(r.name, s, 4, 12, 4, 3.6, 7); feathered(e.name, s, 0, 22, 3.7, 3.2, 6)
        for k in range(6):
            on, x = (r, 5 + 4.2 * k) if k < 2 else (e, 4.2 * (k - 2) + .6)
            quill(on.name, (s * x, -1.6 + .1 * k, 0), (7, s * 90, 0), 6, 4 if k < 4 else 3)
    # The mane: row upon row from the brow, each one higher than the one before.
    for k, (z, rx, ry, lift, long) in enumerate(((-11.6, 3.4, 4, 16, 7), (-9.2, 4.8, 4.6, 22, 8), (-6.8, 5.8, 5, 27, 9), (-4.2, 6.2, 5.4, 32, 10), (-1.6, 6.4, 5.6, 37, 11), (.8, 6.4, 5.6, 40, 11))):
        wide = (30, 58, 80, 98, 110, 112)[k]; many = (3, 6, 8, 9, 10, 10)[k]
        mane("head", z, rx, ry, 0, [-wide + 2 * wide * i / (many - 1) for i in range(many)], lift, long, 4, 2)
    j = Bone("jaw", "head", (0, 2.6, -3), (9, 0, 0))
    j.box(-4.5, -.6, -7, 9, 4, 8, "scale").box(-3.5, 0, -12, 7, 3, 7, "scale").box(-2.5, .2, -15, 5, 2, 4, "scale").box(-1.5, 1, -16.4, 3, 1, 2, "plate").box(-3, -.8, -14, 6, 1, 11, "mouth")
    for s, side in SIDES:
        lump("jaw", (s * 4, 1.4, -3.4), (0, s * -6, s * 6), 3, 5, 8, "scale")
        # Two small horns hang beside the jaw on a dark arm, curved towards the ground. They open with it.
        m = Bone(f"mandible_{side}", "jaw", (s * 4.4, .6, -1), (0, s * -10, s * 10))
        out(m, s, -1, -1.5, -1.5, 8, 3, 3, "scale")
        t = Bone(f"mandible_{side}_end", m.name, (s * 6.6, -1.6, 0), (0, 0, s * -20)); out(t, s, -1.6, -1, -1.6, 3, 6, 3, "quill")
        u = Bone(f"mandible_{side}_low", t.name, (0, 4.4, 0), (-6, 0, s * 26)); out(u, s, -1, 0, -1.1, 2, 5, 2, "quill_tip")
        v = Bone(f"mandible_{side}_tip", u.name, (0, 4.6, 0), (-8, 0, s * 26)); out(v, s, -.5, 0, -.5, 1, 4, 1, "blade")
        for k in range(3):
            quill(t.name, (s * 1.2, -1.4 + 2.2 * k, 0), (-90, 0, s * -22), 5, 2)
        rng = np.random.default_rng(7 + s)
        for up, on, y, rows in ((0, "head", 2, 8), (1, "jaw", 0, 7)):
            for i in range(rows):
                z = (-17.4 if not up else -14) + 1.6 * i + rng.random() * .5
                x = (2 if i < 2 else 3.2) - (.5 if up else 0)
                long = 2 if i % 3 == 1 else 1
                n = Bone(f"tooth_{count('tooth_')}", on, (s * x, y, z), ((-1 if up else 1) * (12 + rng.random() * 16), 0, s * (-1 if not up else 1) * (4 + rng.random() * 8)))
                n.box(-.5, -long if up else 0, -.5, 1, long, 1, "tooth")
                if i % 2:   # a second row, further inside
                    Bone(n.name + "_in", on, (s * (x - 1.3), y, z + .6), ((-1 if up else 1) * 26, 0, 0)).box(-.5, -2 if up else 0, -.5, 1, 2, 1, "tooth")
    Bone("horn_focus", "head", (0, 0, -27))


def build():
    p = Bone("pelvis", None, (0, -11, 20), (3, 0, 0))
    p.box(-6, -7, -7, 12, 14, 15, "scale").box(-4, 6.4, -7, 8, 2, 13, "belly")
    a = Bone("spine_1", "pelvis", (0, -.5, -6), (3, 0, 0))
    a.box(-6, -7, -19, 12, 15, 20, "scale").box(-4.5, 7.4, -19, 9, 2, 20, "belly")
    c = Bone("chest", "spine_1", (0, -.5, -18), (-5, 0, 0))
    c.box(-7, -8, -20, 14, 18, 21, "scale").box(-5.5, 9.4, -18, 11, 3, 19, "belly").box(-6, -7, -23, 12, 15, 4, "scale")
    c.box(-4.5, 7, -22.4, 9, 3, 4, "belly")
    for s, side in SIDES:
        lump("chest", (s * 4.6, 6, -15), (0, s * 6, s * -14), 7, 10, 14, "scale")                     # pectorals
        lump("chest", (s * 6.2, -2, -10), (14, 0, s * 8), 5, 12, 18, "scale")                         # shoulder blade
        lump("spine_1", (s * 5.3, 1, -9), (-6, 0, s * 3), 4, 11, 19, "scale")
        lump("pelvis", (s * 5.2, -1, 1), (-14, 0, s * 8), 5, 12, 14, "scale")
    # The back: rows of long scales that stand off, more and more of them towards the head.
    for on, cy, rx, ry, zs in (("chest", 2, 6.8, 10, (-22.4, -18.8, -15.2, -11.6, -8, -4.4, -1)), ("spine_1", 2, 5.9, 9.4, (-17, -13, -9, -5, -1)), ("pelvis", 2, 5.9, 9.2, (-6, -2, 2, 6))):
        for i, z in enumerate(zs):
            front = on == "chest"
            wide = (74, 70, 64, 58, 52, 47, 43)[i] if front else 40; many = (8, 8, 7, 6, 6, 5, 5)[i] if front else 5 - i % 2
            mane(on, z, rx, ry, cy, [-wide + 2 * wide * k / (many - 1) for k in range(many)], (30 - 2 * i) if front else 20, (10, 10, 9, 9, 8, 8, 8)[i] if front else 8, 4, 2)

    n0 = Bone("neck_0", "chest", (0, -2.6, -20.5), (-26, 0, 0))
    n0.box(-5, -6, -14, 10, 12, 16, "scale").box(-3.5, 5.4, -13, 7, 2, 15, "belly")
    n1 = Bone("neck_1", "neck_0", (0, -.4, -12.5), (-2, 0, 0))
    n1.box(-4.5, -5.5, -13, 9, 11, 14, "scale").box(-3, 4.6, -12, 6, 2, 13, "belly")
    for s, side in SIDES:
        lump("neck_0", (s * 4.1, 1.2, -6), (6, s * 5, 0), 4, 9, 15, "scale"); lump("neck_1", (s * 3.6, 1.2, -6), (6, 0, 0), 4, 8, 13, "scale")
        # A slot along the neck, and the organ that comes out of it like a fin.
        n0.box(s * 4.9 - 1, -3.4, -10, 2, 2, 13, "slot")
        o = Bone(f"organ_{side}", "neck_0", (s * 2.2, -2.4, -7.5), (0, 0, 0), hidden=False)
        o.box(-.5, -.6, -1, 1, 1, 9, "organ")
        q = Bone(f"organ_{side}_fin", o.name, (0, 0, 0), (0, 0, 0)).box(-.5, -1.5, 0, 1, 3, 10, "organ")
        Bone(f"organ_{side}_end", q.name, (0, 0, 9.4), (0, 0, 0)).box(-.5, -1, 0, 1, 2, 6, "organ", -.05)
    for k, (on, z) in enumerate((("neck_1", -12), ("neck_1", -9), ("neck_1", -6), ("neck_1", -3), ("neck_0", -12), ("neck_0", -9), ("neck_0", -6), ("neck_0", -3))):
        many = 8 - k % 2
        mane(on, z, 4.7 + .12 * k, 5.6 + .12 * k, 0, [-104 + 208 * i / (many - 1) for i in range(many)], 40 - 2 * k, 10, 3, 2)
    head()
    for s, side in SIDES:
        wing(s, side); leg(s, side)

    # ---- tail: seven lengths, then a fork
    parent, at = "pelvis", (0, -1.4, 7)
    for i, (w, h, turn) in enumerate(((10, 11, -14), (9, 9, -4), (8, 8, 3), (7, 7, 9), (6, 6, 15), (5, 5, 18), (4, 4, 17))):
        d = 10 if i < 4 else 9
        q = Bone(f"tail_{i}", parent, at, (turn, 0, 0)).box(-w / 2, -h / 2, -1, w, h, d + 2, "scale").box(-w / 2 + 1.5, h / 2 - .5, -1, w - 3, 1, d + 1, "belly")
        for k, z in enumerate((0, d / 3, d * 2 / 3)):
            for a in (-26, 26) if k % 2 else (-52, 0, 52):
                r = math.radians(a)
                quill(q.name, (w / 2 * math.sin(r), -h / 2 * math.cos(r), z), (16, 0, a), 7, 4 if i < 5 else 3, 2)
            for s, _ in SIDES:   # its edges are a saw
                quill(q.name, (s * (w / 2 - .6), -.6, z), (6, s * (38 + 2 * i), s * 8), 8, 3, 2)
        parent, at = q.name, (0, 0, d)
    # Its end: a fan of points.
    Bone("fan_middle", "tail_6", (0, 0, 8), (10, 0, 0)).box(-1.5, -1.5, -1, 3, 3, 8, "quill").box(-1, -1, 6.6, 2, 2, 6, "quill_tip").box(-.5, -.5, 12.4, 1, 1, 4, "blade")
    for s, side in SIDES:
        f = Bone(f"fork_{side}", "tail_6", (s * 1.4, 0, 7.6), (8, s * 24, 0)).box(-1.5, -1.5, -1, 3, 3, 7, "quill").box(-1, -1, 5, 2, 2, 5, "quill_tip")
        Bone(f"fork_{side}_end", f.name, (0, 0, 9.6), (8, s * -10, 0)).box(-.5, -.5, 0, 1, 1, 5, "blade")
        for k, (z, yaw, long) in enumerate(((5.6, 48, 13), (3, 62, 11), (.4, 70, 9))):
            quill("tail_6", (s * 1.8, -.4 * k, z), (10 + 4 * k, s * yaw, 0), long, 3, 2)
        quill("tail_6", (s * 1, -1.6, 6), (44, s * 16, 0), 10, 3, 2)
    crystals("tail_fulgurite_0", "tail_2", (0, -4, 5), (0, 0, 0), ((-3, 0, -30, -34, 5, 2), (3, 1, -24, 30, 7, 2), (4, -2, -8, 50, 4, 2)))
    crystals("tail_fulgurite_1", "tail_5", (0, -2.5, 4), (0, 0, 0), ((-2, 0, -26, -30, 6, 2), (1.5, -1, -14, 20, 8, 2), (2.5, 2, -40, 44, 5, 1), (0, 3, -50, -8, 5, 2)))
    # The sides of the wound, once a blade has gone through.
    Bone("tail_stump", "tail_3", (0, 0, 10.4), (0, 0, 7), hidden=True).box(-2.5, -2.5, 0, 5, 5, 1, "wound").box(-1, -1, .6, 2, 2, 1, "bone")
    Bone("tail_cut", "tail_4", (0, 0, 0), (0, 0, -6), hidden=True).box(-2.5, -2.5, -1.6, 5, 5, 1, "wound").box(-1, -1, -2.2, 2, 2, 1, "bone")
    # What is left of a horn and of a blade.
    for s, side in SIDES:
        b = Bone(f"horn_{side}_broken", f"horn_{side}", (s * 13.4, 0, 0), (0, 0, s * 14), hidden=True); out(b, s, -.5, -1.2, -2.4, 2, 2, 3, "bone"); out(b, s, 1, -.8, -1.4, 2, 1, 1, "bone")
        b = Bone(f"{side}_talon_broken", f"{side}_wrist", (s * 6, -2.6, -4), (0, s * 17, s * -15), hidden=True)
        out(b, s, -5, -2, -4, 18, 4, 7, "quill"); out(b, s, 12.4, -1.6, -2.6, 3, 3, 3, "bone"); out(b, s, 15, -1, -1.8, 2, 1, 2, "bone")


# ------------------------------------------------------------------ texture
C = {k: hexa(v) for k, v in dict(gold="988646", light="DCCD84", deep="3E3519", rust="9C5F42", ochre="B39A4C", moss="7C6E38", scale="584D2E", scale_hi="8A7A45", scale_lo="302A18",
     belly="665A36", web="2A2618", web_hi="463E26", navy="1C2750", horn="A8944E", horn_tip="E8D998", blade="AC9450", blade_tip="EADCA0", claw="3A332C", claw_tip="100F0F",
     tooth="E6D8B4", mouth="431519", socket="0D0B0B", eye="F5A81C", wound="9C2430", bone="E6D9BC", organ="1E63D8", organ_hi="5CE0FF", crystal="3F9CF0", crystal_hi="C9F4FF",
     slot="0F0F13").items()}
SHADE = {"top": 1.08, "bottom": .82, "front": 1, "back": .92, "left": .9, "right": .9}


def mix(a, b, t):
    return a + (b - a) * np.clip(t, 0, 1)[..., None]


def cells(rng, w, h, size, flat=1.0):
    """Small scales: how far each texel is from the edge of its own (0 there), and a tone for each."""
    n = max(1, round(w * h / size))
    px, py, tone = rng.random(n) * w, rng.random(n) * h, rng.random(n)
    yy, xx = np.mgrid[0:h, 0:w]
    dist = np.hypot(xx[..., None] + .5 - px, (yy[..., None] + .5 - py) * flat)
    near = np.sort(dist, -1)
    return (near[..., 1] - near[..., 0] if n > 1 else np.ones((h, w))), tone[dist.argmin(-1)]


def crack(rng, w, h, light, share=1.0):
    """A thin fault that wanders through a plate: this is where the charge shows."""
    if min(w, h) < 4 or rng.random() > share:
        return
    along = w >= h
    x, y = (0, int(rng.integers(1, h - 1))) if along else (int(rng.integers(1, w - 1)), 0)
    begin, end = sorted(rng.integers(0, max(w, h), 2))
    for step in range(max(w, h)):
        if not (0 <= x < w and 0 <= y < h):
            break
        if begin <= step <= max(end, begin + 3):
            light[y, x] = 1
        turn = int(rng.integers(-1, 2)) if rng.random() < .55 else 0
        x, y = (x + 1, y + turn) if along else (x + turn, y + 1)


def paint(material, w, h, face, rng):
    """Colour of a face, and how much each texel lights up with the charge (0 to 1)."""
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    noise = rng.random((h, w))
    light = np.zeros((h, w))
    ex, ey = np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)
    edge = np.minimum(ex, ey)
    if material in ("plate", "horn_plate"):
        gap, tone = cells(rng, w, h, 14)
        t = .42 + .3 * (smooth(rng, w, h, 5) - .5) + .2 * (tone - .5) + .16 * (noise - .5)
        c = mix(C["gold"], C["light"], t * 1.1 - .2)
        c = np.where((gap < .4)[..., None], mix(c, C["deep"], np.full((h, w), .45)), c)
        if min(w, h) >= 3:   # worn, pale edges, and dark just inside them
            c = np.where((edge == 0)[..., None], mix(c, C["light"], .25 + .5 * noise), c)
            if face in ("top", "left", "right"):   # grown in rings from the front
                ring = (yy if face == "top" else xx) + np.round(2 * smooth(rng, w, h, 4))
                c = np.where((ring % 4 == 3)[..., None], mix(c, C["deep"], np.full((h, w), .3)), c)
        crack(rng, w, h, light, .5 if material == "plate" else 1)
        c = np.where((light > 0)[..., None], mix(c, C["deep"], np.full((h, w), .75)), c)
        if material == "horn_plate":
            light = np.maximum(light, .4 * (noise > .72))
        return c, light
    if material.startswith("quill"):   # dark where it leaves the skin, pale on its ridge, rust at its tip
        along, across = (yy, ex) if h >= w else (xx, ey)
        t = across / max(1, across.max()) if across.max() > 0 else np.full((h, w), .6)
        c = mix(C["gold"], C["light"], .55 * t + .5 * noise - .1)
        c = np.where((edge == 0)[..., None], mix(c, C["deep"], .3 + .45 * noise), c)
        groove = (along + np.round(across)) % 4 == 3
        c = np.where(groove[..., None] & (min(w, h) >= 3), mix(c, C["deep"], np.full((h, w), .55)), c)
        c = mix(c, C["rust"], {"quill_tip": .4, "quill_pale": -.1}.get(material, -.05) + .3 * (noise - .5))
        if material == "quill_pale":
            c = mix(c, C["light"], .15 + .4 * noise)
        if material == "quill" and max(w, h) >= 5:
            crack(rng, w, h, light, .35)
            c = np.where((light > 0)[..., None], mix(c, C["deep"], np.full((h, w), .6)), c)
        return c, light
    if material in ("scale", "belly", "pad"):
        gap, tone = cells(rng, w, h, 5 if material == "scale" else 8, 1 if material == "scale" else 1.7)
        c = mix(C["scale_lo"], C["scale_hi" if material == "scale" else "belly"], .25 + .75 * tone + .3 * (smooth(rng, w, h, 5) - .5))
        c = np.where((gap < .45)[..., None], c * .7, c)
        if material == "belly" and face == "bottom":
            c = np.where((yy % 4 == 3)[..., None], c * .6, c)
        if material == "scale" and face in ("top", "left", "right"):   # a few golden scales, more of them high up
            c = np.where(((tone > .93 if face != "top" else tone > .84) & (gap > .4))[..., None], mix(c, C["ochre"], np.full((h, w), .6)), c)
        return c, light
    if material.startswith(("fan", "web")):
        if face not in ("top", "bottom"):
            return mix(C["ochre"], C["deep"], .3 + .5 * noise), light
        right = material.split("_")[1][0] == "r"
        if material.startswith("fan"):
            along = (w - 1 - xx if right else xx) / max(1, w - 1)
            across = (h - 1 - yy if face == "top" else yy)   # from the rib to the free edge
            deep = h
        else:   # the stripes of the arm go backwards, from one strip to the next
            part = int(material[-1])
            along = (part + (h - 1 - yy if face == "top" else yy) / max(1, h - 1)) / 3
            across, deep = (w - 1 - xx if right else xx), w
        # In the texture, the top face has its back (z) at the top: "along" and "across" above undo it.
        # Dark skin, with long flames of ochre that turn to rust towards the end.
        fan = material.startswith("fan")
        if fan and material[-1] == "1":
            along = .8 + .2 * along
        seed = rng.random() * 6 if fan else 2.0
        long = along * (6 if fan else 5)
        warp = 1.5 * np.sin(long + seed) + .9 * np.sin(long * 2.3 + across * .5 + seed * 2) + 2 * (smooth(rng, w, h, 5) - .5)
        flame = np.sin((across + warp) * (1.05 if fan else .8)) + .5 * np.sin(long * 1.7 + across * .33 + seed)
        c = mix(C["web"], C["web_hi"], .8 * noise * (smooth(rng, w, h, 3) > .4))
        share = .95 - .75 * along if fan else .9 - .5 * along
        band = flame > share
        colour = mix(C["moss"], C["ochre"], along * 1.6 + .5 * noise)
        colour = mix(colour, C["rust"], (along - .45) * 2.4 + .3 * (noise - .5)) if fan else colour
        if face == "bottom":
            band &= flame > share + .08
        c = np.where(band[..., None], mix(colour, C["web"], .35 * (flame < share + .22)), c)
        # Its veins carry the light.
        light = np.maximum(light, np.where((np.abs(flame - share) < .1) & (noise > .3), .45, 0))
        return c, light
    if material == "rib":
        return mix(C["gold"], C["deep"], .3 + .4 * noise), light
    if material in ("horn", "blade", "claw", "tooth", "bone"):
        root, tip = {"horn": ("horn", "horn_tip"), "blade": ("blade", "blade_tip"), "claw": ("claw", "claw_tip"), "tooth": ("tooth", "bone"), "bone": ("bone", "tooth")}[material]
        grain = (yy if w > h else xx)
        c = mix(C[root], C[tip], .35 * noise + .35 * (edge == 0) + .2 * np.sin(grain * 1.9))
        if material == "horn" and rng.random() < .5:
            crack(rng, w, h, light)
        if material == "blade":   # dark where it leaves the bone, pale at its edge
            c = mix(c, C["rust"], .5 * (np.sin((xx if w > h else yy) * .9 + 2 * noise) > .75)); crack(rng, w, h, light, .7)
        return c, light
    if material == "organ":
        t = .5 + .5 * np.sin((xx if h > w else yy) * 1.7) * .6 + .4 * (noise - .5)
        return mix(C["organ"], C["organ_hi"], t), .45 + .55 * np.clip(t, 0, 1)
    if material == "crystal":
        t = np.clip((xx + yy * .5) % 4 / 4 * .7 + .5 * (noise - .4), 0, 1)
        return mix(C["crystal"], C["crystal_hi"], t), .35 + .5 * t
    if material.startswith("eye"):
        c = np.broadcast_to(C["eye"], (h, w, 3)).copy()
        if face in ("left", "right") and w >= 2:
            c[:, w // 2 if face == "left" else (w - 1) // 2] = C["socket"]; c[0, 0 if face == "left" else w - 1] = hexa("FFE9A0")
        return c, light
    base = C[material]
    return mix(base, base * .55, noise * .9 + .15 * (edge == 0)), light


def textures(places):
    skin, glow = (np.zeros((SIZE, SIZE, 4)) for _ in range(2))
    for i, b in enumerate(places):
        for face, (x0, y0, w, h) in faces(b["uv"], b["size"]).items():
            rng = np.random.default_rng(zlib.crc32(f"{i} {face} {b['size']} {b['material']}".encode()))
            c, light = paint(b["material"], w, h, face, rng)
            k = 1 if b["material"] in ("organ", "crystal") or b["material"].startswith("eye") else SHADE[face]
            where = (slice(y0, y0 + h), slice(x0, x0 + w))
            skin[where] = np.dstack([c * k, np.full((h, w), 255)])
            hot = mix(np.array([20, 110, 255.]), np.array([150, 245, 255.]), light) * light[..., None]
            glow[where] = np.dstack([hot, np.where(light > 0, 255, 0)])
    return [Image.fromarray(np.clip(a, 0, 255).round().astype(np.uint8), "RGBA") for a in (skin, glow)]


def make():
    build()
    skin, glow = textures(kit.pack())
    return {"galevolt": skin, "galevolt_glow": glow}


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    images = make()
    for folder in ("textures/entity", "geometry"):
        (assets / folder).mkdir(parents=True, exist_ok=True)
    for name, image in images.items():
        image.save(assets / f"textures/entity/{name}.png")
    lines = ",\n    ".join(json.dumps(b) for b in kit.geometry()["bones"])
    (assets / "geometry/galevolt.json").write_text(f'{{\n  "texture": {SIZE},\n  "bones": [\n    {lines}\n  ]\n}}\n')
    if len(sys.argv) > 2:
        project = json.dumps(kit.blockbench(images, {})).replace('"name": "bloodclaw"', '"name": "galevolt"').replace('"model_identifier": "bloodclaw"', '"model_identifier": "galevolt"')
        Path(sys.argv[2]).write_text(project)


if __name__ == "__main__":
    main()

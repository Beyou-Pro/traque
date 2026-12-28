"""Builds the BloodClaw: its geometry, its two skins and the light of its veins. Needs Pillow and numpy.

Units are pixels of the model, x to the left of the creature, y down (ground at 24), z backwards. Angles in degrees.
Usage: python tools/make_bloodclaw.py [assets/wyverncraft folder] [file.bbmodel]
The second file is a project to look at it in Blockbench. What is changed there does not come back here.
"""
import base64, io, json, sys, uuid, zlib
from pathlib import Path
import numpy as np
from PIL import Image

SIZE = 256
BONES, BY = [], {}


class Bone:
    def __init__(self, name, parent, at, turn=(0, 0, 0), hidden=False):
        assert name not in BY, name
        self.name, self.parent, self.at, self.turn, self.boxes, self.hidden = name, parent, at, turn, [], hidden
        BONES.append(self); BY[name] = self

    def box(self, x, y, z, w, h, d, material="skin", grow=0):
        self.boxes.append({"from": (x, y, z), "size": (w, h, d), "material": material, "grow": grow})
        return self

    def mid(self, x, y, z, w, h, d, material="skin", grow=0):
        """Centred on x."""
        return self.box(x - w / 2, y, z, w, h, d, material, grow)


def count(prefix):
    return sum(b.name.startswith(prefix) for b in BONES)


def lump(parent, at, turn, w, h, d, material="skin", grow=0):
    """A mass that turns on its own: centred on its point."""
    n = count("mass_")
    # Never flush with a neighbour: two faces in one plane would flicker in the game.
    return Bone(f"mass_{n}", parent, at, turn).box(-w / 2, -h / 2, -d / 2, w, h, d, material, grow or .04 + .03 * (n % 4))


def spur(parent, at, turn, size, material="bone"):
    """An uneven bony growth, thick at its base. It points up (-y)."""
    n = f"spur_{count('spur_')}"
    b = Bone(n, parent, at, turn)
    if size >= 3:
        b.box(-1.5, -2, -1.5, 3, 3, 3, material).box(-1, -4, -1, 2, 2, 2, material)
        Bone(n + "_t", n, (0, -3.5, 0), (-14, 0, 9)).box(-.5, -size, -.5, 1, size - 1, 1, material)
    elif size == 2:
        b.box(-1, -1.5, -1, 2, 2, 2, material).box(-.5, -3.5, -.5, 1, 2, 1, material)
    else:
        b.box(-.5, -1.5, -1, 1, 2, 2, material)


def tooth(parent, x, y, z, length, lean, out, up=False, thick=1):
    s = -1 if up else 1
    n = f"tooth_{count('tooth_')}"
    b = Bone(n, parent, (x, y, z), (lean, 0, out))
    if thick == 1:
        b.box(-.5, -length if up else 0, -.5, 1, length, 1, "tooth")
    else:
        b.box(-1, -3 if up else 0, -1, 2, 3, 2, "tooth")
        Bone(n + "_t", n, (0, s * 2.7, 0), (lean * .5, 0, 0)).box(-.5, -(length - 3) if up else 0, -.5, 1, length - 3, 1, "tooth")


def foot(limb, side, front):
    """Hard round pads, four fixed spurs over them, and six blades folded against the ankle."""
    f = Bone(f"{limb}_foot", f"{limb}_wrist" if front else f"{limb}_ankle", (0, 5 if front else 10, 0))
    f.box(-3, -1, -4, 6, 3, 6, "dark").box(-3.5, 2, -3, 7, 1, 5, "pad")
    for k, (x, yaw, reach) in enumerate(((-3.1, 24, 0), (-1.1, 7, 1.3), (1.1, -7, 1.5), (3.1, -24, .2))):
        t = Bone(f"{limb}_toe_{k}", f.name, (x, 0, -3.4 - reach), (0, yaw, 0))
        t.box(-1, -.6, -3, 2, 2, 4, "skin").box(-1, 1, -3.4, 2, 2, 3, "pad", .15)
        # The rigid spur comes out of the joint, above the pad.
        Bone(f"{limb}_spur_{k}", t.name, (0, -.6, -2.2), (16, 0, 0)).box(-1, -1, -2, 2, 2, 2, "claw").box(-.5, -.4, -4 - k % 2, 1, 1, 2 + k % 2, "claw")
    for k in range(6):
        # Three along each flank of the ankle: folded, they leave its front bare and the toes free.
        s, row = (-1, k) if k < 3 else (1, 5 - k)
        claw(f"{limb}_claw_{k}", f.name, (s * (2.75, 2.65, 2.55)[row], -1.7 - row * .3, (2.2, .2, -1.8)[row]), s * (1.5, .5, -1)[row], (0, 1, 0)[row], front, k)


def claw(name, parent, at, fan, long, front, k):
    """Folded at rest: it goes up along the ankle. claws() turns it down."""
    lower = 1 if front else 0
    root = Bone(name, parent, at, (-4, 0, fan))
    whole = Bone(name + "_whole", name, (0, 0, 0)) if front else root
    whole.box(-.5, -4, -1, 1, 5, 2, "blade").box(-.5, -2.5 - k % 2, -1.8, 1, 1, 1, "blade").box(-.5, -.8 - k % 2 * .5, .6, 1, 1, 1, "blade")
    m = Bone(name + "_mid", whole.name, (0, -3.7, -.2), (15, 0, 0)).box(-.5, -3 - long, -.8, 1, 3 + long, 2, "blade").box(-.5, -2 - k % 3 * .5, -1.5, 1, 1, 1, "blade")
    Bone(name + "_tip", m.name, (0, -2.8 - long, .1), (17, 0, 0)).box(-.5, -3, -.5, 1, 3, 1, "blade")
    if front:
        Bone(name + "_broken", name, (0, 0, 0), (0, 0, (-6, 5, 0, 8, -4, 3)[k]), hidden=True).box(-.5, (-2, -1, -3, -1, -2, -1)[k], -1, 1, (3, 2, 4, 2, 3, 2)[k], 2, "claw_split")


def build():
    # ---- trunk: pelvis, three lengths of spine
    p = Bone("pelvis", None, (0, -9.13, 14), (3, 0, 0))
    p.box(-5.5, -4, -5, 11, 10, 11).box(-3.5, -5, -5, 7, 1, 11, "ridge")
    for s in (-1, 1):
        lump("pelvis", (s * 5.1, -.6, .4), (-18, 0, s * 8), 5, 9, 11, "muscle")   # gluteal mass
        lump("pelvis", (s * 4.2, -4, -2.5), (0, s * 10, s * 24), 3, 2, 6, "ridge")  # hip bone
    a = Bone("spine_2", "pelvis", (0, -.5, -4.5), (3, 0, 0))
    a.box(-4.5, -3.5, -9, 9, 11, 10).box(-3, 7, -9, 6, 1, 9, "belly").box(-2, -4.3, -9, 4, 1, 9, "ridge")
    for s in (-1, 1):
        lump("spine_2", (s * 4.2, 2, -4), (-12, 0, s * 4), 2, 7, 9, "muscle")
    b = Bone("spine_1", "spine_2", (0, -.3, -8.5), (-3, 0, 0))
    b.box(-5, -4, -8, 10, 14, 9).box(-3.5, 9.5, -8, 7, 1, 8, "belly").box(-2, -4.9, -8, 4, 1, 8, "ridge")
    t = Bone("spine_0", "spine_1", (0, 0, -7.5), (-3, 0, 0))
    t.box(-5.5, -4.5, -13, 11, 16, 14).box(-3.5, 11, -12, 7, 2, 11, "belly").box(-2.5, -5.6, -13, 5, 2, 13, "ridge")
    for s in (-1, 1):
        for k in range(5):  # ribs, barely showing under the flesh
            on, z = ("spine_0", -1.2 - 2.2 * k) if k < 3 else ("spine_1", 5.8 - 2.2 * k)
            lump(on, (s * (5.2 if k < 3 else 4.75), 2.6 + .1 * k, z), (24, 0, s * -3), 1, (10, 10, 10, 8, 8, 7, 6)[k], 1, "rib")
        lump("spine_0", (s * 4.6, 8, -9.8), (0, s * -8, s * -20), 5, 6, 8, "muscle")     # pectorals
        lump("spine_0", (s * 5.4, -1.4, -7.5), (22, 0, s * 12), 4, 8, 12, "muscle")     # shoulder blade
        lump("spine_0", (s * 4.4, -4.5, -8), (22, 0, s * 22), 3, 2, 8, "ridge")
    # Bony growths of the back, never the same nor in a straight line.
    for on, x, y, z, turn, size in (
            ("spine_0", .4, -5.4, -11, (-24, 0, 6), 2), ("spine_0", -.5, -5.4, -7.5, (-30, 0, -8), 2), ("spine_0", .7, -5.4, -4, (-36, 0, 12), 2),
            ("spine_0", -2.8, -5, -9.4, (-30, 0, -34), 1), ("spine_0", 3.1, -5, -6.2, (-34, 0, 36), 1), ("spine_1", .1, -4.7, -7, (-42, 0, 3), 2),
            ("spine_1", -.8, -4.7, -2, (-38, 0, -12), 1), ("spine_2", .5, -4.1, -7, (-34, 0, 9), 2), ("spine_2", -.3, -4.1, -2.5, (-40, 0, -5), 1),
            ("pelvis", .4, -4.8, -3, (-34, 0, 7), 2), ("pelvis", -.6, -4.8, 1, (-38, 0, -9), 2), ("pelvis", 2.8, -4.4, -1, (-30, 0, 32), 1),
            ("pelvis", -2.9, -4.4, 2, (-34, 0, -30), 1)):
        spur(on, (x, y, z), turn, size)

    # ---- neck, three lengths
    n0 = Bone("neck_0", "spine_0", (0, -.8, -12), (4, 0, 0)).box(-4.5, -4, -7, 9, 12, 8).box(-2, -5, -7, 4, 2, 8, "ridge").box(-3, 7.5, -7, 6, 1, 8, "belly")
    n1 = Bone("neck_1", "neck_0", (0, -.2, -6.4), (5, 0, 0)).box(-3.5, -3.5, -6, 7, 10, 7).box(-1.5, -4.4, -6, 3, 2, 7, "ridge").box(-2.5, 6, -6, 5, 1, 7, "belly")
    n2 = Bone("neck_2", "neck_1", (0, -.2, -5.4), (4, 0, 0)).box(-3, -3, -6, 6, 8, 7).box(-1.5, -3.9, -6, 3, 2, 7, "ridge").box(-2, 4.6, -6, 4, 1, 7, "belly")
    for s in (-1, 1):
        lump("neck_0", (s * 4.1, .8, -3), (14, s * 6, 0), 2, 7, 9, "muscle")
        lump("neck_1", (s * 3.3, .8, -2.8), (18, s * 5, 0), 2, 5, 8, "muscle")
        lump("neck_2", (s * 2.8, .8, -3), (12, 0, 0), 2, 4, 7, "muscle")
        lump("neck_1", (s * 2.9, 4.6, -2.5), (-8, 0, s * -14), 1, 2, 9, "muscle")
    spur("neck_0", (-.4, -4.8, -4), (-28, 0, -7), 2); spur("neck_1", (.5, -4.2, -3), (-30, 0, 8), 1); spur("neck_2", (-.2, -3.7, -2), (-32, 0, -4), 1)

    # ---- head: long, wide behind for the muscles of the jaw, narrow in front
    h = Bone("head", "neck_2", (0, .3, -5.2), (6, 0, 0))
    h.box(-4, -4, -7, 8, 7, 8).box(-3, -4.7, -6, 6, 1, 7, "ridge")
    h.box(-3, -2.9, -12, 6, 5, 6).box(-2.5, -2, -17, 5, 4, 6).box(-2, -1.4, -20, 4, 3, 4)
    h.box(-2.6, 1.6, -16.4, 5, 1, 10, "mouth").box(-1, -3.5, -12.6, 2, 1, 7, "ridge").box(-.5, -2.5, -18, 1, 1, 6, "ridge")
    for s in (-1, 1):
        lump("head", (s * 4, .4, -2.6), (10, s * 7, s * 3), 3, 6, 6, "muscle")         # cheek
        lump("head", (s * 3.5, -3.1, -6.8), (13, s * 14, s * 14), 2, 2, 7, "ridge")    # brow, over the orbit
        lump("head", (s * 3.2, .9, -9.6), (5, s * 11, 0), 1, 2, 6, "muscle")
        lump("head", (s * 2.7, -.6, -13.6), (6, s * 7, 0), 1, 1, 6, "ridge")
        h.box(s * 3.35 - .5, -2, -9.3, 1, 2, 3, "socket")
        h.box(s * 3.65 - .5, -1.75, -8.8, 1, 1, 2, "eye")
        h.box(s * 1.75 - .5, -.9, -19.4, 1, 1, 1, "socket")                             # nostril
        spur("head", (s * 2.6, -4.2, -1.2), (-52, 0, s * 26), 2); spur("head", (s * 3.4, -3.2, .2), (-66, 0, s * 44), 1)
    j = Bone("jaw", "head", (0, 2.6, -1.5), (7, 0, 0))
    j.box(-3.5, -.6, -7, 7, 4, 8).box(-2.5, 0, -13, 5, 3, 7).box(-2, .3, -17, 4, 2, 5).box(-1.5, -.7, -15, 3, 1, 11, "mouth")
    for s in (-1, 1):
        lump("jaw", (s * 3.3, 1.4, -3.2), (-8, s * 5, 0), 2, 4, 6, "muscle")
    teeth = Bone("teeth", "head", (0, 0, 0)), Bone("teeth_low", "jaw", (0, 0, 0))
    broken = Bone("teeth_broken", "head", (0, 0, 0), hidden=True), Bone("teeth_low_broken", "jaw", (0, 0, 0), hidden=True)
    # z, length, lean backwards, outwards. Both sides differ.
    upper = {-1: ((-19.3, 2, 8, 6), (-17.4, 5, 10, 9), (-15.4, 2, 18, 4), (-14, 3, 12, 10), (-12.3, 2, 22, 5), (-10.8, 3, 15, 11), (-9.2, 2, 20, 6), (-7.8, 2, 28, 3)),
             1: ((-19.2, 2, 14, 3), (-17.2, 6, 13, 7), (-15.1, 3, 10, 9), (-13.5, 2, 24, 4), (-12, 3, 16, 12), (-10.3, 2, 10, 6), (-8.8, 3, 24, 8), (-7.4, 2, 18, 5))}
    lower = {-1: ((-16.4, 4, -10, 8), (-14.6, 2, -16, 5), (-13.1, 2, -8, 10), (-11.6, 3, -18, 6), (-9.9, 2, -12, 9), (-8.2, 2, -22, 4)),
             1: ((-16.3, 5, -13, 6), (-14.4, 2, -9, 9), (-12.7, 3, -19, 5), (-11.2, 2, -12, 10), (-9.6, 2, -20, 7), (-8, 2, -14, 5))}
    for s in (-1, 1):
        for whole, cut, rows, up in ((teeth[0], broken[0], upper, False), (teeth[1], broken[1], lower, True)):
            for i, (z, length, lean, out) in enumerate(rows[s]):
                if up:
                    x, y = (1.9 if z < -13 else 2.4), .5
                else:
                    x, y = (1.9 if z < -17 else 2.4 if z < -12 else 2.9), 1.3
                roll = s * out * (1 if up else -1)
                tooth(whole.name, s * x, y, z, length, lean, roll, up, 2 if length >= 4 else 1)
                if i % 3 != 1:
                    cut.boxes.append({"from": (s * x - .5, y - 1 if up else y, z - .5), "size": (1, 1, 1), "material": "tooth", "grow": 0})
    broken[0].box(-3, .6, -17.8, 2, 1, 2, "tooth"); broken[1].box(1, -.4, -16.8, 2, 1, 2, "tooth")

    # ---- limbs
    for s, name in ((-1, "right"), (1, "left")):
        limb = f"{name}_fore"
        u = Bone(f"{limb}_shoulder", "spine_0", (s * 6.1, 1.39, -9.4), (36, 0, s * -3))
        u.box(-2.5, -2, -3, 5, 16, 6)
        lump(u.name, (s * .8, 2, 0), (-10, 0, s * 4), 5, 10, 8, "muscle"); lump(u.name, (0, 6.5, 2.6), (7, 0, 0), 4, 10, 4, "muscle")
        lump(u.name, (0, 6.8, -2.8), (-5, 0, 0), 4, 8, 3, "muscle"); spur(u.name, (s * 3.1, -1.8, -.5), (-20, 0, s * 48), 2)
        e = Bone(f"{limb}_elbow", u.name, (0, 13.2, 0), (-54, 0, s * 2))
        e.box(-2, -1.5, -2.5, 4, 15, 5)
        lump(e.name, (s * .5, 2.6, -.2), (5, 0, 0), 5, 9, 6, "muscle"); lump(e.name, (0, -1, 1.6), (32, 0, 0), 2, 3, 3, "ridge")
        spur(e.name, (0, -1.4, 2.8), (-128, 0, 0), 1); lump(e.name, (0, 8.5, 1.6), (-4, 0, 0), 1, 9, 1, "rib")
        w = Bone(f"{limb}_wrist", e.name, (0, 13, 0), (18, 0, s * 1))
        w.box(-2, -1, -2, 4, 6, 4).box(-1.5, -.8, 1.6, 3, 3, 1, "ridge")
        foot(limb, s, True)

        limb = f"{name}_hind"
        u = Bone(f"{limb}_hip", "pelvis", (s * 5.3, 1, 1), (-39, 0, s * -3))
        u.box(-3, -2, -3.5, 6, 16, 7)
        lump(u.name, (s * .8, 3.6, 1), (7, 0, s * 3), 6, 12, 11, "muscle"); lump(u.name, (0, 7.5, -2.4), (-6, 0, 0), 5, 11, 4, "muscle")
        lump(u.name, (0, 7.5, 3.6), (9, 0, 0), 4, 10, 3, "muscle")
        k = Bone(f"{limb}_knee", u.name, (0, 13.2, 0), (84, 0, 0))
        k.box(-2, -1.5, -2.5, 4, 15, 5)
        lump(k.name, (0, -.4, -2), (-12, 0, 0), 3, 3, 2, "ridge"); lump(k.name, (s * .4, 3.2, 1.6), (6, 0, 0), 4, 9, 5, "muscle")
        spur(k.name, (0, -1.4, -2.2), (52, 0, 0), 1)
        n = Bone(f"{limb}_ankle", k.name, (0, 13, .2), (-48, 0, 0))
        n.box(-2, -1.5, -1.5, 4, 12, 4); lump(n.name, (0, -1, 2.2), (24, 0, 0), 2, 3, 3, "ridge")
        foot(limb, s, False)

    # ---- tail, seven lengths: thick and muscular at first
    parent, at = "pelvis", (0, -.8, 5)
    for i, (w, hh, d, turn) in enumerate(((9, 9, 9, -13), (8, 8, 9, -2), (6, 7, 9, 4), (5, 6, 8, 5), (4, 5, 8, 5), (3, 4, 7, 3), (3, 3, 6, 2))):
        q = Bone(f"tail_{i}", parent, at, (turn, 0, 0)).box(-w / 2, -hh / 2, 0, w, hh, d + 1).box(-1 if w < 6 else -1.5, -hh / 2 - .6, 0, 2 if w < 6 else 3, 1, d + 1, "ridge")
        if i < 4:
            for s in (-1, 1):
                lump(q.name, (s * (w / 2 - .3), .2, d / 2), (-3, s * -5, 0), 2 if i < 2 else 1, hh - 3, d, "muscle")
        if i in (0, 1, 3, 5):
            spur(q.name, ((-.4, .5, -.2, .4, -.3, .2)[i], -hh / 2 - .4, (4, 6, 3, 5, 3, 4)[i]), (-46, 0, (-8, 11, -4, 8, -12, 6)[i]), (2, 2, 1, 2, 1, 1)[i])
        parent, at = q.name, (0, 0, d)
    # A blade cuts the last two lengths. Uneven growths all around their end.
    tip = Bone("tail_tip", "tail_6", (0, 0, 5)).box(-2, -2, 0, 4, 4, 4)
    for x, y, z, tx, tz, size in ((0, -1.8, .5, -38, 4, 4), (1.7, -.8, 1.8, -44, 66, 3), (-1.8, -.6, .4, -34, -72, 4), (1.2, 1.6, .8, -40, 142, 3),
                                  (-1.1, 1.7, 2.2, -52, -152, 4), (-.9, -1.6, 2.8, -58, -28, 3), (.8, .3, 3.6, -88, 14, 5), (-.6, .8, 3.4, -80, -40, 3), (1.7, .7, -.6, -30, 98, 2)):
        spur("tail_tip", (x, y, z), (tx, 0, tz), size)
    Bone("tail_stump", "tail_4", (0, 0, 8.4), (0, 0, 9), hidden=True).box(-1.5, -2, 0, 3, 4, 1, "wound").box(-.5, -.5, .6, 1, 1, 1, "bone")
    # The other side of the wound, on what falls.
    Bone("tail_cut", "tail_5", (0, 0, 0), (0, 0, 9), hidden=True).box(-1, -1.5, -.6, 2, 3, 1, "wound").box(-.5, -.5, -1.2, 1, 1, 1, "bone")


# ------------------------------------------------------------------ texture
def hexa(s):
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], float)

SKIN, DARK, LIGHTER, BONEC, EYE, IVORY = map(hexa, ("9E292E", "571D25", "C04443", "D9D0BD", "638BA4", "E7D9B9"))
SHADE = {"top": 1.1, "bottom": .62, "front": 1, "back": .94, "left": .92, "right": .92}


def faces(corner, size):
    (u, v), (w, h, d) = corner, size
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h)}


def pack():
    seen, places, x, y, shelf = {}, [], 0, 0, 0
    boxes = [b for bone in BONES for b in bone.boxes]
    for b in sorted(boxes, key=lambda b: -(b["size"][1] + b["size"][2])):
        shared = seen.setdefault((b["size"], b["material"]), [])
        n = sum(1 for o in boxes if "uv" in o and (o["size"], o["material"]) == (b["size"], b["material"]))
        if len(shared) >= 5:
            b["uv"] = shared[n % 5]; continue
        w, h, d = b["size"]
        if x + 2 * (w + d) > SIZE:
            x, y, shelf = 0, y + shelf, 0
        b["uv"] = (x, y); shared.append((x, y)); places.append(b)
        x, shelf = x + 2 * (w + d), max(shelf, h + d)
    print("texture used to", y + shelf, "boxes", len(boxes), "bones", len(BONES))
    assert y + shelf <= SIZE
    return places


def smooth(rng, w, h, cell):
    g = rng.random((h // cell + 3, w // cell + 3))
    yy, xx = np.mgrid[0:h, 0:w] / cell
    y0, x0 = yy.astype(int), xx.astype(int); fy, fx = yy - y0, xx - x0
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    return (g[y0, x0] * (1 - fx) + g[y0, x0 + 1] * fx) * (1 - fy) + (g[y0 + 1, x0] * (1 - fx) + g[y0 + 1, x0 + 1] * fx) * fy


def ramp(t):
    t = np.clip(t, 0, 1)[..., None]
    return np.where(t < .5, DARK + (SKIN - DARK) * t * 2, SKIN + (LIGHTER - SKIN) * (t * 2 - 1))


def paint(material, w, h, face, rng):
    """Colour of a face, and where its veins are (0 to 1)."""
    yy, xx = np.mgrid[0:h, 0:w]
    noise = rng.random((h, w)) - .5
    veins = np.zeros((h, w))
    ex, ey = np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)
    edge = np.minimum(ex, ey)
    if material in ("skin", "muscle", "ridge", "rib", "belly", "dark"):
        # Small plates of uneven size: each texel belongs to the closest of a few scattered points.
        n = max(1, w * h // 5)
        px, py, tone = rng.random(n) * w, rng.random(n) * h, rng.random(n) - .5
        dist = np.hypot(xx[..., None] + .5 - px, (yy[..., None] + .5 - py) * 1.25)
        near = np.sort(dist, -1); plate = tone[dist.argmin(-1)]
        furrow = (near[..., 1] - near[..., 0] < .45) if n > 1 else np.zeros((h, w), bool)
        t = .5 + .26 * plate + .3 * (smooth(rng, w, h, 4) - .5) + .1 * noise - .16 * furrow
        if material == "muscle":   # fibres along the longer side, lighter in the middle of the mass
            fibre = xx if h >= w else yy
            bulge = np.minimum(edge / max(1, (min(w, h) - 1) / 2), 1)
            t += .14 * np.sin(fibre * 2.2 + rng.random() * 6) + .24 * bulge - .1
        elif material == "skin":
            t += np.where(edge == 0, -.13, .02)
        elif material == "ridge":
            t += .2
        elif material == "rib":
            t += .12
        elif material == "belly":
            t += np.where((xx if face in ("left", "right") else yy) % 3 == 0, -.3, -.12)   # folds
        else:
            t -= .24
        if face not in ("bottom",) and material in ("skin", "muscle", "belly") and min(w, h) >= 4:
            for _ in range(1 + w * h // 70):   # a vein wanders along the muscle, and forks
                x, y = rng.integers(w), rng.integers(h); dx, dy = (rng.choice([-1, 1]), 0) if w > h else (0, rng.choice([-1, 1]))
                for step in range(int(max(w, h) * .8)):
                    if not (0 <= x < w and 0 <= y < h): break
                    veins[y, x] = 1
                    if rng.random() < .42:
                        if dx: y += rng.choice([-1, 1])
                        else: x += rng.choice([-1, 1])
                    else: x += dx; y += dy
        return ramp(t), veins
    base, low, amount = {"bone": (BONEC, hexa("9A8872"), .34), "tooth": (IVORY, hexa("B39A6C"), .25), "claw": (hexa("C2B094"), hexa("4A3230"), .3), "blade": (hexa("A08C74"), hexa("2E1C1E"), .3),
                         "claw_split": (hexa("CDBFA4"), hexa("6B4A40"), .4), "pad": (hexa("4A2A2C"), hexa("2A1518"), .5), "mouth": (hexa("5E1A28"), hexa("300B14"), .5),
                         "socket": (hexa("2B0D12"), hexa("1A070A"), .4), "eye": (EYE, hexa("3F6278"), .1), "wound": (hexa("8E1F2A"), hexa("4B0F18"), .5)}[material]
    t = amount * rng.random((h, w)) + (0 if material == "eye" else .12 * (edge == 0))
    if material in ("claw", "blade", "bone", "tooth") and face not in ("top", "bottom"):
        along = yy / max(1, h - 1)          # the root is darker, the point pale
        t = t + (.5 if material in ("claw", "blade") else .3) * along
    c = base + (low - base) * np.clip(t, 0, 1)[..., None]
    if material == "eye" and face in ("left", "right"):
        c[0, 0 if face == "right" else w - 1] = hexa("B9D3E0");
    return c, veins


def textures(places):
    skin, fury, glow = (np.zeros((SIZE, SIZE, 4)) for _ in range(3))
    for i, b in enumerate(places):
        for face, (x0, y0, w, h) in faces(b["uv"], b["size"]).items():
            rng = np.random.default_rng(zlib.crc32(f"{i} {face} {b['size']} {b['material']}".encode()))
            c, veins = paint(b["material"], w, h, face, rng)
            v = veins[..., None]; k = 1 if b["material"] == "eye" else SHADE[face]
            normal = c * (1 - v * .16) * k
            flesh = b["material"] in ("skin", "muscle", "ridge", "rib", "belly", "dark")
            hot = (c * np.array([1.42, .92, .86]) + np.array([14, 0, 0])) if flesh else c
            hot = np.where(v > 0, np.array([255, 96, 58.]), hot * k)
            where = (slice(y0, y0 + h), slice(x0, x0 + w))
            skin[where] = np.dstack([normal, np.full((h, w), 255)])
            fury[where] = np.dstack([hot, np.full((h, w), 255)])
            glow[where] = np.dstack([np.where(v > 0, np.array([255, 70, 40.]), 0), np.where(veins > 0, 255, 0)])
    return [Image.fromarray(np.clip(a, 0, 255).round().astype(np.uint8), "RGBA") for a in (skin, fury, glow)]


# ------------------------------------------------------------------ poses
def claws(pose, share, limbs=("right_fore", "left_fore", "right_hind", "left_hind")):
    """One control for all: 0 folded, 1 out. A claw turns down and slides forward (the last three numbers), past the toes."""
    for limb in limbs:
        for k in range(6):
            pose[f"{limb}_claw_{k}"] = ((118 + (k % 3) * 7) * share, (k - 2.5) * -5 * share, 0, 0, .8 * share, -4.2 * share)
    return pose

ATTACK = claws({
    "pelvis": (4, 0, 0), "spine_2": (4, 0, 0), "spine_1": (3, 0, 0), "spine_0": (4, 0, 0), "neck_0": (6, 0, 0), "neck_1": (2, 0, 0), "neck_2": (-8, 0, 0),
    "head": (-14, 0, 0), "jaw": (34, 0, 0),
    "left_fore_shoulder": (14, 0, 0), "left_fore_elbow": (-31.4, 0, 0), "left_fore_wrist": (2.4, 0, 0),
    "right_fore_shoulder": (-66, 0, 58), "right_fore_elbow": (-6, 0, 0), "right_fore_wrist": (20, 0, 0), "right_fore_foot": (24, 0, 0),
    "left_hind_hip": (-3.4, 0, 0), "left_hind_knee": (-.4, 0, 0), "left_hind_ankle": (-.2, 0, 0), "right_hind_hip": (14.2, 0, 0), "right_hind_knee": (-8.3, 0, 0), "right_hind_ankle": (-9.9, 0, 0),
    "tail_0": (6, 10, 0), "tail_1": (3, 10, 0), "tail_2": (0, 9, 0), "tail_3": (-3, 7, 0), "tail_4": (-5, -4, 0), "tail_5": (-5, -9, 0), "tail_6": (-4, -9, 0)}, 1, ("right_fore",))


# ------------------------------------------------------------------ files
def geometry():
    return {"texture": SIZE, "bones": [{"name": b.name, **({"parent": b.parent} if b.parent else {}), "at": b.at, "turn": b.turn,
            "boxes": [{"from": x["from"], "size": x["size"], "uv": x["uv"], **({"grow": x["grow"]} if x["grow"] else {})} for x in b.boxes]} for b in BONES]}


def uid(text):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "bloodclaw/" + text))


def blockbench(images, animations):
    """Blockbench turns the model half a turn around z: x and y change sign, the ground is at 0."""
    r = lambda v: [round(a, 4) + 0.0 for a in v]
    abs_at, elements, nodes, top = {}, [], {}, []
    for b in BONES:
        px, py, pz = abs_at.get(b.parent, (0, 0, 0))
        o = abs_at[b.name] = (px + b.at[0], py + b.at[1], pz + b.at[2])
        origin = r((-o[0], 24 - o[1], o[2]))
        node = nodes[b.name] = {"name": b.name, "origin": origin, "rotation": r((-b.turn[0], -b.turn[1], b.turn[2])), "color": 0, "uuid": uid(b.name),
                                "export": True, "mirror_uv": False, "isOpen": False, "locked": False, "visibility": not b.hidden, "autouv": 0, "children": []}
        (nodes[b.parent]["children"] if b.parent else top).append(node)
        hidden = b.hidden or (b.parent and not nodes[b.parent]["visibility"])
        for i, x in enumerate(b.boxes):
            (fx, fy, fz), (w, h, d) = x["from"], x["size"]
            gx, gy, gz = o[0] + fx, o[1] + fy, o[2] + fz
            e = {"name": x["material"], "box_uv": True, "rescale": False, "locked": False, "render_order": "default", "allow_mirror_modeling": True,
                 "from": r((-(gx + w), 24 - (gy + h), gz)), "to": r((-gx, 24 - gy, gz + d)), "autouv": 0, "color": 0, "inflate": x["grow"],
                 "origin": origin, "uv_offset": list(x["uv"]), "visibility": not hidden, "type": "cube", "uuid": uid(f"{b.name}/{i}")}
            elements.append(e); node["children"].append(e["uuid"])
    texs = []
    for i, (name, image) in enumerate(images.items()):
        raw = io.BytesIO(); image.save(raw, "PNG")
        texs.append({"path": "", "name": name + ".png", "folder": "entity", "namespace": "wyverncraft", "id": str(i), "width": SIZE, "height": SIZE, "uv_width": SIZE,
                     "uv_height": SIZE, "particle": False, "use_as_default": i == 0, "render_mode": "default", "render_sides": "auto", "frame_time": 1, "visible": i == 0,
                     "internal": True, "saved": False, "uuid": uid("texture" + name), "source": "data:image/png;base64," + base64.b64encode(raw.getvalue()).decode()})
    anims = []
    for name, (length, loop, keys) in animations.items():
        tracks = {}
        for time, pose in keys:
            for bone, turn in pose.items():
                assert bone in BY, bone
                tracks.setdefault(bone, []).append((time, turn))
        anims.append({"uuid": uid("anim" + name), "name": name, "loop": loop, "override": False, "length": length, "snapping": 20, "selected": False, "anim_time_update": "",
                      "blend_weight": "", "start_delay": "", "loop_delay": "", "animators": {uid(bone): {"name": bone, "type": "bone", "keyframes": [
                          {"channel": channel, "data_points": [{"x": str(round(v[0], 3)), "y": str(round(v[1], 3)), "z": str(round(v[2], 3))}], "uuid": uid(f"{name}{bone}{time}{channel}"),
                           "time": time, "color": -1, "interpolation": "catmullrom" if loop == "loop" else "linear"} for time, t in track
                          for channel, v in [("rotation", t[:3])] + ([("position", (t[3], -t[4], t[5]))] if len(t) > 3 else [])]} for bone, track in tracks.items()}})
    return {"meta": {"format_version": "4.10", "model_format": "modded_entity", "box_uv": True}, "name": "bloodclaw", "model_identifier": "bloodclaw",
            "visible_box": [8, 4, 1], "variable_placeholders": "", "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
            "resolution": {"width": SIZE, "height": SIZE}, "elements": elements, "outliner": top, "textures": texs, "animations": anims}


def animations():
    rest = claws({b: (0, 0, 0) for b in ATTACK}, 0, ("right_fore",))
    breath = lambda s: {"spine_0": (-1.2 * s, 0, 0), "neck_0": (1.5 * s, 0, 0), "neck_2": (-1 * s, 0, 0), "head": (1.5 * s, 0, 0), "jaw": (3 * s, 0, 0),
                        "tail_0": (1.5 * s, 3 * s, 0), "tail_2": (0, 4 * s, 0), "tail_4": (0, 5 * s, 0), "tail_6": (0, 5 * s, 0)}
    return {"repos": (3, "loop", [(0, breath(0)), (.75, breath(1)), (1.5, breath(0)), (2.25, breath(-1) | {"jaw": (0, 0, 0)}), (3, breath(0))]),
            "griffes_sortie": (.2, "hold", [(0, claws({}, 0)), (.2, claws({}, 1))]),
            "griffes_repli": (.2, "hold", [(0, claws({}, 1)), (.2, claws({}, 0))]),
            "posture_attaque": (.4, "hold", [(0, rest), (.4, ATTACK)])}


def make():
    build()
    skin, fury, glow = textures(pack())
    return {"bloodclaw": skin, "bloodclaw_fureur": fury, "bloodclaw_fureur_lueur": glow}


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    images = make()
    names = {"bloodclaw": "bloodclaw", "bloodclaw_fureur": "bloodclaw_fury", "bloodclaw_fureur_lueur": "bloodclaw_glow"}
    for folder in ("textures/entity", "geometry"):
        (assets / folder).mkdir(parents=True, exist_ok=True)
    for name, image in images.items():
        image.save(assets / f"textures/entity/{names[name]}.png")
    lines = ",\n    ".join(json.dumps(b) for b in geometry()["bones"])
    (assets / "geometry/bloodclaw.json").write_text(f'{{\n  "texture": {SIZE},\n  "bones": [\n    {lines}\n  ]\n}}\n')
    if len(sys.argv) > 2:
        Path(sys.argv[2]).write_text(json.dumps(blockbench(images, animations())))


if __name__ == "__main__":
    main()

"""Builds the greatsword, roll and arm wrestling animations. Needs numpy.

Usage: python tools/make_animations.py [assets/wyverncraft folder]

Poses are written as "where the hands and the blade are", and the bone angles are worked out from that.
Units are model pixels: x to the player's left, y down (ground at 24), z backwards.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

from make_greatsword import GRIP, PARTS

SCALE = 0.9375  # the game draws players slightly smaller than their model
GROUND = 24.0
SHOULDER = {"right": np.array([-5.0, 2, 0]), "left": np.array([5.0, 2, 0])}
HAND = {"right": np.array([-1.0, 10, -2]), "left": np.array([1.0, 10, -2])}
HIP = {"right": np.array([-1.9, 12, 0]), "left": np.array([1.9, 12, 0])}
PIVOT = np.array([0, GROUND - 12 / SCALE, 0])  # what the "body" bone turns around


def rx(a): c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def ry(a): c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def rz(a): c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler(m):
    """Angles x, y, z such that m = rz(z) @ ry(y) @ rx(x)."""
    y = math.asin(max(-1, min(1, -m[2, 0])))
    return np.array([math.atan2(m[2, 1], m[2, 2]), y, math.atan2(m[1, 0], m[0, 0])])


def matrix(angles):
    return rz(angles[2]) @ ry(angles[1]) @ rx(angles[0])


def unit(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


def about(axis, a):
    x, y, z = axis
    k = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
    return np.eye(3) + math.sin(a) * k + (1 - math.cos(a)) * k @ k


def turn_onto(a, b):
    a, b = unit(a), unit(b)
    axis, c = np.cross(a, b), float(a @ b)
    if np.linalg.norm(axis) < 1e-6:
        return np.eye(3) if c > 0 else rx(math.pi)
    return about(unit(axis), math.acos(max(-1, min(1, c))))


def aim(rest, direction):
    """Arm rotation: open sideways first, then swing. Stays smooth from the ground to overhead."""
    x, y, z = unit(direction) * np.linalg.norm(rest)
    side = math.hypot(rest[0], rest[1])
    phase, open_ = math.atan2(rest[1], rest[0]), math.acos(max(-1, min(1, x / side)))
    c = min((open_ - phase, -open_ - phase), key=abs)
    _, y0, z0 = rz(c) @ rest
    return rx(math.atan2(z, y) - math.atan2(z0, y0)) @ rz(c)


def slerp_matrix(a, b, t):
    m = a.T @ b
    angle = math.acos(max(-1, min(1, (np.trace(m) - 1) / 2)))
    if angle < 1e-6:
        return a
    axis = np.array([m[2, 1] - m[1, 2], m[0, 2] - m[2, 0], m[1, 0] - m[0, 1]])
    return a @ about(unit(axis), angle * t)


def slerp_direction(a, b, t):
    return slerp_matrix(np.eye(3), turn_onto(a, b), t) @ unit(a)


def blade(axis, edge):
    """Orientation of the item from where the tip points and where the edge faces."""
    y = unit(axis)
    x = -np.array(edge, float)
    x = unit(x - y * (x @ y))
    return np.column_stack([x, y, np.cross(x, y)])


# Must match client/WeaponLooks (onBack): middle of the weapon on the back, turned by BACK_TILT degrees.
BACK_CENTRE, BACK_TILT = np.array([0.5, 6.5, 4.6]), -34
GRIP_TO_CENTRE = 12.2
BACK_BLADE = rz(math.radians(BACK_TILT))
BACK_GRIP = BACK_CENTRE - BACK_BLADE @ np.array([0, GRIP_TO_CENTRE, 0])
# Corners of the weapon from its grip; then the same ones on the back.
WEAPON = [np.array([x, y, z]) - GRIP for _, low, high, _ in PARTS for x in (low[0], high[0]) for y in (low[1], high[1])
          for z in (low[2], high[2])]
PACK = [BACK_GRIP + BACK_BLADE @ corner for corner in WEAPON]

DEFAULT = dict(lean=0, twist=0, tilt=0, lift=0, right_leg=0, left_leg=0, spread=0, tuck=0, head=0,
               right_hand=HAND["right"], left_hand=HAND["left"], hold=0, reach=4, blade=BACK_BLADE, back=0,
               # Attacks only. With plant=1 the feet stay on these (x, z) spots, whatever the body does above them.
               plant=0, right_foot=np.zeros(2), left_foot=np.zeros(2), shift=np.zeros(2), gaze=0,
               # Height of a planted foot above the ground, and a turn of the whole pose, feet included.
               right_up=0, left_up=0, turn=0,
               # Gap between the left hand and the middle of the blade, for a palm that pushes on its flat.
               palm=0,
               # With pack=1 the weapon on the back also has to stay above the ground.
               pack=0)


def pose(base=None, **changes):
    return {**(base or DEFAULT), **changes}


def mix(a, b, t):
    out = {}
    for key, value in a.items():
        if key == "blade":
            out[key] = slerp_matrix(value, b[key], t)
        elif key.endswith("hand"):
            out[key] = slerp_direction(value, b[key], t)
        else:
            out[key] = value + (b[key] - value) * t
    return out


EASE = {
    "linear": lambda t: t,
    "in": lambda t: t * t,
    "out": lambda t: 1 - (1 - t) ** 2,
    "both": lambda t: t * t * (3 - 2 * t),
}


def at(keys, tick):
    for (t0, a, _), (t1, b, ease) in zip(keys, keys[1:]):
        if tick <= t1:
            return mix(a, b, EASE[ease]((tick - t0) / (t1 - t0)))
    return keys[-1][1]


def solve(p):
    """Bone angles (radians) and offsets for a pose."""
    heading = ry(math.radians(p["turn"]))
    if p["turn"]:
        spin = heading[np.ix_([0, 2], [0, 2])]
        turned = {key: spin @ p[key] for key in ("right_foot", "left_foot", "shift")}
        p = pose(p, **turned, twist=p["twist"] + p["turn"], turn=0)
    body = matrix(np.radians([p["lean"], p["twist"], p["tilt"]]))
    bones = {}

    right = aim(HAND["right"], p["right_hand"])
    bones["right_arm"] = [euler(right), np.zeros(3)]
    grip = SHOULDER["right"] + right @ HAND["right"]
    wanted = grip + (BACK_GRIP - grip) * p["back"]
    base = right @ rx(-math.pi / 2) @ ry(math.pi)
    item = base.T @ p["blade"] @ ry(math.pi / 2).T
    e = euler(item)
    bones["right_item"] = [np.array([-e[0], -e[2], -e[1]]), right.T @ (wanted - grip)]

    # The left hand holds the grip a little closer to the blade; the shoulder gives a bit if it is too far.
    target = wanted + p["blade"] @ np.array([0, p["reach"], 0]) + np.array([0, 0, p["palm"]]) - SHOULDER["left"]
    free = slerp_direction(p["left_hand"], target, p["hold"])
    left = aim(HAND["left"], free)
    miss = np.linalg.norm(target) - np.linalg.norm(HAND["left"])
    bones["left_arm"] = [euler(left), unit(target) * max(-1.0, min(2.5, miss)) * p["hold"]]

    if p["head"] or p["gaze"]:
        # gaze=1 keeps the face towards the target while the body turns under it.
        look = slerp_matrix(np.eye(3), body.T @ heading, p["gaze"]) @ rx(math.radians(p["head"]))
        bones["head"] = [euler(look), np.zeros(3)]

    offset = np.zeros(3)
    for _ in range(4 if p["plant"] else 1):
        add_legs(p, bones, body, offset)
        # Keep the lowest point of the player on the ground.
        low = max(point[1] for box in boxes(bones, body, np.zeros(3)).values() for point in box)
        if p["pack"]:
            low += p["pack"] * max(0, max((body @ (c - PIVOT) + PIVOT)[1] for c in PACK) - low)
        offset = np.array([p["shift"][0], -(low - GROUND), p["shift"][1]])
    bones["body"] = [np.radians([p["lean"], p["twist"], p["tilt"]]),
                     np.array([offset[0] * SCALE, -offset[1] * SCALE + p["lift"], offset[2] * SCALE])]
    return bones


def add_legs(p, bones, body, offset):
    for side, sign in (("right", 1), ("left", -1)):
        planted = free = body.T @ rz(math.radians(p["spread"] * sign)) @ rx(math.radians(p[side + "_leg"]))
        if p["plant"]:
            hip = body @ (HIP[side] - PIVOT) + PIVOT + offset
            x, y, z = unit([p[side + "_foot"][0] - hip[0], GROUND - p[side + "_up"] - hip[1], p[side + "_foot"][1] - hip[2]])
            planted = body.T @ rz(math.atan2(-x, y)) @ rx(math.asin(z))
            if p[side + "_up"]:  # may rise past the hip
                planted = body.T @ rx(math.atan2(z, y)) @ rz(math.asin(-x))
            if p["plant"] < 1:
                planted = slerp_matrix(free, planted, p["plant"])
        tucked = rx(math.radians(-118)) @ rz(math.radians(6 * sign))
        bones[side + "_leg"] = [euler(slerp_matrix(planted, tucked, p["tuck"])), np.zeros(3)]


BOXES = {
    "head": ([0, 0, 0], [-4, -8, -4], [4, 0, 4]), "torso": ([0, 0, 0], [-4, 0, -2], [4, 12, 2]),
    "right_arm": (SHOULDER["right"], [-3, -2, -2], [1, 10, 2]), "left_arm": (SHOULDER["left"], [-1, -2, -2], [3, 10, 2]),
    "right_leg": (HIP["right"], [-2, 0, -2], [2, 12, 2]), "left_leg": (HIP["left"], [-2, 0, -2], [2, 12, 2]),
}


def boxes(bones, body, offset):
    """Corners of every body part once posed."""
    out = {}
    for name, (pivot, lo, hi) in BOXES.items():
        angles, shift = bones.get(name, (np.zeros(3), np.zeros(3)))
        m = matrix(angles)
        corners = [m @ np.array([x, y, z]) + pivot + shift for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])]
        out[name] = [body @ (c - PIVOT) + PIVOT + offset / SCALE for c in corners]
    return out


# ---- Poses ----

STOWED = pose(back=1)  # standing, weapon still on the back

# Weight on the right shoulder: blade lying on it, both hands in front of the chest, wide stance.
GUARD = pose(lean=5, twist=-9, right_leg=17, left_leg=-15, spread=4,
             right_hand=(2.5, 5, -8.3), hold=1, blade=blade((-6.4, -8.6, 8.4), (-1, .25, -.3)))

GRAB = pose(lean=7, twist=-14, tilt=3, right_leg=13, left_leg=-15, spread=5,
            right_hand=BACK_GRIP - SHOULDER["right"], left_hand=(3, 9, -4), back=1)
HEAVE = pose(GRAB, lean=-6, twist=-4, right_leg=20, left_leg=-20, spread=5, right_hand=(.5, -9.5, -2),
             hold=.2, back=0, blade=blade((-.45, .12, .9), (-.8, .5, -.3)))
OVER = pose(GUARD, lean=17, twist=-5, right_leg=26, left_leg=-26, spread=6, right_hand=(2.2, 3.4, -9),
            blade=blade((-.3, -.95, .18), (-.7, .1, -.6)))
LAND = pose(GUARD, lean=11, twist=-11, right_leg=25, left_leg=-23, spread=6, right_hand=(2.5, 6.4, -7.4))

DRAW = [(0, STOWED, None),
        (1.5, pose(lean=9, twist=-10, tilt=2, right_leg=11, left_leg=-12, spread=4, right_hand=(-2.5, 0, -9),
                   left_hand=(3, 9, -3), back=1), "both"),
        (2.5, GRAB, "out"), (4, HEAVE, "in"), (5.5, OVER, "linear"), (6.5, LAND, "out"), (8, GUARD, "both")]

DIP = pose(GUARD, lean=13, twist=-15, right_leg=24, left_leg=-23, spread=6, right_hand=(2.2, 6.6, -7.4),
           blade=blade((-5.6, -9.4, 7), (-1, .25, -.3)))
RAISE = pose(HEAVE, lean=-7, right_leg=19, left_leg=-21, hold=.6, right_hand=(1, -8.5, -5),
             blade=blade((-.4, -.45, .8), (-.8, .2, -.3)))
SLIDE = pose(GRAB, lean=-3, twist=-10, tilt=4, back=.75, blade=slerp_matrix(HEAVE["blade"], BACK_BLADE, .75))
THUD = pose(GRAB, lean=14, twist=-12, right_leg=24, left_leg=-24, spread=6)

SHEATHE = [(0, GUARD, None), (3, DIP, "both"), (6, RAISE, "in"), (8.5, HEAVE, "both"), (10, SLIDE, "in"),
           (11, pose(GRAB, lean=4), "linear"), (12, THUD, "out"),
           (14, pose(lean=8, twist=-6, right_leg=13, left_leg=-13, spread=3, right_hand=(-2.5, 0, -9), back=1), "both"),
           (16, STOWED, "out")]

# The blade is carried across the belly, along the axis of the roll, so that it never sweeps the ground.
BALL = dict(right_hand=(5, 6, -6.5), left_hand=(-5, 6, -6.5), hold=0, tuck=1, head=48, blade=blade((-1, 0, 0), (0, .3, -1)))
READY = pose(lean=24, right_leg=20, left_leg=-34, spread=3, head=12, right_hand=(3, 7, -6), left_hand=(-3, 7, -6),
             blade=BALL["blade"])
ROLL = [(0, pose(blade=BALL["blade"]), None), (1.5, READY, "out"), (3.5, pose(**BALL, lean=125), "linear"),
        (7.5, pose(**BALL, lean=322), "linear"),
        (9.5, pose(READY, lean=378, right_leg=26, left_leg=-46, spread=5), "out"),
        (12, pose(lean=360, blade=BALL["blade"]), "both")]


# Same roll with the weapon out: it leaves from the guard and comes back to it.
ROLL_ARMED = [(0, GUARD, None), *ROLL[1:-1], (12, pose(GUARD, lean=360 + GUARD["lean"]), "both")]


# ---- Attacks ----

def foot(p, side):
    """Where the sole rests, in x and z."""
    bones = solve(p)
    body = matrix(bones["body"][0])
    sole = matrix(bones[side + "_leg"][0]) @ np.array([0, 12, 0]) + HIP[side]
    return (body @ (sole - PIVOT) + PIVOT)[[0, 2]]


def strike(base=None, tip=None, edge=None, **changes):
    """A pose whose blade is given as seen from the ground, not from the turned body."""
    p = pose(base, **changes)
    if tip is not None:
        p["blade"] = matrix(np.radians([p["lean"], p["twist"], p["tilt"]])).T @ blade(tip, edge)
    return p


STAND = pose(GUARD, plant=1, right_foot=foot(GUARD, "right"), left_foot=foot(GUARD, "left"))
WIDE = dict(right_foot=np.array([-4.8, 10.6]), left_foot=np.array([3.6, -7.8]))

# The blade slides off the shoulder and trails low behind the hip, like something being towed.
UNLOAD = strike(STAND, lean=9, twist=4, gaze=.6, shift=np.array([0, .6]), right_foot=np.array([-3.4, 6.5]),
                left_foot=WIDE["left_foot"], right_hand=(1, 7.5, -7), tip=(-.62, -.62, .75), edge=(-1, -.2, -.5))
LOADED = strike(STAND, **WIDE, lean=24, twist=54, tilt=-4, gaze=.85, shift=np.array([0, 2.4]),
                right_hand=(1.5, 8, -5.5), tip=(-.3, .16, 1), edge=(-.75, -.7, 0))
CHARGE = [(0, STAND, None), (6, UNLOAD, "both"), (11, strike(LOADED, lean=26.5, twist=57, shift=np.array([0, 2.8])), "both"),
          (12, LOADED, "both")]


def wave(t, length, times=1, shift=0.0):
    return math.sin(2 * math.pi * (times * t / length + shift))


def strain(keys):
    """Plays the wind-up, then breathes and trembles, more at each charge level, until the load is too much."""
    end, held = keys[-1][:2]

    def source(t):
        if t <= end:
            return at(keys, t)
        effort = min(1, (t - end) / 24)
        breath, tremble = wave(t - end, 24), (.25 + .75 * effort) * wave(t - end, 24, 6) + .3 * effort * wave(t - end, 24, 10)
        sag = EASE["both"](min(1, max(0, (t - 48) / 8)))
        return pose(held, lean=held["lean"] + 1.6 * breath + 3 * sag, twist=held["twist"] + 1.2 * tremble,
                    shift=held["shift"] + np.array([0, .35 * breath]),
                    blade=rx(math.radians(1.1 * tremble + 1.2 * breath)) @ held["blade"])
    return source


# Until the forced release. The strike has its own fast sampling.
CHARGE_FRAMES = [i / 2 for i in range(24)] + list(range(12, 73))


# The front foot stamps forward under the falling blade.
STAMP = dict(right_foot=np.array([-3.4, 7]), left_foot=np.array([2.6, -8.8]))

# The hands leave first and drag the blade up behind the head; it then falls over in three ticks.
SINK = strike(LOADED, lean=30, twist=60, shift=np.array([0, 3]), tip=(-.25, .16, 1), edge=(-.75, -.7, 0))
HOIST = strike(STAND, **WIDE, lean=-2, twist=24, gaze=.8, shift=np.array([0, 1.6]), right_hand=(3.5, -5, -7),
               reach=3, tip=(-.2, .0, 1), edge=(-.3, -1, 0))
APEX = strike(STAND, **WIDE, lean=-9, twist=6, gaze=.6, shift=np.array([0, 0.]), right_hand=(4, -9, -3),
              reach=2, tip=(-.05, -.35, .94), edge=(0, -1, -.3))
FALL = strike(STAND, **STAMP, lean=10, twist=-4, gaze=.6, shift=np.array([0, -1.4]), right_hand=(4, -4, -9),
              reach=3, tip=(0, -.82, -.57), edge=(0, .57, -.82))
IMPACT = strike(STAND, **STAMP, lean=30, twist=-9, gaze=.5, shift=np.array([0, -2.2]), right_hand=(4, 5.6, -8),
                tip=(.02, .23, -1), edge=(0, 1, .23))
CRUSH = strike(IMPACT, lean=36, shift=np.array([0, -2.7]), right_hand=(4, 6.4, -7), tip=(.02, .2, -1), edge=(0, 1, .2))
STUCK = strike(IMPACT, lean=32, shift=np.array([0, -2.3]), tip=(.02, .21, -1), edge=(0, 1, .21))
PRY = strike(IMPACT, lean=20, twist=-3, shift=np.array([0, -.2]), right_hand=(4, 6.6, -7), tip=(.02, .23, -1), edge=(-.2, 1, .23))
CARRY = strike(STAND, right_foot=np.array([-3.2, 5.4]), left_foot=np.array([2.6, -5]), lean=2, twist=2, gaze=.4,
               shift=np.array([0, .9]), right_hand=(3, 4, -9), tip=(-.25, -.85, -.5), edge=(-.7, .3, -.4))
SHOULDER_DIP = pose(DIP, plant=1, right_foot=STAND["right_foot"], left_foot=STAND["left_foot"], gaze=.2)

CLEAVE = [(0, LOADED, None), (2, SINK, "both"), (3.6, HOIST, "in"), (5, APEX, "linear"), (6.6, FALL, "in"),
          (8, IMPACT, "linear"), (9, CRUSH, "out"), (10.5, STUCK, "both"), (13, STUCK, "linear"), (16, PRY, "both"),
          (20, CARRY, "both"), (23, SHOULDER_DIP, "both"), (26, STAND, "both")]

# The hips open to the right, then the whole body unwinds and the blade follows it across the waist.
SWEEP_FEET = dict(right_foot=np.array([-4.4, 4.6]), left_foot=np.array([3.6, -3.6]))


def flat(degrees, drop=.05):
    """Tip and edge of a level blade going from right to left; 0 is straight ahead, positive is left."""
    a = math.radians(degrees)
    return dict(tip=(math.sin(a), drop, -math.cos(a)), edge=(math.cos(a), 0, math.sin(a)))


WIND = strike(STAND, **SWEEP_FEET, lean=11, twist=44, tilt=-4, gaze=.85, shift=np.array([-1.4, 1]),
              right_hand=(3, 4.6, -8.6), **flat(-112, .02))
OPEN = strike(WIND, twist=34, shift=np.array([-1, .6]), **flat(-80))
ACROSS = strike(WIND, lean=19, twist=-6, tilt=0, gaze=.7, shift=np.array([0, -1.2]), right_hand=(3.4, 3.4, -9), **flat(0))
CLOSED = strike(WIND, lean=13, twist=-46, tilt=4, gaze=.7, shift=np.array([.8, -.4]), right_hand=(4, 4, -8.6), **flat(80))
PAST = strike(CLOSED, lean=16, twist=-56, shift=np.array([1, -.3]), **flat(104))
LIFT = strike(STAND, lean=4, twist=-22, gaze=.5, shift=np.array([.4, .4]), right_hand=(3.6, 4, -8.6),
              tip=(.25, -.9, -.3), edge=(-.3, .2, -.9))
SWEEP = [(0, STAND, None), (3, WIND, "both"), (4, OPEN, "in"), (6, ACROSS, "linear"), (8, CLOSED, "linear"),
         (9.5, PAST, "out"), (13, LIFT, "both"), (16, SHOULDER_DIP, "both"), (18, STAND, "both")]


# Second cleave: the weapon swings up over the left shoulder, then comes down across the body with a step in.
MIRROR = dict(right_foot=np.array([-3.4, -7.6]), left_foot=np.array([4.8, 10.2]))
LUNGE = dict(right_foot=np.array([-3.4, -10]), left_foot=np.array([4, 9]))

# It starts as the first cleave ends: folded over the planted blade. The weapon is dragged back, then heaved up.
DRAG = strike(PRY, right_foot=np.array([-3.4, 2]), left_foot=np.array([3.6, -2]), lean=24, twist=8, shift=np.array([0, 3]), right_hand=(4, 7.4, -6),
              tip=(-.04, .24, -1), edge=(0, -1, -.24))
CROSS = strike(STAND, **MIRROR, lean=2, twist=-22, tilt=2, gaze=.7, shift=np.array([0, 1.4]), right_hand=(6, -3, -8),
               reach=3, tip=(.35, -.9, -.1), edge=(-.2, -.2, 1))
HEAVY_LOADED = strike(STAND, **MIRROR, lean=20, twist=-52, tilt=6, gaze=.85, shift=np.array([.6, 2.6]),
                      right_hand=(6.5, -1.4, -7.6), reach=3, tip=(.2, -.6, .78), edge=(-.1, -.78, -.6))
CHARGE_HEAVY = [(0, mix(STUCK, PRY, .4), None), (3, DRAG, "both"),
                (5.5, strike(CROSS, twist=-8, right_hand=(5, 1, -9), tip=(.2, -.75, -.65), edge=(-.2, -.65, .75)), "in"),
                (7.5, CROSS, "linear"),
                (10.5, strike(HEAVY_LOADED, lean=23, twist=-56, shift=np.array([.6, 3.2]), tip=(.2, -.45, .87), edge=(-.1, -.87, -.45)), "both"),
                (12, HEAVY_LOADED, "both")]

# The hips unwind first and the weapon is still behind when the foot lands.
HEAVY_SINK = strike(HEAVY_LOADED, lean=25, twist=-60, shift=np.array([.6, 3.4]), tip=(.18, -.3, .95), edge=(-.1, -.95, -.3))
HEAVY_STEP = strike(HEAVY_LOADED, right_foot=np.array([-3.2, -9]), left_foot=np.array([4, 9]), right_up=2.5, lean=4, twist=-18,
                    shift=np.array([0, 0]), right_hand=(6.5, -5, -7), tip=(.26, -.2, .94), edge=(-.1, -1, -.2))
HEAVY_APEX = strike(STAND, **LUNGE, lean=-4, twist=-4, tilt=3, gaze=.7, shift=np.array([0, -.6]), right_hand=(5.5, -8.5, -4),
                    reach=2, tip=(.26, -.55, .8), edge=(0, -.8, -.55))
HEAVY_FALL = strike(STAND, **LUNGE, lean=18, twist=8, gaze=.6, shift=np.array([0, -1.8]), right_hand=(4, -4, -9), reach=3,
                    tip=(.1, -.84, -.54), edge=(-.1, .54, -.84))
HEAVY_IMPACT = strike(STAND, **LUNGE, lean=38, twist=20, tilt=-4, gaze=.6, shift=np.array([-.4, -3]), right_hand=(4, 5.2, -8.4),
                      tip=(-.06, .2, -1), edge=(-.1, 1, .2))
HEAVY_CRUSH = strike(HEAVY_IMPACT, lean=48, twist=25, shift=np.array([-.4, -4]), right_hand=(4, 5.4, -8), tip=(-.07, .12, -1), edge=(-.1, 1, .12))
HEAVY_STUCK = strike(HEAVY_IMPACT, lean=44, twist=23, shift=np.array([-.4, -3.4]), right_hand=(4, 5.4, -8), tip=(-.07, .14, -1), edge=(-.1, 1, .14))
HEAVY_PRY = strike(HEAVY_IMPACT, right_foot=np.array([-3, -6]), left_foot=np.array([3.4, 6.5]), lean=24, twist=12, tilt=0,
                   shift=np.array([0, 1.6]), right_hand=(4, 6.8, -7), tip=(-.05, .22, -1), edge=(-.3, 1, .22))
HEAVY_CARRY = strike(CARRY, right_foot=np.array([-3.2, 2]), left_foot=np.array([3, -1]), right_up=1.5)

CLEAVE_HEAVY = [(0, HEAVY_LOADED, None), (2.5, HEAVY_SINK, "both"), (5, HEAVY_STEP, "in"), (7, HEAVY_APEX, "linear"),
                (8.6, HEAVY_FALL, "in"), (10, HEAVY_IMPACT, "linear"), (11, HEAVY_CRUSH, "out"), (12.5, HEAVY_STUCK, "both"),
                (16.5, HEAVY_STUCK, "linear"), (20, HEAVY_PRY, "both"), (24, HEAVY_CARRY, "both"), (27, SHOULDER_DIP, "both"),
                (30, STAND, "both")]

# Third cleave: the blade stands upright like a mast, a full turn of the body winds it, a hop throws it down.
BRACE = dict(right_foot=np.array([-6.4, 9]), left_foot=np.array([5.4, -8]))
HOP = dict(right_foot=np.array([-5, 5]), left_foot=np.array([4.6, -2]))
SQUAT = dict(right_foot=np.array([-6.4, 5.5]), left_foot=np.array([5.4, -8]))

FALL_LOADED = strike(STAND, **BRACE, lean=9, twist=50, tilt=-4, gaze=.85, shift=np.array([-.6, 2.4]), right_hand=(3.6, -3, -9),
                     reach=2.5, tip=(-.16, -.96, .24), edge=(0, -.24, -.96))
CHARGE_FALL = [(0, mix(HEAVY_STUCK, HEAVY_PRY, .5), None),
               (3, strike(HEAVY_PRY, right_foot=np.array([-4, 1]), left_foot=np.array([4, 1]), lean=26, twist=4, shift=np.array([0, 3.4]), right_hand=(4, 7.4, -6),
                          tip=(-.05, .24, -1), edge=(-.2, 1, .24)), "both"),
               (6, strike(FALL_LOADED, lean=8, twist=16, right_hand=(3.6, 3, -9), tip=(-.1, -.75, -.65), edge=(0, .65, -.75)), "in"),
               (9.5, strike(FALL_LOADED, lean=-3, twist=42, right_hand=(3.6, -5, -8.6), tip=(-.16, -.9, .4), edge=(0, -.4, -.9)), "both"),
               (12, FALL_LOADED, "both")]

FALL_SINK = strike(FALL_LOADED, lean=14, twist=58, shift=np.array([-.6, 2.4]), right_hand=(3.6, 1, -9), tip=(-.45, -.62, .64), edge=(-.6, -.4, -.7))
# During the turn the blade trails behind the right shoulder.
TRAIL = dict(right_hand=(2.5, .5, -9), reach=3, tip=(-.72, -.5, .48), edge=(-.55, -.1, -.83))
WHIRL = strike(STAND, right_foot=np.array([-3.4, 3.5]), left_foot=np.array([3.4, -3.5]), lean=12, twist=30, gaze=.4, **TRAIL)
FALL_RISE = strike(STAND, **HOP, lean=-2, twist=16, gaze=.5, lift=4.5, right_hand=(3.6, -6, -7.5), reach=2.5,
                   tip=(-.3, -.6, .74), edge=(-.2, -.75, -.6), turn=-330)
FALL_APEX = strike(STAND, **HOP, lean=-15, twist=2, gaze=.6, lift=8.5, right_hand=(4, -9, -2.6), reach=2,
                   tip=(-.03, -.55, .84), edge=(0, -.84, -.55), turn=-360)
FALL_DROP = strike(STAND, right_foot=np.array([-6, 4]), left_foot=np.array([5, -6]), lean=16, twist=-3, gaze=.6, lift=4, right_hand=(4, -4.5, -9), reach=3,
                   tip=(0, -.8, -.6), edge=(0, .6, -.8), turn=-360)
FALL_IMPACT = strike(STAND, **SQUAT, lean=44, twist=-6, gaze=.55, shift=np.array([0, -1.6]), right_hand=(4, 4.6, -8.6),
                     tip=(.02, .14, -1), edge=(0, 1, .14), turn=-360)
FALL_CRUSH = strike(FALL_IMPACT, right_foot=np.array([-7.4, 6.4]), left_foot=np.array([6.4, -8.8]), lean=53, shift=np.array([0, -1.2]),
                    right_hand=(4, 4.6, -8.6), tip=(.02, .08, -1), edge=(0, 1, .08))
FALL_STUCK = strike(FALL_CRUSH, lean=48, tip=(.02, .1, -1), edge=(0, 1, .1))
FALL_PANT = strike(FALL_STUCK, lean=44, gaze=.3)
FALL_PRY = strike(FALL_IMPACT, right_foot=np.array([-4.4, 6.4]), left_foot=np.array([3.4, -7]), lean=20, twist=4, shift=np.array([0, .8]),
                  right_hand=(4, 6.6, -7), tip=(.02, .23, -1), edge=(-.2, 1, .23))

CLEAVE_FALL = [(0, FALL_LOADED, None), (4, FALL_SINK, "both"), (6.5, pose(WHIRL, turn=-45), "in"),
               (8.25, pose(WHIRL, turn=-130, right_up=2), "linear"), (9.75, pose(WHIRL, turn=-215, left_up=2), "linear"),
               (11.25, pose(WHIRL, turn=-290), "linear"), (13.5, FALL_RISE, "linear"), (17, FALL_APEX, "out"), (18.6, FALL_DROP, "in"),
               (20, FALL_IMPACT, "linear"), (21.5, FALL_CRUSH, "out"), (24, FALL_STUCK, "both"), (30, FALL_PANT, "both"),
               (35, FALL_PRY, "both"), (40, pose(CARRY, turn=-360), "both"), (44, pose(SHOULDER_DIP, turn=-360), "both"),
               (48, pose(STAND, turn=-360), "both")]


def lunge(lean, twist, tilt=0):
    """Body angles for a chest turned by twist that then leans towards the target, not towards where it faces."""
    x, y, z = np.degrees(euler(rx(math.radians(lean)) @ rz(math.radians(tilt)) @ ry(math.radians(twist))))
    return dict(lean=x, twist=y, tilt=z)


# The left shoulder rams forward, low. The weapon falls off the other one and is left behind at hip height.
COIL = strike(STAND, right_foot=np.array([-4, 8]), left_foot=np.array([2.4, -1]), **lunge(14, 46), gaze=.9, shift=np.array([0, 2.6]),
              right_hand=(2, 6.5, -7.5), tip=(-.4, -.5, .8), edge=(-.8, -.2, -.5))
RAM = strike(STAND, right_foot=np.array([-3.4, 10.4]), left_foot=np.array([1.8, -5]), **lunge(34, 70), gaze=.75, shift=np.array([0, -2.4]),
             right_hand=(2.5, 7.5, -6.5), tip=(-.32, -.22, 1), edge=(-.8, -.5, -.2))
RAMMED = strike(RAM, right_foot=np.array([-3.4, 10]), left_foot=np.array([2.2, -8.6]), **lunge(41, 74), shift=np.array([0, -4.2]),
                tip=(-.3, .06, 1), edge=(-.8, -.5, -.2))
# Landing: the weight goes back and winds the blade low behind, ready to leap.
WOUND = strike(RAMMED, right_foot=np.array([-3.8, 7.4]), left_foot=np.array([3, -5.6]), **lunge(27, 62), gaze=.85, shift=np.array([0, 1.4]),
               right_hand=(2, 7.4, -6.6), **flat(-150, .1))
TACKLE = [(0, strike(STAND, lean=11, twist=8, gaze=.5, right_hand=(3, 4.6, -8.4), tip=(-.4, -.85, .1), edge=(-.8, .3, -.4)), None),
          (2, COIL, "both"), (4, RAM, "in"), (6, RAMMED, "linear"), (7.5, strike(RAMMED, **lunge(39, 74)), "both"), (11, WOUND, "both"),
          (15, strike(STAND, lean=9, twist=16, gaze=.5, right_hand=(2.6, 6, -7.6), tip=(-.6, -.45, .7), edge=(-.9, .1, -.4)), "both"),
          (18, STAND, "both")]

# A long flat leap, then one wide cut that lands with it.
CROUCH = strike(WOUND, **lunge(34, 66), shift=np.array([0, .6]), **flat(-146, .12))
AIRBORNE = strike(WIND, right_foot=np.array([-3.4, 11]), left_foot=np.array([3.4, -10]), lean=22, twist=58, tilt=-6, gaze=.8, lift=8,
                  shift=np.array([0, -1.6]), right_hand=(2.5, 4.4, -8.6), **flat(-138, .06))
SWOOP = strike(AIRBORNE, right_foot=np.array([-3.4, 9.5]), left_foot=np.array([3.4, -9]), lift=5.5, twist=50, right_hand=(3, 4.4, -8.6), **flat(-100, .06))
TOUCH = strike(WIND, right_foot=np.array([-4, 9]), left_foot=np.array([4, -9]), lean=26, twist=-4, tilt=0, gaze=.7, shift=np.array([0, -1.6]),
               right_hand=(3.4, 2.6, -9.4), **flat(0, .04))
CARVE = strike(WIND, right_foot=np.array([-3.4, 7]), left_foot=np.array([4.8, -9.4]), lean=26, twist=-58, tilt=8, gaze=.65, shift=np.array([.8, -2]),
               right_hand=(4, 3, -9), **flat(100, .02))
SKID = strike(CARVE, right_foot=np.array([-3.4, 6.2]), lean=29, twist=-74, shift=np.array([1, -2.2]), **flat(134, -.02))
SKID_HELD = strike(SKID, lean=26, twist=-68, **flat(126, -.04))
RISE_UP = strike(LIFT, right_foot=np.array([-3.4, 5.4]), left_foot=np.array([3.4, -5.4]), lean=8, twist=-26, shift=np.array([.3, 0]))
BOUND = [(0, WOUND, None), (2, CROUCH, "out"), (4.5, AIRBORNE, "out"), (7, SWOOP, "in"), (9.25, TOUCH, "linear"), (11, CARVE, "linear"), (13, SKID, "out"),
         (16.5, SKID_HELD, "both"), (20.5, RISE_UP, "both"), (23.5, SHOULDER_DIP, "both"), (26, STAND, "both")]

# Crouched with the tip on the ground behind, then the legs, the back and at last the weapon go up.
COILED = strike(STAND, right_foot=np.array([-8.4, 7.4]), left_foot=np.array([6.6, -7.4]), **lunge(42, 58, -4), gaze=.8, shift=np.array([-.8, 1.6]),
                right_hand=(.5, 8, -6), tip=(-.78, .27, .6), edge=(-.5, .3, -.8))
CHARGE_UPSWING = [(0, strike(STAND, lean=9, twist=6, gaze=.4, right_hand=(2.4, 5.6, -8)), None),
                  (6, strike(COILED, right_foot=np.array([-6, 6]), left_foot=np.array([5, -5.6]), **lunge(20, 48), right_hand=(1, 7, -7),
                             tip=(-.75, -.15, .65), edge=(-.6, .1, -.7)), "both"),
                  (10.5, strike(COILED, **lunge(46, 62, -4), shift=np.array([-.8, 2]), tip=(-.76, .26, .62), edge=(-.5, .3, -.8)), "both"),
                  (12, COILED, "both")]

SCRAPE = strike(COILED, right_foot=np.array([-6, 7]), left_foot=np.array([5, -6.6]), lean=36, twist=6, tilt=0, gaze=.6, shift=np.array([0, -.6]), right_hand=(3.4, 7, -7), tip=(-.14, .2, -1), edge=(-.1, -1, -.2))
HEAVE_UP = strike(STAND, right_foot=np.array([-4.4, 6.4]), left_foot=np.array([3.4, -6]), lean=6, twist=-6, gaze=.5, shift=np.array([0, -1.4]),
                  right_hand=(4, -2, -9.6), reach=3, tip=(-.04, -.8, -.6), edge=(0, -.6, .8))
SOAR = strike(STAND, right_foot=np.array([-2.8, 2.6]), left_foot=np.array([2.6, -2.4]), lean=-10, twist=-16, gaze=.4, lift=3, shift=np.zeros(2),
              right_hand=(4, -9.4, -2.6), reach=2, tip=(.1, -.62, .78), edge=(0, .78, .62))
HANG = strike(SOAR, right_foot=np.array([-3.2, 4]), left_foot=np.array([2.8, -3.6]), lean=-14, twist=-10, lift=0, shift=np.array([0, 1]),
              right_hand=(4, -8.6, -3), tip=(.02, -.1, 1), edge=(0, 1, .1))
SAG = strike(STAND, right_foot=np.array([-3.4, 5.6]), left_foot=np.array([2.8, -5]), lean=14, twist=2, gaze=.3, shift=np.array([0, .8]),
             right_hand=(2.6, 5.6, -7.8), tip=(-.5, -.45, .75), edge=(-.8, .1, -.5))
UPSWING = [(0, COILED, None), (2, strike(COILED, **lunge(45, 64, -4), shift=np.array([-.8, 2.2])), "both"),
           # The hips and the shoulders are already unwound while the blade still lies on the ground.
           (4.5, strike(COILED, lean=34, twist=26, tilt=0, shift=np.array([0, .4]), right_hand=(2, 7, -7), tip=(-.98, -.02, .05),
                        edge=(-.1, -.5, -.8)), "in"),
           (6, SCRAPE, "linear"), (8, HEAVE_UP, "linear"), (10, SOAR, "linear"), (12, HANG, "out"), (15, SAG, "in"), (17, SAG, "out"),
           (24, STAND, "both")]

# The flat of the blade is the shield: right hand on the grip, left palm behind the far end of the blade.
BLOCK = strike(STAND, right_foot=np.array([-4, 5.6]), left_foot=np.array([3.4, -4.6]), lean=9, twist=6, gaze=.8, shift=np.array([0, .8]),
               right_hand=(-4.6, 7.2, -7.8), reach=22, palm=3.2, tip=(.93, -.36, -.1), edge=(.36, .93, 0))


def guard(t):
    if t <= 4:
        return at([(0, strike(BLOCK, lean=5, shift=np.array([0, .2]), right_hand=(-4.6, 6.2, -8.4)), None),
                   (2, strike(BLOCK, lean=12, shift=np.array([0, 1.2])), "out"), (4, BLOCK, "both")], t)
    breath = wave(t - 4, 40)
    return pose(BLOCK, lean=BLOCK["lean"] + .7 * breath, right_hand=np.array(BLOCK["right_hand"]) + np.array([0, .2, 0]) * breath)


JOLT = strike(BLOCK, lean=-9, twist=13, shift=np.array([0, 3.4]), right_hand=(-4.6, 7, -6.2), tip=(.91, -.41, .03), edge=(.41, .91, .1))
GUARD_HIT = [(0, BLOCK, None), (1.25, JOLT, "out"), (3, strike(JOLT, lean=-5, shift=np.array([0, 3])), "both"),
             (6, strike(BLOCK, lean=11, shift=np.array([0, .5])), "both"), (8, BLOCK, "both")]

# A push kick under the raised blade. The left foot carries the weight.
PIVOT_FOOT = np.array([1.6, -.6])
CHAMBER = strike(BLOCK, left_foot=PIVOT_FOOT, right_foot=np.array([-2.4, -5]), right_up=6, lean=-6, twist=10, shift=np.array([.6, 1]),
                 right_hand=(-5.4, 5.6, -7.8), tip=(.89, -.45, -.04), edge=(.45, .89, 0))
SHOVE = strike(BLOCK, left_foot=PIVOT_FOOT, right_foot=np.array([-1.4, -14]), right_up=13.5, lean=-20, twist=16, tilt=-3, gaze=.8,
               shift=np.array([.6, -3.4]), right_hand=(-6, 4.4, -8), tip=(.86, -.51, -.04), edge=(.51, .86, 0))
KICK = [(0, BLOCK, None), (2.75, CHAMBER, "both"), (4, strike(CHAMBER, right_foot=np.array([-2, -9]), right_up=10, lean=-12, shift=np.array([.6, -.6])), "in"),
        (5.5, SHOVE, "out"), (7, SHOVE, "linear"), (9.5, CHAMBER, "both"), (14, BLOCK, "both")]



# ---- Thrown to the ground ----
# The hunter faces the blow and falls on the back, feet towards it. "tilt" rolls a lying body: negative to its right.

NEUTRAL_ITEM = rx(-math.pi / 2) @ ry(math.pi) @ ry(math.pi / 2)  # how the game holds an item in a hanging hand


def feet(right, left, right_up=0, left_up=0):
    return dict(plant=1, right_foot=np.array(right, float), left_foot=np.array(left, float), right_up=right_up, left_up=left_up)


STANDING = pose(blade=NEUTRAL_ITEM, **feet((-1.9, 0), (1.9, 0)))
ITEM_BESIDE = dict(tip=(-1, .02, -.12), edge=(0, 0, -1))  # flat on the ground, away from the body


def hands(p, right=None, left=None):
    """Directions of the arms as seen from the ground, not from the turned body."""
    body = matrix(np.radians([p["lean"], p["twist"], p["tilt"]]))
    out = pose(p)
    for name, direction in (("right_hand", right), ("left_hand", left)):
        if direction is not None:
            out[name] = body.T @ np.array(direction, float)
    return out


def laid(p, tip, edge):
    """The blade rests on the ground, as low as the hand that holds it lets it."""
    bones = solve(p)
    body = matrix(bones["body"][0])
    grip = body @ (SHOULDER["right"] + matrix(bones["right_arm"][0]) @ HAND["right"] - PIVOT) + PIVOT
    height = GROUND - grip[1] + bones["body"][1][1] / SCALE
    for slope in np.arange(-.4, .4, .01):
        turned = blade((tip[0], -slope, tip[2]), edge)
        if max((turned @ corner)[1] for corner in WEAPON) <= height - .4:
            break
    return pose(p, blade=body.T @ turned)


def thrown(weight, start, end):
    """The same fall for every hunter. weight: 0 without weapon, 1 weapon in hand, 2 weapon on the back."""
    free = dict(plant=0, hold=0, pack=float(weight == 2))
    armed = weight == 1
    # The weapon on the back is under the hunter, who ends up leaning on one side of it.
    rest = -13 if weight == 2 else -3

    def key(right, left, item=None, **changes):
        item = item or ITEM_BESIDE
        p = hands(strike(**{**free, **changes}, **item), right, left)
        return laid(p, **item) if armed and item["tip"][1] >= 0 else p  # y goes down: this one is on the ground

    # The chest is struck first: it goes back while the head, the arms and the feet are still in front.
    struck = key((-3, 4, -9), (3.5, 3, -9), dict(tip=(-.75, -.6, .5), edge=(-.6, .2, -.8)) if armed else dict(tip=(-.5, .5, -.8), edge=(0, -.6, -.6)),
                 lean=-14, head=24, right_leg=-16, left_leg=-28, spread=4, lift=1.5)
    flying = key((-6, -1.5, -7), (6.5, -2.5, -6.5), dict(tip=(-.95, -.3, .15), edge=(-.2, .5, -.8)) if armed else dict(tip=(-.8, -.2, -.6), edge=(0, -.6, -.6)),
                 lean=-50, head=30, right_leg=-40, left_leg=-56, spread=5, lift=6)
    falling = key((-8.5, -.5, -4), (8.5, -1.5, -4), dict(tip=(-1, -.12, 0), edge=(0, .3, -1)),
                  lean=-77, head=24, right_leg=-84, left_leg=-98, spread=6, lift=4.5)
    landed = key((-9.5, .6, -1), (9.5, .3, -1), lean=-86, head=10, right_leg=-108, left_leg=-118, spread=7, tilt=rest / 2)
    bounce = key((-9, -1.4, -1.5), (9, -2, -1.5), dict(tip=(-1, .06, -.1), edge=(0, 0, -1)),
                 lean=-82, head=16, right_leg=-88, left_leg=-96, spread=9, tilt=rest / 2, lift=1.8)
    down = key((-9.6, 1.1, 1.5), (9.6, 1.1, 2), lean=-86, head=6, right_leg=-83, left_leg=-84, spread=11, tilt=rest)
    breath = pose(down, head=9)
    # Rolls to the right, over the arm that will push.
    curl = key((-9, 3.7, 0), (-2, 5, -8), lean=-74, twist=-6, tilt=-38, head=20, right_leg=-86, left_leg=-72, spread=3)
    prop = key((-9, 3.4, 1), (-3, 7, -6.5), lean=-34, twist=-16, tilt=-40, head=14, right_leg=-74, left_leg=-62, spread=24)
    # The lower leg sweeps back around the hip, close to the ground, until the hunter is on one knee.
    sweep = key((-7, 7, -2), (1, 7, -7), lean=2, twist=-8, tilt=-24, head=4, right_leg=0, left_leg=-58, spread=60)
    kneel = key((-4.5, 9, -1.5), (3.5, 6.5, -6.5), dict(tip=(-1, .04, .25), edge=(-.2, 0, -1)),
                lean=36, twist=4, tilt=-12, head=-8, spread=8,
                **{**feet((-2.6, 9), (3, -8)), "plant": 0, "right_leg": 54, "left_leg": -46})
    push = key((-3, 9, -3), (2.5, 7, -7), dict(tip=(-.75, 0, .75), edge=(-.5, 0, -.5)),
               lean=27, twist=4, tilt=-3, head=-8, **feet((-2.6, 7), (2.8, -6.5)))
    if armed:
        rise = strike(UNLOAD, lean=15, twist=2, hold=.6, pack=0.)
    else:
        rise = key((-2, 9.6, -2), (2, 9.8, -2.5), dict(tip=(-.2, .3, -1), edge=(0, -1, -.3)), lean=9,
                   **feet((-2.2, 2.6), (2.2, -2.4)))
    return [(0, start, None), (1.5, struck, "out"), (5, flying, "linear"), (8, falling, "linear"), (10, landed, "in"), (12, bounce, "out"), (14.5, down, "in"),
            (20, breath, "both"), (25, down, "both"), (29, curl, "both"), (32, prop, "both"), (34.5, sweep, "linear"), (37, kneel, "out"), (39.5, push, "both"),
            (42, rise, "both"), (44, end, "both")]


DOWNED = thrown(0, STANDING, STANDING)
DOWNED_ON_BACK = thrown(2, pose(STANDING, pack=1.), pose(STANDING, pack=1.))
DOWNED_ARMED = thrown(1, STAND, STAND)


def idle(t):
    b = wave(t, 60)
    return pose(GUARD, lean=GUARD["lean"] + 1.3 * b, twist=GUARD["twist"] + .8 * wave(t, 60, 1, .2),
                right_leg=17 + .8 * b, left_leg=-15 - .8 * b,
                right_hand=np.array(GUARD["right_hand"]) + np.array([0, .35, 0]) * wave(t, 60, 1, .1),
                blade=rx(math.radians(1.1 * wave(t, 60, 1, .15))) @ GUARD["blade"])


def walk(t):
    # Two steps per loop. The load drops on each step, slightly after the foot lands.
    step, drop = wave(t, 16), wave(t, 16, 2, .12)
    return pose(GUARD, lean=9 + 2 * drop, twist=GUARD["twist"] + 5 * step, tilt=2.2 * wave(t, 16, 1, .1), spread=2,
                right_leg=34 * step, left_leg=-34 * step,
                right_hand=np.array(GUARD["right_hand"]) + np.array([0, .55, 0]) * drop,
                blade=rx(math.radians(2.6 * wave(t, 16, 2, .25))) @ GUARD["blade"])


# Both arms only: the hunter may walk meanwhile. The blade lies across the body, edge up, and the other hand rubs it.
STROKE_TICKS = 10


def whet(t):
    out = EASE["both"](min(1, t / 6)) if t <= 6 else 1 - EASE["both"]((t - 6) / 4)
    lifted = max(0, math.sin(math.pi * (t - 6) / 4)) if t > 6 else 0  # the stone comes back above the edge
    p = pose(right_hand=(-.6, 8.6, -5.4 - .5 * out), blade=blade((1, .2 - .03 * out, -.2), (.1, -1, -.25)))
    return pose(p, left_hand=np.array([-3.4 + 6.6 * out, 5.2 - 2.4 * lifted, -8.2]))


# Arm wrestling. The other hunter stands 1.8 blocks away and does the same with the opposite lead, so both fists have to be at the same place in
# the world: over the middle of the barrel, moving to the left of whoever wins and down to the wood.
WRESTLING_STEPS = 6  # on each side of the balance, must match WrestlingPoses
WRESTLING_TREMBLE = 10
FIST_AHEAD, FIST_HIGH, FIST_ASIDE, FIST_DROPS = .9 * 16 / SCALE + .4, GROUND - 21.5 / SCALE, 5.5, 2.9


def wrestling(lead):
    """@param lead from -1, the hand of this hunter pinned, to 1"""
    def source(t):
        effort = .5 * wave(t, WRESTLING_TREMBLE, 1) + .3 * wave(t, WRESTLING_TREMBLE, 3, .3)
        turn = -30 - 8 * lead  # the right shoulder goes first, and keeps the heads apart
        fist = np.array([FIST_ASIDE * lead + .25 * effort, FIST_HIGH + FIST_DROPS * abs(lead) ** 2, -FIST_AHEAD])
        p = pose(lean=20 + 2 * lead, twist=turn, tilt=6 * lead, gaze=.8, plant=1., head=4,
                 right_foot=np.array([-3., 1.]), left_foot=np.array([3.2, 7.]), left_hand=(-1, 6.5, -6.5))
        # The hand is given from the shoulder of a body that leans, so it takes a few rounds to be on the spot.
        for _ in range(12):
            bones = solve(p)
            body, offset = matrix(bones["body"][0]), bones["body"][1] / SCALE * [1, -1, 1]
            hand = body @ (SHOULDER["right"] + matrix(bones["right_arm"][0]) @ HAND["right"] - PIVOT) + PIVOT + offset
            miss = fist - hand
            p = pose(p, right_hand=body.T @ (fist - offset - PIVOT) + PIVOT - SHOULDER["right"],
                     shift=p["shift"] + np.array([0, max(-2, min(2, miss[2]))]))
        return p
    return source


# ---- Focus attack ----
# A small sweep that looks for a wound, then the big attack that bursts it: together, one movement of 80 ticks.

def seen(p, **hands_to):
    """Arms that point where they should as seen from the ground, whatever the body does."""
    body = matrix(np.radians([p["lean"], p["twist"], p["tilt"]]))
    return pose(p, **{hand: body.T @ np.array(to, float) for hand, to in hands_to.items()})


# The left arm points at the wound, the weapon waits low behind the right hip.
FOCUS_AIM = seen(strike(STAND, right_foot=np.array([-4, 6.4]), left_foot=np.array([3, -5.6]), lean=5, twist=30, gaze=.95, shift=np.array([-.4, 1.2]),
                        hold=0, tip=(-.5, .2, .85), edge=(-.75, -.5, -.3)), left_hand=(-.6, .2, -10), right_hand=(-4.5, 8, 4.5))
FOCUS_TENSE = strike(FOCUS_AIM, lean=7, twist=34, shift=np.array([-.6, 1.9]), tip=(-.52, .2, .85), edge=(-.75, -.5, -.3))
# The torso wrings first, the arms follow.
FOCUS_WRING = seen(strike(FOCUS_AIM, right_foot=np.array([-5, 5.6]), left_foot=np.array([4.2, -5]), **lunge(22, 50), gaze=.9, shift=np.array([-1, 1.4]),
                          hold=.1, **flat(-112, .06)), right_hand=(-7.5, 5.5, 1), left_hand=(3.5, 5, -7))
FOCUS_PLUNGE = seen(strike(STAND, right_foot=np.array([-5.8, 4.8]), left_foot=np.array([5, -5.4]), **lunge(58, 18), gaze=.7, shift=np.array([-.4, 1.6]),
                           hold=.75, **flat(-52, .04)), right_hand=(-3.4, 8, -5.4), left_hand=(1, 8, -5))
FOCUS_SWEPT = seen(strike(STAND, right_foot=np.array([-6, 4.6]), left_foot=np.array([5.2, -5.6]), **lunge(58, -30), gaze=.65, shift=np.array([.6, 1.4]),
                          hold=1, **flat(62, .03)), right_hand=(4, 8, -5), left_hand=(3, 8, -5))
FOCUS_DRAGGED = seen(strike(FOCUS_SWEPT, **lunge(54, -42), shift=np.array([1, 1.6]), **flat(92, .04)), right_hand=(6, 7, -3.4), left_hand=(5, 7, -4))
FOCUS_HEAVY = seen(strike(FOCUS_SWEPT, **lunge(48, -44), gaze=.7, shift=np.array([.9, 1.7]), **flat(98, .08)), right_hand=(6, 7.4, -3), left_hand=(5, 7, -4))
# It gets up with the blade still hanging on the left, then everything goes up at once.
FOCUS_RISES = seen(strike(STAND, right_foot=np.array([-4.8, 4]), left_foot=np.array([4.2, -4.4]), **lunge(20, -28), gaze=.8, shift=np.array([.6, .8]),
                          tip=(.8, .42, -.35), edge=(.2, .2, 1)), right_hand=(4.6, 8, -5.4), left_hand=(3, 8, -5))
FOCUS_MAST = seen(strike(STAND, right_foot=np.array([-3.4, -3]), left_foot=np.array([3, 2.6]), right_up=5, lean=-9, twist=2, gaze=.8, shift=np.array([0, -.4]),
                         reach=2.5, tip=(.03, -1, .04), edge=(0, -.04, -1)), right_hand=(3.8, -9, -3.4), left_hand=(-3, -9, -3.4))
FOCUS_STEP = seen(strike(STAND, right_foot=np.array([-4, -6.4]), left_foot=np.array([3.4, 6.4]), lean=4, twist=6, tilt=1, gaze=.8, shift=np.array([0, -.8]),
                         reach=2.5, tip=(-.12, -.96, .16), edge=(0, -.16, -.96)), right_hand=(3.8, -8.4, -4), left_hand=(-3, -8.4, -4))
FOCUS_PASS = seen(strike(STAND, right_foot=np.array([-4, 1.4]), left_foot=np.array([3.8, -.6]), left_up=3.4, lean=6, twist=9, tilt=3, gaze=.8,
                         shift=np.array([0, -.4]), reach=2.5, tip=(-.3, -.9, .26), edge=(-.1, -.26, -.96)), right_hand=(3.6, -7.6, -5), left_hand=(-3, -7.6, -5))
# Wide legs, the torso leaning to the left, the blade over the right shoulder: all the weight pushes.
FOCUS_PUSH = seen(strike(STAND, right_foot=np.array([-7.4, 6]), left_foot=np.array([6.8, -6.8]), lean=10, twist=16, tilt=18, gaze=.8, shift=np.array([.8, -.6]),
                         reach=2.5, tip=(-.62, -.72, .32), edge=(-.35, -.1, -.93)), right_hand=(3.2, -7, -5.4), left_hand=(-3.6, -7, -5))
FOCUS_GATHER = seen(strike(FOCUS_PUSH, lean=6, twist=22, tilt=19, shift=np.array([.6, .4]), tip=(-.6, -.62, .5), edge=(-.35, -.4, -.85)),
                    right_hand=(3, -8, -4), left_hand=(-3.8, -8, -4))
# Over the shoulder and down to the ground, in front of the left foot.
FOCUS_OVER = seen(strike(STAND, right_foot=np.array([-6, 6.4]), left_foot=np.array([5.4, -7.6]), lean=14, twist=6, tilt=6, gaze=.6, shift=np.array([.4, -1.4]),
                         reach=3, tip=(-.1, -.9, -.44), edge=(0, .44, -.9)), right_hand=(4, -5.4, -8), left_hand=(-2.6, -5.4, -8))
FOCUS_BLOW = seen(strike(STAND, right_foot=np.array([-6.4, 6.4]), left_foot=np.array([5.8, -8]), **lunge(44, -14), gaze=.55, shift=np.array([.4, -2]),
                         tip=(.24, .16, -1), edge=(0, 1, .16)), right_hand=(4, 6.4, -7.6), left_hand=(0, 6.4, -7))
FOCUS_CRUSH = seen(strike(FOCUS_BLOW, right_foot=np.array([-7, 6.4]), left_foot=np.array([6.4, -8.4]), **lunge(52, -20), shift=np.array([.6, -1.6]),
                          tip=(.4, .1, -1), edge=(0, 1, .1)), right_hand=(4.4, 6.6, -7), left_hand=(1, 6.6, -7))
FOCUS_REST = seen(strike(FOCUS_CRUSH, **lunge(42, -20), gaze=.6, shift=np.array([.5, -1]), tip=(.88, .1, -.5), edge=(.2, 1, .2)),
                  right_hand=(4, 7, -6.4), left_hand=(1.4, 7, -6))
FOCUS_LIFT = strike(CARRY, lean=7, twist=-4, right_hand=(3, 5, -8.6), tip=(.02, -.85, -.55), edge=(-.5, .3, -.6))

FOCUS = [(0, STAND, None), (4, FOCUS_AIM, "both"), (11, FOCUS_TENSE, "both"), (12, FOCUS_WRING, "in"), (14, FOCUS_PLUNGE, "in"), (16, FOCUS_SWEPT, "linear"),
         (18, FOCUS_DRAGGED, "out"), (23, FOCUS_HEAVY, "both"), (27, FOCUS_RISES, "both"), (29, FOCUS_MAST, "in"), (31, FOCUS_STEP, "out"),
         (35, FOCUS_PASS, "both"), (39, strike(FOCUS_STEP, right_foot=np.array([-4.4, 6]), left_foot=np.array([4.2, -6.6]), lean=8, twist=11, tilt=7,
                                             tip=(-.45, -.83, .3), edge=(-.2, -.2, -.94)), "both"),
         (45, FOCUS_PUSH, "both"), (59, strike(FOCUS_PUSH, lean=13, tilt=20, shift=np.array([1, -1.4]), tip=(-.62, -.72, .32), edge=(-.35, -.1, -.93)), "both"),
         (62, FOCUS_GATHER, "both"), (64, FOCUS_OVER, "in"), (65.5, FOCUS_BLOW, "linear"), (66.5, FOCUS_CRUSH, "out"), (69, FOCUS_REST, "both"),
         (74, FOCUS_REST, "linear"), (77, FOCUS_LIFT, "both"), (80, STAND, "both")]
# The big attack begins here, only when the sweep met a wound. Without one the weapon goes back to the shoulder.
FOCUS_CUT, FOCUS_SMALL = 23, 34
FOCUS_ALONE = [*(key for key in FOCUS if key[0] <= FOCUS_CUT), (28, LIFT, "both"), (31, SHOULDER_DIP, "both"), (FOCUS_SMALL, STAND, "both")]


def focus(start):
    def source(t):
        p = at(FOCUS, start + t)
        # All its strength against the weight of the blade: the torso and the arms tremble.
        effort = max(0, 1 - abs(start + t - 53.5) / 9) ** .5
        shake = effort * (wave(t, 5) + .5 * wave(t, 3, shift=.3))
        return pose(p, lean=p["lean"] + 1.1 * shake, twist=p["twist"] + .7 * shake, blade=rx(math.radians(1.3 * shake)) @ p["blade"])
    return source


def sample(source, tick):
    return source(tick) if callable(source) else at(source, tick)


ANIMATIONS = {
    # name: (source, ticks, sampling step in ticks or list of ticks, loop). "hold" keeps the last pose until something else plays.
    "great_sword_draw": (DRAW, 8, .25, "hold_on_last_frame"),
    "great_sword_sheathe": (SHEATHE, 16, .5, False),
    "great_sword_idle": (idle, 60, 5, True),
    "great_sword_walk": (walk, 16, 1, True),
    # A number is the tick the loop goes back to.
    "great_sword_charge": (strain(CHARGE), 72, CHARGE_FRAMES, "hold_on_last_frame"),
    "great_sword_charge_heavy": (strain(CHARGE_HEAVY), 72, CHARGE_FRAMES, "hold_on_last_frame"),
    "great_sword_charge_fall": (strain(CHARGE_FALL), 72, CHARGE_FRAMES, "hold_on_last_frame"),
    "great_sword_cleave": (CLEAVE, 26, .25, "hold_on_last_frame"),
    "great_sword_charge_upswing": (strain(CHARGE_UPSWING), 72, CHARGE_FRAMES, "hold_on_last_frame"),
    "great_sword_cleave_heavy": (CLEAVE_HEAVY, 30, .25, "hold_on_last_frame"),
    "great_sword_cleave_fall": (CLEAVE_FALL, 48, .25, "hold_on_last_frame"),
    "great_sword_sweep": (SWEEP, 18, .25, "hold_on_last_frame"),
    "great_sword_tackle": (TACKLE, 18, .25, "hold_on_last_frame"),
    "great_sword_bound": (BOUND, 26, .25, "hold_on_last_frame"),
    "great_sword_upswing": (UPSWING, 24, .25, "hold_on_last_frame"),
    "great_sword_focus_strike": (FOCUS_ALONE, FOCUS_SMALL, .25, "hold_on_last_frame"),
    "great_sword_focus_finish": (focus(FOCUS_CUT), 80 - FOCUS_CUT, .25, "hold_on_last_frame"),
    "great_sword_guard": (guard, 44, 1, 4),
    "great_sword_guard_hit": (GUARD_HIT, 8, .25, "hold_on_last_frame"),
    "great_sword_kick": (KICK, 14, .25, "hold_on_last_frame"),
    # The hunter is thrown to the ground: weapon in hand, weapon on the back, anything else.
    "great_sword_downed": (DOWNED_ARMED, 44, .25, "hold_on_last_frame"),
    "great_sword_downed_on_back": (DOWNED_ON_BACK, 44, .25, False),
    "downed": (DOWNED, 44, .25, False),
    "whetstone": (whet, STROKE_TICKS, 1, True),
    **{f"arm_wrestling_{step}": (wrestling(step / WRESTLING_STEPS - 1), WRESTLING_TREMBLE, 1, True) for step in range(2 * WRESTLING_STEPS + 1)},
    "roll": (ROLL, 12, .5, False),
    "roll_armed": (ROLL_ARMED, 12, .5, "hold_on_last_frame"),
}


def bake(source, ticks, step, loop):
    frames = []
    for tick in step if isinstance(step, list) else [i * step for i in range(round(ticks / step) + 1)]:
        frames.append((tick, solve(sample(source, 0 if loop is True and tick == ticks else tick))))
    names = {name for _, bones in frames for name in bones}
    out = {}
    for name in sorted(names):
        rotation, position = {}, {}
        turns = [bones.get(name, (np.zeros(3),))[0] for _, bones in frames]
        if name != "body":
            # Held animations are unrolled from their end, so that they finish on the very angles the idle starts with.
            order = range(len(turns)) if loop != "hold_on_last_frame" else range(len(turns) - 1, -1, -1)
            for i, previous in zip(order[1:], order):
                turns[i] = nearest(turns[i], turns[previous], name)
        for (tick, bones), angles in zip(frames, turns):
            offset = bones.get(name, (0, np.zeros(3)))[1]
            key = str(round(tick / 20, 4))
            rotation[key] = [round(float(v), 2) + 0.0 for v in np.degrees(angles)]
            # The body bone already counts upwards; the others are given here downwards.
            up = offset if name == "body" else offset * [1, -1, 1]
            position[key] = [round(float(v), 2) + 0.0 for v in up]
        out[name] = {"rotation": rotation}
        if any(any(v) for v in position.values()):
            out[name]["position"] = position
    result = {"animation_length": ticks / 20, "bones": out}
    if type(loop) is int:
        return {"loopTick": loop / 20, **result}
    return {"loop": loop, **result} if loop else result


def arms_only(animation):
    animation["bones"] = {name: bone for name, bone in animation["bones"].items() if name.endswith(("arm", "item"))}


def mirrored(animation):
    """The same motion with the hands swapped."""
    def flip(name):
        return name.replace("right", "left") if "right" in name else name.replace("left", "right")

    def turn(channel, signs):
        return {key: [round(v * s, 2) + 0.0 for v, s in zip(value, signs)] for key, value in channel.items()}

    signs = {"rotation": (1, -1, -1), "position": (-1, 1, 1)}
    return {**animation, "bones": {flip(name): {channel: turn(keys, signs[channel]) for channel, keys in bone.items()}
                                   for name, bone in animation["bones"].items()}}


MAX_REACH = 3.2


def blade_ends(p):
    """Hilt and tip in blocks from the feet: x to the left, y up, z forward."""
    bones = solve(p)
    offset = bones["body"][1] * [1, -1, 1]
    arm = matrix(bones["right_arm"][0])
    grip = SHOULDER["right"] + arm @ (HAND["right"] + bones["right_item"][1])
    ends = []
    for point in (grip, grip + p["blade"] @ np.array([0, 31, 0])):
        x, y, z = (matrix(bones["body"][0]) @ (point - PIVOT) + PIVOT) * SCALE + offset
        ends.append(np.array([x, GROUND * SCALE - y, -z]) / 16)
    return ends


def check_reach(name, source, ticks):
    reach = max(math.hypot(tip[0], tip[2]) for _, tip in
                (blade_ends(sample(source, i / 4)) for i in range(ticks * 4 + 1)))
    assert reach <= MAX_REACH, f"{name} reaches {reach:.2f} blocks"


def nearest(angles, last, bone):
    """Same orientation, written with the angles closest to the previous ones, so that nothing spins between keys."""
    options = [angles]
    if bone != "right_item":
        options.append(np.array([angles[0] + math.pi, math.pi - angles[1], angles[2] + math.pi]))
    options = [a - 2 * math.pi * np.round((a - last) / (2 * math.pi)) for a in options]
    return min(options, key=lambda a: float(np.abs(a - last).sum()))


def follow(animation, previous, tick):
    """The blade makes a full turn from guard to guard. Until this tick, count its angles from where the previous
    animation stopped, then switch to those of the guard: both ends can be faded without a spin."""
    for name, bone in animation["bones"].items():
        turns = bone["rotation"]
        last = np.radians(list(previous["bones"][name]["rotation"].values())[-1])
        for key in list(turns):
            if float(key) * 20 >= tick:
                turns[key] = {"vector": turns[key], "easing": "constant"}
                break
            last = nearest(np.radians(turns[key]), last, name)
            turns[key] = [round(float(v), 2) + 0.0 for v in np.degrees(last)]


def unwind(animation, tick, turn):
    """A full turn is the same pose as none: go back to 0 there, so that a later fade does not spin backwards."""
    turns = animation["bones"]["body"]["rotation"]
    for key in list(turns):
        if float(key) * 20 >= tick:
            turns[key] = [round(angle - full, 2) for angle, full in zip(turns[key], turn)]
    first = next(key for key in turns if float(key) * 20 >= tick)
    turns[first] = {"vector": turns[first], "easing": "constant"}


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft") / "player_animations"
    folder.mkdir(parents=True, exist_ok=True)
    baked = {}
    for name, spec in ANIMATIONS.items():
        check_reach(name, *spec[:2])
        animation = baked[name] = bake(*spec)
        if name == "great_sword_cleave":
            follow(animation, baked["great_sword_charge"], 12)
        if name.startswith("roll"):
            unwind(animation, 9.5, (360, 0, 0))
        if name == "great_sword_cleave_fall":
            unwind(animation, 18, (0, -360, 0))
        if name.startswith("arm_wrestling"):
            del animation["bones"]["right_item"]
        if name == "whetstone":
            arms_only(animation)
            write(folder, "whetstone_main_hand", mirrored(animation))
        write(folder, name, animation)


def write(folder, name, animation):
    text = json.dumps({"format_version": "1.8.0", "animations": {name: animation}})
    # One line per bone channel.
    text = text.replace('"rotation": {', '\n      "rotation": {').replace('"position": {', '\n      "position": {')
    text = text.replace('"bones": {', '"bones": {\n    ').replace("}}, ", "}},\n    ")
    json.loads(text)
    (folder / f"{name}.json").write_text(text + "\n", newline="\n")


if __name__ == "__main__":
    main()

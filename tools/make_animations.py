"""Builds the greatsword and roll animations. Needs numpy.

Usage: python tools/make_animations.py [assets/traque folder]

Poses are written as "where the hands and the blade are", and the bone angles are worked out from that.
Units are model pixels: x to the player's left, y down (ground at 24), z backwards.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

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


# Must match SheathedWeaponLayer: middle of the weapon on the back, turned by BACK_TILT degrees.
BACK_CENTRE, BACK_TILT = np.array([0.5, 6.5, 4.6]), -34
GRIP_TO_CENTRE = 12.2
BACK_BLADE = rz(math.radians(BACK_TILT))
BACK_GRIP = BACK_CENTRE - BACK_BLADE @ np.array([0, GRIP_TO_CENTRE, 0])

DEFAULT = dict(lean=0, twist=0, tilt=0, lift=0, right_leg=0, left_leg=0, spread=0, tuck=0, head=0,
               right_hand=HAND["right"], left_hand=HAND["left"], hold=0, reach=4, blade=BACK_BLADE, back=0)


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
    target = wanted + p["blade"] @ np.array([0, p["reach"], 0]) - SHOULDER["left"]
    free = slerp_direction(p["left_hand"], target, p["hold"])
    left = aim(HAND["left"], free)
    miss = np.linalg.norm(target) - np.linalg.norm(HAND["left"])
    bones["left_arm"] = [euler(left), unit(target) * max(-1.0, min(2.5, miss)) * p["hold"]]

    for side, sign in (("right", 1), ("left", -1)):
        planted = body.T @ rz(math.radians(p["spread"] * sign)) @ rx(math.radians(p[side + "_leg"]))
        tucked = rx(math.radians(-118)) @ rz(math.radians(6 * sign))
        bones[side + "_leg"] = [euler(slerp_matrix(planted, tucked, p["tuck"])), np.zeros(3)]
    if p["head"]:
        bones["head"] = [np.array([math.radians(p["head"]), 0, 0]), np.zeros(3)]

    # Keep the lowest point of the player on the ground.
    low = max(point[1] for box in boxes(bones, body, np.zeros(3)).values() for point in box)
    bones["body"] = [np.radians([p["lean"], p["twist"], p["tilt"]]),
                     np.array([0, (low - GROUND) * SCALE - p["lift"], 0])]
    return bones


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


def wave(t, length, times=1, shift=0.0):
    return math.sin(2 * math.pi * (times * t / length + shift))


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


def sample(source, tick):
    return source(tick) if callable(source) else at(source, tick)


ANIMATIONS = {
    # name: (source, ticks, sampling step in ticks, loop). "hold" keeps the last pose until something else plays.
    "great_sword_draw": (DRAW, 8, .25, "hold_on_last_frame"),
    "great_sword_sheathe": (SHEATHE, 16, .5, False),
    "great_sword_idle": (idle, 60, 5, True),
    "great_sword_walk": (walk, 16, 1, True),
    "roll": (ROLL, 12, .5, False),
    "roll_armed": (ROLL_ARMED, 12, .5, "hold_on_last_frame"),
}


def bake(source, ticks, step, loop):
    frames = []
    for i in range(round(ticks / step) + 1):
        tick = i * step
        frames.append((tick, solve(sample(source, 0 if loop is True and tick == ticks else tick))))
    names = {name for _, bones in frames for name in bones}
    out = {}
    for name in sorted(names):
        rotation, position = {}, {}
        turns = [bones.get(name, (np.zeros(3),))[0] for _, bones in frames]
        if name != "body":
            # Held animations are unrolled from their end, so that they finish on the very angles the idle starts with.
            order = range(len(turns)) if loop in (True, False) else range(len(turns) - 1, -1, -1)
            for i, previous in zip(order[1:], order):
                turns[i] = nearest(turns[i], turns[previous])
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
    return {"loop": loop, **result} if loop else result


def nearest(angles, last):
    """Same orientation, written with the angles closest to the previous ones, so that nothing spins between keys."""
    twin = np.array([angles[0] + math.pi, math.pi - angles[1], angles[2] + math.pi])
    options = [a - 2 * math.pi * np.round((a - last) / (2 * math.pi)) for a in (angles, twin)]
    return min(options, key=lambda a: float(np.abs(a - last).sum()))


def unwind(animation, tick):
    """A full turn is the same pose as none: go back to 0 there, so that a later fade does not spin backwards."""
    turns = animation["bones"]["body"]["rotation"]
    for key in list(turns):
        if float(key) * 20 >= tick:
            turns[key] = [round(turns[key][0] - 360, 2), *turns[key][1:]]
    first = next(key for key in turns if float(key) * 20 >= tick)
    turns[first] = {"vector": turns[first], "easing": "constant"}


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/traque") / "player_animations"
    folder.mkdir(parents=True, exist_ok=True)
    for name, spec in ANIMATIONS.items():
        animation = bake(*spec)
        if name.startswith("roll"):
            unwind(animation, 9.5)
        text = json.dumps({"format_version": "1.8.0", "animations": {name: animation}})
        # One line per bone channel.
        text = text.replace('"rotation": {', '\n      "rotation": {').replace('"position": {', '\n      "position": {')
        text = text.replace('"bones": {', '"bones": {\n    ').replace("}}, ", "}},\n    ")
        json.loads(text)
        (folder / f"{name}.json").write_text(text + "\n", newline="\n")


if __name__ == "__main__":
    main()

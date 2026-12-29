"""Builds the animations of the hammer. Needs numpy.

Usage: python tools/make_hammer_animations.py [assets/wyverncraft folder]

It is held like a greatsword, so it goes through some of the same poses (see make_animations.py), at its own pace. The timings are those of
data/wyverncraft/moveset/hammer.json, read from there: change them in the file, then run this.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

import make_animations as base
from make_animations import (ACROSS, APEX, CLEAVE, CLEAVE_FALL, CLEAVE_HEAVY, CLOSED, CRUSH, DIP, FALL, GUARD, HOIST, IMPACT, LIFT, LOADED,
                             OPEN, PAST, SHOULDER_DIP, STAND, SWEEP, UPSWING, WIND, bake, flat, lunge, pose, seen, strain, strike, unwind, wave, write)

MOVES = json.loads((Path(__file__).parent.parent / "src/main/resources/data/wyverncraft/moveset/hammer.json").read_text())


def warp(keys, *anchors, start=STAND):
    """The same poses at other moments. anchors: (tick there, tick here), the rest in between."""
    before, after = zip(*anchors)
    out = [(float(np.interp(t, before, after)), p, ease) for t, p, ease in keys]
    return [(0, start or out[0][1], None), *out[1:]]


def overhead(ticks, a, b):
    return warp(CLEAVE, (0, 0), (5, a), (8, b), (13, b + 5), (26, ticks))


def overhead_across(ticks, a, b):
    """From over the left shoulder."""
    return warp(CLEAVE_HEAVY, (0, 0), (7, a), (10, b), (16.5, b + 5), (30, ticks))


def leaping(ticks, a, b):
    return warp(CLEAVE_FALL, (0, 0), (17, a), (20, b), (30, b + 8), (48, ticks))


def sideways(ticks, a, b):
    return warp(SWEEP, (0, 0), (4, a), (8, b), (18, ticks))


def upwards(ticks, a, b):
    return warp(UPSWING, (0, 0), (6, a), (10, b), (17, b + 9), (24, ticks))


def backhand(ticks, a, b):
    """From the left to the right: the other face of the head strikes."""
    middle = (a + b) / 2
    return [(0, STAND, None), (a * .75, PAST, "both"), (a, CLOSED, "in"), (middle, ACROSS, "linear"), (b, OPEN, "linear"),
            (b + 1.5, WIND, "out"), (b + 5, strike(WIND, twist=30, **flat(-96)), "both"), (ticks - 3, SHOULDER_DIP, "both"), (ticks, STAND, "both")]


IN_THE_AIR = dict(plant=0, right_leg=34, left_leg=-38, spread=8, lift=2)


def falling(ticks, a, b):
    """From the air, legs bent, down on the ground."""
    return [(0, pose(HOIST, **IN_THE_AIR), None), (a, pose(APEX, **IN_THE_AIR), "both"), (a + .55 * (b - a), pose(FALL, **{**IN_THE_AIR, "lift": 1}), "in"),
            (b, IMPACT, "linear"), (b + 1.5, CRUSH, "out"), (b + 5, CRUSH, "linear"), (ticks - 4, SHOULDER_DIP, "both"), (ticks, STAND, "both")]


def spinning(turns, ticks, a, b):
    """Whole turns with the hammer at arm's length, stepping around."""
    held = strike(ACROSS, lean=8, twist=0, right_hand=(3.4, 3, -9.2), right_foot=np.array([-3.2, 1.6]), left_foot=np.array([3.2, -1.6]), **flat(0, -.02))

    def source(t):
        angle = 360 * turns * min(1, max(0, (t - a) / (b - a)))
        step = math.sin(math.radians(angle * 2))
        return pose(held, turn=90 - angle, right_up=2 * max(0, step), left_up=2 * max(0, -step), gaze=0)
    return source


def rolling(turns, ticks, a, b):
    """Like a wheel, head first, with the hammer stretched out over the head."""
    held = pose(lean=0, right_leg=42, left_leg=30, spread=5, tuck=.25, lift=7, right_hand=(4, -9, -3.4), hold=1, reach=3,
                blade=base.blade((0, -.92, .4), (0, .4, .92)))

    def source(t):
        turned = 360 * turns * min(1, max(0, (t - a) / (b - a)))
        if t <= b:
            return pose(held, lean=turned)
        rest = 360 * turns
        done = [(b, pose(held, lean=rest), None), (b + 3, pose(IMPACT, lean=rest + 34), "out"), (ticks - 2, pose(SHOULDER_DIP, lean=rest + DIP["lean"]), "both"),
                (ticks, pose(STAND, lean=rest + GUARD["lean"]), "both")]
        return base.at(done, t)
    return source


# ---- Focus attack ----
# One movement of 110 ticks, cut into four attacks: a blow from the side, two whole turns to the left that hit in front, then one down on the ground.
# The hammer pulls the body along: the hips lead, the hammer arrives last. All angles count to the left and never go back.

def curve(*points):
    """Smooth through all these (tick, value), without going past any of them."""
    x, y = (np.array(values, float) for values in zip(*points))
    slope = np.diff(y) / np.diff(x)
    tangent = np.zeros(len(x))
    for i in range(1, len(x) - 1):
        if slope[i - 1] * slope[i] > 0:
            tangent[i] = 2 / (1 / slope[i - 1] + 1 / slope[i])

    def value(t):
        i = min(len(x) - 2, max(0, int(np.searchsorted(x, t, "right")) - 1))
        length = x[i + 1] - x[i]
        s = min(1, max(0, (t - x[i]) / length))
        return float(y[i] + (y[i + 1] - y[i]) * s * s * (3 - 2 * s) + length * s * (1 - s) * (tangent[i] * (1 - s) - tangent[i + 1] * s))
    return value


# Where the hammer points and where the hips face, in degrees to the left of the target.
HEAD_AT = curve((0, -52), (11, -62), (16, -165), (19, -88), (21, 0), (23, 42), (27, 92), (29.5, 185), (32, 275), (34, 360), (36, 452), (41, 500), (43, 545),
                (44.4, 630), (46, 720), (47.5, 810), (50, 895), (53, 965), (56, 1005))
HIPS_AT = curve((0, 0), (11, -14), (16, -48), (19, -16), (21, 0), (23, 12), (27, 48), (29.5, 140), (32, 268), (34, 356), (36, 400), (41, 462), (43, 525),
                (44.4, 625), (46, 716), (47.5, 760), (50, 850), (53, 975), (56, 1050), (59, 1080))
LEAN_AT = curve((0, 10), (4, 20), (11, 25), (16, 20), (21, 16), (27, 4), (30, -7), (34, 12), (38, -3), (42, -9), (44, -4), (46, 25), (49, 16), (56, 0))
# How much the head of the hammer hangs, or rises when it is negative.
DROP_AT = curve((0, .75), (11, .85), (16, .5), (19, .06), (21, -.02), (27, 0), (34, -.02), (40, .08), (46, 0), (50, -.1), (56, -.75))
# The right foot leaves the ground while the hunter turns on the left leg, twice, then it stamps.
RIGHT_UP = curve((13, 0), (17, 0), (28, 0), (30, 3), (32.5, 0), (36, 0), (39, 7), (41, 7), (43, 0), (48, 0), (50, 3), (52, 0))
LEFT_UP = curve((29, 0), (31.3, 0), (32.7, 2), (34, 0), (43, 0), (44.3, 2), (45.6, 0), (51.5, 0), (53.5, 2.5), (56, 0))
RIGHT_BACK = curve((0, 4.6), (28, 5), (36, 5), (39, 9), (41, 9), (43, 5), (56, 5))


def turning(t):
    local, hips = HEAD_AT(t) - HIPS_AT(t), HIPS_AT(t)
    a, drop = math.radians(local), DROP_AT(t)
    sink = curve((0, .5), (11, 1.8), (21, .4), (34, .4), (46, .4), (56, .4))(t)
    p = strike(STAND, lean=LEAN_AT(t), twist=max(-52, min(52, -.62 * local)), gaze=.35, turn=-hips, hold=1, reach=4,
               right_foot=np.array([-4.6, RIGHT_BACK(t)]), left_foot=np.array([4, -4.6 + .4 * (RIGHT_BACK(t) - 5)]), right_up=RIGHT_UP(t), left_up=LEFT_UP(t),
               shift=np.array([0, sink]), **flat(local, drop))
    # The arms are stretched towards the hammer.
    way = np.array([9 * math.sin(a), 2.5 + 4 * max(0, drop) + 9 * min(0, drop), -9 * math.cos(a)])
    return seen(p, right_hand=way, left_hand=way)


FACING = dict(turn=-1080, right_foot=np.array([-6.4, 5]), left_foot=np.array([5.6, -5.4]))
BRAKE = seen(strike(STAND, **FACING, **lunge(12, -8), gaze=.7, shift=np.array([0, .6]), hold=1, **flat(12, .5)), right_hand=(2, 7.5, -7), left_hand=(2, 7.5, -7))
BEHIND = seen(strike(STAND, **FACING, **lunge(14, -44), gaze=.7, shift=np.array([.4, .4]), hold=1, tip=(.75, .5, .55), edge=(.2, .5, .9)),
              right_hand=(7, 6.5, -3), left_hand=(6, 6.5, -2))
UPWARDS = seen(strike(STAND, **FACING, lean=-6, twist=-10, gaze=.7, shift=np.array([0, .4]), hold=1, reach=3, tip=(.12, -1, .05), edge=(0, -.05, -1)),
               right_hand=(3.8, -9, -3.6), left_hand=(-3, -9, -3.6))
ARCHED = seen(strike(STAND, **FACING, lean=-17, twist=0, gaze=.7, shift=np.array([0, .8]), hold=1, reach=3, tip=(0, -.72, .7), edge=(0, -.7, -.72)),
              right_hand=(3.8, -9.4, -1.6), left_hand=(-3, -9.4, -1.6))
SMASHED = seen(strike(STAND, **{**FACING, "right_foot": np.array([-7.4, 5.6]), "left_foot": np.array([7, -7])}, lean=54, twist=-4, gaze=.5, shift=np.array([0, -1.4]),
                      hold=1, tip=(.02, .2, -1), edge=(0, 1, .2)), right_hand=(4, 6.6, -7.4), left_hand=(-1, 6.6, -7.4))
CRUSHED = strike(SMASHED, lean=60, shift=np.array([0, -1]), tip=(.02, .14, -1), edge=(0, 1, .14))
SPENT = strike(SMASHED, lean=46, twist=-2, gaze=.25, shift=np.array([0, -.8]), tip=(.02, .2, -1), edge=(0, 1, .2))
STANDS_UP = seen(strike(STAND, turn=-1080, lean=14, twist=12, gaze=.4, shift=np.array([0, .4]), hold=1, tip=(-.62, .3, -.6), edge=(-.3, .8, .4)),
                 right_hand=(1.5, 7.5, -7), left_hand=(1.5, 7.5, -7))
# From the last turn on, by tick of the whole movement.
SMASH = [(56, turning(56), None), (59, BRAKE, "both"), (63, BEHIND, "both"), (66, UPWARDS, "in"), (67, ARCHED, "out"), (69, SMASHED, "in"), (70, CRUSHED, "out"),
         (75, CRUSHED, "linear"), (80, SPENT, "both"), (100, SPENT, "linear"), (105, STANDS_UP, "both"), (108, pose(SHOULDER_DIP, turn=-1080), "both"),
         (110, pose(STAND, turn=-1080), "both")]
FOCUS_START = 4  # from standing to where the movement begins
FOCUS_CUTS = {"focus_strike": 0, "focus_turn_1": 26, "focus_turn_2": 42, "focus_finish": 56}


def focus(t):
    if t < FOCUS_START:
        return base.at([(0, STAND, None), (FOCUS_START, turning(FOCUS_START), "both")], t)
    if t <= 56:
        return turning(t)
    p = base.at(SMASH, t)
    if 69 <= t <= 77:  # the shock goes through the body
        p = pose(p, lean=p["lean"] + 1.6 * wave(t - 69, 2) * (1 - (t - 69) / 8), tilt=p["tilt"] + 1.1 * wave(t - 69, 3) * (1 - (t - 69) / 8))
    if 78 <= t <= 102:  # out of breath
        p = pose(p, lean=p["lean"] + 2.4 * math.sin(math.pi * (t - 78) / 24) * wave(t - 78, 12))
    return p


def focus_strike(ticks, *_):
    """The blow from the side, which goes back to the shoulder when it is alone."""
    alone = [(26, turning(26), None), (31, LIFT, "both"), (35, SHOULDER_DIP, "both"), (ticks, STAND, "both")]
    return lambda t: focus(t) if t <= 26 else base.at(alone, t)


def focus_part(name):
    """It begins with the same angles as the one before ends: that one counts again from 0 after each whole turn."""
    start = FOCUS_CUTS[name]
    done = 360 * (HIPS_AT(start) // 360)

    def source(t):
        p = focus(start + t)
        return pose(p, turn=p["turn"] + done)
    return lambda ticks, *_: source


# The hunter walks meanwhile: only the arms move. The hammer rises behind the right shoulder.
RAISED = pose(right_hand=(1.4, -1.8, -8.8), hold=1, reach=3.4, blade=base.blade((-.42, -.72, .7), (-.9, .2, -.4)))
CHARGED = [(0, pose(right_hand=GUARD["right_hand"], hold=1, blade=GUARD["blade"]), None),
           (4, pose(RAISED, right_hand=(1.8, 1, -9)), "in"), (8, pose(RAISED, right_hand=(1.2, -2.6, -8.4)), "out"), (12, RAISED, "both")]
SLIDING = [(0, STAND, None), (6, strike(LOADED, lean=20, twist=48, right_foot=np.array([-5.5, 8]), left_foot=np.array([4.4, -9]), shift=np.array([0, 3.2])), "out"),
           (12, strike(LOADED, lean=22, twist=50, right_foot=np.array([-5.5, 8]), left_foot=np.array([4.4, -9]), shift=np.array([0, 3.4])), "both")]
HELD = 72
HELD_FRAMES = [i / 2 for i in range(24)] + list(range(12, HELD + 1))

SHAPES = {
    "swing": sideways, "side_smash": sideways, "quick_side_blow": sideways, "charged_side_blow": sideways, "spinning_side_smash": sideways,
    "spinning_follow_up": sideways, "spinning_swing": sideways,
    "backswing": backhand, "charged_follow_up": backhand,
    "overhead_smash_1": overhead, "big_bang_1": overhead, "big_bang_3": overhead, "charged_big_bang": overhead,
    "overhead_smash_2": overhead_across, "big_bang_2": overhead_across,
    "upswing": upwards, "big_bang_4": upwards, "charged_upswing": upwards, "charged_brutal_upswing": upwards, "spinning_strong_upswing": upwards,
    "big_bang_finisher": leaping, "charged_brutal_big_bang": leaping,
    "jumping_smash": falling, "jumping_charge_1": falling, "jumping_charge_2": falling, "jumping_charge_3": falling,
    "spinning_bludgeon": lambda *timings: spinning(MOVES["attacks"]["spinning_bludgeon"]["path"][1], *timings),
    "midair_spinning_bludgeon": lambda *timings: rolling(MOVES["attacks"]["midair_spinning_bludgeon"]["path"][1], *timings),
    "focus_strike": focus_strike, "focus_turn_1": focus_part("focus_turn_1"), "focus_turn_2": focus_part("focus_turn_2"), "focus_finish": focus_part("focus_finish"),
}


def whole_turns(animation):
    """A full turn is the same pose as none: count again from 0 after each, so that a fade never spins back."""
    turns = animation["bones"]["body"]["rotation"]
    while True:
        beyond = next(((float(key) * 20, axis, math.copysign(360, value[axis])) for key, value in turns.items() if isinstance(value, list)
                       for axis in (0, 1) if abs(value[axis]) >= 360), None)
        if beyond is None:
            return
        tick, axis, full = beyond
        unwind(animation, tick, [full if i == axis else 0 for i in range(3)])


def until(animation, tick):
    """What it has played when it is cut at this tick."""
    return {"bones": {name: {"rotation": {key: value for key, value in bone["rotation"].items() if float(key) * 20 <= tick + 1e-6}}
                      for name, bone in animation["bones"].items()}}


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft") / "player_animations"
    folder.mkdir(parents=True, exist_ok=True)
    assert SHAPES.keys() == MOVES["attacks"].keys(), SHAPES.keys() ^ MOVES["attacks"].keys()
    for name, shape in SHAPES.items():
        move = MOVES["attacks"][name]
        ticks, (first, last) = move["ticks"], move["hits"]
        source = shape(ticks, first, last)
        base.check_reach(name, source, ticks)
        focused = name.startswith("focus_")
        animation = bake(source, ticks, .5 if callable(source) and not focused else .25, "hold_on_last_frame")
        if focused and name != "focus_strike":
            # The limbs have turned too: their angles go on from there, and are those of the guard again once they no longer move.
            limbs = {"bones": {bone: channels for bone, channels in animation["bones"].items() if bone != "body"}}
            base.follow(limbs, before, 40 if name == "focus_finish" else math.inf)
        whole_turns(animation)
        if focused:
            before = until(animation, FOCUS_CUTS["focus_turn_1"] if name == "focus_strike" else ticks)
        write(folder, f"hammer_{name}", animation)

    charge = bake(strain(CHARGED), HELD, HELD_FRAMES, "hold_on_last_frame")
    base.arms_only(charge)
    write(folder, "hammer_charge", charge)
    write(folder, "hammer_slide", bake(strain(SLIDING), HELD, HELD_FRAMES, "hold_on_last_frame"))


if __name__ == "__main__":
    main()

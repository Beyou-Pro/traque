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
from make_animations import (ACROSS, APEX, CLEAVE, CLEAVE_FALL, CLEAVE_HEAVY, CLOSED, CRUSH, DIP, FALL, GUARD, HOIST, IMPACT, LOADED, OPEN,
                             PAST, SHOULDER_DIP, STAND, SWEEP, UPSWING, WIND, bake, flat, pose, strain, strike, unwind, write)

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


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft") / "player_animations"
    folder.mkdir(parents=True, exist_ok=True)
    assert SHAPES.keys() == MOVES["attacks"].keys(), SHAPES.keys() ^ MOVES["attacks"].keys()
    for name, shape in SHAPES.items():
        move = MOVES["attacks"][name]
        ticks, (first, last) = move["ticks"], move["hits"]
        source = shape(ticks, first, last)
        base.check_reach(name, source, ticks)
        animation = bake(source, ticks, .5 if callable(source) else .25, "hold_on_last_frame")
        whole_turns(animation)
        write(folder, f"hammer_{name}", animation)

    charge = bake(strain(CHARGED), HELD, HELD_FRAMES, "hold_on_last_frame")
    base.arms_only(charge)
    write(folder, "hammer_charge", charge)
    write(folder, "hammer_slide", bake(strain(SLIDING), HELD, HELD_FRAMES, "hold_on_last_frame"))


if __name__ == "__main__":
    main()

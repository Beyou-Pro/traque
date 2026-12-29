"""What the hammers of the scripts `make_<name>_hammer.py` share: boxes, limbs, the shaft, and the two models of each one.
A hammer strikes along x, at both ends of its head. Its paint is that of the great sword of the same name.
"""
import json
import math

import numpy as np
from PIL import Image

from make_greatsword import DENSITY, uv, write_models

FLANKS, ENDS = ("north", "south"), ("west", "east")


def part(name, lo, hi, zone, light=0, angle=0, origin=None, side=None, column=None, row=None, only=None):
    """A box painted from inside its zone, elsewhere in it for each place so that neighbours differ.

    side: another zone for all but the flanks. column, row: where to start in the zones. only: the faces to keep.
    """
    lo, hi = [round(v, 3) for v in lo], [round(v, 3) for v in hi]
    w, h, d = ((hi[i] - lo[i]) * DENSITY for i in range(3))

    def area(zone, wide, high):
        x = (lo[0] + 16) * DENSITY % (max(0, zone[2] - wide) + 1) if column is None else column
        y = (32 - hi[1]) * DENSITY % (max(0, zone[3] - high) + 1) if row is None else row
        return uv(zone, int(x), int(y), wide, high)

    side = side or zone
    front, end, cap = area(zone, w, h), area(side, d, h), area(side, w, d)
    areas = {"south": front, "north": [front[i] for i in (2, 1, 0, 3)], "east": end, "west": end, "up": cap, "down": cap}
    out = {"name": name, "from": lo, "to": hi, "faces": {k: {"uv": v, "texture": "#blade"} for k, v in areas.items() if not only or k in only}}
    if light:
        out["neoforge_data"] = {"block_light": light, "sky_light": light}
    if angle:
        out["rotation"] = {"origin": [round(v, 3) for v in origin], "axis": "z", "angle": angle}
    return out


def both(name, lo, hi, zone, **more):
    """The same on both sides of the shaft."""
    return [part(name, lo, hi, zone, **more), part(name, (16 - hi[0], lo[1], lo[2]), (16 - lo[0], hi[1], hi[2]), zone, **more)]


def limb(name, x, y, joints, zone, tip=None, z=8, **more):
    """Grows from there. joints: direction, length, width and half depth of each one, from the end of the last one.
    Directions: 0 up, 90 towards -x, -90 towards +x, 180 down. tip: the zone of the last joint."""
    out = []
    for i, (direction, long, wide, deep) in enumerate(joints):
        # The model format only turns a box by 45 degrees: the box itself lies the nearest way.
        way = round(direction / 90)
        turn = direction - 90 * way
        half, root = wide / 2, wide * .2
        lo, hi = (((x - half, y - root), (x + half, y + long)), ((x - long, y - half), (x + root, y + half)),
                  ((x - half, y - long), (x + half, y + root)), ((x - root, y - half), (x + long, y + half)))[way % 4]
        last = tip and i == len(joints) - 1
        out.append(part(name, (*lo, z - deep), (*hi, z + deep), tip if last else zone, angle=turn, origin=(x, y, z), row=0 if last else None, **more))
        r = math.radians(direction)
        x, y = x - math.sin(r) * long * .93, y + math.cos(r) * long * .93
    return out


def shaft(fitting, wrap, top, rod=None, pommel=1.9):
    """Pommel, grip, collar, and the rod up to the head."""
    p = pommel
    return [part("pommel", (8 - p, -16, 8 - p), (8 + p, -13.4, 8 + p), fitting), part("grip", (6.9, -13.4, 6.9), (9.1, -3, 9.1), wrap),
            part("collar", (6.3, -3.3, 6.3), (9.7, -1.9, 9.7), fitting), part("rod", (7, -1.9, 7), (9, top, 9), rod or wrap)]


def shining(texture):
    """The same with the power of the hunter in it: nearly white."""
    pixels = np.array(texture).astype(float)
    pixels[..., :3] += (255 - pixels[..., :3]) * .72
    return Image.fromarray(pixels.round().astype(np.uint8))


def write_hammer(assets, name, texture, elements):
    """The model of a hammer, and the one it takes during a powerful charge."""
    lit = [{**element, "neoforge_data": {"block_light": 15, "sky_light": 15}} for element in elements]
    write_models(assets, name + "_power", shining(texture), lit)
    write_models(assets, name, texture, elements)
    model = assets / f"models/item/{name}.json"
    shown = json.loads(model.read_text())
    shown["overrides"] = [{"predicate": {"wyverncraft:power": 1}, "model": f"wyverncraft:item/{name}_power"}]
    model.write_text(json.dumps(shown, indent=2) + "\n", newline="\n")

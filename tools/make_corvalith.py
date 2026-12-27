"""Builds the Corvalith: its geometry, its texture and the texture of what glows. Needs Pillow.

The geometry is written to geometry/corvalith.json, which CorvalithModel reads: this script is the only place that
knows the boxes. Units are pixels of the model, x to the left of the creature, y down, z backwards. Angles in degrees.

Usage: python tools/make_corvalith.py [assets/wyverncraft folder]
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

from make_dummy import LIGHT, clamp, faces, lerp

SIZE = 256
rng = random.Random(41)

NIGHT = ((38, 36, 68), (68, 66, 118), (108, 106, 172))
HIDE = ((96, 84, 88), (134, 120, 122), (164, 149, 146))
BEAK = ((48, 46, 62), (74, 72, 90), (104, 102, 122))
CLAW = ((34, 32, 42), (54, 52, 64), (84, 82, 96))
CRYSTAL = ((104, 48, 178), (156, 84, 226), (214, 158, 255))
CREAM = ((168, 150, 140), (204, 188, 176), (228, 214, 202))
BARE = ((112, 74, 82), (156, 108, 110), (188, 142, 136))
WOUND = ((92, 34, 48), (138, 56, 66), (186, 104, 96))
EYE = (255, 150, 40)


class Bone:
    def __init__(self, name, parent, at, turn=(0, 0, 0)):
        self.name, self.parent, self.at, self.turn, self.boxes = name, parent, at, turn, []
        BONES.append(self)

    def box(self, x, y, z, w, h, d, material, grow=0):
        """grow: pixels added on each side, for what lies over another box."""
        self.boxes.append({"from": (x, y, z), "size": (w, h, d), "material": material, "grow": grow})
        return self


BONES = []


def feather(parent, at, turn, w, length, tip=False, thick=1):
    """A flat plume. It lies backwards from where it grows."""
    name = f"plume_{sum(b.name.startswith('plume_') for b in BONES)}"
    Bone(name, parent, at, turn).box(-w / 2, -thick / 2, 0, w, thick, length, "tipped" if tip else "plume")


def coat(parent, rows, half_width, top, bottom, length, lift=14, tips=()):
    """Rows of plumes over the back and down both sides. rows: distances backwards."""
    for i, z in enumerate(rows):
        shift = 0.5 if i % 2 else 0
        feather(parent, (0, top - .3, z), (lift, 0, 0), 5, length)
        for side in (-1, 1):
            feather(parent, (side * (half_width * .62 + shift), top + .5, z + 1), (lift, side * 7, side * 24), 5, length)
            drop = bottom - top
            for k, share in enumerate((.2, .48, .76)):
                feather(parent, (side * (half_width + .3), top + drop * share + shift, z + k), (lift * .8, side * (lift + 6 * k), side * 80),
                        5, length + (k == 2), tip=k >= 1 and i in tips)


def build():
    # Low and long: the head has to stay within the reach of a blade, whatever the size. Only the crest goes high.
    body = Bone("body", None, (0, 1, 3), (-9, 0, 0))
    body.box(-6, -7, -14, 12, 14, 18, "plume").box(-5, -4, -16, 10, 11, 4, "belly").box(-5, 6, -12, 10, 2, 13, "belly")
    coat("body", (-15, -10, -5, 0), 6, -7, 6, 8, tips=(0, 2))

    neck = Bone("neck", "body", (0, -2, -13), (-11, 0, 0))
    neck.box(-4, -6, -9, 8, 10, 11, "plume").box(-3, 1, -10, 6, 5, 9, "belly")
    coat("neck", (-7, -3), 4, -6, 3, 7, lift=18)

    head = Bone("head", "neck", (0, -2, -8), (26, 0, 0))
    head.box(-4, -5, -7, 8, 8, 8, "face")
    head.box(-3, -4, -13, 6, 5, 6, "beak").box(-2, -3, -16, 4, 6, 3, "beak")
    for side in (-1, 1):
        Bone(f"brow_{side}", "head", (side * 3.6, -4, -7), (12, side * -8, 0)).box(-1, -1, -1, 2, 2, 8, "plume")
        for k in range(3):
            feather("head", (side * 4, -3 + 2.4 * k, -1), (-4 - 8 * k, side * 16, side * 70), 4, 7)
    feather("head", (0, -5, -1), (16, 0, 0), 5, 7)
    Bone("jaw", "head", (0, 2, 0), (0, 0, 0)).box(-3, -1, -13, 6, 3, 13, "hide")
    # One of the two is shown.
    Bone("crest", "head", (0, -4, 0))
    Bone("crest_broken", "head", (0, -4, 0))
    for k, (x, z, w, h, d, back, side) in enumerate((
            (0, -5, 3, 16, 6, 22, 0), (0, 0, 3, 20, 5, 40, 0), (0, 3, 2, 13, 4, 58, 0),
            (3, -2, 2, 13, 4, 34, 20), (-3, -2, 2, 13, 4, 34, -20))):
        Bone(f"crest_{k}", "crest", (x, 0, z), (-back, 0, side)).box(-w / 2, -h, -d / 2, w, h, d, "crystal")
        left = (3, 2, 4, 2, 1)[k]
        Bone(f"crest_stub_{k}", "crest_broken", (x, 0, z), (-back, 0, side + (-9, 7, 0, 5, -6)[k])).box(-w / 2, -left, -d / 2, w, left, d, "split")

    for side, name in ((-1, "right"), (1, "left")):
        arm = Bone(f"{name}_arm", "body", (side * 6, 1, -12), (38, 0, side * -10))
        arm.box(-2, -1, -2, 4, 8, 4, "tipped_down")
        feather(f"{name}_arm", (side * 2, 0, 0), (-70, 0, 0), 4, 8, tip=True)
        hand = Bone(f"{name}_hand", f"{name}_arm", (0, 7, 0), (-50, 0, 0)).box(-1.5, -1, -1.5, 3, 4, 3, "hide")
        for x in (-1.5, .5):
            hand.box(x, 3, -1.5, 1, 3, 2, "claw")

        # Wide apart, so that a blade that comes down beside the body finds them.
        Bone(f"{name}_leg", None, (side * 7, 3.7, 3), (-28, 0, 0))
        thigh = f"{name}_thigh"
        Bone(thigh, f"{name}_leg", (0, 0, 0)).box(-3, -4, -5, 6, 12, 10, "plume")
        for k, y in enumerate((-2, 2, 6)):
            feather(thigh, (side * 3.2, y, -4), (12, side * 62, side * 84), 5, 8, tip=k == 2)
            feather(thigh, (0, y - 1, 4.6), (-66, 0, 0), 5, 6)
        # What is left of it once it is broken: bare skin, and two plumes that hang.
        bare = f"{name}_bare"
        Bone(bare, f"{name}_leg", (0, 0, 0)).box(-3, -4, -5, 6, 12, 10, "bare")
        feather(bare, (side * 3.2, -2, -4), (12, side * 62, side * 84), 5, 5)
        feather(bare, (side * 1, 1, 4.6), (-84, 0, side * 20), 5, 6)
        Bone(f"{name}_shin", f"{name}_leg", (0, 7, 1), (62, 0, 0)).box(-2, -1, -2.5, 4, 10, 5, "hide")
        Bone(f"{name}_scar", f"{name}_shin", (0, 0, 0)).box(-2, -1, -2.5, 4, 10, 5, "scar", grow=.2)
        Bone(f"{name}_foot", f"{name}_shin", (0, 8, 0), (-34, 0, 0)).box(-2, -1, -2, 4, 7, 4, "hide")
        toes = Bone(f"{name}_toes", f"{name}_foot", (0, 5, 0), (0, 0, 0)).box(-3, 0, -4, 6, 2, 6, "hide")
        for x in (-3.5, -1, 1.5):
            toes.box(x, -1, -6, 2, 3, 3, "hide").box(x, 0, -8, 2, 2, 2, "claw")

    # Each length of the tail hangs on the one before it. The last one is what a blade cuts off.
    parent, at, turn = "body", (0, -2, 3), (3, 0, 0)
    for k, (w, h, d) in enumerate(((10, 10, 12), (8, 8, 12), (7, 6, 11))):
        tail = Bone(f"tail_{k}", parent, at, turn).box(-w / 2, -h / 2, 0, w, h, d, "plume")
        coat(tail.name, (0, 5), w / 2, -h / 2, h / 2, 8, lift=12, tips=(1,) if k != 1 else (0,))
        parent, at, turn = tail.name, (0, 0, d - 1), ((-6, -11)[k == 1], 0, 0)
    Bone("tail_stump", "tail_1", (0, 0, 11), (0, 0, 8)).box(-3, -2.5, 0, 6, 5, 2, "wound").box(-1, -1, 2, 2, 2, 2, "claw")
    Bone("tail_cut", "tail_2", (0, 0, 0), (0, 0, 8)).box(-3, -2.5, -1, 6, 5, 2, "wound").box(-1, -1, -2, 2, 2, 1, "claw")
    Bone("tail_crystals", "tail_2", (0, 0, 9), (0, 0, 0))
    for k, (x, y, z, w, h, d, tx, ty, tz) in enumerate((
            (0, 0, 0, 6, 6, 11, 0, 0, 45), (3, -3, 1, 5, 5, 11, 16, 16, 10), (-3, -3, 1, 5, 5, 9, 14, -16, -10),
            (3, 3, 0, 4, 4, 9, -16, 16, 20), (-3, 3, 0, 5, 5, 10, -14, -14, -15))):
        Bone(f"crystal_{k}", "tail_crystals", (x, y, z), (tx, ty, tz)).box(-w / 2, -h / 2, 0, w, h, d, "crystal")


def pack():
    """Shelves, the tallest boxes first. Boxes of one size and material share their place, two versions at most."""
    seen, places, x, y, shelf = {}, [], 0, 0, 0
    boxes = [box for bone in BONES for box in bone.boxes]
    for box in sorted(boxes, key=lambda b: -(b["size"][1] + b["size"][2])):
        key = (box["size"], box["material"])
        shared = seen.setdefault(key, [])
        count = sum(1 for b in boxes if "uv" in b and (b["size"], b["material"]) == key)
        if len(shared) >= 2:
            box["uv"] = shared[count % 2]
            continue
        w, h, d = box["size"]
        if x + 2 * (w + d) > SIZE:
            x, y, shelf = 0, y + shelf, 0
        box["uv"] = (x, y)
        shared.append(box["uv"])
        places.append(box)
        x, shelf = x + 2 * (w + d), max(shelf, h + d)
    assert y + shelf <= SIZE, f"texture too small: {y + shelf}"
    return places


def shade(tones, t):
    return lerp(tones[0], tones[1], t * 2) if t < .5 else lerp(tones[1], tones[2], min(1, t * 2 - 1))


def plume(x, y, w, h, face, tip):
    """Along a plume: dark at the root, lighter at the end, with a quill in the middle."""
    along = {"top": y / max(1, h - 1), "bottom": y / max(1, h - 1), "right": x / max(1, w - 1),
             "left": 1 - x / max(1, w - 1), "front": 0, "back": 1}[face]
    t = .08 + .68 * along + rng.uniform(-.12, .12)
    if face == "top":
        t += .1 if x == w // 2 else -.1 if x in (0, w - 1) else 0
    if tip and along > .68:
        return shade(CREAM, .5 + rng.uniform(-.3, .3))
    return shade(NIGHT, max(0, min(1, t)))


def paint(material, x, y, w, h, face, size):
    noise = rng.uniform(-.16, .16)
    if material in ("plume", "tipped"):
        if size[1] > 1:  # a body under the plumes
            return shade(NIGHT, .28 + noise + (.12 if (y + x // 3 * 2) % 5 == 0 else 0))
        return plume(x, y, w, h, face, material == "tipped")
    if material == "tipped_down":
        side = face not in ("top", "bottom")
        return shade(CREAM, .5 + noise) if side and y >= h - 2 + x % 2 else shade(NIGHT, .35 + noise)
    if material == "belly":
        scale = (x + (y // 3 % 2) * 2) % 4 == 0 or y % 3 == 2
        return shade(HIDE, (.3 if scale else .62) + noise)
    if material == "hide":
        return shade(HIDE, .5 + noise - (.3 if y % 4 == 3 and face == "front" else 0))
    if material == "crystal":
        edge = x in (0, w - 1) or y in (0, h - 1)
        band = .5 + .3 * math.sin((x * 1.1 + y * .8) * .9)
        return shade(CRYSTAL, max(0, min(1, .82 + noise / 2 if edge else .15 + .6 * band + noise)))
    if material == "bare":
        gash = (x * 2 + y) % 9 == 0 and 2 <= y <= h - 3 and face not in ("top", "bottom")
        root = x % 3 == 1 and y % 4 == 1  # where a plume was
        return shade(WOUND if gash else BARE, .35 + noise if gash else .62 + noise - (.3 if root else 0))
    if material == "scar":
        # Only the marks: the leg shows between them.
        gash = (x + y * 2) % 11 in (0, 1) and 1 <= y <= h - 2 and face not in ("top", "bottom")
        return shade(WOUND, .6 + noise) if gash else None
    if material == "wound":
        rim = x in (0, w - 1) or y in (0, h - 1)
        return shade(WOUND, (.2 if rim else .6) + noise)
    if material == "split":
        # The break is pale and dull.
        return shade(((88, 60, 134), (134, 98, 184), (206, 180, 234)), (.85 if face == "top" or y == 0 else .3) + noise)
    if material == "claw":
        return shade(CLAW, .5 + noise)
    if material == "beak":
        if face in ("left", "right") and h >= 5 and w == 6 and y == 1 and (x == 4 if face == "right" else x == 1):
            return CLAW[0]  # nostril
        return shade(BEAK, .75 - .5 * y / max(1, h - 1) + noise)
    if material == "face":
        if face in ("left", "right"):
            fore = x if face == "left" else w - 1 - x  # from the beak backwards
            if y in (2, 3) and fore in (1, 2):
                return (20, 14, 20) if fore == 1 and y == 3 else EYE
            if 1 <= y <= 4 and fore <= 3:
                return NIGHT[0]
        return shade(NIGHT, .35 + noise)
    raise ValueError(material)


def texture(places):
    skin, glow = (Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0)) for _ in range(2))
    for box in places:
        for face, (x0, y0, w, h) in faces(box["uv"], box["size"]).items():
            for y in range(h):
                for x in range(w):
                    c = paint(box["material"], x, y, w, h, face, box["size"])
                    if c is None:
                        continue
                    lit = c == EYE or box["material"] == "crystal"
                    skin.putpixel((x0 + x, y0 + y), clamp(c if lit else tuple(v * LIGHT[face] for v in c)))
                    if lit:
                        glow.putpixel((x0 + x, y0 + y), clamp(c if c == EYE else tuple(v * .5 for v in c)))
    return skin, glow


def geometry():
    return {"texture": SIZE, "bones": [{
        "name": bone.name, **({"parent": bone.parent} if bone.parent else {}), "at": bone.at, "turn": bone.turn,
        "boxes": [{"from": box["from"], "size": box["size"], "uv": box["uv"], **({"grow": box["grow"]} if box["grow"] else {})}
                  for box in bone.boxes]} for bone in BONES]}


def main():
    assets = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft")
    build()
    skin, glow = texture(pack())
    (assets / "textures/entity").mkdir(parents=True, exist_ok=True)
    (assets / "geometry").mkdir(parents=True, exist_ok=True)
    skin.save(assets / "textures/entity/corvalith.png")
    glow.save(assets / "textures/entity/corvalith_glow.png")
    bones = geometry()
    lines = ",\n    ".join(json.dumps(bone) for bone in bones["bones"])
    (assets / "geometry/corvalith.json").write_text(f'{{\n  "texture": {SIZE},\n  "bones": [\n    {lines}\n  ]\n}}\n')


if __name__ == "__main__":
    main()

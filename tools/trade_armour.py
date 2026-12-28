"""What the scripts of the trade armours share: materials, boxes, texture and icons. Needs Pillow.

Each set has a script of its own, armour_<set>.py, run by make_trade_armours.py. Units are pixels of the player model, x to the left of
the player, y down, z backwards. The textures have two pixels for each unit, so every size is a multiple of a half.

Bones are named <piece>_<part of the body>. Four others hang on the body, <piece>_<front|back>_<right|left>: the game
swings them with the legs, for all that hangs from the waist. What is in helmet_glow shines in the dark.

Sets can be mixed, so each piece keeps to its own distance from the body, half width and half depth on the torso: trousers 4.5 and 2.5, tunic
4.75 and 2.75, coat 5 and 3, belt 5.25 and 3.25, then what hangs. Skins go up to 4.25 and 2.25, 4.5 on the head, and 12.25 under the foot.
"""
import json
import math
import random

from PIL import Image

from make_dummy import LIGHT, clamp, faces
from make_armour import shade

SIZE = 128
HIP = 1.9, 12

# From the shadow to the light.
TONES = {
    "sage": ((52, 70, 40), (86, 110, 62), (122, 146, 88)), "ecru": ((142, 128, 108), (190, 176, 152), (224, 212, 190)),
    "ochre": ((112, 74, 24), (170, 120, 42), (208, 158, 68)), "leather": ((46, 28, 22), (82, 52, 38), (122, 82, 56)),
    "dark": ((32, 21, 20), (54, 36, 32), (80, 56, 46)), "rust": ((92, 26, 20), (152, 48, 34), (196, 78, 52)),
    "gold": ((122, 80, 28), (190, 138, 56), (238, 200, 108)), "paper": ((176, 154, 116), (222, 204, 166), (246, 234, 206)),
    "indigo": ((28, 30, 52), (46, 50, 84), (74, 80, 120)), "faded": ((104, 108, 124), (142, 144, 152), (178, 176, 172)),
    "copper": ((122, 56, 28), (180, 88, 46), (218, 128, 76)), "patina": ((58, 104, 96), (92, 144, 130), (134, 180, 162)),
    "olive": ((44, 40, 24), (76, 70, 42), (108, 100, 62)), "mud": ((112, 98, 62), (150, 132, 88), (184, 166, 120)),
    "cream": ((158, 138, 108), (208, 188, 152), (240, 226, 196)), "night": ((22, 20, 28), (38, 35, 44), (58, 54, 64)),
    "charcoal": ((34, 30, 32), (58, 52, 54), (86, 78, 78)), "garnet": ((74, 16, 24), (124, 30, 38), (168, 54, 54)),
    "tile": ((150, 136, 120), (204, 192, 174), (238, 230, 214)), "ember": ((130, 52, 18), (194, 88, 30), (236, 142, 56)),
    "steel": ((78, 74, 74), (134, 128, 124), (196, 188, 178)), "plum": ((50, 26, 48), (86, 48, 80), (122, 76, 112)),
    "earth": ((68, 48, 34), (106, 78, 56), (142, 110, 80)), "dusk": ((68, 44, 78), (104, 72, 116), (140, 106, 150)),
    "pale": ((108, 128, 96), (152, 174, 138), (192, 210, 176)), "amber": ((226, 118, 20), (255, 180, 48), (255, 236, 150)),
    "rope": ((112, 80, 44), (164, 124, 74), (206, 168, 112)),
    "raven": ((20, 19, 42), (44, 43, 88), (74, 73, 148)), "violet": ((76, 30, 142), (126, 54, 208), (186, 118, 246)),
    "bone": ((104, 94, 82), (164, 152, 134), (208, 197, 176)), "talon": ((26, 26, 32), (50, 50, 60), (82, 82, 98)),
    "scarlet": ((84, 14, 22), (154, 32, 36), (216, 76, 60)), "mane": ((138, 128, 122), (204, 197, 189), (246, 242, 234)),
    "firefly": ((122, 146, 24), (196, 224, 62), (242, 255, 170)),
    "galvan": ((74, 64, 34), (146, 132, 76), (212, 200, 136)), "flush": ((96, 48, 42), (164, 98, 82), (212, 156, 132)),
    "amethyst": ((52, 38, 100), (118, 94, 184), (184, 164, 236)), "arc": ((52, 150, 220), (130, 226, 255), (232, 255, 255)),
}
CUT = "cut"


def tone(name, t):
    return shade(TONES[name], t)


class Pixel:
    """One pixel of one face. x goes to the left of the player on the front, y down."""

    def __init__(self, face, x, y, w, h, noise, outside):
        self.face, self.x, self.y, self.w, self.h, self.noise = face, x, y, w, h, noise
        # Dark between the legs, which touch each other.
        if outside and face in ("front", "back") and x == (0 if (face == "front") == (outside == "left") else w - 1):
            self.noise -= .28
        self.side = face not in ("top", "bottom")
        self.outside = face == outside
        # From the front to the back on the flanks.
        self.fore = x if face == "left" else w - 1 - x
        self.edge = x in (0, w - 1) or y in (0, h - 1)
        self.low = h - 1 - y

    def at(self, x0, y0, x1, y1):
        return x0 <= self.x <= x1 and y0 <= self.y <= y1


# What a box is made of: a base, then what covers it. Each takes a pixel, and gives a colour, CUT, or None to change nothing.

def stuff(name, level=.52, fall=.22, rim=.1):
    """Cut in large squares of slightly different tones, lit from above."""
    def paint(p):
        t = level + p.noise + (fall * (.5 - p.y / max(1, p.h - 1)) if p.side else fall / 2)
        return tone(name, t - (rim if p.side and p.edge and p.y else 0))
    return paint


def on(face, *layers):
    return lambda p: next((c for c in (layer(p) for layer in reversed(layers)) if c), None) if p.face == face else None


def rows(first, last, name, level=.5):
    """On the four sides. Negative rows count from the bottom, -1 being the last."""
    return lambda p: tone(name, level + p.noise) if p.side and first <= (p.y if first >= 0 else p.y - p.h) <= last else None


def patch(x0, y0, x1, y1, name, level=.5):
    return lambda p: tone(name, level + p.noise) if p.at(x0, y0, x1, y1) else None


def buckle(name="gold"):
    """A frame around the leather that shows through."""
    return lambda p: tone(name, .85 - .5 * (p.x + p.y) / (p.w + p.h) + p.noise) if p.edge or not p.side else tone("dark", .1)


def stitches(name, inset=1, level=.6):
    def paint(p):
        x, y, right, bottom = p.x - inset, p.y - inset, p.w - 1 - inset, p.h - 1 - inset
        if min(x, y) < 0 or p.x > right or p.y > bottom or not p.side:
            return None
        return tone(name, level + p.noise) if y == 0 and x % 3 < 2 or p.y == bottom and x % 3 < 2 or (x == 0 or p.x == right) and y % 3 < 2 else None
    return paint


def steps(p, salt, most):
    """A torn height that is the same all along two pixels."""
    return random.Random(f"{salt}{p.face}{p.x // 2}").randint(0, most) + (p.x // 2) % 2


def worn(name, most, salt, level=.5, least=0):
    """An uneven border at the bottom."""
    return lambda p: tone(name, level + p.noise * 1.6) if p.side and p.low < steps(p, salt, most) + least else None


def torn(most, salt):
    return lambda p: CUT if p.side and p.low < steps(p, salt, most) else None


def spots(name, share, salt, below=0.0, level=.5):
    return lambda p: tone(name, level + p.noise) if p.y >= below * p.h and random.Random(f"{salt}{p.face}{p.x // 2}{p.y}").random() < share else None


def without(*hidden):
    return lambda p: CUT if p.face in hidden else None


class Set:
    def __init__(self, name):
        self.name, self.bones = name, {}

    def bone(self, name, parent=None, at=(0, 0, 0), turn=(0, 0, 0)):
        return self.bones.setdefault(name, {"name": name, **({"parent": parent} if parent else {}), "at": at, "turn": turn, "boxes": []})

    def box(self, bone, at, size, *layers, outside=None, grow=0.0):
        assert all(2 * v == round(2 * v) for v in size), f"half a pixel would stay transparent: {size}"
        self.bone(bone)["boxes"].append({"from": at, "size": size, "grow": grow, "layers": layers, "outside": outside})

    def body(self, piece, at, size, *layers):
        self.box(f"{piece}_body", at, size, *layers)

    def both(self, piece, limb, at, size, *layers):
        """The same on both sides, given for the left one. No two of them end on the same plane, which would flicker."""
        x, y, z = at
        self.box(f"{piece}_left_{limb}", at, size, *layers, outside="left", grow=.055)
        self.box(f"{piece}_right_{limb}", (round(-x - size[0], 3), y, z), size, *layers, outside="right", grow=.04)

    def hanging(self, piece, end, side):
        """A bone that swings with a leg. Its boxes are placed from the hip."""
        self.bone(f"{piece}_body")
        name = f"{piece}_{end}_{side}"
        self.bone(name, f"{piece}_body", (HIP[0] if side == "left" else -HIP[0], HIP[1], 0))
        return name

    def panel(self, piece, end, side, at, size, *layers):
        """Placed from the neck, for the left one, as the rest of the body."""
        x, y, z = at
        self.box(self.hanging(piece, end, side), (round(x - HIP[0], 3) if side == "left" else round(HIP[0] - x - size[0], 3), y - HIP[1], z), size, *layers,
                 outside=side, grow=.035 if side == "left" else .02)

    def pack(self):
        boxes = [b for bone in self.bones.values() for b in bone["boxes"]]
        x = y = shelf = 0
        for b in sorted(boxes, key=lambda b: -(b["size"][1] + b["size"][2])):
            w, h, d = b["size"]
            wide, high = math.ceil(2 * (w + d)), math.ceil(h + d)
            if x + wide > SIZE:
                x, y, shelf = 0, y + shelf, 0
            b["uv"] = x, y
            x, shelf = x + wide, max(shelf, high)
        assert y + shelf <= SIZE, f"texture of {self.name} too small: {y + shelf}"
        return boxes

    def texture(self, boxes):
        image = Image.new("RGBA", (2 * SIZE, 2 * SIZE), (0, 0, 0, 0))
        rng = random.Random(self.name)
        for b in boxes:
            for face, (x0, y0, w, h) in faces([2 * v for v in b["uv"]], [round(2 * v) for v in b["size"]]).items():
                large = [[rng.uniform(-.1, .1) for _ in range(w // 3 + 1)] for _ in range(h // 3 + 1)]
                for y in range(h):
                    for x in range(w):
                        p = Pixel(face, x, y, w, h, large[y // 3][x // 3] + rng.uniform(-.04, .04), b["outside"])
                        colour = next(c for c in (layer(p) for layer in reversed(b["layers"])) if c)
                        if colour != CUT:
                            image.putpixel((x0 + x, y0 + y), clamp(tuple(v * LIGHT[face] for v in colour)))
        return image

    def geometry(self):
        lines = ",\n    ".join(json.dumps({**bone, "boxes": [{key: b[key] for key in ("from", "size", "uv", "grow") if key != "grow" or b["grow"]}
                                                                 for b in bone["boxes"]]}) for bone in self.bones.values())
        return f'{{\n  "texture": {SIZE},\n  "bones": [\n    {lines}\n  ]\n}}\n'


def icon(rows, key):
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rows = rows.split()
    assert len(rows) == 16, rows
    for y, row in enumerate(rows):
        assert len(row) == 16, row
        for x, pixel in enumerate(row):
            if pixel != ".":
                name, t = key[pixel]
                image.putpixel((x, y), clamp(tone(name, t)))
    return image

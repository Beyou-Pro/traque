"""Paints the people of the hub: one 64x64 skin for each role. Needs Pillow.

Usage: python tools/make_townsfolk.py [assets/wyverncraft folder]
"""
import random
import sys
from pathlib import Path

from PIL import Image

# Texture corner (u, v) and box size (w, h, d). The first ones are those of a player. The others must match TownsfolkModel.
HEAD, HAT, BODY, ARM, LEG = ((0, 0), (8, 8, 8)), ((32, 0), (8, 8, 8)), ((16, 16), (8, 12, 4)), ((40, 16), (4, 12, 4)), ((0, 16), (4, 12, 4))
APRON, BEARD, HAMMER_HANDLE, HAMMER = ((0, 32), (9, 14, 1)), ((20, 32), (6, 5, 1)), ((20, 38), (1, 1, 11)), ((44, 32), (3, 6, 3))
HOOD_TIP, CAPE, SATCHEL = ((44, 32), (6, 6, 3)), ((0, 48), (10, 5, 6)), ((32, 48), (3, 6, 7))
KNOT, LADLE_HANDLE, LADLE = ((20, 32), (4, 4, 2)), ((20, 38), (1, 1, 10)), ((44, 32), (3, 2, 3))
CROWN, BRIM = ((0, 32), (9, 4, 9)), ((0, 46), (16, 1, 16))
BIG_ARM, BIG_BODY = ((0, 32), (5, 13, 5)), ((20, 32), (10, 12, 5))
LIGHT = {"top": 1.1, "bottom": .7, "front": 1, "back": .92, "left": .88, "right": .88}
SIDES = ("front", "back", "left", "right")
SOOT, LEATHER, IRON, WOOD = (46, 42, 42), (122, 78, 46), (118, 122, 130), (138, 100, 62)


def faces(box):
    """Zones of the standard box unwrap: x, y, width, height."""
    (u, v), (w, h, d) = box
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h)}


def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


class Skin:
    def __init__(self, seed):
        self.image = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.rng = random.Random(seed)

    def put(self, box, face, x, y, colour, grain=.05):
        """One pixel, seen from outside: x to the right, y down."""
        x0, y0, w, h = faces(box)[face]
        if 0 <= x < w and 0 <= y < h:
            shade = LIGHT[face] * (1 + self.rng.uniform(-grain, grain))
            self.image.putpixel((x0 + x, y0 + y), tuple(max(0, min(255, round(v * shade))) for v in colour) + (255,))

    def fill(self, box, colour, rows=None, where=("top", "bottom") + SIDES, grain=.05):
        """The sides from the top row to the last one, a little darker towards the bottom."""
        for face in where:
            _, _, w, h = faces(box)[face]
            if rows and face in ("top", "bottom") and (rows[0] > 0 if face == "top" else rows[1] < box[1][1]):
                continue
            for y in range(h):
                if rows and face in SIDES and not rows[0] <= y < rows[1]:
                    continue
                for x in range(w):
                    self.put(box, face, x, y, mix(colour, (30, 24, 34), .16 * y / h if face in SIDES else 0), grain)

    def marks(self, box, face, colour, *at):
        for x, y in at:
            self.put(box, face, x, y, colour, .02)

    def frayed(self, box, colour, chance, where=SIDES):
        """Stains, soot or patches."""
        for face in where:
            _, _, w, h = faces(box)[face]
            for y in range(h):
                for x in range(w):
                    if self.rng.random() < chance:
                        self.put(box, face, x, y, colour, .1)

    def face(self, skin, hair, eyes, brow=None):
        self.fill(HEAD, skin, grain=.03)
        dark, pale = mix(skin, (90, 40, 40), .35), (236, 232, 224)
        self.marks(HEAD, "front", pale, (1, 4), (6, 4))
        self.marks(HEAD, "front", eyes, (2, 4), (5, 4))
        self.marks(HEAD, "front", brow or hair, (1, 3), (2, 3), (5, 3), (6, 3))
        self.marks(HEAD, "front", mix(skin, dark, .5), (3, 5), (4, 5))
        self.marks(HEAD, "front", dark, (3, 6), (4, 6))

    def hair(self, colour, sides=4, back=6):
        for face, rows in (("front", 1), ("left", sides), ("right", sides), ("back", back)):
            for y in range(rows):
                for x in range(8):
                    self.put(HEAD, face, x, y, colour, .1)
        self.fill(HEAD, colour, where=("top",), grain=.1)

    def trousers(self, cloth, boots):
        self.fill(LEG, cloth)
        self.fill(LEG, boots, (8, 12))
        self.fill(LEG, mix(boots, (255, 240, 200), .2), (8, 9))


def smith():
    s = Skin(1)
    skin, shirt = (196, 138, 104), (92, 86, 84)
    s.face(skin, (70, 40, 26), (60, 90, 110))
    s.hair((70, 40, 26), 3, 4)
    s.fill(HEAD, skin, where=("top",))
    s.frayed(HEAD, mix(skin, SOOT, .55), .1, ("front", "left", "right"))
    # Goggles pushed up on the forehead.
    for face in SIDES:
        s.marks(HAT, face, (58, 40, 28), *((x, 1) for x in range(8)))
    s.marks(HAT, "front", IRON, (1, 0), (2, 0), (5, 0), (6, 0), (0, 1), (3, 1), (4, 1), (7, 1), (1, 2), (2, 2), (5, 2), (6, 2))
    s.marks(HAT, "front", (226, 150, 60), (1, 1), (2, 1), (5, 1), (6, 1))
    s.fill(BEARD, (92, 50, 30), grain=.14)
    s.fill(BODY, shirt)
    s.fill(ARM, shirt, (0, 4))
    s.fill(ARM, skin, (4, 8))
    s.fill(ARM, (74, 50, 34), (8, 12))
    s.fill(ARM, (150, 112, 70), (8, 9))
    s.frayed(ARM, SOOT, .08)
    s.trousers((64, 58, 60), (44, 36, 34))
    # The straps of the apron, on the shoulders and across the back.
    s.marks(BODY, "top", LEATHER, *((x, y) for x in (1, 6) for y in range(4)))
    s.marks(BODY, "back", LEATHER, *((x, y) for x in (1, 6) for y in range(6)), *((x, 7) for x in range(8)))
    s.fill(APRON, LEATHER, grain=.08)
    s.marks(APRON, "front", mix(LEATHER, (240, 200, 140), .4), *((x, 0) for x in range(9)), *((x, 8) for x in (2, 4, 6)))
    s.marks(APRON, "front", (84, 52, 30), *((x, 9) for x in range(1, 8)), (1, 10), (7, 10), (1, 11), (7, 11), *((x, 12) for x in range(1, 8)))
    s.frayed(APRON, mix(LEATHER, SOOT, .7), .14, ("front",))
    s.fill(HAMMER_HANDLE, WOOD)
    s.fill(HAMMER, IRON, grain=.08)
    s.fill(HAMMER, (170, 174, 182), (0, 1))
    s.fill(HAMMER, (170, 174, 182), (5, 6))
    return s


def merchant():
    s = Skin(2)
    skin, green, gold, sand = (222, 178, 140), (40, 92, 78), (222, 176, 88), (206, 186, 146)
    s.face(skin, (52, 40, 34), (70, 110, 60))
    s.hair((52, 40, 34), 5, 8)
    s.marks(HEAD, "front", (52, 40, 34), (2, 6), (3, 6), (4, 6), (5, 6), (3, 7), (4, 7))
    # The hood leaves the face open.
    s.fill(HAT, green, where=("top", "back", "left", "right"))
    s.marks(HAT, "front", mix(green, (10, 20, 30), .25), *((x, 0) for x in range(8)), *((x, y) for x in (0, 7) for y in range(1, 8)))
    s.fill(HOOD_TIP, mix(green, (10, 20, 30), .15))
    s.fill(CAPE, green)
    s.fill(CAPE, gold, (4, 5))
    s.marks(CAPE, "front", (240, 208, 120), (4, 1), (5, 1), (4, 2), (5, 2))
    s.fill(BODY, sand)
    s.fill(BODY, (112, 62, 44), (8, 10))
    s.marks(BODY, "front", gold, (3, 8), (4, 8), (3, 9), (4, 9))
    s.fill(ARM, sand)
    s.fill(ARM, green, (0, 5))
    s.fill(ARM, gold, (8, 9))
    s.fill(ARM, skin, (10, 12))
    s.trousers((104, 84, 66), (84, 54, 36))
    # The strap goes from a shoulder to the satchel on the other side.
    s.marks(BODY, "front", (84, 50, 30), *((min(7, y * 2 // 3), y) for y in range(12)))
    s.marks(BODY, "back", (84, 50, 30), *((max(0, 7 - y * 2 // 3), y) for y in range(12)))
    s.fill(SATCHEL, (150, 96, 52), grain=.08)
    for face in SIDES:
        _, _, w, _ = faces(SATCHEL)[face]
        s.marks(SATCHEL, face, (106, 64, 34), *((x, 2) for x in range(w)))
    s.marks(SATCHEL, "left", gold, (3, 2), (3, 3))
    return s


def cook():
    s = Skin(3)
    skin, red, linen, white = (232, 180, 146), (186, 54, 46), (110, 142, 160), (236, 230, 216)
    s.face(skin, (120, 70, 36), (80, 56, 40))
    s.hair((120, 70, 36), 6, 7)
    s.marks(HEAD, "front", (222, 130, 110), (1, 5), (6, 5))
    s.marks(HEAD, "front", (150, 60, 50), (3, 6), (4, 6))
    # The headscarf: red with pale dots, tied behind.
    s.fill(HAT, red, where=("top",))
    for face, rows in (("front", 2), ("left", 3), ("right", 3), ("back", 5)):
        for y in range(rows):
            for x in range(8):
                s.put(HAT, face, x, y, white if (x + 2 * y) % 5 == 1 else red)
    for x, y in ((1, 1), (4, 2), (6, 5), (2, 6), (5, 7)):
        s.marks(HAT, "top", white, (x, y))
    s.fill(KNOT, mix(red, (60, 10, 20), .25))
    s.fill(BODY, linen)
    s.fill(ARM, linen, (0, 5))
    s.fill(ARM, mix(linen, (255, 255, 255), .4), (5, 6))
    s.fill(ARM, skin, (6, 12))
    s.trousers((86, 72, 84), (70, 48, 38))
    s.marks(BODY, "top", white, *((x, y) for x in (1, 6) for y in range(4)))
    s.marks(BODY, "back", white, *((x, 6) for x in range(8)), (3, 7), (4, 7), (3, 8), (5, 8), (2, 9), (5, 9))
    s.marks(BODY, "front", white, *((x, y) for x in (1, 6) for y in range(3)))
    s.fill(APRON, white, grain=.03)
    s.marks(APRON, "front", red, *((x, 5) for x in range(9)), *((x, 13) for x in range(9)))
    s.marks(APRON, "front", (206, 198, 182), *((x, 7) for x in range(2, 7)), (2, 8), (6, 8), (2, 9), (6, 9), *((x, 10) for x in range(2, 7)))
    s.marks(APRON, "front", (204, 140, 70), (1, 3), (7, 11), (6, 12))
    s.fill(LADLE_HANDLE, WOOD)
    s.fill(LADLE, IRON)
    s.fill(LADLE, (190, 104, 48), where=("top",))
    return s


def angler():
    s = Skin(4)
    skin, straw, sea, oil = (204, 152, 112), (222, 192, 116), (54, 98, 134), (196, 164, 66)
    s.face(skin, (208, 204, 196), (70, 120, 150))
    s.hair((208, 204, 196), 5, 6)
    s.marks(HEAD, "front", (208, 204, 196), *((x, 6) for x in range(1, 7)), (1, 7), (2, 7), (5, 7), (6, 7))
    for face in ("left", "right"):
        s.marks(HEAD, face, (208, 204, 196), *((x, 5) for x in range(8)))
    # Woven straw, in rings on the brim.
    for box in (CROWN, BRIM):
        for face in faces(box):
            _, _, w, h = faces(box)[face]
            for y in range(h):
                for x in range(w):
                    ring = max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2)) if face in ("top", "bottom") else x + y
                    s.put(box, face, x, y, mix(straw, (156, 118, 58), .45 if int(ring) % 2 else 0), .06)
    s.fill(CROWN, sea, (2, 4), SIDES)
    s.marks(CROWN, "left", (224, 90, 60), (3, 2), (3, 1), (4, 1))
    # A striped jersey under oilskin dungarees.
    white = (226, 224, 214)
    for box in (BODY, ARM):
        for face in faces(box):
            _, _, w, h = faces(box)[face]
            for y in range(h):
                for x in range(w):
                    s.put(box, face, x, y, white if y % 3 == 2 and face in SIDES else sea)
    s.fill(ARM, skin, (10, 12))
    s.fill(BODY, oil, (5, 12))
    s.marks(BODY, "front", oil, *((x, y) for x in range(1, 7) for y in (3, 4)), *((x, y) for x in (1, 6) for y in range(3)))
    s.marks(BODY, "front", (120, 96, 36), (1, 3), (6, 3), (2, 6), (3, 6), (4, 6), (5, 6))
    s.marks(BODY, "back", oil, *((x, y) for x in (2, 5) for y in range(5)))
    s.marks(BODY, "top", oil, *((x, y) for x in (1, 6) for y in range(4)))
    s.trousers(oil, (62, 72, 62))
    s.fill(LEG, (62, 72, 62), (6, 12))
    s.fill(LEG, (92, 104, 88), (6, 7))
    return s


def champion():
    s = Skin(5)
    skin, black, wine, gold = (200, 136, 92), (40, 28, 26), (138, 38, 50), (228, 182, 80)
    dark = mix(skin, (100, 40, 30), .4)
    s.face(skin, black, (60, 40, 30))
    s.hair(black, 2, 3)
    # Shaved, but for a crest, with a headband and a large moustache.
    s.fill(HEAD, skin, where=("top",))
    s.marks(HEAD, "top", black, *((x, y) for x in (3, 4) for y in range(8)))
    for face in SIDES:
        s.marks(HEAD, face, mix(skin, black, .25), *((x, 0) for x in range(8)))
        s.marks(HEAD, face, wine, *((x, y) for x in range(8) for y in (1, 2)))
    s.marks(HEAD, "front", black, *((x, 6) for x in range(1, 7)), (1, 7), (6, 7), (3, 0), (4, 0))
    # A vest open on the chest.
    s.fill(BIG_BODY, wine)
    for y in range(9):
        s.marks(BIG_BODY, "front", skin, *((x, y) for x in range(3, 7)))
    s.marks(BIG_BODY, "front", dark, (3, 3), (4, 4), (5, 4), (6, 3), (4, 6), (5, 6), (4, 8), (5, 8))
    s.marks(BIG_BODY, "front", gold, *((x, y) for x in (2, 7) for y in range(9)))
    s.fill(BIG_BODY, (74, 46, 32), (9, 12))
    s.marks(BIG_BODY, "front", gold, *((x, y) for x in range(3, 7) for y in range(9, 12)))
    s.marks(BIG_BODY, "front", (150, 104, 40), (4, 10), (5, 10))
    s.marks(BIG_BODY, "top", skin, *((x, y) for x in range(3, 7) for y in range(3, 5)))
    # Bare arms: the light and the shadow of the muscles, then a leather band on the wrist.
    s.fill(BIG_ARM, skin, grain=.03)
    light = mix(skin, (255, 226, 190), .4)
    for face in SIDES:
        s.marks(BIG_ARM, face, light, (1, 1), (2, 1), (3, 1), (1, 4), (2, 4), (2, 5), (3, 4))
        s.marks(BIG_ARM, face, dark, (0, 3), (1, 3), (3, 3), (4, 3), (1, 6), (2, 6), (3, 6), (4, 5), (0, 5))
    s.fill(BIG_ARM, (84, 52, 34), (9, 12))
    s.fill(BIG_ARM, gold, (10, 11), grain=.12)
    s.trousers((62, 58, 74), (52, 38, 32))
    return s


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft") / "textures/entity/townsfolk"
    folder.mkdir(parents=True, exist_ok=True)
    for paint in (smith, merchant, cook, angler, champion):
        paint().image.save(folder / f"{paint.__name__}.png")


if __name__ == "__main__":
    main()

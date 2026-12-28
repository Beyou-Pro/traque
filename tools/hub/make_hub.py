"""Builds the hub of the hunters. Usage: python3 tools/hub/make_hub.py [out.nbt]

PLAN says where everything is. Timber is the style: the shapes and the blocks of every building. Then one function for each place.
In the plan and in the shapes, height 1 is the first block above the ground.
"""
import math
import pathlib
import re
import sys

from check_hub import check
from structure import Structure

SIZE = 56, 40, 56
GROUND = 6
OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/data/wyverncraft/structure/hub.nbt"

# ---------------------------------------------------------------- the plan

PLAN = {
    "arrival": (28, 50),
    "gate": (28, 46),
    # The middle of the front, on the row of the front posts.
    "forge": (14, 31),
    "canteen": (45, 35),
    # The middle of the counter.
    "shop": (27, 26),
    "tower": (20, 13),
    "board": (31, 35),
    "wrestling": ((24, 34), (25, 41)),
    "wrestling_stools": ((21, 33), (21, 36), (26, 36), (22, 40), (22, 43), (27, 43)),
    "pond": (11, 43),
    "camp": (45, 45),
    "pergola": (38, 9),
    "store": (9, 12),
    # Tall lamps around the square, small ones farther away.
    "lamps": ((20, 45), (36, 45), (21, 30), (33, 20), (14, 18), (25, 18)),
    "lights": ((7, 35), (4, 25), (4, 50), (4, 36), (17, 51), (51, 40), (51, 50), (40, 51), (5, 18), (4, 7), (15, 5), (29, 5), (52, 15), (51, 5), (36, 14),
               (24, 53), (33, 52), (26, 12), (35, 24), (28, 13), (33, 43), (37, 41), (36, 37), (19, 39), (36, 32), (22, 5)),
    "bushes": ((6, 33), (3, 30), (51, 43), (38, 50), (53, 18), (12, 5), (5, 21), (22, 52), (3, 44), (35, 49), (48, 39), (30, 17), (8, 51), (46, 15), (24, 7), (40, 41)),
    "flowers": ((5, 32), (7, 33), (50, 42), (39, 51), (37, 49), (52, 19), (21, 53), (4, 45), (47, 40), (31, 18), (30, 16), (24, 8), (41, 42), (17, 36), (18, 37), (6, 20), (45, 16), (34, 50)),
}

# Paving: rectangles (x1, z1, x2, z2) with round corners. Its edge is worn, and what is around stays as the world made it.
PAVING = ((17, 26, 38, 46), (7, 20, 21, 35), (14, 8, 27, 30), (21, 19, 40, 30), (36, 17, 53, 39), (24, 42, 33, 54), (40, 40, 50, 49), (17, 39, 21, 46), (30, 6, 46, 12),
          (30, 10, 35, 24), (5, 8, 16, 15), (34, 40, 44, 46))


def paving_depth(x, z):
    """How far inside the paving, in blocks; below 0 outside. Uneven."""
    best = -99
    for x1, z1, x2, z2 in PAVING:
        dx, dz = min(x - x1, x2 - x), min(z - z1, z2 - z)
        corner = 3 - math.hypot(3 - dx, 3 - dz) if dx < 3 and dz < 3 else min(dx, dz)
        best = max(best, corner)
    return best + 0.9 * math.sin(x * 0.9 + z * 0.5) + 0.7 * math.sin(z * 1.1 - x * 0.4)


def chance(x, z):
    """Always the same number from 0 to 1 for the same place."""
    return ((x * 73856093 ^ z * 19349663) * 2654435761 >> 7) % 1000 / 1000


# ---------------------------------------------------------------- tools

AWAY = {"front": "back", "back": "front", "left": "right", "right": "left"}
TURNS = {"south": {"front": "south", "back": "north", "left": "west", "right": "east"},
         "west": {"front": "west", "back": "east", "left": "north", "right": "south"}}


class Frame:
    """Builds something that looks south or west with the same code. a: to the side, b: toward the front."""

    def __init__(self, s, x, z, facing, ground=GROUND):
        self.s, self.x, self.z, self.facing, self.ground = s, x, z, facing, ground

    def at(self, a, b):
        return (self.x + a, self.z + b) if self.facing == "south" else (self.x - b, self.z + a)

    def put(self, a, y, b, block):
        block = re.sub(r"facing=(front|back|left|right)", lambda m: "facing=" + TURNS[self.facing][m[1]], block)
        block = re.sub(r"axis=(a|b)\b", lambda m: "axis=" + ("x" if (m[1] == "a") == (self.facing == "south") else "z"), block)
        x, z = self.at(a, b)
        self.s.set(x, self.ground + y, z, block)

    def has(self, a, y, b):
        x, z = self.at(a, b)
        return self.s.get(x, self.ground + y, z) is not None

    def fill(self, a1, y1, b1, a2, y2, b2, block):
        for a in range(a1, a2 + 1):
            for y in range(y1, y2 + 1):
                for b in range(b1, b2 + 1):
                    self.put(a, y, b, block)

    def clear(self, a1, y1, b1, a2, y2, b2):
        for a in range(a1, a2 + 1):
            for b in range(b1, b2 + 1):
                x, z = self.at(a, b)
                for y in range(y1, y2 + 1):
                    self.s.unset(x, self.ground + y, z)

    def person(self, a, b, role, y=1.0, look="front"):
        x, z = self.at(a, b)
        yaw = {"south": 0, "west": 90, "north": 180, "east": -90}[TURNS[self.facing][look]]
        self.s.summon(x + 0.5, self.ground + y, z + 0.5, yaw, "wyverncraft:townsfolk", Role=role)


LAMP, LAMP_UP = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
FIRE = "campfire[lit=true,facing=south,signal_fire=false,waterlogged=false]"
CRATE, CRATE_UP = "barrel[facing=front,open=false]", "barrel[facing=up,open=false]"
STOOL, ARENA = "wyverncraft:stool", "wyverncraft:arm_wrestling_barrel"


def stairs(block, facing, half="bottom", shape="straight"):
    return f"{block}[facing={facing},half={half},shape={shape},waterlogged=false]"


# ---------------------------------------------------------------- the style

class Timber:
    """Dark posts on a stone base, planks set back between them, and steep slate roofs with a wide eave."""
    STONE, PLANK, LIGHT_PLANK = "stone_bricks", "spruce_planks", "oak_planks"
    SLATE, SLATE_CAP = "deepslate_tile_stairs", "deepslate_tile_slab[type=bottom,waterlogged=false]"
    BOARD, FENCE = "spruce_slab", "spruce_fence"
    WORN, TRACK = "gravel", "coarse_dirt"
    GLOW = "ochre_froglight[axis=y]"  # a lit window

    @staticmethod
    def log(axis="y"):
        return f"spruce_log[axis={axis}]"

    def roof(self, f, half, wall, b1, b2, flare=True):
        """Its ridge runs along b. half: from the middle to the posts. wall: height of the posts."""
        for side, inward in (-1, "right"), (1, "left"):
            for b in range(b1, b2 + 1):
                if flare:
                    f.put(side * (half + 2), wall + 1, b, self.SLATE_CAP)
                for i in range(half + 1):
                    f.put(side * (half + 1 - i), wall + 1 + i, b, stairs(self.SLATE, inward))
                    if i < half:
                        f.put(side * (half - i), wall + 1 + i, b, stairs(self.SLATE, AWAY[inward], "top"))
        f.fill(0, wall + 1 + half, b1, 0, wall + 1 + half, b2, self.log("b"))
        f.fill(0, wall + 2 + half, b1, 0, wall + 2 + half, b2, self.SLATE_CAP)
        for side in (-1, 1):
            f.fill(side * half, wall + 1, b1 + 1, side * half, wall + 1, b2 - 1, self.log("b"))

    def posts(self, f, half, wall, rows):
        for b in rows:
            for side in (-1, 1):
                f.fill(side * half, 1, b, side * half, wall, b, self.log())

    def side_wall(self, f, side, half, wall, b1, b2):
        """One block behind the posts, on a base that sticks out."""
        f.fill(side * (half - 1), 1, b1, side * (half - 1), wall + 1, b2, self.PLANK)
        for b in range(b1, b2 + 1):
            if not f.has(side * half, 1, b):
                f.put(side * half, 1, b, self.STONE)

    def gable(self, f, half, wall, b, block):
        for y in range(wall + 1, wall + half + 1):
            wide = wall + half - y
            for a in range(-wide, wide + 1):
                if not f.has(a, y, b):
                    f.put(a, y, b, block)

    def truss(self, f, half, wall, b):
        """The beams of an open gable, with its planks one block behind."""
        f.fill(1 - half, wall + 1, b, half - 1, wall + 1, b, self.log("a"))
        f.fill(0, wall + 2, b, 0, wall + half, b, self.log())
        if half > 3:
            f.fill(3 - half, wall + 3, b, half - 3, wall + 3, b, self.log("a"))
            for a in (-1, 1):  # lit windows on both sides of the post
                f.put(a, wall + 4, b - 1, self.GLOW)
        self.gable(f, half, wall, b - 1, self.LIGHT_PLANK)

    def dormer(self, f, side, half, wall, b):
        """A lit window in the slope, under its own little roof."""
        for a in range(1, half + 1):
            slope = wall + 2 + half - a
            for db, y, block in ((-2, wall + 4, stairs(self.SLATE, "front")), (2, wall + 4, stairs(self.SLATE, "back")), (-1, wall + 5, stairs(self.SLATE, "front")),
                                 (1, wall + 5, stairs(self.SLATE, "back")), (0, wall + 5, self.log("a")), (0, wall + 6, self.SLATE_CAP),
                                 (-1, wall + 4, self.log()), (1, wall + 4, self.log()), (-1, wall + 3, self.log()), (1, wall + 3, self.log())):
                if y >= slope and (a < half or y > wall + 4 or abs(db) == 2):
                    f.put(side * a, y, b + db, block)
        f.fill(side * (half - 1), wall + 3, b, side * (half - 1), wall + 4, b, self.GLOW)

    def hearth(self, f, b, height, wide=1):
        """Fires in a stone chimney that goes through the roof. b: the row of the fires."""
        f.fill(-wide - 1, 1, b - 1, wide + 1, 4, b, self.STONE)
        f.fill(-1, 1, b - 3, 1, height, b - 1, self.STONE)
        f.clear(-wide, 1, b, wide, 2, b)
        f.fill(-wide, 1, b, wide, 1, b, FIRE)
        f.fill(-1, height + 1, b - 3, 1, height + 1, b - 1, self.SLATE_CAP)
        f.put(0, height, b - 2, FIRE), f.clear(0, height + 1, b - 2, 0, height + 1, b - 2)

    def shelter(self, f, half):
        """Posts and a roof that comes down to the back."""
        for b, y, kind in (0, 4, "top"), (-1, 4, "bottom"), (-2, 3, "top"), (-3, 3, "bottom"):
            f.fill(-half - 1, y, b, half + 1, y, b, f"deepslate_tile_slab[type={kind},waterlogged=false]")
        for a in (-half, half):
            f.fill(a, 1, 0, a, 3, 0, self.log())
            f.fill(a, 1, -3, a, 2, -3, self.log())
        f.fill(1 - half, 1, -3, half - 1, 2, -3, self.PLANK)
        f.fill(1 - half, 3, 0, half - 1, 3, 0, self.log("a"))

    def ring(self, s, x, y, z, r, half="bottom"):
        """A square of slates that rises toward the middle, or, turned over, a ledge."""
        y += GROUND
        s.fill(x - r, y, z - r, x + r, y, z - r, stairs(self.SLATE, "south", half))
        s.fill(x - r, y, z + r, x + r, y, z + r, stairs(self.SLATE, "north", half))
        s.fill(x - r, y, z - r, x - r, y, z + r, stairs(self.SLATE, "east", half))
        s.fill(x + r, y, z - r, x + r, y, z + r, stairs(self.SLATE, "west", half))
        for dx, dz, facing in (-r, -r, "east"), (r, -r, "south"), (r, r, "west"), (-r, r, "north"):
            s.set(x + dx, y, z + dz, stairs(self.SLATE, facing, half, "outer_right"))

    def lamp(self, s, x, z, high):
        s.fill(x, GROUND + 1, z, x, GROUND + high, z, self.log())
        s.set(x, GROUND + high + 1, z, LAMP_UP)


def banner(colour, facing):
    return f"{colour}_wall_banner[facing={facing}]"


# ---------------------------------------------------------------- the places

def ground(s, style):
    for x in range(2, 54):
        for z in range(2, 54):
            depth, luck = paving_depth(x, z), chance(x, z)
            if depth > 1.5:
                block = style.STONE
            elif depth > 0:
                block = style.STONE if luck < depth / 2 else style.WORN if luck < 0.8 else style.TRACK
            elif depth > -1.6 and luck < 0.3:
                block = style.WORN if luck < 0.2 else style.TRACK
            else:
                continue
            s.set(x, GROUND, z, block)
    # The square is drawn with beams.
    for x1, x2, z1, z2, axis in (19, 36, 30, 30, "x"), (19, 36, 45, 45, "x"), (19, 19, 30, 45, "z"), (36, 36, 30, 45, "z"):
        s.fill(x1, GROUND, z1, x2, GROUND, z2, style.log(axis))


def forge(s, style, place):
    """The highest gable, and the biggest chimney."""
    f = Frame(s, *place, "south")
    half, wall = 5, 5
    style.roof(f, half, wall, -10, 2)
    style.posts(f, half, wall, (0, -4, -9))
    for side in (-1, 1):
        style.side_wall(f, side, half, wall, -8, -1)
    f.fill(-4, 1, -9, 4, wall, -9, style.PLANK)
    style.gable(f, half, wall, -9, style.PLANK)
    style.truss(f, half, wall, 0)
    style.hearth(f, -7, 17)
    f.fill(-2, 1, -10, 2, 9, -9, style.STONE)
    for a in (-3, 3):
        f.put(a, wall, 0, LAMP)
    for a in (-half, half):
        f.put(a, wall, 1, LAMP)
    f.put(0, wall, -5, LAMP), f.put(0, wall + 1, -5, style.log("a")), f.fill(-3, wall + 1, -5, 3, wall + 1, -5, style.log("a"))
    # Its sign: a grindstone under the beam
    f.put(0, wall, 0, "grindstone[face=ceiling,facing=right]")
    for a in (-half, half):
        f.put(a, 3, 1, banner("orange", "front"))
    f.put(3, 1, -1, "wyverncraft:forge[facing=front]")
    f.person(1, -1, "smith")
    f.put(-2, 1, -3, "anvil[facing=front]")
    f.put(-3, 1, -6, "water_cauldron[level=3]"), f.put(-3, 1, -5, CRATE_UP)
    f.put(3, 1, -6, CRATE_UP), f.put(3, 1, -5, CRATE_UP), f.put(3, 2, -6, CRATE_UP)
    f.put(-3, 1, -1, CRATE_UP)


def shop(s, style, place):
    """The only one whose long side is the front, with a striped awning."""
    x, z = place
    f = Frame(s, x - 4, z - 3, "west")  # b: to the west. The front is on the right.
    half, wall = 3, 4
    style.roof(f, half, wall, -9, 1)
    style.posts(f, half, wall, (0, -8))
    style.side_wall(f, -1, half, wall, -7, -1)
    for b in (-7, -1):
        f.fill(-2, 1, b, 2, wall, b, style.PLANK)
        style.gable(f, half, wall, b, style.LIGHT_PLANK)
    for b in (0, -8):
        f.fill(1 - half, 1, b, half - 1, 1, b, style.STONE)
        f.fill(1 - half, wall + 1, b, half - 1, wall + 1, b, style.log("a"))
    for b in range(-9, 2):
        cloth = "red_wool" if b % 2 else "white_wool"
        f.put(5, wall + 1, b, cloth), f.put(6, wall, b, cloth)
    for b in (-9, 1):
        f.fill(6, 1, b, 6, wall - 1, b, style.FENCE)
    f.fill(half, 1, -6, half, 1, -2, "barrel[facing=right,open=false]")
    for b in (-7, -1):
        f.fill(half, 1, b, half, 3, b, style.log())
    f.fill(-1, 1, -6, -1, 1, -2, "barrel[facing=right,open=false]")
    f.fill(-1, 2, -6, -1, 2, -5, "barrel[facing=right,open=false]"), f.put(-1, 2, -2, "barrel[facing=right,open=false]"), f.put(-1, 3, -6, CRATE_UP)
    f.put(-1, 2, -3, LAMP_UP), f.put(half, 2, -2, "decorated_pot[facing=right,cracked=false,waterlogged=false]"), f.put(half, 2, -6, LAMP_UP)
    for b in (-6, -4, -2):
        f.put(half, wall, b, LAMP)
    s.summon(x + 0.5, GROUND + 1, z - 0.6, 0, "wyverncraft:townsfolk", Role="merchant")
    # Goods outside
    f.put(4, 1, 0, CRATE_UP), f.put(4, 2, 0, "melon"), f.put(5, 1, 0, "pumpkin")
    f.put(4, 1, -8, "hay_block[axis=b]"), f.put(5, 1, -8, CRATE_UP)


def canteen(s, style, place):
    """A long low hall, open on three sides, with lit dormers. The kitchen is at its end."""
    f = Frame(s, *place, "south")
    half, wall, end = 6, 4, -15
    style.roof(f, half, wall, end - 1, 2)
    style.posts(f, half, wall, (0, -4, -8, -12, end))
    for side in (-1, 1):
        style.side_wall(f, side, half, wall, end + 1, -12)
        for b in (-6, -2) if side > 0 else ():
            f.fill(half, 1, b - 1, half, 1, b + 1, style.STONE)
    f.fill(-5, 1, end, 5, wall, end, style.PLANK)
    style.gable(f, half, wall, end, style.PLANK)
    style.truss(f, half, wall, 0)
    style.hearth(f, end + 1, 14, wide=2)
    for b in (-4, -8, -12):
        f.fill(-5, wall + 1, b, 5, wall + 1, b, style.log("a"))
        for a in (-3, 3) if b > -12 else (-4, 0, 4):
            f.put(a, wall, b, LAMP)
    for side in (-1, 1):
        for b in (-10, -4):
            style.dormer(f, side, half, wall, b)
        for b in (0, -4, -8):
            f.put(side * (half + 1), wall, b, LAMP)
    # Its sign: the bell for the meals
    f.put(0, wall, 0, "bell[attachment=ceiling,facing=front,powered=false]")
    for a in (-half, half):
        f.put(a, 3, 1, banner("yellow", "front"))
    for a in (-3, 3):
        f.put(a, wall, 0, LAMP)
        for b in range(-8, -1):
            leg = b in (-8, -5, -2)
            f.put(a, 1, b, style.log() if leg else f"{style.BOARD}[type=top,waterlogged=false]")
            f.put(a, 2, b, "red_carpet")
            for bench in (a - 1, a + 1):
                f.put(bench, 1, b, f"wyverncraft:bench[axis=b,joined_low={str(b > -8).lower()},joined_high={str(b < -2).lower()}]")
        for b in (-7, -3):
            f.put(a, 2, b, "candle[candles=3,lit=true,waterlogged=false]")
        f.put(a, 2, -5, "cake[bites=0]" if a < 0 else "cake[bites=3]")
    f.fill(-2, 1, -10, 2, 1, -10, CRATE)
    f.put(-2, 2, -10, "cake[bites=2]"), f.put(2, 2, -10, "candle[candles=2,lit=true,waterlogged=false]")
    f.person(0, -11, "cook")
    f.put(-4, 1, -13, "smoker[facing=right,lit=true]"), f.put(-4, 1, -12, "smoker[facing=right,lit=true]")
    f.put(4, 1, -13, "water_cauldron[level=3]"), f.put(4, 1, -12, CRATE_UP), f.put(4, 2, -12, "hay_block[axis=b]")


def board(s, style, place):
    """Small, but on its own: the hunting board on both faces."""
    f = Frame(s, *place, "south")
    half, wall = 3, 4
    style.roof(f, half, wall, -2, 2, flare=False)
    style.posts(f, half, wall, (0,))
    f.fill(-2, 1, -1, 2, 1, 1, style.STONE)
    f.fill(-2, 2, 0, 2, wall, 0, style.LIGHT_PLANK)
    f.fill(-2, wall + 1, 0, 2, wall + 1, 0, style.log("a")), f.put(0, wall + 2, 0, style.GLOW)
    style.gable(f, half, wall, 0, style.LIGHT_PLANK)
    for b, look in (1, "front"), (-1, "back"):
        for y in (2, 3):
            f.fill(-2, y, b, 2, y, b, f"wyverncraft:hunting_board[facing={look}]")
        f.fill(-2, wall + 1, b, 2, wall + 1, b, style.log("a"))
        for a in (-1, 1):
            f.put(a, wall, b, LAMP)
        for a in (-half, half):
            f.put(a, 3, b, banner("blue", look))


def tower(s, style, place):
    """A lookout under a great lantern. One climbs inside, by a ladder."""
    x, z = place
    f = Frame(s, x, z, "south")
    deck = 14
    s.walls(x - 2, GROUND + 1, z - 2, x + 2, GROUND + 5, z + 2, style.STONE)
    s.walls(x - 2, GROUND + 6, z - 2, x + 2, GROUND + deck - 1, z + 2, style.PLANK)
    f.clear(-1, 1, 2, 1, 3, 2)
    for y, light in (3, False), (9, True):
        for a, b in (-2, 0), (2, 0), (0, -2), (0, 2):
            if light:
                f.fill(a, y, b, a, y + 1, b, style.GLOW)
    f.fill(-4, deck, -4, 4, deck, 4, style.PLANK)
    style.ring(s, x, 5, z, 4)
    style.ring(s, x, deck - 1, z, 4, "top")
    for a in (-3, 3):
        for b in (-3, 3):
            f.fill(a, 1, b, a, 18, b, style.log())
    for y in (6, 12, 18):
        f.fill(-2, y, -3, 2, y, -3, style.log("a")), f.fill(-2, y, 3, 2, y, 3, style.log("a"))
        f.fill(-3, y, -2, -3, y, 2, style.log("b")), f.fill(3, y, -2, 3, y, 2, style.log("b"))
    s.walls(x - 4, GROUND + deck + 1, z - 4, x + 4, GROUND + deck + 1, z + 4, style.FENCE)
    f.fill(0, 1, -1, 0, deck, -1, "ladder[facing=front,waterlogged=false]")
    # Above the heads, the lantern
    style.ring(s, x, 18, z, 4), style.ring(s, x, 19, z, 3)
    f.fill(-2, 19, -2, 2, 19, 2, style.PLANK)
    f.fill(-1, 20, -1, 1, 22, 1, style.GLOW)
    s.walls(x - 2, GROUND + 20, z - 2, x + 2, GROUND + 22, z + 2, style.FENCE)
    for a in (-2, 2):
        for b in (-2, 2):
            f.fill(a, 20, b, a, 22, b, style.log())
    f.fill(-1, 23, -1, 1, 23, 1, style.PLANK)
    for i in range(3):
        style.ring(s, x, 23 + i, z, 3 - i)
        if i:
            style.ring(s, x, 22 + i, z, 3 - i, "top")
    f.fill(0, 24, 0, 0, 25, 0, style.log()), f.put(0, 26, 0, style.SLATE_CAP)
    for a, b in (0, 4), (0, -4), (4, 0), (-4, 0):
        f.put(a, 4, b, LAMP), f.put(a, deck - 2, b, LAMP), f.put(a, 17, b, LAMP)
    for a in (-1, 1):
        f.put(a, 18, 0, LAMP)
    f.put(1, 1, -1, LAMP_UP)
    f.put(-2, deck + 1, -2, STOOL), f.put(2, deck + 1, -2, STOOL)
    for a in (-3, 3):
        f.put(a, 10, 4, banner("red", "front"))


def gate(s, style, place):
    f = Frame(s, *place, "south")
    for a in (-7, 7):
        f.put(a, 1, 0, style.STONE), f.put(a, 1, -1, style.STONE), f.put(a, 1, 1, style.STONE)
        f.fill(a, 2, 0, a, 7, 0, style.log())
        f.put(a, 5, 1, banner("red", "front")), f.put(a, 5, -1, banner("red", "back"))
        f.put(a, 2, -1, LAMP_UP), f.put(a, 2, 1, LAMP_UP)
    f.fill(-8, 8, 0, 8, 8, 0, style.log("a"))
    f.fill(-8, 8, 1, 8, 8, 1, stairs(style.SLATE, "back")), f.fill(-8, 8, -1, 8, 8, -1, stairs(style.SLATE, "front"))
    f.fill(-8, 9, 0, 8, 9, 0, style.SLATE_CAP)
    for a in (-4, 4):
        f.put(a, 7, 0, LAMP)


def wrestling(s, style, barrels, stools):
    for x, z in barrels:
        s.set(x, GROUND + 1, z, ARENA)
        s.fill(x - 1, GROUND, z - 1, x + 1, GROUND, z + 1, style.PLANK)
    x, z = barrels[0]
    s.summon(x + 0.5, GROUND + 1, z + 0.5 - 0.9, 0, "wyverncraft:townsfolk", Role="champion")
    for x, z in stools:
        s.set(x, GROUND + 1, z, STOOL)


def pond(s, style, place):
    px, pz = place

    def depth(x, z):
        """How many blocks of water here."""
        far = math.hypot((x - px) / 6.9, (z - pz) / 6.4) + 0.07 * math.sin(x * 1.3 + z * 0.7)
        return 0 if far >= 1 else 3 if far < 0.75 else 2
    water = {(x, GROUND - d, z) for x in range(3, 20) for z in range(35, 52) for d in range(depth(x, z))}
    for x, y, z in water:
        s.set(x, y, z, "water[level=0]")
    for x, y, z in water:
        for at in (x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1), (x, y - 1, z):
            if at not in water:
                luck = chance(at[0], at[2])
                s.set(*at, ("grass_block[snowy=false]" if luck < 0.5 else style.WORN if luck < 0.75 else style.STONE) if at[1] == GROUND
                      else style.STONE if luck < 0.4 else style.TRACK)
    # The jetty, from the square
    end = px + 3
    for x in range(end, px + 9):
        for z in (pz - 1, pz):
            s.set(x, GROUND + 1, z, f"{style.BOARD}[type=bottom,waterlogged=false]")
    for x in (end, end + 3):
        for z in (pz - 2, pz + 1):
            y = GROUND
            while (x, y, z) in water:
                s.set(x, y, z, style.log())
                y -= 1
            s.set(x, GROUND + 1, z, style.log())
            s.set(x, GROUND + 2, z, LAMP_UP if x == end else f"{style.BOARD}[type=bottom,waterlogged=false]")
    s.summon(px + 5.5, GROUND + 1.5, pz - 0.5, -90, "wyverncraft:townsfolk", Role="angler")
    for x, z in (px + 8, pz - 2), (px + 8, pz + 1):
        s.set(x, GROUND + 1, z, CRATE_UP)
    s.set(px + 8, GROUND + 2, pz - 2, CRATE_UP)
    for x, z in (px - 5, pz - 2), (px - 5, pz + 2), (px - 1, pz + 5), (px + 1, pz + 5), (px - 4, pz + 3):
        if (x, GROUND, z) in water:
            s.set(x, GROUND + 1, z, "lily_pad")
    s.set(px + 6, GROUND + 1, pz + 5, STOOL), s.set(px + 5, GROUND + 1, pz + 7, STOOL)


def camp(s, style, place):
    """A fire, and a shelter to watch it from."""
    x, z = place
    s.set(x, GROUND + 1, z, FIRE)
    f = Frame(s, x + 5, z + 1, "west")
    style.shelter(f, 2)
    f.put(-1, 1, -2, "hay_block[axis=a]"), f.put(1, 1, -2, CRATE_UP), f.put(0, 2, 0, LAMP)
    for dx, dz in (-3, 0), (-2, 2), (0, 3), (2, 2), (-1, -3):
        s.set(x + dx, GROUND + 1, z + dz, STOOL)
    s.fill(x + 1, GROUND + 1, z - 4, x + 3, GROUND + 1, z - 4, style.log("x")), s.set(x + 2, GROUND + 2, z - 4, style.log("x"))


def pergola(s, style, place):
    """A quiet walk under leaves."""
    f = Frame(s, *place, "south")
    for a in range(-6, 7, 3):
        for b in (-2, 2):
            f.fill(a, 1, b, a, 4, b, style.log())
        f.fill(a, 5, -3, a, 5, 3, style.log("b"))
        f.put(a, 4, 0, LAMP)
    for b in (-2, 2):
        f.fill(-7, 5, b, 7, 5, b, style.log("a"))
    for a in range(-7, 8):
        for b in range(-3, 4):
            if not f.has(a, 5, b) and chance(a + 20, b + 20) < 0.6 and (a % 3 != 0) and abs(b) != 3:
                f.put(a, 5, b, "flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]")
    for a, b in (-5, -2), (-4, -2), (4, -2), (5, -2):
        f.put(a, 1, b, f"wyverncraft:bench[axis=a,joined_low={str(a in (-4, 5)).lower()},joined_high={str(a in (-5, 4)).lower()}]")
    for a, plant in (-2, "poppy"), (-1, "dandelion"), (1, "cornflower"), (2, "poppy"):
        f.put(a, 0, -2, "grass_block[snowy=false]"), f.put(a, 1, -2, plant)


def store(s, style, place):
    f = Frame(s, *place, "south")
    style.shelter(f, 3)
    for a, h in (-2, 1), (-1, 2), (1, 1), (2, 2):
        f.fill(a, 1, -2, a, min(h, 1), -2, CRATE)
    f.put(0, 1, -2, "chest[facing=front,type=single,waterlogged=false]")
    f.put(0, 2, 0, LAMP)
    f.put(5, 1, -1, "hay_block[axis=b]"), f.put(5, 1, -2, "hay_block[axis=b]"), f.put(5, 2, -1, "hay_block[axis=a]")
    f.put(-3, 1, 2, CRATE_UP), f.put(4, 1, 2, "target")


def nature(s, bushes, flowers):
    leaves = "spruce_leaves[distance=7,persistent=true,waterlogged=false]"
    for x, z in bushes:
        s.set(x, GROUND + 1, z, leaves)
        if chance(x, z) < 0.5:
            s.set(x + 1 if x < 50 else x - 1, GROUND + 1, z, leaves)
            s.set(x, GROUND + 2, z, leaves)
    for i, (x, z) in enumerate(flowers):
        if not s.get(x, GROUND + 1, z):
            s.set(x, GROUND, z, "grass_block[snowy=false]")
            s.set(x, GROUND + 1, z, ("poppy", "cornflower", "dandelion")[i % 3])


def join_fences(s):
    for (x, y, z), block in list(s.cells.items()):
        if block.endswith("_fence"):
            sides = {"north": (x, y, z - 1), "south": (x, y, z + 1), "west": (x - 1, y, z), "east": (x + 1, y, z)}
            joined = (f"{side}={str(any(k in (s.get(*at) or '') for k in ('_fence', '_log'))).lower()}" for side, at in sides.items())
            s.cells[x, y, z] = f"{block}[{','.join(joined)},waterlogged=false]"


def build(plan, style):
    s = Structure(*SIZE)
    ground(s, style)
    nature(s, plan["bushes"], plan["flowers"])
    pond(s, style, plan["pond"])
    forge(s, style, plan["forge"])
    shop(s, style, plan["shop"])
    canteen(s, style, plan["canteen"])
    board(s, style, plan["board"])
    tower(s, style, plan["tower"])
    gate(s, style, plan["gate"])
    wrestling(s, style, plan["wrestling"], plan["wrestling_stools"])
    camp(s, style, plan["camp"])
    pergola(s, style, plan["pergola"])
    store(s, style, plan["store"])
    for x, z in plan["lamps"]:
        style.lamp(s, x, z, 3)
    for x, z in plan["lights"]:
        style.lamp(s, x, z, 1)
    join_fences(s)
    return s


if __name__ == "__main__":
    hub = build(PLAN, Timber())
    fine = check(hub, GROUND, PLAN["arrival"], (PLAN["tower"][0], GROUND + 15, PLAN["tower"][1] + 3), (PLAN["pond"][0] + 3, GROUND + 1, PLAN["pond"][1]))
    out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    out.parent.mkdir(parents=True, exist_ok=True)
    hub.write(out)
    sys.exit(not fine)

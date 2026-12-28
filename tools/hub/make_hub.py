"""Builds the hub of the hunters. Usage: python3 tools/hub/make_hub.py [out.nbt]

PLAN says where everything is. Bones is a style: the shapes and the blocks. Another style is another class with the same methods, given to build().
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
    # Halls: the middle of the front, and where it looks.
    "forge": (14, 29, "south"),
    "canteen": (37, 31, "west"),
    "store": (12, 15, "south"),
    # The great fire, and the shop under it.
    "beacon": (28, 20),
    "board": (32, 38),
    "wrestling": ((24, 34), (24, 40)),
    "wrestling_stools": ((21, 33), (21, 36), (26, 37), (21, 39), (27, 41), (22, 42)),
    "pond": (11, 43),
    "lookout": (45, 15),
    "camp": (45, 46),
    "remains": (27, 8),
    # Tall lamps around the square, small ones farther away.
    "lamps": ((20, 45), (36, 45), (38, 41), (19, 32), (36, 22), (21, 26), (38, 13), (20, 12)),
    "lights": ((8, 34), (5, 25), (4, 50), (4, 36), (16, 51), (51, 41), (51, 50), (40, 52), (5, 17), (8, 7), (17, 4), (50, 6), (51, 12), (39, 4), (53, 27), (53, 35),
               (24, 53), (33, 52), (50, 20), (28, 13), (22, 38), (35, 25), (23, 47), (34, 48)),
    "rocks": ((5, 31, 2), (49, 26, 1), (52, 45, 2), (18, 52, 1), (4, 11, 2), (39, 19, 1), (35, 52, 1), (52, 17, 2)),
    "bushes": ((6, 33), (3, 30), (51, 43), (38, 50), (53, 19), (16, 5), (5, 19), (23, 52), (3, 44), (34, 50), (47, 41), (47, 7), (8, 51)),
}

# Paving: rectangles (x1, z1, x2, z2) with round corners. Its edge is worn, and what is around stays as the world made it.
PAVING = ((16, 25, 40, 44), (6, 19, 22, 32), (20, 12, 36, 28), (34, 23, 53, 40), (25, 42, 32, 54), (41, 42, 49, 50), (17, 39, 21, 46), (39, 13, 48, 24),
          (7, 9, 17, 16), (10, 14, 24, 19), (16, 4, 40, 12), (32, 41, 44, 47))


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

    def __init__(self, s, x, z, facing):
        self.s, self.x, self.z, self.facing = s, x, z, facing

    def at(self, a, b):
        return (self.x + a, self.z + b) if self.facing == "south" else (self.x - b, self.z + a)

    def put(self, a, y, b, block):
        block = re.sub(r"facing=(front|back|left|right)", lambda m: "facing=" + TURNS[self.facing][m[1]], block)
        block = re.sub(r"axis=(a|b)\b", lambda m: "axis=" + ("x" if (m[1] == "a") == (self.facing == "south") else "z"), block)
        x, z = self.at(a, b)
        self.s.set(x, GROUND + y, z, block)

    def has(self, a, y, b):
        x, z = self.at(a, b)
        return self.s.get(x, GROUND + y, z) is not None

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
                    self.s.unset(x, GROUND + y, z)

    def person(self, a, b, role, y=1.0):
        x, z = self.at(a, b)
        yaw = {"south": 0, "west": 90}[self.facing]
        self.s.summon(x + 0.5, GROUND + y, z + 0.5, yaw, "wyverncraft:townsfolk", Role=role)


LAMP, LAMP_UP = "lantern[hanging=true,waterlogged=false]", "lantern[hanging=false,waterlogged=false]"
FIRE = "campfire[lit=true,facing=south,signal_fire=false,waterlogged=false]"
BEACON_FIRE = FIRE.replace("signal_fire=false", "signal_fire=true")
CRATE, CRATE_UP = "barrel[facing=front,open=false]", "barrel[facing=up,open=false]"
STOOL, ARENA = "wyverncraft:stool", "wyverncraft:arm_wrestling_barrel"


def stairs(block, facing, half="bottom", shape="straight"):
    return f"{block}[facing={facing},half={half},shape={shape},waterlogged=false]"


# ---------------------------------------------------------------- the style

class Bones:
    """Ribs of giant beasts, with red cloth stretched between them."""
    CLOTH, STONE, FLOOR, WORN, TRACK = "red_wool", "cobbled_deepslate", "packed_mud", "coarse_dirt", "rooted_dirt"
    STEPS, BOARD, FENCE = "cobbled_deepslate_stairs", "spruce_slab", "spruce_fence"
    CHIP = "quartz_stairs"  # same colour as the bone: softens each step of a curve

    # Half of a rib, from the foot to the tip: distance to the middle, lowest and highest y. Each piece starts at the height where the last one ends.
    RIBS = {
        "tent": ((4, 1, 3), (3, 3, 5), (2, 5, 6), (1, 6, 8)),
        "high": ((6, 1, 5), (5, 5, 7), (4, 7, 9), (3, 9, 10), (2, 10, 11), (1, 11, 13)),
        "wide": ((7, 1, 4), (6, 4, 6), (5, 6, 7), (4, 7, 8), (3, 8, 9), (2, 9, 10), (1, 10, 11)),
        "sign": ((3, 1, 5), (2, 5, 6), (1, 6, 8)),
        "gate": ((6, 1, 4), (5, 4, 7), (4, 7, 9), (3, 9, 10)),
    }

    @staticmethod
    def bone(axis="y"):
        return f"bone_block[axis={axis}]"

    @staticmethod
    def pole(axis):
        return f"spruce_log[axis={axis}]"

    def rib(self, f, b, name, tip=0):
        rib = self.RIBS[name]
        for side, inward in (-1, "right"), (1, "left"):
            for i, (d, y1, y2) in enumerate(rib):
                last = i == len(rib) - 1
                for y in range(y1, y2 + 1 + (tip if last else 0)):
                    f.put(side * d, y, b, self.bone())
            for (d, _, y2), (inner, _, _) in zip(rib, rib[1:]):
                f.put(side * d, y2 + 1, b, stairs(self.CHIP, inward))
                if not f.has(side * inner, y2 - 1, b):
                    f.put(side * inner, y2 - 1, b, stairs(self.CHIP, AWAY[inward], "top"))

    def hall(self, f, name, depth, ribs, skirt=1, tips=(0,)):
        """Open at the front, closed at the back. skirt: how high the cloth begins on the sides."""
        rib = self.RIBS[name]
        top = rib[-1][1]
        for d, y1, y2 in rib[:-1]:
            for y in range(max(skirt, y1 - (y1 > 1)), y2 + (y1 == 1)):
                for b in range(-depth, 0):
                    for side in (-1, 1):
                        f.put(side * (d - 1), y, b, self.STONE if y == 1 else self.CLOTH)
            for a in range(1 - d, d):
                for y in range(1, y2):
                    f.put(a, y, -depth, self.STONE if y == 1 else self.CLOTH)
        for b in range(-depth - 1, 2):
            f.put(0, top, b, self.pole("b"))
            if -depth <= b < 0:
                f.put(0, top - 1, b, self.CLOTH)
        for i, b in enumerate(ribs):
            self.rib(f, b, name, tips[i % len(tips)])

    def hearth(self, f, b, height, wide=1):
        """Fires in a stone chimney that goes through the roof. b: the row of the fires."""
        f.fill(-wide - 1, 1, b - 1, wide + 1, 4, b, self.STONE)
        f.fill(-1, 1, b - 2, 1, height, b, self.STONE)
        f.clear(-wide, 1, b, wide, 2, b)
        f.fill(-wide, 1, b, wide, 1, b, FIRE)
        f.fill(-wide, 1, b - 1, wide, 2, b - 1, self.STONE)
        f.put(0, height, b - 1, FIRE)
        for a, c, facing in (0, b, "back"), (0, b - 2, "front"), (-1, b - 1, "right"), (1, b - 1, "left"):
            f.put(a, height + 1, c, stairs(self.STEPS, facing))

    def crossbar(self, f, half, y, b, lamps):
        f.fill(-half, y, b, half, y, b, self.pole("a"))
        for a in lamps:
            f.put(a, y - 1, b, LAMP)

    def beacon(self, s, x, z):
        """Four tusks that hold a great fire."""
        def tusk(d, y1, y2, thin=False):
            for sx in (-1, 1):
                for sz in (-1, 1):
                    for y in range(y1, y2 + 1):
                        for dx, dz in ((d, d),) if thin else ((d, d), (d - 1, d), (d, d - 1), (d - 1, d - 1)):
                            s.set(x + sx * dx, GROUND + y, z + sz * dz, self.bone())

        def shoulder(d, y, half, grows):
            """The three cells left bare by a step of the curve. grows: 1 if the stairs rise toward the middle, -1 if away from it."""
            for sx in (-1, 1):
                for sz in (-1, 1):
                    along_x = ("west" if sx * grows > 0 else "east")
                    along_z = ("north" if sz * grows > 0 else "south")
                    far, near = (d, d - 1) if grows > 0 else (d - 1, d)
                    corner = {("east", "south"): "east", ("west", "south"): "south", ("west", "north"): "west", ("east", "north"): "north"}[along_x, along_z]
                    for dx, dz, block in ((far, near, stairs(self.CHIP, along_x, half)), (near, far, stairs(self.CHIP, along_z, half)),
                                          (far, far, stairs(self.CHIP, corner, half, "outer_right"))):
                        s.set(x + sx * dx, GROUND + y, z + sz * dz, block)

        path = (5, 1, 5), (4, 6, 9), (3, 10, 14), (4, 15, 17), (5, 18, 20)
        for piece in path:
            tusk(*piece)
        for (d, _, y), (after, _, _) in zip(path, path[1:]):
            if after < d:
                shoulder(d, y + 1, "bottom", 1)
                shoulder(after, y, "top", -1)
            else:
                shoulder(d, y + 1, "bottom", -1)
                shoulder(after, y, "top", 1)
        tusk(5, 21, 23, thin=True)
        shoulder(5, 21, "bottom", -1)
        tusk(5, 21, 23, thin=True)

        def disc(r, y, block):
            s.fill(x - r, GROUND + y, z - r, x + r, GROUND + y, z + r, lambda *at: None if s.get(*at) else block)
        disc(1, 10, self.STONE)
        disc(2, 11, self.STONE)
        for a in range(-1, 2):
            for side in (-2, 2):
                s.set(x + a, GROUND + 12, z + side, "magma_block")
                s.set(x + side, GROUND + 12, z + a, "magma_block")
                s.set(x + a, GROUND + 13, z + side, self.pole("x"))
                s.set(x + side, GROUND + 13, z + a, self.pole("z"))
        disc(1, 12, self.STONE)
        disc(1, 13, "hay_block[axis=y]")
        disc(1, 14, BEACON_FIRE)
        s.set(x, GROUND + 14, z, "hay_block[axis=y]")
        s.set(x, GROUND + 15, z, BEACON_FIRE)
        for a, c in (0, 3), (0, -3), (3, 0), (-3, 0):
            for y in (10, 11, 12):
                s.set(x + a, GROUND + y, z + c, self.CLOTH)

    def sign(self, f, wide):
        """The hunting board, on both faces."""
        for b, look in (1, "front"), (-1, "back"):
            f.fill(-wide, 1, b, wide, 1, b, self.STONE)
            for y in (2, 3):
                f.fill(-wide, y, b, wide, y, b, f"wyverncraft:hunting_board[facing={look}]")
            f.fill(-wide, 5, b, wide, 5, b, self.pole("a"))
            for a in (-1, 1):
                f.put(a, 4, b, LAMP)
        f.fill(-wide, 1, 0, wide, 1, 0, self.STONE)
        f.fill(-wide, 2, 0, wide, 5, 0, self.CLOTH)
        f.fill(-wide + 1, 6, -1, wide - 1, 6, 1, self.CLOTH)
        f.fill(0, 7, -2, 0, 7, 2, self.pole("b"))

    def lamp(self, s, x, z, toward):
        side = 1 if toward > x else -1
        for y in range(1, 4):
            s.set(x, GROUND + y, z, self.bone())
        s.set(x, GROUND + 4, z, stairs(self.CHIP, "east" if side > 0 else "west"))
        s.set(x + side, GROUND + 4, z, self.bone("x"))
        s.set(x + side, GROUND + 3, z, LAMP)


# ---------------------------------------------------------------- the places

def ground(s, style):
    for x in range(2, 54):
        for z in range(2, 54):
            depth, luck = paving_depth(x, z), chance(x, z)
            if depth > 1.5:
                block = style.FLOOR
            elif depth > 0:
                block = style.FLOOR if luck < depth / 2 else style.WORN if luck < 0.75 else style.TRACK
            elif depth > -1.6 and luck < 0.3:
                block = style.WORN if luck < 0.2 else style.TRACK
            else:
                continue
            s.set(x, GROUND, z, block)
    # A ring of stone around the open square
    for x in range(56):
        for z in range(56):
            if 8.5 <= math.hypot(x - 28, z - 34) < 9.5:
                s.set(x, GROUND, z, style.STONE)


def forge(s, style, place):
    f = Frame(s, *place)
    style.hall(f, "high", 8, (-8, -4, 0), tips=(1, 0, 2))
    style.hearth(f, -7, 16)
    f.fill(-4, 0, -7, 4, 0, -3, style.STONE)
    style.crossbar(f, 4, 6, 0, (-2, 2))
    f.put(2, 1, -4, "wyverncraft:forge[facing=front]")
    f.person(0, -4, "smith")
    f.put(-3, 1, -4, "anvil[facing=front]")
    f.put(4, 1, -6, CRATE_UP), f.put(4, 1, -5, CRATE_UP), f.put(4, 2, -6, CRATE_UP)
    f.put(-4, 1, -6, "water_cauldron[level=3]"), f.put(-4, 1, -5, "grindstone[face=floor,facing=right]")
    f.put(-4, 1, -2, CRATE_UP), f.put(4, 1, -2, "hay_block[axis=b]")


def shop(s, style, place):
    f = Frame(s, *place, "south")
    style.beacon(s, *place)
    front = Frame(s, place[0], place[1] + 2, "south")
    style.hall(front, "tent", 4, (-4, 0))
    front.fill(-2, 1, 0, 2, 1, 0, CRATE)
    front.fill(-2, 1, -3, 2, 1, -3, CRATE), front.fill(-1, 2, -3, 1, 2, -3, CRATE), front.put(0, 3, -3, CRATE)
    front.put(-2, 2, -3, "decorated_pot[facing=front,cracked=false,waterlogged=false]"), front.put(2, 2, -3, "hay_block[axis=y]")
    front.person(0, -0.8, "merchant")
    # An awning between the front tusks
    f.fill(-3, 5, 4, 3, 5, 4, style.pole("a"))
    f.fill(-3, 6, 3, 3, 6, 3, style.CLOTH), f.fill(-3, 5, 5, 3, 5, 5, style.CLOTH), f.fill(-3, 6, 4, 3, 6, 4, style.CLOTH)
    for a in (-2, 2):
        f.put(a, 4, 4, LAMP)
    # Supplies between the back tusks
    for a, h in (-3, 1), (-2, 2), (2, 2), (3, 1), (0, 1):
        f.fill(a, 1, -4, a, h, -4, CRATE_UP)
    f.put(0, 2, -4, LAMP_UP)


def canteen(s, style, place):
    f = Frame(s, *place)
    style.hall(f, "wide", 14, (-14, -10, -5, 0), skirt=4, tips=(0, 1, 0, 2))
    style.hearth(f, -13, 13, wide=2)
    f.fill(-4, 0, -13, 4, 0, -9, style.STONE)
    style.crossbar(f, 5, 6, 0, (-3, 0, 3)), style.crossbar(f, 5, 6, -7, (-4, 0, 4))
    for side in (-1, 1):
        table = side * 3
        for b in range(-6, -1):
            leg = b in (-6, -2)
            f.put(table, 1, b, style.pole("y") if leg else f"{style.BOARD}[type=top,waterlogged=false]")
            for a in (table - 1, table + 1):
                low, high = (b != -2, b != -6) if f.facing == "west" else (b != -6, b != -2)
                f.put(a, 1, b, f"wyverncraft:bench[axis=b,joined_low={str(low).lower()},joined_high={str(high).lower()}]")
        f.put(table, 2, -4, "candle[candles=3,lit=true,waterlogged=false]")
        f.put(table, 2, -5, "cake[bites=0]" if side > 0 else "cake[bites=3]")
    f.fill(-2, 1, -9, 2, 1, -9, CRATE)
    f.put(-2, 2, -9, "cake[bites=2]"), f.put(2, 2, -9, "candle[candles=2,lit=true,waterlogged=false]")
    f.person(0, -10, "cook")
    f.put(-4, 1, -11, "smoker[facing=right,lit=true]"), f.put(-4, 1, -12, "smoker[facing=right,lit=true]")
    f.put(4, 1, -12, "water_cauldron[level=3]"), f.put(4, 1, -11, CRATE_UP), f.put(4, 2, -11, "hay_block[axis=b]")
    f.put(4, 1, -10, CRATE_UP)


def board(s, style, place):
    f = Frame(s, *place, "south")
    style.sign(f, 2)
    style.rib(f, 0, "sign", 1)


def wrestling(s, style, barrels, stools):
    for x, z in barrels:
        s.set(x, GROUND + 1, z, ARENA)
        for dx in range(-1, 2):
            for dz in range(-1, 2):
                s.set(x + dx, GROUND, z + dz, style.STONE)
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
                      else style.STONE if luck < 0.4 else style.FLOOR)
    # The jetty, from the square
    end = px + 3
    for x in range(end, px + 9):
        for z in (pz - 1, pz):
            s.set(x, GROUND + 1, z, f"{style.BOARD}[type=bottom,waterlogged=false]")
    for x in (end, end + 3):
        for z in (pz - 2, pz + 1):
            y = GROUND
            while (x, y, z) in water:
                s.set(x, y, z, style.pole("y"))
                y -= 1
            s.set(x, GROUND + 1, z, style.pole("y"))
            s.set(x, GROUND + 2, z, LAMP_UP if x == end else f"{style.BOARD}[type=bottom,waterlogged=false]")
    s.summon(px + 5.5, GROUND + 1.5, pz - 0.5, -90, "wyverncraft:townsfolk", Role="angler")
    for x, z in (px + 8, pz - 2), (px + 8, pz + 1):
        s.set(x, GROUND + 1, z, CRATE_UP)
    s.set(px + 8, GROUND + 2, pz - 2, CRATE_UP)
    for x, z in (px - 5, pz - 2), (px - 5, pz + 2), (px - 1, pz + 5), (px + 1, pz + 5), (px - 4, pz + 3):
        if (x, GROUND, z) in water:
            s.set(x, GROUND + 1, z, "lily_pad")
    s.set(px + 6, GROUND + 1, pz + 5, STOOL), s.set(px + 5, GROUND + 1, pz + 7, STOOL)


def lookout(s, style, place):
    """Steps that turn once around a heap of stones, up to a platform that looks over the square, to the south."""
    x, z = place

    def column(dx, dz, h, block):
        s.fill(x + dx, GROUND + 1, z + dz, x + dx, GROUND + h, z + dz, style.STONE)
        s.set(x + dx, GROUND + h, z + dz, block)
    floor, rail = GROUND + 12, GROUND + 13
    s.fill(x - 1, GROUND + 1, z - 1, x + 1, floor, z + 1, style.STONE)
    for i in range(3):
        column(i - 1, 2, 1 + i, stairs(style.STEPS, "east"))
        column(2, 1 - i, 4 + i, stairs(style.STEPS, "north"))
        column(1 - i, -2, 7 + i, stairs(style.STEPS, "west"))
        column(-2, i - 1, 10 + i, stairs(style.STEPS, "south"))
    column(2, 2, 3, style.STONE), column(2, -2, 6, style.STONE), column(-2, -2, 9, style.STONE)
    s.fill(x - 1, floor, z - 1, x + 1, floor, z + 1, style.pole("x"))
    s.fill(x - 3, floor, z + 2, x + 3, floor, z + 3, style.pole("x"))
    for dx in (-3, 3):
        s.fill(x + dx, GROUND + 1, z + 3, x + dx, rail, z + 3, style.bone())
        s.set(x + dx, rail, z + 2, style.FENCE)
    s.fill(x - 1, floor - 3, z + 3, x + 1, floor - 1, z + 3, style.CLOTH)
    s.fill(x - 2, rail, z + 3, x + 2, rail, z + 3, style.FENCE)
    s.fill(x + 2, rail, z + 2, x + 2, rail, z + 2, style.FENCE)
    s.fill(x + 1, rail, z - 1, x + 1, rail, z + 1, style.FENCE)
    s.fill(x - 1, rail, z - 1, x, rail, z - 1, style.FENCE)
    s.fill(x - 1, rail, z, x - 1, rail, z, style.FENCE)
    s.set(x + 1, rail + 1, z - 1, LAMP_UP), s.set(x + 2, rail + 1, z + 2, LAMP_UP)
    s.set(x - 2, floor - 1, z + 3, LAMP), s.set(x + 2, floor - 1, z + 3, LAMP)
    s.set(x, rail, z + 1, STOOL)


def camp(s, style, place):
    """A fire under a tusk stuck in the ground."""
    x, z = place
    s.fill(x - 1, GROUND, z - 1, x + 1, GROUND, z + 1, style.STONE)
    s.set(x, GROUND + 1, z, FIRE)
    for dx, dz in (-3, 0), (-2, 2), (0, 3), (2, 2), (-2, -2):
        s.set(x + dx, GROUND + 1, z + dz, STOOL)
    for d, y1, y2 in (4, 1, 4), (3, 4, 6), (2, 6, 7):
        s.fill(x + d, GROUND + y1, z - 1, x + d, GROUND + y2, z - 1, style.bone())
        s.set(x + d, GROUND + y2 + 1, z - 1, stairs(style.CHIP, "west"))
        if d < 4:
            s.set(x + d, GROUND + y1 - 1, z - 1, stairs(style.CHIP, "east", "top"))
    s.set(x + 1, GROUND + 7, z - 1, style.bone("x"))
    s.set(x + 1, GROUND + 6, z - 1, LAMP)
    s.fill(x + 3, GROUND + 1, z, x + 3, GROUND + 1, z + 1, style.pole("z"))
    s.set(x + 1, GROUND + 1, z - 4, CRATE_UP), s.set(x + 2, GROUND + 1, z - 4, CRATE_UP), s.set(x + 2, GROUND + 2, z - 4, CRATE_UP)


def remains(s, style, place):
    """What is left of a beast, half as long as the square. One walks through its ribs."""
    x, z = place
    f = Frame(s, x, z, "west")  # b goes to the tail
    spine = {4: 7, 3: 6, 2: 4}
    ribs = {4: ((4, 1, 3), (3, 3, 5), (2, 5, 6), (1, 6, 6)), 3: ((3, 1, 3), (2, 3, 5), (1, 5, 5)), 2: ((2, 1, 2), (1, 2, 3))}
    for b, size in (-7, 4), (-4, 4), (-1, 4), (2, 3), (5, 3), (8, 2):
        for side, inward in (-1, "right"), (1, "left"):
            for d, y1, y2 in ribs[size]:
                f.fill(side * d, y1, b, side * d, y2, b, style.bone())
            for d, _, y2 in ribs[size][:-1]:
                f.put(side * d, y2 + 1, b, stairs(style.CHIP, inward))
        f.put(0, spine[size] + 1, b, stairs(style.CHIP, "front"))
    for b in range(-9, 11):
        y = spine[4 if b < 1 else 3 if b < 7 else 2]
        f.put(0, y, b, style.bone("b"))
        if b in (1, 7):
            f.fill(0, y, b, 0, spine[4 if b == 1 else 3], b, style.bone())
    f.fill(0, 1, 10, 0, 4, 10, style.bone())
    for b in (-7, -1):
        f.put(0, 6, b, LAMP)
    # The skull rests on its jaw
    f.fill(-2, 4, -13, 2, 6, -10, style.bone())
    f.fill(-1, 7, -12, 1, 7, -10, style.bone("b"))
    f.fill(-1, 4, -16, 1, 5, -14, style.bone("b"))
    f.put(-1, 6, -14, stairs(style.CHIP, "front")), f.put(0, 6, -14, stairs(style.CHIP, "front")), f.put(1, 6, -14, stairs(style.CHIP, "front"))
    for a, horn in (-2, "right"), (2, "left"):
        f.fill(a, 1, -11, a, 3, -10, style.bone())
        f.clear(a, 5, -13, a, 5, -13)
        f.put(a, 7, -10, style.bone()), f.put(a, 8, -10, style.bone())
        f.fill(a, 1, -13, a, 1, -12, style.bone("b"))
        f.put(a // 2, 3, -16, style.bone())
    f.fill(-1, 1, -16, -1, 1, -13, style.bone("b")), f.fill(1, 1, -16, 1, 1, -13, style.bone("b")), f.put(0, 1, -16, style.bone("a"))
    f.put(0, 3, -12, LAMP)
    for a, b in (-2, -5), (2, -3):
        f.put(a, 1, b, STOOL)


def store(s, style, place):
    f = Frame(s, *place)
    style.hall(f, "tent", 5, (-5, 0), tips=(0, 1))
    for a, b, h in (-2, -4, 2), (-1, -4, 1), (1, -4, 3), (2, -4, 2), (2, -3, 1), (-2, -3, 1):
        f.fill(a, 1, b, a, h, b, CRATE)
    f.put(0, 1, -4, "chest[facing=front,type=single,waterlogged=false]")
    f.put(0, 5, -2, LAMP)
    f.put(5, 1, -1, "hay_block[axis=b]"), f.put(5, 1, -2, "hay_block[axis=b]"), f.put(5, 2, -1, "hay_block[axis=a]")
    f.put(-3, 1, 2, CRATE_UP), f.put(4, 1, 2, "target")


def nature(s, style, rocks, bushes):
    for x, z, size in rocks:
        s.fill(x, GROUND + 1, z, x + size - 1, GROUND + 1, z + size - 1, style.STONE)
        s.set(x, GROUND + 2, z, stairs(style.STEPS, "east")) if size > 1 else None
    for x, z in bushes:
        s.set(x, GROUND + 1, z, "spruce_leaves[distance=7,persistent=true,waterlogged=false]")
        if chance(x, z) < 0.5:
            s.set(x + 1 if x < 50 else x - 1, GROUND + 1, z, "spruce_leaves[distance=7,persistent=true,waterlogged=false]")
            s.set(x, GROUND + 2, z, "spruce_leaves[distance=7,persistent=true,waterlogged=false]")


def join_fences(s):
    for (x, y, z), block in list(s.cells.items()):
        if block.endswith("_fence"):
            sides = {"north": (x, y, z - 1), "south": (x, y, z + 1), "west": (x - 1, y, z), "east": (x + 1, y, z)}
            joined = (f"{side}={str(any(k in (s.get(*at) or '') for k in ('_fence', 'bone_block', '_log'))).lower()}" for side, at in sides.items())
            s.cells[x, y, z] = f"{block}[{','.join(joined)},waterlogged=false]"


def build(plan, style):
    s = Structure(*SIZE)
    ground(s, style)
    nature(s, style, plan["rocks"], plan["bushes"])
    pond(s, style, plan["pond"])
    forge(s, style, plan["forge"])
    shop(s, style, plan["beacon"])
    canteen(s, style, plan["canteen"])
    board(s, style, plan["board"])
    wrestling(s, style, plan["wrestling"], plan["wrestling_stools"])
    lookout(s, style, plan["lookout"])
    camp(s, style, plan["camp"])
    remains(s, style, plan["remains"])
    store(s, style, plan["store"])
    for x, z in plan["lamps"]:
        style.lamp(s, x, z, 28)
    for x, z in plan["lights"]:
        s.set(x, GROUND + 1, z, style.STONE)
        s.set(x, GROUND + 2, z, LAMP_UP)
    gate = Frame(s, *plan["gate"], "south")
    style.rib(gate, 0, "gate", 2)
    join_fences(s)
    return s


if __name__ == "__main__":
    hub = build(PLAN, Bones())
    fine = check(hub, GROUND, PLAN["arrival"], (PLAN["lookout"][0], GROUND + 13, PLAN["lookout"][1] + 2), (PLAN["pond"][0] + 3, GROUND + 1, PLAN["pond"][1]))
    out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    out.parent.mkdir(parents=True, exist_ok=True)
    hub.write(out)
    sys.exit(not fine)

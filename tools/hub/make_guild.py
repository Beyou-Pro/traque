"""Builds the guild of the villages, one for each kind of village. Usage: python3 tools/hub/make_guild.py [folder]

One plan, in the style of the hub, and the blocks of each kind of village: see STYLES. Height 0 is the floor, at the level of the ground around.
"""
import pathlib
import sys

from check_hub import check
from make_hub import FIRE, LAMP, LAMP_UP, STOOL, Frame, Timber, banner, join_fences, stairs
from structure import Structure

# Any deeper, and most villages have no room for it: VillageGuildGameTests counts them.
SIZE = 15, 15, 13
OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/data/wyverncraft/structure/village"
HALF, WALL = 5, 5
UP = 4  # the upper floor
FRONT, BACK = -2, -11
ROWS = FRONT, -5, -8, BACK


def style(wood, stone, wall, roof, post=None):
    """`wall`: between the posts. `roof`: a kind that has stairs and slabs."""
    class Style(Timber):
        STONE, PLANK, LIGHT_PLANK, FLOOR = stone, wall, wall, f"{wood}_planks"
        SLATE, SLATE_CAP = f"{roof}_stairs", f"{roof}_slab[type=bottom,waterlogged=false]"
        BOARD, FENCE = f"{wood}_slab", f"{wood}_fence"

        @staticmethod
        def log(axis="y"):
            return f"{post or wood + '_log'}[axis={axis}]"
    return Style()


STYLES = {
    "plains": style("dark_oak", "stone_bricks", "white_terracotta", "deepslate_tile"),
    "desert": style("jungle", "cut_sandstone", "smooth_sandstone", "smooth_red_sandstone", "stripped_jungle_log"),
    "savanna": style("acacia", "stone_bricks", "orange_terracotta", "dark_oak"),
    "snowy": style("spruce", "stone_bricks", "diorite", "deepslate_tile"),
    "taiga": style("spruce", "mossy_cobblestone", "spruce_planks", "cobbled_deepslate"),
}


def pane(*sides):
    return "glass_pane[" + ",".join(f"{side}={str(side in sides).lower()}" for side in ("east", "north", "south", "west")) + ",waterlogged=false]"


def shell(f, style):
    """a: to the side. b: toward the front, 0 being the row that touches the street."""
    f.fill(-HALF, 0, BACK, HALF, 0, 0, style.STONE)
    f.fill(1 - HALF, 0, BACK + 1, HALF - 1, 0, FRONT - 1, style.FLOOR)
    style.roof(f, HALF, WALL, BACK - 1, 0)
    style.posts(f, HALF, WALL, (0, *ROWS))
    for side in (-1, 1):
        for b in range(BACK + 1, FRONT):
            if b not in ROWS:
                f.put(side * HALF, 1, b, style.STONE)
                f.fill(side * HALF, 2, b, side * HALF, WALL, b, style.PLANK)
                if (side, b) not in ((-1, -3), (-1, -4)):  # the board hangs there
                    f.fill(side * HALF, 2, b, side * HALF, 3, b, pane("north", "south"))
        f.fill(side * HALF, UP, BACK, side * HALF, UP, 0, style.log("b"))
        style.dormer(f, side, HALF, WALL, -6)
    for b in (FRONT, BACK):
        f.fill(1 - HALF, 1, b, HALF - 1, 1, b, style.STONE)
        f.fill(1 - HALF, 2, b, HALF - 1, WALL, b, style.PLANK)
        style.gable(f, HALF, WALL, b, style.PLANK)
    # The upper floor, which goes on outside as a balcony
    f.fill(1 - HALF, UP, BACK + 1, HALF - 1, UP, 0, style.FLOOR)
    for b in (0, *ROWS):
        f.fill(1 - HALF, UP, b, HALF - 1, UP, b, style.log("a"))
    # The way in, and the balcony above it
    f.clear(-1, 1, FRONT, 1, 3, FRONT)
    for a in (-2, 2):
        f.fill(a, 1, FRONT, a, 3, FRONT, style.log())
        f.fill(a, 1, 0, a, 3, 0, style.log())
        f.put(a, WALL + 1, FRONT, style.GLOW), f.put(a, WALL + 2, FRONT, style.GLOW)
    f.clear(0, WALL, FRONT, 0, WALL + 1, FRONT)
    for a in (-1, 1):
        f.fill(a, WALL, FRONT, a, WALL + 1, FRONT, style.log())
    f.fill(-1, WALL + 2, FRONT, 1, WALL + 2, FRONT, style.log("a"))
    f.put(0, WALL + 4, FRONT, style.GLOW)
    f.fill(1 - HALF, WALL, 0, HALF - 1, WALL, 0, style.FENCE)
    for side in (-1, 1):
        f.put(side * HALF, WALL, -1, style.FENCE)
        f.put(side * 4, WALL + 1, -1, banner("blue", "front")), f.put(side * 3, WALL + 1, -1, banner("blue", "front"))
    f.fill(-3, WALL + 3, 0, 3, WALL + 3, 0, style.log("a")), f.fill(0, WALL + 4, 0, 0, WALL + 5, 0, style.log())
    f.put(0, WALL + 2, 0, LAMP)
    for a in (-3, 3):
        f.put(a, 3, -1, LAMP)
    # A chimney against the back
    f.fill(-1, 1, BACK - 1, 1, 13, BACK, style.STONE)
    f.clear(0, 2, BACK, 0, 2, BACK), f.put(0, 1, BACK, FIRE), f.put(0, 13, BACK, FIRE)
    f.fill(-1, 14, BACK - 1, 1, 14, BACK - 1, style.SLATE_CAP)
    for a in (-1, 1):
        f.put(a, 14, BACK, style.SLATE_CAP)


def hall(f, style):
    """Below: the board, the Forge, the shop, and a table before the fire."""
    for a in (3, 4):
        f.fill(a, 1, -1, a, 2, -1, "wyverncraft:hunting_board[facing=front]")
    f.fill(-4, 1, -1, -3, 1, -1, f"{style.BOARD}[type=top,waterlogged=false]"), f.put(-4, 2, -1, "decorated_pot[facing=front,cracked=false,waterlogged=false]")
    f.fill(-4, 1, -5, -4, 2, -3, "wyverncraft:hunting_board[facing=right]")

    f.fill(-4, 0, -10, -2, 0, -7, style.STONE)
    f.put(-4, 1, -9, "wyverncraft:forge[facing=right]"), f.put(-4, 1, -7, "anvil[facing=right]")
    f.person(-4, -8, "smith", look="right")
    f.fill(-4, 1, -10, -3, 1, -10, style.STONE), f.put(-4, 2, -10, LAMP_UP)

    f.fill(3, 1, -10, 3, 1, -8, style.FLOOR), f.put(4, 1, -8, style.FLOOR)
    f.person(4, -9, "merchant", look="left")
    f.put(3, 2, -10, "decorated_pot[facing=left,cracked=false,waterlogged=false]"), f.put(3, 2, -8, LAMP_UP)

    for b in range(-7, -3):
        f.put(0, 1, b, style.log() if b in (-7, -4) else f"{style.BOARD}[type=top,waterlogged=false]")
        f.put(0, 2, b, "candle[candles=3,lit=true,waterlogged=false]" if b == -6 else "blue_carpet")
        for a in (-1, 1):
            f.put(a, 1, b, f"wyverncraft:bench[axis=b,joined_low={str(b > -7).lower()},joined_high={str(b < -4).lower()}]")
    for a in (-2, 2):
        for b in (-5, -8):
            f.put(a, 3, b, LAMP)

    # Up along the right wall
    f.clear(4, UP, -6, 4, UP, -4)
    for i in range(4):
        f.fill(4, 1, -4 - i, 4, i, -4 - i, style.FLOOR)
        f.put(4, 1 + i, -4 - i, stairs(style.FLOOR.replace("_planks", "_stairs"), "back"))


def loft(f, style):
    """Above: books, a table and the balcony."""
    y = UP + 1
    f.fill(3, y, -6, 3, y, -3, style.FENCE), f.put(4, y, -3, style.FENCE)
    for a in (-4, -3, -2, 2, 3, 4):
        f.fill(a, y, BACK + 1, a, y + 1, BACK + 1, "bookshelf")
    for b in (-5, -8):
        f.fill(-3, WALL + 3, b, 3, WALL + 3, b, style.log("a"))
        for a in (-2, 2):
            f.put(a, WALL + 2, b, LAMP)
    f.fill(-3, y, -8, -1, y, -8, f"{style.BOARD}[type=top,waterlogged=false]"), f.put(-2, y, -8, style.log())
    f.put(-2, y + 1, -8, "candle[candles=2,lit=true,waterlogged=false]")
    for a in (-3, -1):
        f.put(a, y, -7, STOOL)
    f.fill(-1, y, -6, 1, y, -4, "blue_carpet")
    f.put(-4, y, -3, "decorated_pot[facing=right,cracked=false,waterlogged=false]")


def clear_under_roof(s):
    """Air takes the place of the land. Where nothing is written, the land stays."""
    for x in range(SIZE[0]):
        for z in range(SIZE[2]):
            top = max((y for y in range(SIZE[1]) if s.get(x, y, z)), default=0)
            for y in range(1, top):
                if not s.get(x, y, z):
                    s.set(x, y, z, "air")


def build(style):
    s = Structure(*SIZE)
    f = Frame(s, 7, 12, "south", ground=0)
    shell(f, style)
    hall(f, style)
    loft(f, style)
    join_fences(s)
    fine = check(s, 0, f.at(0, 0), (f.at(0, -1)[0], WALL, f.at(0, -1)[1]))
    clear_under_roof(s)
    # Where the street of the village comes.
    x, z = f.at(0, 0)
    s.set(x, 1, z, "jigsaw[orientation=south_up]", {"id": "minecraft:jigsaw", "name": "minecraft:building_entrance", "target": "minecraft:building_entrance",
                                                  "pool": "minecraft:empty", "final_state": "minecraft:air", "joint": "aligned"})
    return s, fine


if __name__ == "__main__":
    folder = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    folder.mkdir(parents=True, exist_ok=True)
    wrong = []
    for name, blocks in STYLES.items():
        guild, fine = build(blocks)
        guild.write(folder / f"{name}_guild.nbt")
        if not fine:
            wrong.append(name)
    sys.exit(f"WRONG: {wrong}" if wrong else 0)

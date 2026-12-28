"""One small drawing for each skill, 7 by 7. Shared by the icons of the jewels and by those of the screens."""

FIRE, WATER, THUNDER, ICE, VOID = """
...#...
..##...
..###..
.##.##.
.#...#.
.##.##.
..###..
""", """
...#...
..##...
..###..
.#####.
.#.###.
.##..#.
..###..
""", """
....##.
...##..
..##...
.#####.
...##..
..##...
.##....
""", """
...#...
.#.#.#.
..###..
###.###
..###..
.#.#.#.
...#...
""", """
..####.
.#....#
#..##..
#.#..#.
#..#.#.
.#..#..
..##...
"""

GLYPHS = {
    # Weapon
    "attack": """
.....##
....###
...###.
#.###..
.###...
..##...
##..#..
""", "keen_eye": """
.......
..###..
.#...#.
#..#..#
.#...#.
..###..
.......
""", "lasting_edge": """
.....##
....#.#
...#.#.
..#.#..
.#.#...
##.....
#......
""", "masters_blow": """
#..#..#
.#.#.#.
..###..
###.###
..###..
.#.#.#.
#..#..#
""", "swift_draw": """
....#..
....##.
######.
#######
######.
....##.
....#..
""", "riposte": """
##...##
#.#.#.#
#..#..#
#..#..#
#.#.#.#
.#...#.
..###..
""", "fire_attack": FIRE, "water_attack": WATER, "thunder_attack": THUNDER, "ice_attack": ICE, "void_attack": VOID,
    "elemental_critical": """
...#...
...#...
..#.#..
##...##
..#.#..
...#...
...#...
""", "concentration": """
.#####.
#.....#
#.###.#
#.#.#.#
#.###.#
#.....#
.#####.
""", "longer_edge": """
...#...
..###..
.#.#.#.
...#...
...#...
.#####.
...#...
""", "quick_sharpening": """
#..#...
.#..#..
..#..#.
...#..#
..#..#.
.#..#..
#..#...
""", "lasting_polish": """
#######
.#...#.
..#.#..
...#...
..#.#..
.#.#.#.
#######
""", "stubborn_blade": """
.....#.
....##.
#..##..
####...
.###...
#.##...
.#..##.
""", "guard": """
#######
#.....#
#.....#
#.....#
.#...#.
..#.#..
...#...
""", "heavy_guard": """
#######
###.###
#.....#
###.###
.##.##.
..###..
...#...
""",
    # Armour
    "constitution": """
.##....
#..#...
...#.##
####..#
......#
#####..
.......
""", "stamina_regeneration": """
..###.#
.#...##
#...###
#......
#.....#
.#...#.
..###..
""", "weak_point": """
...#...
.##.##.
.#...#.
#..#..#
.#...#.
.##.##.
...#...
""", "full_health": """
.##.##.
#######
#######
#######
.#####.
..###..
...#...
""", "last_breath": """
.##.##.
#..#..#
#.....#
#######
.#####.
..###..
...#...
""", "quiet_strength": """
...#...
..###..
...#...
.#.#.#.
##.#.##
.#####.
..###..
""", "chain": """
.##....
#..#...
#.###..
.##.##.
..###.#
...#..#
....##.
""", "grudge": """
.##.##.
###.###
##.####
###.###
.#.###.
..#.#..
...#...
""", "payback": """
..#....
.#.....
######.
.#....#
..#...#
......#
..####.
""", "part_breaker": """
###.###
###..##
##.####
#..####
###..##
##.####
#.#####
""", "quick_sheathe": """
...#...
...#...
.#.#.#.
..###..
#..#..#
#.....#
#######
""", "defence": """
##...##
#######
#######
.#####.
.#####.
.##.##.
.#...#.
""", "fire_resistance": FIRE, "water_resistance": WATER, "thunder_resistance": THUNDER, "ice_resistance": ICE, "void_resistance": VOID,
    "lucky_star": """
...#...
...#...
#######
.#####.
..###..
.##.##.
.#...#.
""", "recovery": """
..###..
..###..
#######
#######
#######
..###..
..###..
""", "red_recovery": """
.##.##.
#..#..#
#..#..#
#.###.#
.#.#.#.
..#.#..
...#...
""", "poison_resistance": """
.#####.
#######
#..#..#
#..#..#
.##.##.
.#####.
.#.#.#.
""", "firm_footing": """
..###..
..###..
..###..
..####.
.######
.######
#######
""", "longer_roll": """
.......
.#...#.
##...##
#######
##...##
.#...#.
.......
""", "evasion": """
..#..#.
.#..#..
#..#..#
#..#..#
#..#..#
.#..#..
..#..#.
""", "hunger_resistance": """
...###.
..#####
..#####
..####.
..##...
##.....
##.....
""", "hearty_appetite": """
#.#.#..
#.#.#.#
#.#.#.#
.###..#
..#...#
..#...#
..#...#
""", "leftovers": """
..#.#..
...#...
#######
#.....#
#.....#
.#...#.
..###..
""", "long_potion": """
..###..
...#...
..#.#..
.#...#.
#.###.#
#######
.#####.
""", "steel_shoulder": """
....##.
..####.
.#####.
######.
##..###
#...###
.....##
""", "slipstream": """
..####.
......#
#####.#
.....#.
####...
....#..
.###...
""", "scarlet_fury": """
#..#..#
##.#.##
.#.#.#.
.##.##.
..#.#..
#..#..#
.#...#.
""", "overvoltage": """
...##..
..##...
.#####.
...##..
#.##..#
#.#...#
.#...#.
""", "quick_rise": """
...#...
..#.#..
.#...#.
#..#..#
..#.#..
.#...#.
#.....#
"""}

# Dark and light shade of each one, for the stones and for the screens.
FLAME, TIDE, STORM, FROST, NOTHING = ((120, 30, 14), (250, 128, 48)), ((14, 52, 120), (84, 168, 250)), ((120, 88, 8), (252, 224, 84)), (
    (32, 96, 116), (168, 236, 246)), ((52, 20, 92), (184, 120, 246))
STEEL, BLOOD, MOSS, SAND, DUSK = ((44, 56, 74), (166, 190, 214)), ((104, 16, 26), (244, 104, 100)), ((18, 78, 40), (116, 214, 120)), (
    (100, 70, 30), (232, 196, 128)), ((44, 38, 104), (150, 146, 240))
COLORS = {
    "attack": BLOOD, "keen_eye": ((120, 52, 12), (250, 172, 60)), "lasting_edge": ((26, 58, 96), (130, 196, 232)), "masters_blow": FLAME,
    "swift_draw": SAND, "riposte": STEEL, "fire_attack": FLAME, "water_attack": TIDE, "thunder_attack": STORM, "ice_attack": FROST,
    "void_attack": NOTHING, "elemental_critical": ((20, 88, 88), (120, 240, 214)), "concentration": DUSK, "longer_edge": TIDE,
    "quick_sharpening": STEEL, "lasting_polish": ((116, 78, 10), (250, 206, 96)), "stubborn_blade": ((70, 46, 34), (206, 158, 124)),
    "guard": ((30, 60, 90), (140, 186, 220)), "heavy_guard": ((36, 36, 44), (176, 176, 190)),
    "constitution": ((18, 78, 52), (108, 208, 136)), "stamina_regeneration": ((128, 88, 10), (248, 222, 92)), "weak_point": BLOOD,
    "full_health": MOSS, "last_breath": BLOOD, "quiet_strength": ((14, 84, 84), (124, 226, 206)), "chain": SAND, "grudge": ((92, 10, 48), (240, 92, 140)),
    "payback": FLAME, "part_breaker": ((70, 46, 34), (206, 158, 124)), "quick_sheathe": SAND, "defence": STEEL, "fire_resistance": FLAME,
    "water_resistance": TIDE, "thunder_resistance": STORM, "ice_resistance": FROST, "void_resistance": NOTHING,
    "lucky_star": ((116, 78, 10), (252, 220, 110)), "recovery": MOSS, "red_recovery": BLOOD, "poison_resistance": ((58, 84, 12), (178, 224, 84)),
    "firm_footing": ((70, 46, 34), (206, 158, 124)), "longer_roll": DUSK, "evasion": ((14, 84, 84), (124, 226, 206)), "hunger_resistance": SAND,
    "hearty_appetite": MOSS, "leftovers": SAND, "long_potion": ((92, 24, 92), (240, 140, 230)), "steel_shoulder": STEEL, "quick_rise": DUSK,
    # Of a set only: no jewel gives it
    "slipstream": ((24, 44, 104), (132, 178, 250)), "scarlet_fury": ((110, 10, 20), (255, 84, 66)),
    "overvoltage": ((56, 34, 130), (150, 226, 255)),
}


def pixels(name):
    """The lit pixels of a skill, as (x, y)."""
    rows = GLYPHS[name].strip("\n").split("\n")
    assert len(rows) == 7 and all(len(row) == 7 for row in rows), name
    return [(x, y) for y, row in enumerate(rows) for x, letter in enumerate(row) if letter == "#"]

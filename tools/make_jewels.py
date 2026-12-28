"""Draws the icons of the jewels, of the talismans, and of the skills in the screens. Needs Pillow.

Usage: python tools/make_jewels.py [assets/wyverncraft folder]
"""
import json

from PIL import Image

from make_greatsword import assets_folder, lerp
from skill_glyphs import COLORS, GLYPHS, pixels

# One letter for each pixel. From d, dark, to w, almost white: the stone. i, k and l: the setting. c and b: cord and bone.
WEAPON_JEWEL = """
................
.......kk.......
......kwlk......
.....kwsmdk.....
....kwssmmdk....
...kwsssmmmdk...
..iwsssmmmmmdi..
..klssmmmmmddk..
...kmsmmmmddk...
....kmmmmddk....
.....kmmddk.....
......kddk......
....iikiikii....
.....ilkkli.....
......kiik......
................
"""
ARMOUR_JEWEL = """
................
................
.....kkkkkk.....
....kwwssmmk....
...kwwssssmmk...
..iwwsssmmmmdi..
..kwsssmmmmmdk..
..kssssmmmmmdk..
..kssmmmmmmddk..
..kmmmmmmmdddk..
..ilmmmmmdddli..
...klmmmdddlk...
....kliiiilk....
.....kkkkkk.....
................
................
"""
TALISMAN = """
.....cc..cc.....
....c......c....
...c........c...
...c........c...
....c......c....
.....ciiiic.....
.....kllllk.....
....kblbbblk....
...kblwwmblik...
...kbbwsmdblk...
...kblsmmdbik...
...kblbmdbbik...
....kbbbbbik....
.....kbblik.....
......kiik......
.......kk.......
"""
IRON = {"i": (122, 120, 126), "k": (46, 42, 46), "l": (196, 192, 190)}
GOLD = {"i": (196, 142, 52), "k": (74, 48, 22), "l": (250, 218, 120)}
STRAPS = {"c": (120, 74, 44), "b": (214, 200, 168)}


def gem(dark, light):
    return {"d": dark, "m": lerp(dark, light, 0.4), "s": lerp(dark, light, 0.75), "w": lerp(light, (255, 255, 255), 0.55)}


# The jewels, by the skill they give. Those of tier I have an iron setting, those of tier II a gold one.
WEAPON_I = ["keen_eye", "lasting_edge", "riposte", "fire_attack", "water_attack", "thunder_attack", "ice_attack", "void_attack",
            "elemental_critical", "quick_sharpening", "lasting_polish", "stubborn_blade", "guard", "heavy_guard"]
WEAPON_II = ["attack", "masters_blow", "swift_draw", "concentration", "longer_edge", "keen_eye", "guard"]
ARMOUR_I = ["constitution", "stamina_regeneration", "part_breaker", "quick_sheathe", "defence", "fire_resistance", "water_resistance",
            "thunder_resistance", "ice_resistance", "void_resistance", "recovery", "red_recovery", "poison_resistance", "firm_footing",
            "longer_roll", "hunger_resistance", "hearty_appetite", "leftovers", "long_potion", "steel_shoulder", "quick_rise"]
ARMOUR_II = ["weak_point", "full_health", "last_breath", "quiet_strength", "chain", "grudge", "payback", "lucky_star", "evasion",
             "defence", "constitution"]
# Given by a set only: an icon in the screens, no jewel.
SET_ONLY = ["slipstream", "scarlet_fury", "overvoltage"]
TALISMANS = {"hunters": ((84, 66, 52), (168, 140, 108), (78, 40, 128), (196, 144, 246)),
             "lookouts": (*COLORS["weak_point"], *COLORS["weak_point"]), "bulwark": (*COLORS["guard"], *COLORS["guard"]),
             "serene": (*COLORS["quiet_strength"], *COLORS["quiet_strength"])}
# Where a glyph goes on a stone, and the size of an icon of the screens: the glyph and a border.
ON_STONE = {"weapon": (4, 3), "armour": (4, 4)}
ICON = 9
FRAMES = {"weapon": (150, 96, 50), "armour": (78, 108, 124)}


def drawn(drawing, colors):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(drawing.strip("\n").split("\n")):
        for x, letter in enumerate(row):
            if letter != ".":
                img.putpixel((x, y), (*map(round, colors[letter]), 255))
    return img


def jewel(skill, kind, setting):
    dark, light = COLORS[skill]
    drawing = WEAPON_JEWEL if kind == "weapon" else ARMOUR_JEWEL
    img = drawn(drawing, setting | gem(dark, lerp(dark, light, 0.6)))
    rows = drawing.strip("\n").split("\n")
    left, top = ON_STONE[kind]
    for x, y in pixels(skill):
        if rows[top + y][left + x] in "dmsw":
            img.putpixel((left + x, top + y), (*map(round, lerp(light, (255, 255, 255), 0.45)), 255))
    return img


def skill_icon(skill, kind):
    dark, light = COLORS[skill]
    img = Image.new("RGBA", (ICON, ICON), (*FRAMES[kind], 255))
    for x in range(1, ICON - 1):
        for y in range(1, ICON - 1):
            img.putpixel((x, y), (*map(round, lerp(dark, (0, 0, 0), 0.55)), 255))
    for x, y in pixels(skill):
        img.putpixel((x + 1, y + 1), (*map(round, lerp(light, (255, 255, 255), 0.15)), 255))
    for corner in ((0, 0), (0, ICON - 1), (ICON - 1, 0), (ICON - 1, ICON - 1)):
        img.putpixel(corner, (0, 0, 0, 0))
    return img


def item_name(skill, tier, both):
    # The first two were named before the others.
    name = {"stamina_regeneration": "stamina"}.get(skill, skill)
    return f"{name}_jewel_ii" if tier == 2 and skill in both else f"{name}_jewel"


def main():
    assets = assets_folder()
    items = {}
    for kind, small, large in ("weapon", WEAPON_I, WEAPON_II), ("armour", ARMOUR_I, ARMOUR_II):
        for skill in small:
            items[item_name(skill, 1, small)] = jewel(skill, kind, IRON)
        for skill in large:
            items[item_name(skill, 2, small)] = jewel(skill, kind, GOLD)
        for skill in dict.fromkeys(small + large + (SET_ONLY if kind == "armour" else [])):
            (assets / "textures/gui/skill").mkdir(parents=True, exist_ok=True)
            skill_icon(skill, kind).save(assets / f"textures/gui/skill/{skill}.png")
    assert set(GLYPHS) == set(COLORS) == set(WEAPON_I + WEAPON_II + ARMOUR_I + ARMOUR_II + SET_ONLY)
    for name, (dark, light, dark_ii, light_ii) in TALISMANS.items():
        items[f"{name}_talisman"] = drawn(TALISMAN, IRON | STRAPS | gem(dark, light))
        items[f"{name}_talisman_ii"] = drawn(TALISMAN, GOLD | STRAPS | gem(dark_ii, light_ii))
    for name, img in items.items():
        img.save(assets / f"textures/item/{name}.png")
        (assets / f"models/item/{name}.json").write_text(json.dumps(
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"wyverncraft:item/{name}"}}, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    main()

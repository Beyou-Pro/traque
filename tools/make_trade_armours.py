"""Builds the trade armours: the boxes and the texture of each set, and the icons of its pieces. Needs Pillow.

The boxes go to geometry/armour/<set>.json, which ArmourModel reads: the scripts of the sets, armour_<set>.py, are the only place that knows them.

Usage: python tools/make_trade_armours.py [set ...]
"""
import sys
from importlib import import_module
from pathlib import Path

from trade_armour import icon

SETS = "edge_surveyor", "flood_warden", "ember_tiler", "spore_watcher", "corvalith", "bloodclaw", "galevolt"
ASSETS = Path("src/main/resources/assets/wyverncraft")


def main():
    (ASSETS / "geometry/armour").mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or SETS:
        module = import_module(f"armour_{name}")
        made = module.build()
        made.texture(made.pack()).save(ASSETS / f"textures/entity/armour/{name}.png")
        (ASSETS / f"geometry/armour/{name}.json").write_text(made.geometry(), newline="\n")
        for piece, rows in module.ICONS.items():
            icon(rows, module.KEY).save(ASSETS / f"textures/item/{name}_{piece}.png")


if __name__ == "__main__":
    main()

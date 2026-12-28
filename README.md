# Wyverncraft

An original hunting mod for Minecraft 1.21.1 (NeoForge): heavy weapons, deliberate attacks, readable beasts.

- Build: `./gradlew build`
- Play: `./gradlew runClient`, take the Hunter's Greatsword (combat tab), right click to equip it, then left click to draw, E to sheathe, Left Alt to roll.
  Armour, weapons, talismans and jewels are made at the Forge: `docs/forge-contract.md`.
  Weapon out: left mouse to charge and cleave, right to sweep, both for the upswing, R to guard.
  V held: choose the part of a monster to strike. B: other shoulder, F6: camera, see `docs/aim-and-camera-contract.md`.
  Every control and combo: `docs/combat-contract.md`. K lists the active skills: `docs/armour-contract.md`
- Unit tests: `./gradlew test`
- In-game tests: `./gradlew runGameTestServer`
- Two-player check: `./gradlew runProbeServer`, then `runProbeHunter` and `runProbeWatcher`

- Same game with the example addon: `./gradlew runExampleClient`

- How the code works, in French: `docs/guide/README.md`
- How to write an addon, in French: `docs/guide/15-addons.md`

Requires Player Animation Library.

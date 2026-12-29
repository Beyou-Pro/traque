# Wyverncraft

An original hunting mod for Minecraft 1.21.1 (NeoForge): heavy weapons, deliberate attacks, readable beasts.

- Build: `./gradlew build`
- Play: `./gradlew runClient`, take the Hunter's Greatsword (creative tab "Weapons"), right click to equip it, then left click to draw, E to sheathe, Left Alt to roll.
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

## Making a release

Releases publish themselves, never create a tag or a release by hand:

1. In a pull request, increase `mod_version` in `gradle.properties`. The `version` check fails if the number is already taken, and says which one to take.
2. Merge it into `main`.
3. Once the tests have passed, GitHub publishes `vX.Y.Z` in the [releases](https://github.com/Beyou-Pro/traque/releases), with the mod, its sources and the example addon.

A merge that leaves `mod_version` as it is publishes nothing. If the tests fail, nothing is published: merge a fix, with the same version.
Merge one version at a time, and wait for its release: a version merged while another run is going may be skipped.

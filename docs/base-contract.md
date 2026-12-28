# Combat base: health, blows, guard, stamina, supplies

What everything else is counted against. Numbers and names of items are original to Wyverncraft; the mechanics are inspired by
Monster Hunter Wilds. The rules are plain Java, in `harm/rules`, `vitals/rules`, `combat/rules` and `armour/rules/Protection`.

## 100 health

- Players really have 100 health: the attribute `MAX_HEALTH` holds it, nothing is translated on screen. Creatures keep the health of the game.
- A player saved out of 20 gets the same share of 100, once: 12 of 20 gives 60 of 100. A maximum that somebody chose with a command is kept,
  with its health.
- Only a meal changes the maximum. The modifiers of other mods and the Health Boost effect are taken away, with a line in the log.
- Death: back with 100 health, 100 stamina, no meal and no red health. Changing dimension and leaving the End change nothing.

## What hurts a player

`harm/HarmTaken` counts each blow once: scale, guard, then defence and resistances (`armour-contract.md`). The game does the rest:
invulnerability after a blow, absorption, totem, death and its author, PvP, creative.

- The damage of the game and of other mods counts **five times**: a zombie that did 3 does 15. Our attacks are already out of 100.
  Nothing changes for what players and creatures do to creatures.
- `data/wyverncraft/data_maps/damage_type/harm.json` describes each damage type, by its name, else by its tag (the last tag of the file wins).
  Nothing found: physical, five times, cannot be guarded, and one line in the log.
- A blow is made of a physical share, shares of elements, and a `fixed` share that nothing reduces.

| Source | Made of | Guard |
|---|---|---|
| creatures, players, arrows, stings, spit | physical | impact 20; trident 35 |
| explosions | physical | impact 60, firm |
| fireballs; wither skulls | half fire; half void | impact 40 |
| flames, lava, magma; lightning; powder snow; dragon breath | fire; thunder; ice; void | no |
| cactus, berries, thorns, falling blocks | physical | no |
| sonic boom | direct | impact 60, only with Heavy guard |
| falling, drowning, hunger, magic, poison, wither, the world border, out of the world, `/kill` | direct | no |

- Poison never kills. The enchantments of protection, the Resistance effect and shields do nothing for a player.
- The armour of the game wears as it did before the change of scale.

## Guard

A blow has an impact, apart from its damage. The weapon (`wyverncraft:guard` component, 25 and 50 without one) turns it into a reaction:

| Reaction | Impact | Stamina | Goes through |
|---|---|---|---|
| weak | up to 25 | 10 | 0 |
| medium | up to 50 | 25 | 10 % |
| strong | above | 40 | 20 %, pushed twice as far |

- What goes through still meets the armour. The direct share ignores the guard, unless the profile says `fixed_blockable`.
- Not enough stamina: the guard falls and the whole blow lands.
- Perfect guard: weak reaction, and it cannot fall. A `firm` blow, an explosion for now, keeps a medium reaction.
- `blocking` is `ordinary`, `guard_up` or `none`. A `guard_up` blow goes through as a whole, and costs nothing, unless the hunter has Heavy guard: then
  70, 50 or 20 % goes through, whatever the reaction. Only the sonic boom of the warden is so for now.
- Skill Guard: 10, 20 or 30 points on both thresholds, and 15, 30 or 50 % less stamina. The price is the one of the new reaction, once.
- Heavy guard also takes 10, 20 or 30 % off what goes through an ordinary guard.
- Steel shoulder: during the tackle, 40, 30 or 20 % of the damage instead of 50.
- Firm footing: ordinary blows push half as far, a quarter, not at all. A heavy one still throws to the ground.
- Lucky star: one blow of the hunt out of four does 15, 30 or 50 % less, once the guard and the armour have done their part.
- For 10 ticks after a blow, the next ones only cost what a stronger reaction adds.

## Stamina

- 100, refilled by 1.25 per tick from 20 ticks after the last cost. A skill makes it faster, another one makes the roll cheaper.
- Every 5 minutes of hunting take 25 from the cap, never under 25. Hunting means that a great beast is after the player; it stops 10 seconds
  after. Outside, the count waits. Hunger resistance: every 7.5 minutes, 10 minutes, never.
- Saved with the player.

## Healing

- **Red health:** half of what a blow really took comes back, 1 per second, 3 seconds after the last blow. Healing by other means takes from it.
  Red recovery: 2, 3 or 4 per second.
  Falls, poison, hunger and the like leave none.
- A full stomach no longer heals. Peaceful still gives 1 health per second. Hunger hurts five times more, down to the same share as before.
- The healing, regeneration and absorption effects of the game are worth five times more: Healing I gives 20. What another mod heals by itself is not scaled.
- Recovery: 10, 20 or 30 % more from all care, meals and mods included, but not from the red health.
- Poison resistance: 30 or 60 % shorter, then never poisoned.

## Supplies

Eaten or drunk with the weapon away, in 1.6 seconds, with an effect at the end only. The recipes have no shape.

| Item | Effect | Recipe |
|---|---|---|
| `hunting_ration` | +25 stamina, and +25 cap if a hunt wore it down | bread, carrot, sugar: 2 rations |
| `hunting_potion` | +35 health | glass bottle, any small flower, apple |
| `camp_meal` | 150 health and 150 stamina for 50 minutes | ration, any cooked meat, bowl |
| `fish_soup` | the same for 30 minutes | any cooked fish, potato, bowl |
| `hearty_meal` | the same for 70 minutes | ration, any cooked meat, any mushroom, sweet berries, bowl |

- The first meal also gives 50 health. Another one during it gives no health: it fills the stamina and keeps the longest of the two times.
- The time of a meal stops when the player is offline. When it is over, what is above 100 is lost without any damage.
- A ration or a potion that would do nothing is not used.
- Hearty appetite, Leftovers and Long potion work on everything that is eaten or drunk, of the game and of other mods too: 27, 21 or 19 ticks instead of
  32; 10, 25 or 45 % of chance to keep it, without its bowl or bottle then; good effects 10, 25 or 50 % longer. The time of a meal is
  not an effect: it does not change.

## On screen

- Top left: health with its number, stamina, sharpness, then the minutes left to the meal. The hearts are gone; the armour, hunger and air of the
  game stay.
- The length of a frame tells its maximum. Red: health that will come back. Yellow line and `+n`: absorption. Hatched brown: stamina worn
  down by the hunt.
- Under them, the marks of the skills that count now, see `armour-contract.md`.
- In creative there is no health bar.

## Not there yet

- A reserve of stamina hidden behind the bar: no armour would use it.
- Safe places where the time of a meal waits, a camp.

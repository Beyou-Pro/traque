# Armour and skills

A hunter wears five pieces of armour and a talisman. Helmet, chestplate, leggings and boots go in the four armour slots of the game, the
belt and the talisman in slots of the mod, next to the weapon of `equipment-contract.md`. They are made at the Forge, see
`forge-contract.md`. Names, shapes, textures and texts are original to Wyverncraft; the mechanics are inspired by Monster Hunter Wilds, see the
sources in `talents.md`.

## Slots

- HEAD, CHEST, LEGS and FEET belong to the game: our pieces, those of the game, elytra and heads share them, one item each, with every
  gesture, command and enchantment rule of the game.
- Belt and talisman: one item of the item tag `wyverncraft:belts` or `wyverncraft:talismans`.
- Survival: belt, talisman and weapon in a column right of the player, above the off hand. Creative: weapon left of the off hand, belt and
  talisman right of the player.
- Clicks, shift-click, number keys, dragging, right click with the item in the main hand: the same in the seven slots. Pieces can be
  changed with the weapon out; the weapon itself still cannot.
- Saving, death, keepInventory, `/clear`, curses of binding and of vanishing, leaving the End: as for the armour of the game.
- Everybody around sees the pieces, on players, armour stands and mobs. The belt only shows on players, the talisman nowhere.
- Our pieces do not wear out and take no enchantment from the table.

## Worlds of 0.8.0 and 0.9.0

Armour had slots of its own then. The first time such a player is loaded:

1. An old piece goes to the slot of the game for its part of the body if that is free. Gloves go on the feet.
2. If something is already worn there, it stays, and the old piece goes to the inventory.
3. Without room, the old piece waits: a panel right of the survival inventory shows it, it gives nothing, and it can be taken out by hand. It
   goes to the inventory by itself as soon as a slot is free. It is saved, drops at death, and `/clear` takes it.

Belt, talisman and weapon stay where they are. Every piece keeps all of its data. The old slots are not written again, so this happens once.
A line in the chat says when something was moved or waits.

`wayfarer_gloves` still exist, for the feet, with their look on the hands. They cannot be made any more. Reinforcing works on them too.

## A piece

Data component `wyverncraft:armour` (persistent, synchronised), so `/give` and data packs can change it. It is also what gives skills and
sockets to a weapon or a talisman. All fields are optional:

    {defence: 10, resistances: {fire: -2, ice: 3}, skills: {"wyverncraft:constitution": 2}, set: "wyverncraft:wayfarer",
     groups: ["example:crest"], sockets: [{kind: "armour", tier: 1}]}

`defence` 0 to 1000, `resistances` -100 to 100 (percent), levels 1 to 100, up to 3 sockets of tier 1 to 3. Wrong values are refused with a
message that names the field.

| Component | Holds |
|---|---|
| `wyverncraft:jewels` | the jewels in place, each under the number of its socket |
| `wyverncraft:jewel` | on a jewel: `{kind, tier, skills}` |
| `wyverncraft:reinforcement` | what the piece allows: `{defence, points}`, points added up from the start |
| `wyverncraft:reinforced` | how far it is: `{level, credit}` |

## Protection

`armour/rules/Protection` is plain Java and holds the only formula. For a player, server side, each share of a blow is reduced by
what stops it, then they add up. See `base-contract.md` for the scale and the guard.

    physical share x 80 / (80 + total defence)
    share of an element x (1 - total resistance / 100)
    direct share: nothing reduces it

- 80 of defence halves a physical blow, 160 leaves a third: each point helps less than the one before, and nothing is ever stopped whole.
- The resistance counts between -100 (double damage) and 75 (a quarter). Whatever is above or below is lost.
- A piece without the component, of the game or of another mod, is worth `2 x armour + toughness` of defence, shown in its tooltip: whole
  iron 30, whole diamond 48. It gives no resistance. An elytra is worth nothing.
- The armour, Protection enchantments, Resistance effect and shields of the game no longer reduce anything for a player.
  Creatures keep them all.
- Example, whole Wayfarer set (37): Corvalith POUNCE, 55 physical, takes 55 x 80 / 117 = 37.6. SHARDS, 25 physical and 15 of the
  void, take 32.1. Lava, 20 of fire, FIRE -10: 22.

### Elements of what hurts players

Damage type tags `wyverncraft:element/<element>`:

| Element | Damage types now |
|---|---|
| FIRE | all of `#minecraft:is_fire`: flames, lava, magma, campfires; half of a fireball |
| THUNDER | lightning |
| ICE | powder snow |
| VOID | dragon breath, half of a wither skull |
| WATER | none. Drowning is a lack of air, not a blow |

- The elemental blade of another hunter: the resistance only counts for the elemental part of the blow.
- The tags are for blows made of one element only. Mixed blows have a line of their own in `harm.json`: fireballs are half fire.
- SHARDS of the Corvalith are 15 of the void out of 40. WATER only comes from a tide greatsword for now.

## Skills

A skill is a file `data/<namespace>/wyverncraft/skill/<name>.json`, in a registry of data packs that clients receive. It needs a restart of the
world, not `/reload`. Each level says all that it changes, not what it adds to the one before:

    {"family": "weapon", "levels": [{"raw": 3}, {"raw": 5}, {"raw_factor": 1.02, "raw": 8}]}

| Parameter | Changes |
|---|---|
| `raw_factor`, then `raw` | raw strength of the weapon |
| `affinity` | points of affinity |
| `edge_kept` | chance in percent that a swing takes nothing from the edge, drawn once for the whole swing |
| `fixed_cost` | factor of what is paid at once: the roll for now. Never under a half. The guard has its own prices |
| `stamina_refill` | factor of what comes back each tick. The pause before it does not change |

- **Two families.** The weapon only gives weapon skills and the armour only armour skills, sets and groups included. A talisman gives both.
  A level on the wrong item stays written on it, is shown as such, and does nothing.
- Only the weapon in its slot counts, never one in the inventory.
- All the levels add up, then stop at the highest one of the skill. An unknown skill does nothing and is called so.
- The client reads the same total as the server, so the roll and the stamina it foresees are right.

| Skill | Family | Levels |
|---|---|---|
| `attack` | weapon | raw +3, +5, +7, x 1.02 + 8, x 1.04 + 9 |
| `keen_eye` | weapon | affinity +4, +8, +12, +16, +20 |
| `lasting_edge` | weapon | 10, 25, 50 % |
| `constitution` | armour | fixed cost x 0.9, 0.8, 0.7, 0.6, 0.5: a roll from 25 down to 12.5 |
| `stamina_regeneration` | armour | refill x 1.1, 1.3, 1.5 |

A file of 0.8.0 (`{"max_level": 7}`) still loads, as an armour skill without effect.

## Sets and groups

- Only the five pieces of armour count: no weapon, talisman or jewel.
- A set is a file `data/<namespace>/wyverncraft/armour_set/<name>.json`. The highest tier that is reached replaces those before it:

      {"version": 2, "tiers": [{"pieces": 2, "skills": {"example:calm": 1}}, {"pieces": 4, "skills": {"example:calm": 2}}]}

- The former format still loads, and its bonuses still add up: `{"bonuses": [{"pieces": 2, "skills": {...}}]}`.
- A group goes across the sets: `data/<namespace>/wyverncraft/armour_group/<name>.json`, `{"pieces": 3, "skills": {...}}`. A piece says in which groups
  it is. Each group has its own threshold, and works beside the sets.
- **No shipped set has a tier, and no group is shipped.** The rules, the tooltip and the tests are ready, with made-up data in `src/probe`.

## Sockets and jewels

- A socket has a kind, weapon or armour, and a tier. It takes one jewel of its kind, of its tier or below.
- A jewel only gives skills of its own kind. One that does not fit, put there by a command, gives nothing but can be taken out.
- They go in and out at the Forge, see `forge-contract.md`.

## What exists

| Item | Defence | Gives |
|---|---|---|
| `wayfarer_helmet` | 7 | |
| `wayfarer_chestplate` | 10 | constitution 1 |
| `wayfarer_belt` | 6 | one armour socket I |
| `wayfarer_leggings` | 8 | |
| `wayfarer_boots` | 6 | stamina_regeneration 1 |
| Whole set | 37, so -32 % | |
| `hunters_talisman`, `hunters_talisman_ii` | | constitution 1, constitution 2 |
| every great sword | | attack 1, one weapon socket I. The keen one also lasting_edge 1 |
| `keen_eye_jewel`, `lasting_edge_jewel` | | weapon jewels I, one level each |
| `constitution_jewel`, `stamina_jewel` | | armour jewels I, one level each |

Each piece: FIRE -2, WATER +2, THUNDER -1, ICE +3. The whole set: FIRE -10, WATER +10, THUNDER -5, ICE +15, VOID 0. Reinforcing adds 1 of defence
three times to each piece: 52 at most.

The most constitution of these items is 1 + 2 + 1 = 4, and the most stamina_regeneration 2, since the belt has a single socket.

## Tooltip

Defence; resistances, in red when negative; reinforcement; skills with the level worn and the highest, those of the wrong family marked;
sockets with what is in them; set with the pieces worn and its tiers, groups, green once reached; total defence worn and the damage it takes away.

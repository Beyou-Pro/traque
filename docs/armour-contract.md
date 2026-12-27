# Armour

A hunter wears five pieces of armour and a talisman in slots of the mod, with the weapon slot of `equipment-contract.md`. The four
armour slots of the game stay, and fill the places that our pieces leave empty, see Protection. Names, shapes, textures and texts are original to Wyverncraft; the mechanics are
inspired by Monster Hunter Wilds, see the sources in `talents.md`.

## Slots

- Helmet, chest, gloves, belt, leggings, talisman. One item each, of the item tag `wyverncraft:helmets`, `chestplates`, `gloves`,
  `belts`, `leggings` or `talismans`.
- Survival: a panel on the right of the inventory, from head to toe, then the talisman. The effects of the player move further right.
  Creative: two rows right of the player; the weapon is now beside the off hand.
- Clicks, shift-click, number keys, dragging, right click with the item in the main hand: as for the weapon slot. Pieces can be
  changed with the weapon out; the weapon itself still cannot.
- Saving, death, keepInventory, `/clear`, curse of vanishing, leaving the End: as for the weapon. A save of an earlier version keeps
  its weapon, and the new slots are empty.
- Everybody around sees the pieces, over the armour of the game if there is some. The talisman does not show.
- Pieces do not wear out and take no enchantment from the table.

## A piece

Data component `wyverncraft:armour` (persistent, synchronised), so `/give` and data packs can change it. All fields are optional:

    {defence: 10, resistances: {fire: -2, ice: 3}, skills: {"wyverncraft:attack": 2}, set: "wyverncraft:wayfarer"}

`defence` 0 to 1000, `resistances` -100 to 100 (percent), levels 1 to 100. Wrong values are refused with a message.

## Protection

`armour/rules/Protection` is plain Java and holds the only formula. For a player, server side, each share of a blow is reduced by
what stops it, then they add up. See `base-contract.md` for the scale and the guard.

    physical share x 80 / (80 + total defence)
    share of an element x (1 - total resistance / 100)
    direct share: nothing reduces it

- 80 of defence halves a physical blow, 160 leaves a third: each point helps less than the one before, and nothing is ever stopped whole.
- The resistance counts between -100 (double damage) and 75 (a quarter). Whatever is above or below is lost.
- **One piece counts for each part of the body.** Ours if it is worn, otherwise the one of the game: helmet, chestplate, leggings, and
  the boots of the game against our gloves. Our belt has no counterpart. A piece of the game is worth `2 x armour + toughness` of
  defence, shown in its tooltip: whole iron 30, whole diamond 48. It gives no resistance.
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

- A skill is a file `data/<namespace>/wyverncraft/skill/<name>.json` with its highest level: `{"max_level": 7}`. A registry of data packs,
  sent to clients. It needs a restart of the world, not `/reload`.
- Levels of all the pieces, the talisman and the set bonuses add up, then stop at the highest level. An unknown skill does nothing.
- **Only one skill exists, `wyverncraft:attack`: 7 levels, +3 % of raw strength each.** The others are proposals, in `talents.md`.
- **No shipped item gives a skill.** Try it with `/give @s wyverncraft:wayfarer_chestplate[wyverncraft:armour={defence:10,skills:{"wyverncraft:attack":2}}]`.

## Sets

- A set is a file `data/<namespace>/wyverncraft/armour_set/<name>.json`. Every bonus reached counts, and gives levels of skills:

      {"bonuses": [{"pieces": 2, "skills": {"example:calm": 1}}, {"pieces": 4, "skills": {"example:calm": 1}}]}

- **No shipped set has a bonus.** The rules, the tooltip and the tests are ready, with made-up data in `src/probe`.

## The Wayfarer set (`wyverncraft:wayfarer`, "Ensemble d'arpenteur")

Leather, green cloth and a few plates. No skill, no bonus.

| Item | Defence | Recipe: L leather, I iron ingot, S string |
|---|---|---|
| `wayfarer_helmet` | 7 | `LIL` / `S S` |
| `wayfarer_chestplate` | 10 | `S S` / `LIL` / `LLL` |
| `wayfarer_gloves` | 6 | `S S` / `L L` / `I I` |
| `wayfarer_belt` | 6 | `SIS` / `LLL` |
| `wayfarer_leggings` | 8 | `LIL` / `S S` / `L L` |
| All | 37, so -32 % | 16 leather, 6 iron ingots, 10 string |

Each piece: FIRE -2, WATER +2, THUNDER -1, ICE +3. The whole set: FIRE -10, WATER +10, THUNDER -5, ICE +15, VOID 0.

## Talisman

The slot works, but **no talisman is shipped**: the tag `wyverncraft:talismans` is empty. A talisman is any item of the tag with the
component. A data pack can already add one. In development runs, the data of the probe puts the heart of the sea in it.

## Tooltip

Defence; resistances, in red when negative; skills with the level worn and the highest; name of the set with the pieces worn; bonuses, green
once reached; total defence worn and the damage it takes away.

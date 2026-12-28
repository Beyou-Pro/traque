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
| `wyverncraft:rarity` | a whole number from 1 to 12, on weapons, armour and talismans: see below |

## Rarity

Every weapon, piece of armour and talisman of the mod has a rarity, R1 to R12: how far along the Forge it is. Jewels and items of the game have none.

- It belongs to the model, never to chance, and closes nothing: any hunter meets, fights, loots and wears anything. It is not the hunter rank.
- It changes no number of the item.
- `equipment/Rarity` holds the only table of colours. The frame around the icon, the tooltip and the Forge all read it.
- The frame is around the icon wherever the game draws items: hotbar, inventory, chests, creative, Forge, on the pointer. `R<n>` is always written with it, since some
  colours look alike. The armour on the body is never recoloured.
- Reinforcing keeps it. Turning an item into another gives it the rarity of the result of the recipe: it changes only when the recipe says so.

| Rarity | Colour | Equipment |
|---|---|---|
| R1 | `969696` | hunter's great sword, Wayfarer, `edge_surveyor`, talismans I |
| R2 | `DEDEDE` | every other great sword, `flood_warden`, `ember_tiler`, `corvalith`, talismans II |
| R3 | `A4C43B` | `spore_watcher`, `bloodclaw`, BloodClaw great sword |
| R4 | `47A33F` | `galevolt`, Galevolt great sword |
| R5, R6 | `5CAEBB`, `575FD9` | |
| R7, R8, R9 | `9272E3`, `C76D46`, `B3436A` | |
| R10, R11, R12 | `0AD5FA`, `FAC81E`, `B4F5FF` | |

All of these places are provisional, until the progression is settled.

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

What only counts at some moments is written under the name of its condition, which can stand beside what always counts:

    {"family": "armour", "levels": [{"rested": {"affinity": 10}}, {"rested": {"affinity": 20}}, {"rested": {"affinity": 30}}]}

- **Two families.** The weapon only gives weapon skills and the armour only armour skills, sets and groups included. A talisman gives both.
  A level on the wrong item stays written on it, is shown as such, and does nothing.
- Only the weapon in its slot counts, never one in the inventory.
- All the levels add up, then stop at the highest one of the skill. An unknown skill does nothing and is called so.
- The client reads the same total as the server, so the moves and the stamina it foresees are right.
- `talents.md` lists the 51 skills, their levels and what gives them. `data/wyverncraft/wyverncraft/skill` holds the numbers.

A file of 0.8.0 (`{"max_level": 7}`) still loads, as an armour skill without effect.

### Conditions

| Condition | True when |
|---|---|
| `full_health`, `low_health` | health at its maximum; at 35 % of it or below |
| `red_health` | some health is still to come back by itself |
| `rested` | the stamina has been full for 3 seconds, until 2 seconds after it no longer is |
| `chain`, `long_chain` | 1 to 4 swings of the blade landed in a row; 5 or more. The swing that lands helps the next ones, not itself. One count for each swing, however many creatures it hits |
| `riposte` | after a perfect guard |
| `counter` | after having been thrown to the ground |
| `polished` | after having sharpened the weapon, until another one takes its place |
| `dodge` | after an attack that would have hit without the safe part of a roll |
| `draw_attack` | the first attack since the weapon was drawn, begun within 10 ticks |
| `weak_zone` | the part that is struck has a physical zone of 45 or more. On screen, "weak" still means 60 |
| `hard_zone` | the blade on a part below 40 |
| `fire`, `water`, `thunder`, `ice`, `void` | element of the weapon |

`chain`, `long_chain`, `riposte`, `counter`, `polished` and `dodge` last for the `seconds` written with them, and begin again from the start each time.
They are lost at death, when the player leaves, and as soon as no skill waits for them.

**Dodge.** One attack counts once, however long the hunter stays in its way, also when it still hits them afterwards. The way up from the ground does not
count, nor a fall, fire, or anything that nobody did. After one that counts, another only does once `recharge` is over, even if the pieces were taken off
in between. A breath of wind and a small cloud show it.

### What a level can change

| Parameter | Changes |
|---|---|
| `raw_factor`, then `raw`, then `power` | raw strength of the weapon: factor, points, factor of the whole |
| `element_factor`, then `element` | element of the weapon, if it has one. In all, at most the greater of + 400 and x 2.3 |
| `affinity` | points of affinity. The total stays between -100 and 100 |
| `critical`, `critical_element` | added to what a critical hit multiplies, 1.25 for the physical part and 1 for the element |
| `breaking` | factor of what counts to break a part, not of the damage |
| `edge_kept` | chance in percent that a swing takes nothing from the edge, drawn once for the whole swing |
| `edge_points` | points of edge that only show with this, see `damage-contract.md` |
| `sharpening_saved` | ticks that the whetstone no longer takes |
| `charge_time`, `sheathe_speed`, `rise_saved`, `roll_distance`, `roll_safe` | the moves, see `combat-contract.md` |
| `fixed_cost` | factor of what is paid at once: the roll. Never under a half in all |
| `guard`, `guard_cost`, `guard_through`, `guard_up`, `shoulder_through`, `push` | the guard, the shoulder and the push, see `base-contract.md`. `guard_cost` never under a half in all |
| `stamina_refill`, `hunt_wear` | factor of what comes back each tick; pace at which hunting wears the cap, 0 to stop it |
| `defence_factor`, then `defence` | defence of all the pieces, then points |
| `defence_kept` | part that is kept of all that the skills add to the defence |
| `resistance`, `fire_resistance`, ... | points of resistance, to every element or to one |
| `softening`, `softened` | chance in percent that a blow is softened, and factor of what it then takes |
| `healing`, `red_healing` | factor of all care received; factor of the pace of the red health |
| `poison_time`, `effect_time`, `eating_time`, `leftovers` | how long poison lasts, 0 for never; how long the good effects of food and drink last; time to eat; chance in percent to keep what is eaten |
| `seconds` | how long the condition lasts |
| `stamina_back` | under `dodge`: stamina that comes back at once. The pause before the rest comes back goes on |
| `recharge` | under `dodge`: seconds before another one counts |

- Values of several skills add up, and factors multiply. The formula is read once, in `Worn.value`: no effect counts twice.
- `fixed_cost` never touches the guard, nor `guard_cost` the roll.
- A draw of chance is made by the server, once for each event.

### Seeing them

- **The list:** key K, or the button with a star in the inventory, survival and creative. Every active skill with its icon, level and
  highest level; what it does now, each condition in green while it is true; what gives it. It also says which levels are lost, over the highest.
- **The marks:** 13 x 13 under the bars, top left, only for the skills whose condition is true now. A line tells the time left; a gold frame, the
  strong part of the chain. What depends on the part that is struck is only in the list.
- **Beside the inventory**, survival and creative: on the left what is worn in the seven places, with a square for each socket, and the sets; or the
  skills and their levels. On the right the status: health, stamina, attack, defence, resistances. The pointer shows the tooltip of an item, or what
  a skill does. The recipe book takes the left side: everything is then in one panel on the right. The effects of the player keep their icons, and
  the status becomes a page of the left panel when there is no room for both. A window with less than 116 free pixels on both sides has no panel.
- A resistance is written as a plain number, without %, though a point is one percent of the damage of its element.
- **The tooltip** of a jewel and of a talisman says what its skills do at the level it gives.

## Sets and groups

- Only the five pieces of armour count: no weapon, talisman or jewel.
- A set is a file `data/<namespace>/wyverncraft/armour_set/<name>.json`. The highest tier that is reached replaces those before it:

      {"version": 2, "tiers": [{"pieces": 2, "skills": {"example:calm": 1}}, {"pieces": 4, "skills": {"example:calm": 2}}]}

- The former format still loads, and its bonuses still add up: `{"bonuses": [{"pieces": 2, "skills": {...}}]}`.
- A group goes across the sets: `data/<namespace>/wyverncraft/armour_group/<name>.json`, `{"pieces": 3, "skills": {...}}`. A piece says in which groups
  it is. Each group has its own threshold, and works beside the sets.
- **Only the Corvalith set has tiers** (2 and 4 pieces: slipstream 1 and 2), **and no group is shipped.** Groups are tested with made-up data in `src/probe`.

## Sockets and jewels

- A socket has a kind, weapon or armour, and a tier. It takes one jewel of its kind, of its tier or below.
- A jewel only gives skills of its own kind. One that does not fit, put there by a command, gives nothing but can be taken out.
- They go in and out at the Forge, see `forge-contract.md`.

## What exists

| Item | Defence | Gives |
|---|---|---|
| `wayfarer_helmet` | 7 | armour socket I |
| `wayfarer_chestplate` | 10 | constitution 1, armour socket II |
| `wayfarer_belt` | 6 | armour socket I |
| `wayfarer_leggings` | 8 | armour socket I |
| `wayfarer_boots` | 6 | stamina_regeneration 1, armour socket I |
| Whole set | 37, so -32 % | |
| `hunters_talisman`, `hunters_talisman_ii` | | constitution 1, 2 |
| `lookouts_talisman`, `lookouts_talisman_ii` | | weak_point 1, 2 |
| `bulwark_talisman`, `bulwark_talisman_ii` | | guard 1, 2 |
| `serene_talisman`, `serene_talisman_ii` | | quiet_strength 1, 2 |
| `hunters_greatsword` | | attack 1, two weapon sockets I |
| every other great sword | | attack 1, weapon sockets II and I. The keen one also lasting_edge 1, the BloodClaw one masters_blow 1, the Galevolt one elemental_critical 1 |
| `<skill>_jewel` | | tier I or II, one level of that skill. `stamina_jewel` gives stamina_regeneration |
| `keen_eye_jewel_ii`, `guard_jewel_ii`, `constitution_jewel_ii`, `defence_jewel_ii` | | tier II, two levels |

Each piece: FIRE -2, WATER +2, THUNDER -1, ICE +3. The whole set: FIRE -10, WATER +10, THUNDER -5, ICE +15, VOID 0. Reinforcing adds 1 of defence
three times to each piece: 52 at most.

### The trade armours

Four sets with a look of their own, one for each trade: `edge_surveyor`, `flood_warden`, `ember_tiler`, `spore_watcher`. Their pieces are
`<set>_helmet`, `_chestplate`, `_belt`, `_leggings` and `_boots`.

- **Provisional numbers.** Each piece has the defence, the sockets and the reinforcement of the Wayfarer piece of the same slot, without any skill. Only the
  resistances differ, until the progression is settled.
- For each piece: surveyor WATER, THUNDER and ICE +1; warden WATER +4, ICE +1, THUNDER -3; tiler FIRE +4, WATER -2; watcher VOID +2, WATER +2, FIRE -2.
- Sleeves and gloves belong to the chestplate. The accessory (satchel, floats, apron, drawers) belongs to the belt and never shows without it.
- Pieces of all sets can be mixed, the Wayfarer ones too.
- What hangs from the waist follows the hips: a thigh that rises pushes what is in front of it, a leg that goes back what is behind it. It hangs straight when
  sneaking.
- The lamp of the watcher's hood shines in the dark, but lights nothing around.

### The Corvalith armour

`corvalith_helmet`, `_chestplate`, `_belt`, `_leggings` and `_boots`, R2, made from the materials of the beast. A hood with its beak over the brow, a coat
under feathers, a long cloak of them. The numbers are provisional.

| Piece | Defence | Skill | Socket |
|---|---|---|---|
| Hood (`_helmet`) | 9 | `weak_point` 1 | armour I |
| Cloak (`_chestplate`) | 13 | `stamina_regeneration` 1 | armour II |
| Belt | 8 | `constitution` 1 | armour I |
| Leggings | 10 | `evasion` 1 | armour I |
| Boots | 8 | `longer_roll` 1 | armour I |
| Whole set | 48 | | |

- Each piece: FIRE -1, WATER +1, THUNDER -3, ICE +1, VOID +3. The whole set: FIRE -5, WATER +5, THUNDER -15, ICE +5, VOID +15.
- **2 pieces**, `slipstream` 1: a dodge gives back 10 stamina, once in 5 seconds. **4 pieces**, `slipstream` 2: the same, and affinity +15 for 8 seconds.
- Reinforcing adds 1 of defence three times to each piece: 63 at most.
- The cloak trails behind whoever runs, more at its bottom, and hangs straight when sneaking. The weapon on the back lies over it and holds it still; the legs
  can then come through it at full speed.
- It takes the place of the cape of the account, which is not drawn.
- The eyes of the hood shine in the dark, but light nothing around.

### The BloodClaw armour

`bloodclaw_helmet`, `_chestplate`, `_belt`, `_leggings` and `_boots`, R3, made from the materials of the beast. Its muzzle as a mask under a white mane, a
carved red plate over black cloth, plates that rise from the shoulders, a rope belt, wide trousers and clawed greaves. The numbers are provisional.

| Piece | Defence | Skill | Socket |
|---|---|---|---|
| Mask (`_helmet`) | 10 | `chain` 1 | armour I |
| Mail (`_chestplate`) | 14 | `grudge` 1 | armour II |
| Belt | 9 | `constitution` 1 | armour I |
| Leggings | 11 | `evasion` 1 | armour I |
| Greaves (`_boots`) | 9 | `payback` 1 | armour I |
| Whole set | 53 | | |

- Each piece: FIRE +3, WATER -1, ICE -3, VOID +1. The whole set: FIRE +15, WATER -5, ICE -15, VOID +5.
- **2 pieces**, `scarlet_fury` 1: affinity +10 while there is red health. **4 pieces**, `scarlet_fury` 2: affinity +20 and raw +8 instead.
- Reinforcing adds 1 of defence three times to each piece: 68 at most.
- The tassels and what else hangs from the belt swing with the legs.
- The eyes of the mask shine in the dark, but light nothing around.

### The Galevolt armour

`galevolt_helmet`, `_chestplate`, `_belt`, `_leggings` and `_boots`, R4, made from the materials of the beast. A crown of pale scales with two great horns,
thorns on the shoulders, a purple mask on the belt, a skirt of scales on a net and long purple braids. The numbers are provisional.

| Piece | Defence | Skill | Socket |
|---|---|---|---|
| Helm (`_helmet`) | 11 | `weak_point` 1 | armour I |
| Mail (`_chestplate`) | 15 | `chain` 1 | armour II |
| Belt | 10 | `stamina_regeneration` 1 | armour I |
| Tassets (`_leggings`) | 12 | `evasion` 1 | armour I |
| Greaves (`_boots`) | 10 | `longer_roll` 1 | armour I |
| Whole set | 58 | | |

- Each piece: FIRE +1, WATER -2, THUNDER +4, ICE -3. The whole set: FIRE +5, WATER -10, THUNDER +20, ICE -15.
- **2 pieces**, `overvoltage` 1: element +20 after a blow; after five, element +40 and affinity +10. **4 pieces**, `overvoltage` 2: +40, then element +80,
  affinity +15 and raw +6 instead. It ends 5 seconds after the last blow. The element only counts on a weapon that has one.
- Reinforcing adds 1 of defence three times to each piece: 73 at most.
- The braids and the skirt swing with the legs.

The jewels of tier II are attack, masters_blow, swift_draw, concentration and longer_edge for the weapon; weak_point, full_health,
last_breath, quiet_strength, chain, grudge, payback, lucky_star and evasion for the armour. The others are of tier I.

Items of 0.10.0 keep what they are: the sockets come with the item, not with each stack, so an old sword or piece has them too.

**The strongest that can be made** without the equipment of a beast, on average over that beast: keen great sword, attack II and keen eye I, chain II in the chestplate, serene
talisman II. Once five swings have landed and the stamina is full, a hit does 18 % more than the best of 0.10.0; 26 % after a
perfect guard with two ripostes; 5 % without any condition. For defence, six levels of `defence`: 54 instead of 37, or 40 % less physical damage.

## Tooltip

Rarity; defence; resistances, in red when negative; reinforcement; skills with the level worn and the highest, those of the wrong family marked;
sockets with what is in them; what the skills of a jewel or of a talisman do; set with the pieces worn and its tiers, groups, green once reached; total defence worn and the damage it takes away.

# The Forge

`wyverncraft:forge` is where the equipment of the mod is made, improved and fitted with jewels. Its block, screen, texts and icons are
original; the way of working is inspired by the smithy of Monster Hunter Wilds.

## The block

- Crafting table, without a shape: 3 stone, 2 iron ingots, 1 coal or charcoal. Broken with a pickaxe, it drops itself.
- Right click opens its screen. It holds nothing: several players can use the same one, each with their own inventory. The screen closes when the
  block is gone or the player too far.

## The screen

- Six tabs: weapons, armour, talismans, jewels, upgrades, and setting jewels in what the player owns.
- Every recipe is listed, also those that cannot be made yet. Search by name; "craftable" only leaves those that can be made now.
- Armour and upgrades are not a list of names but a grid: one line for each set, under its name, one column for each place (head, chest, belt, legs, feet). A set
  with two pieces for one place gets another line. Talismans, then pieces of no set, have lines of their own. The search also finds the name of a set.
  A dark icon cannot be made yet, a tick is for what the player already owns, a lock for what is locked.
- The right side has pages: the sheet, the skills and the status. The last two add up all that the hunter wears, now and with what is chosen in its place:
  what gets better is green, what gets worse is red. They use the same rules as a fight, at this moment, and change nothing.
- The hunter tries on what is chosen, weapon and talisman included, and can be turned with the mouse. For a piece of a set, a button tries on the whole set, new,
  with the chosen piece as it would be. Other players see nothing of it, and the server is not told.
- The sheet: price with what is held and needed, what is missing in red, what the recipe requires, then everything the item is
  and gives. For an item that changes: which one, and what goes, comes and stays.
- What has a rarity shows it in the list, the sheet and the wishlist: a frame of its colour and `R<n>`. An item that changes shows both rarities
  when they differ. See [Rarity](armour-contract.md#rarity).
- Any number of recipes can be put in the wishlist, with a button. A heart marks them, and they stay in sight at the bottom in every tab: a click goes to the recipe.
- It fits in 320 x 240, so in every scale the game allows. There, the hunter is on a fourth page. A larger window has room for them on the left, and longer lists.

## The wishlist

- Its page is in the hunter's menu (G), under equipment, and opens anywhere. For each wish: the item to change if there is one, each material held and needed, and a
  cross to take it out. Above them, what is still missing for all the wishes together: one ingot does not pay for two.
- The server keeps it with the player, through death too. A recipe can only be there once, and only if it exists: what a data pack takes away is forgotten.
- What is made at the forge leaves the wishlist. For a reinforcement, one level is enough.
- The recipe that was followed in 0.20.0 becomes the first wish.

## Orders

- Materials come from the 36 slots of the inventory. What is worked on may also be worn.
- The server works out each order again with its own recipe: menu, reach, lock, target, materials, room for the result. It does it on copies,
  then puts everything in place within the tick. Refused, it takes nothing and says why.
- Each order has a number and is answered once. The same one sent again is ignored.
- When two lines of a price accept the same item, one item only pays for one of them.
- The result has to fit in the inventory, after the price is paid.

| Operation | Does |
|---|---|
| `craft` | takes the price, gives the result |
| `transform` | takes the price and turns one item into another. It keeps its name, enchantments, jewels, reinforcement and other data, except what the recipe resets. What makes its kind, rarity included, is that of the result. Refused when a jewel in place would not fit |
| `reinforce` | buys the next level of a piece, whole. The rarity stays. Paid in points, with one kind of material. What is paid in excess stays on the piece for the next levels |

Jewels: one goes from the inventory into an empty socket that accepts it, or back. Taking one out needs room.

## Recipes

In the recipe manager of the game, type `wyverncraft:forge`, so any data pack can add, change or remove them, with `/reload`:

    {"type": "wyverncraft:forge", "category": "weapons", "operation": "transform", "base": {"item": "wyverncraft:hunters_greatsword"},
     "ingredients": [{"item": "minecraft:blaze_rod", "count": 3}, {"tag": "minecraft:logs", "count": 1}],
     "result": {"id": "wyverncraft:ember_greatsword"}, "reset": ["wyverncraft:edge_lost"], "requires": "minecraft:story/enter_the_nether"}

`category` weapons, armour, talismans, jewels or upgrades. `operation` is `craft` when left out. `base` for the two others. `reinforce` has neither
`ingredients` nor `result`. `requires` is an advancement: without it the recipe is shown, locked. Wrong recipes are refused, with the field to blame.

### What is shipped

| Armour | Leather | Iron ingot | String |
|---|---|---|---|
| `wayfarer_helmet` | 2 | 1 | 2 |
| `wayfarer_chestplate` | 5 | 1 | 2 |
| `wayfarer_boots` | 2 | 2 | 2 |
| `wayfarer_belt` | 3 | 1 | 2 |
| `wayfarer_leggings` | 4 | 1 | 2 |
| Whole set | 16 | 6 | 10 |

Prices of the trade armours, provisional like their numbers:

| Armour | Price |
|---|---|
| `edge_surveyor_helmet` | 1 leather, 1 red dye, 2 string |
| `edge_surveyor_chestplate` | 4 leather, 2 green dye, 2 string |
| `edge_surveyor_belt` | 3 leather, 2 paper, 2 string |
| `edge_surveyor_leggings` | 4 leather, 1 yellow dye, 2 string |
| `edge_surveyor_boots` | 3 leather, 2 string |
| `flood_warden_helmet` | 5 copper ingot, 1 leather |
| `flood_warden_chestplate` | 5 leather, 2 blue dye, 1 honeycomb |
| `flood_warden_belt` | 3 leather, 1 copper ingot, 4 bamboo |
| `flood_warden_leggings` | 4 leather, 1 ink sac, 2 string |
| `flood_warden_boots` | 4 leather, 1 honeycomb |
| `ember_tiler_helmet` | 2 iron ingot, 1 leather, 1 glass pane |
| `ember_tiler_chestplate` | 4 leather, 6 brick, 2 gold nugget |
| `ember_tiler_belt` | 3 leather, 1 iron ingot, 2 red dye |
| `ember_tiler_leggings` | 4 leather, 1 charcoal, 2 string |
| `ember_tiler_boots` | 3 leather, 1 iron ingot |
| `spore_watcher_helmet` | 3 white wool, 1 glowstone dust, 1 leather |
| `spore_watcher_chestplate` | 4 leather, 2 purple dye, 2 string |
| `spore_watcher_belt` | 3 leather, 1 copper ingot, 1 barrel |
| `spore_watcher_leggings` | 4 leather, 1 purple dye, 2 string |
| `spore_watcher_boots` | 3 leather, 2 string |

Prices of the Corvalith armour, provisional too. The tail crystal is only carved on a severed tail, the crest shard mostly comes from a broken crest:

| Armour | Price |
|---|---|
| `corvalith_helmet` | 3 plumes, 2 talons, 1 crest shard, 1 leather |
| `corvalith_chestplate` | 5 plumes, 3 talons, 1 tail crystal, 3 leather |
| `corvalith_belt` | 2 plumes, 2 talons, 2 leather |
| `corvalith_leggings` | 4 plumes, 2 talons, 2 leather, 1 iron ingot |
| `corvalith_boots` | 3 plumes, 2 talons, 1 leather, 1 iron ingot |
| Whole set | 17 plumes, 11 talons, 1 crest shard, 1 tail crystal, 9 leather, 2 iron ingots |

Prices of the BloodClaw armour, provisional as well. Broken forelegs give claws, a broken head fangs, a broken tail spurs:

| Armour | Price |
|---|---|
| `bloodclaw_helmet` | 3 hides, 2 fangs, 1 claw, 2 string |
| `bloodclaw_chestplate` | 5 hides, 3 claws, 1 fang, 3 leather |
| `bloodclaw_belt` | 2 hides, 1 tail spur, 4 string, 1 leather |
| `bloodclaw_leggings` | 4 hides, 2 claws, 2 leather, 2 string |
| `bloodclaw_boots` | 3 hides, 3 claws, 1 leather |
| Whole set | 17 hides, 9 claws, 3 fangs, 1 tail spur, 7 leather, 8 string |

Prices of the Galevolt armour, provisional as well. A broken head gives horns, broken wings talons, a broken tail fulgurite:

| Armour | Price |
|---|---|
| `galevolt_helmet` | 3 plates, 2 horns, 1 talon, 2 string |
| `galevolt_chestplate` | 5 plates, 3 talons, 1 horn, 3 leather |
| `galevolt_belt` | 2 plates, 1 fulgurite, 4 amethyst shards, 4 string |
| `galevolt_leggings` | 4 plates, 2 talons, 2 leather, 2 chains |
| `galevolt_boots` | 3 plates, 3 talons, 1 iron ingot |
| Whole set | 17 plates, 9 talons, 3 horns, 1 fulgurite, 5 leather, 6 string, 4 amethyst shards, 2 chains, 1 iron ingot |

| Weapon | Price |
|---|---|
| `hunters_greatsword` | 6 iron ingots, 1 log of any wood, 2 leather |
| `ember_greatsword` | the hunter's one, 3 blaze rods, 4 magma blocks, 4 iron ingots |
| `tide_greatsword` | the hunter's one, 8 prismarine shards, 4 prismarine crystals, 4 iron ingots |
| `storm_greatsword` | the hunter's one, 8 copper ingots, 1 lightning rod, 6 amethyst shards |
| `frost_greatsword` | the hunter's one, 12 snow blocks, 8 lapis lazuli, 4 iron ingots |
| `void_greatsword` | the hunter's one, 8 amethyst shards, 6 feathers, 2 ender pearls, 4 obsidian |
| `keen_greatsword` | the hunter's one, 3 diamonds, 4 flint, 4 iron ingots |
| `bloodclaw_greatsword` | the hunter's one, 4 claws, 3 hides, 3 fangs, 2 tail spurs, 4 iron ingots |
| `galevolt_greatsword` | the hunter's one, 4 talons, 3 plates, 3 horns, 2 fulgurites, 6 amethyst shards |
| `hunters_hammer` | 7 iron ingots, 1 log of any wood, 2 leather |
| `ember_hammer`, `tide_hammer`, `storm_hammer`, `frost_hammer`, `void_hammer`, `keen_hammer`, `bloodclaw_hammer`, `galevolt_hammer` | the hunter's hammer, and what the great sword of the same name asks |

A new weapon has its whole edge.

| Talisman, jewel | Price |
|---|---|
| `hunters_talisman` | 2 string, 1 gold ingot, 1 leather |
| `hunters_talisman_ii` | the first one, 4 amethyst shards, 3 gold ingots |
| `lookouts_talisman` | 2 string, 1 gold ingot, 2 glass |
| `bulwark_talisman` | 2 string, 1 gold ingot, 3 iron ingots |
| `serene_talisman` | 2 string, 1 gold ingot, 4 quartz |
| `_ii` of these three | the first one, 6 amethyst shards, 4 gold ingots |

A jewel of tier I costs 2 amethyst shards and what is in the table; one of tier II, 4 amethyst shards, 2 gold ingots and what is in the table.

| Jewel, tier I | Price |
|---|---|
| `constitution_jewel` | 3 feathers |
| `defence_jewel` | 3 iron ingots |
| `elemental_critical_jewel` | 6 glowstone dust |
| `fire_attack_jewel` | 3 blaze powder |
| `fire_resistance_jewel` | 2 magma cream |
| `firm_footing_jewel` | 16 cobbled deepslate |
| `guard_jewel` | 4 iron ingots |
| `hearty_appetite_jewel` | 4 apples |
| `heavy_guard_jewel` | 1 iron block |
| `hunger_resistance_jewel` | 4 loaves of bread |
| `ice_attack_jewel` | 3 packed ice |
| `ice_resistance_jewel` | 4 wool of any colour |
| `keen_eye_jewel` | 2 lapis lazuli |
| `lasting_edge_jewel` | 3 flint |
| `lasting_polish_jewel` | 3 honeycombs |
| `leftovers_jewel` | 4 bowls |
| `long_potion_jewel` | 6 redstone |
| `longer_roll_jewel` | 3 slime balls |
| `part_breaker_jewel` | 3 gunpowder |
| `poison_resistance_jewel` | 3 spider eyes |
| `quick_rise_jewel` | 6 string |
| `quick_sharpening_jewel` | 1 grindstone |
| `quick_sheathe_jewel` | 3 leather |
| `recovery_jewel` | 2 glistering melon slices |
| `red_recovery_jewel` | 8 sweet berries |
| `riposte_jewel` | 2 gold ingots |
| `stamina_jewel` | 3 sugar |
| `steel_shoulder_jewel` | 4 iron ingots |
| `stubborn_blade_jewel` | 3 obsidian |
| `thunder_attack_jewel` | 6 copper ingots |
| `thunder_resistance_jewel` | 1 lightning rod |
| `void_attack_jewel` | 1 ender pearl |
| `void_resistance_jewel` | 2 obsidian |
| `water_attack_jewel` | 3 prismarine shards |
| `water_resistance_jewel` | 8 kelp |

| Jewel, tier II | Price |
|---|---|
| `attack_jewel` | 8 quartz |
| `chain_jewel` | 4 chains |
| `concentration_jewel` | 8 lapis lazuli |
| `constitution_jewel_ii` | 6 feathers |
| `defence_jewel_ii` | 1 iron block |
| `evasion_jewel` | 12 feathers |
| `full_health_jewel` | 2 golden carrots |
| `grudge_jewel` | 4 nether wart |
| `guard_jewel_ii` | 2 iron blocks |
| `keen_eye_jewel_ii` | 4 spider eyes |
| `last_breath_jewel` | 8 bones |
| `longer_edge_jewel` | 8 flint |
| `lucky_star_jewel` | 3 emeralds |
| `masters_blow_jewel` | 1 diamond |
| `payback_jewel` | 4 gunpowder |
| `quiet_strength_jewel` | 6 quartz |
| `swift_draw_jewel` | 4 leather |
| `weak_point_jewel` | 1 spyglass |

Reinforcing a piece of armour, whatever its set: +1 of defence at 10, 30 and 60 points, so 10, 20 then 30. Points of one item, in
`data/wyverncraft/data_maps/item/forge_points.json`:

| Copper ingot | Leather | Iron ingot | Gold ingot | Amethyst shard | Diamond | Corvalith feather | Talon | Crest shard | Tail crystal |
|---|---|---|---|---|---|---|---|---|---|
| 2 | 2 | 5 | 5 | 5 | 20 | 8 | 10 | 20 | 20 |

| BloodClaw hide | BloodClaw claw | BloodClaw fang | BloodClaw tail spur |
|---|---|---|---|
| 8 | 10 | 20 | 20 |

| Galevolt plate | Galevolt talon | Galevolt horn | Galevolt fulgurite |
|---|---|---|---|
| 8 | 10 | 20 | 20 |

The dummies are made at the crafting table: training dummy ` H ` / `SHS` / ` S ` with 2 hay bales and 3 sticks; sparring dummy with a training dummy,
2 iron ingots and 1 redstone, without a shape.

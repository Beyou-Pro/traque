# Combat contract (draw, sheathe, roll)

- `combat/rules` is plain Java. Its public signatures are shared: do not change them alone.
- The server owns the state. Clients send a request, the server answers with the new stance.
- DRAW: from SHEATHED only. DRAWING lasts 8 ticks, then DRAWN.
- SHEATHE: from DRAWN only. SHEATHING lasts 16 ticks, then SHEATHED. Quick sheathe: 15, 14, 12.
- ROLL: from SHEATHED, DRAWN or SHEATHING, costs 25 stamina, less with the Constitution skill, refused if there is less.
  ROLLING lasts 12 ticks, then DRAWN if `armed`, else SHEATHED. A roll out of SHEATHING keeps the weapon out.
- Invulnerable while ROLLING with 2 <= ticks <= 6. Evasion adds 1 to 5 ticks at the end. Longer roll: 10, 25 or 40 % further in the same time.
- Stamina: +1.25 per tick, from 20 ticks after the last cost, not while GUARDING nor during a charge. Never above its cap, which a long
  hunt wears down and a meal raises, see `base-contract.md`.
- Speed x0.6, no sprint and no item use in every stance except SHEATHED. ROLLING moves the player itself.
- The weapon is the one in the weapon slot, see `equipment-contract.md`. Losing it returns to SHEATHED at once.
- While the weapon is out the hotbar is locked.
- Animation ids: `wyverncraft:great_sword_draw`, `_sheathe`, `_idle`, `_walk`, `wyverncraft:roll` (weapon on the back) and `wyverncraft:roll_armed`.
- DOWNED lasts 44 ticks, invulnerable. Quick rise: 38, 32, 26; the fall keeps its pace, only getting up is faster.
- **What the skills change to a move is read when it begins** and kept in `CombatState.handling` until it ends, on both sides and for those who
  watch. Taking the armour off in the middle changes nothing to it. The animations follow: charge, sheathing, getting up.
- Item id: `wyverncraft:hunters_greatsword`. All names, shapes, textures and motions are original to Wyverncraft.

# Attacks and guard

`combat/rules` holds every number (timings, damage, blade paths, forward steps). This page says what the player gets.
All names, motions, sounds and shapes are original to Wyverncraft.

## Controls

| Input | Weapon on the back | Weapon out |
|---|---|---|
| Left mouse | Vanilla. With an empty main hand and no block aimed at: draws; the click counts, and a held button charges as soon as the weapon is out | Hold to charge, release to cleave. A tap is a level 0 cleave |
| Right mouse | Vanilla. Held on a carcass within reach: carves it, see `corvalith-contract.md` | Sweep. During a charge: tackle. On a door, chest, button...: used as before |
| Both, within 3 ticks | - | Hold both to charge the upswing, let go of either to strike. A tap is a level 0 upswing |
| R held | Draws, whatever is in the hand, then guards | Guard |
| R held + left mouse | - | Kick |
| E | Inventory | Sheathes, the inventory does not open |
| Left Alt | Roll | Roll |
| V, B, F6 | Aim at a part, other shoulder, camera settings, see `aim-and-camera-contract.md` | Same |
| Wheel, 1-9, swap, drop, pick block | Vanilla | Nothing |

- The first button starts its own move at once (no input delay). The second one within 3 ticks turns it into the upswing.
- A mouse button or R still held when a move can be followed starts the next one: holding is never "too early".
- With any screen open the keys keep their vanilla meaning. Keys can be rebound (E: "Sheathe", R: "Guard").

With the weapon out, the bottom right corner tells the current move and what each button does next. J hides it.

This table is the greatsword's. The hammer has its own controls and moves, see `guide/17-marteau.md`.

## Moves

- CHARGE: levels 1, 2, 3 after 12, 24, 36 ticks, back to 2 after 48, forced release at 70. Concentration: level 3 after 35, 33, 31, and
  always 12 ticks to use it.
  The player cannot walk nor jump; the body turns with the view.
- Upswing charge (`upswing_charge`): same levels, times, aura and chimes as the cleave. Damage 12, 19, 28, 42.
  Only the release and the roll leave it.
- Main combo: `cleave`, `heavy_cleave`, `mountainfall`. Each can be charged. Then it starts over.
- Running combo: sweep, tackle, bounding sweep. Three right clicks.
- Tackle out of a charge: the next charge is one combo step further. Half damage and no push while the shoulder is forward.
- Guard: 120 degrees in front, no walking, no stamina refill. A blow costs 10, 25 or 40 stamina and lets 0, 10 or 20 % through,
  after its impact, see `base-contract.md`. Without enough stamina the guard falls and the blow lands.
- Perfect guard: a blow within the first 5 ticks costs 10 stamina or what is left, lets nothing through, and opens 40 ticks (`opening`) during which the left
  mouse, R held or not, starts a charge of the mountainfall straight away.
- Any attack can be followed by a roll, the guard or another attack from its `cancelFrom` tick.
- An attack goes where the player looks, or towards the part they aim at, see `aim-and-camera-contract.md`.
- One swing hurts a given target once. Walls between the player and the target stop the hit.

## Aura

Third person, on every charging player: a small, soft, translucent glow hugging the body.
Nothing at level 0, white at level 1, yellow at level 2, red at level 3, yellow again when the charge is overheld.
It replaces the charge particles; the chimes stay. In first person, a few motes of the same colour instead.

## Animation ids (`wyverncraft:`)

`great_sword_charge` (12 ticks then holds), `great_sword_charge_heavy`, `great_sword_charge_fall` (same, for the heavy cleave and the mountainfall),
`great_sword_cleave` (26), `great_sword_cleave_heavy` (30), `great_sword_cleave_fall` (48), `great_sword_sweep` (18),
`great_sword_tackle` (18), `great_sword_bound` (26), `great_sword_charge_upswing` (12 then holds), `great_sword_upswing` (24), `great_sword_guard` (4 then holds),
`great_sword_guard_hit` (8, back to the guard pose), `great_sword_kick` (14, starts and ends in the guard pose).

- Training dummy: entity and item `wyverncraft:training_dummy`.

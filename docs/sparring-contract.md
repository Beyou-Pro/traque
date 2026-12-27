# Sparring dummy and body parts

`beast/rules` holds every number and is plain Java, ready for the beasts to come. Everything is original to Wyverncraft.

## Sparring dummy (entity and item `wyverncraft:sparring_dummy`)

- A bigger sibling of the training dummy: wood, rope and iron, a post with a head and two heavy arms.
  1.2 blocks wide, 2.6 high. Placed, picked up, invulnerable and counted (numbers, summary) like the training dummy.
- It sleeps until a hunter hits it. Then it turns towards that player and repeats the attacks of its program,
  with `REST_TICKS` between two attacks. It never walks.
- It turns at most 6 degrees per tick, and not at all from `lockFrom` to the end of the move.
- It goes back to sleep, upright, when its target is dead, gone, in spectator mode or further than 10 blocks for 60 ticks.
  It first finishes the attack it has begun.
  Another hunter hitting it does not change the target while there is one.
- SLAM and SPIN can be guarded. CRUSH has the damage type `wyverncraft:crushing`, a heavy blow (see below).
- Each attack hurts a given player once. An attack avoided by the invulnerability of a roll can still hit later in the same
  move if the player stays in the zone. Walls stop the blows.
- Training never kills: a blow leaves at least 1 health. Blows ignore the difficulty: SLAM 30, SPIN 25, CRUSH 60, out of 100.
- Creative players are aimed at but not hurt.

## Signals

- SLAM: one arm rises, then waits an instant at the top. Creak.
- SPIN: both arms open to the sides, the body winds up the other way. Rattle.
- CRUSH: both arms rise, the eyes glow red from the first tick to the blow. Low horn, unlike the others.
- Dust on the ground where SLAM and CRUSH land.
- Remote clients see the same thing at the same time: the server sends the move and its start, clients count the ticks.

## Body parts

- Sparring dummy: HEAD, BODY, two ARMs, with the zones of `damage-contract.md`. They follow the pose roughly: raised arms are hit where they are.
- One swing hurts the creature once, on the part the blade meets first. At the same moment, the weakest part (highest
  zone for that blow) wins.
- A part chosen with the wheel comes before both, see `aim-and-camera-contract.md`.
- Damage numbers: orange and slightly bigger on a weak part, grey and smaller on a hard one, as today otherwise.
- The training dummy has no parts.

## Heavy blows

- A damage type in the tag `wyverncraft:heavy` is a heavy blow, for the dummy now and for beasts later. `wyverncraft:crushing` is in it. SLAM and SPIN are not heavy. No vanilla damage type is.
- Taken without defence: full damage, and the hunter is thrown to the ground (`Stance.DOWNED`).
- Guard: the impact of all ours is strong, so 20 % goes through for 40 stamina, and the push back is twice as far; no knockdown. Not enough stamina: the guard breaks, full damage and knockdown.
- Perfect guard: nothing goes through for 10 stamina, same opening as usual.
- Tackle while braced: half damage, no push, no knockdown, the tackle goes on. This is the way through a heavy blow.
- Roll at the right time: nothing at all.
- A blow that does no damage (creative, invulnerable) throws nobody. A dead hunter is not thrown.

## Thrown to the ground

- `DOWNED` lasts `DOWNED_TICKS`: thrown backwards, facing the blow; on the back from `DOWNED_LANDS`; getting up from
  `DOWNED_RISES`; then DRAWN or SHEATHED as before the blow. Any action or charge is lost.
- No action nor movement meanwhile, no damage either, so that nobody is hit twice on the ground.
- Works for every player, armed or not, whatever is in the hand. Changing item does not cancel it.
- The throw covers about 3 blocks, low, stopped by walls. In water or while riding: damage only, no throw.
- Chests and the inventory close. Buttons held through the fall start nothing at its end, except the guard key.
- The body faces the blow (`Wyverncraft.SWING` yaw), the camera does not turn.

## Programs (`SparringProgram`)

- Right click with an empty hand, without sneaking: next program, with a click and its name above the hotbar. Sneaking still picks up.
- A dummy starts on CYCLE. The program is saved with it. The current attack ends first, then the new program starts at its beginning.
- IDLE sleeps and stays asleep when hit; it still shows damage and the summary, with its body parts.
- The program shows on the dummy: a cloth band of a different colour for each, visible from 10 blocks.
- API for the renderer: `SparringDummy.program()`, known by clients at any time, even asleep.

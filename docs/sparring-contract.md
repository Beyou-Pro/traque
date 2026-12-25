# Sparring dummy and body parts

`beast/rules` holds every number and is plain Java, ready for the beasts to come. Everything is original to Traque.

## Sparring dummy (entity and item `traque:sparring_dummy`)

- A bigger sibling of the training dummy: wood, rope and iron, a post with a head and two heavy arms.
  1.2 blocks wide, 2.6 high. Placed, picked up, invulnerable and counted (numbers, summary) like the training dummy.
- It sleeps until a hunter hits it. Then it turns towards that player and repeats `SparringMove.PATTERN`,
  with `REST_TICKS` between two attacks. It never walks.
- It turns at most 6 degrees per tick, and not at all from `lockFrom` to the end of the move.
- It goes back to sleep, upright, when its target is dead, gone, in spectator mode or further than 10 blocks for 60 ticks.
  It first finishes the attack it has begun.
  Another hunter hitting it does not change the target while there is one.
- SLAM and SPIN can be guarded. CRUSH has the damage type `traque:crushing`, in the tag `bypasses_shield`: roll or step away.
  The shoulder of the tackle does not soften it either.
- Each attack hurts a given player once. An attack avoided by the invulnerability of a roll can still hit later in the same
  move if the player stays in the zone. Walls stop the blows.
- Training never kills: a blow leaves at least half a heart. Blows ignore the difficulty.
- Creative players are aimed at but not hurt.

## Signals

- SLAM: one arm rises, then waits an instant at the top. Creak.
- SPIN: both arms open to the sides, the body winds up the other way. Rattle.
- CRUSH: both arms rise, the eyes glow red from the first tick to the blow. Low horn, unlike the others.
- Dust on the ground where SLAM and CRUSH land.
- Remote clients see the same thing at the same time: the server sends the move and its start, clients count the ticks.

## Body parts

- Sparring dummy: HEAD (x1.5), BODY (x1), two ARMs (x0.6). They follow the pose roughly: raised arms are hit where they are.
- One swing hurts the creature once, on the part the blade meets first. At the same moment, the weakest part (highest
  multiplier) wins.
- Damage numbers: orange and slightly bigger on a weak part, grey and smaller on a hard one, as today otherwise.
- The training dummy has no parts.

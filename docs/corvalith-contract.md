# Corvalith (entity `wyverncraft:corvalith`)

A tall raven on two legs, dark blue, with a crest and a tail of violet crystal. Its name, shape, textures, motions and texts are
original to Wyverncraft. `beast/rules` holds every number: `CorvalithMove` its attacks, `CorvalithThought` its pauses,
`CorvalithSize` its sizes, `CorvalithBreaks` the strength of its parts.
Damage counts out of the 100 health of a hunter, before armour. Distances are those of an ordinary one, 5.8 blocks high.

## Life

- 500 health. It appears by itself, or with its spawn egg or a command. When it leaves, where it lives and who may hunt it: `hunt-contract.md`.
- It attacks players on sight, and runs faster than they walk. No knockback, no fall damage.
- Below 30 % of its health it runs away for 6 seconds, once in its life, then comes back.

## Size

- From 5 blocks (`SMALLEST`) to 6.6 (`LARGEST`) at rest, crest included. Middling ones, near 5.8, are the most common. An ordinary one is
  about 9 blocks long.
- Everything follows the size: what is drawn, the shadow, the parts, the collisions, the reach of the attacks and the distances at which it
  chooses them. Health and damage do not.
- Drawn when it appears, saved as `Height`, held in the game by the attribute `minecraft:generic.scale`. One saved by an older version gets
  a size when it loads.
- `/summon wyverncraft:corvalith ~ ~ ~ {Height:6.5f}` chooses it. The limits do not apply to it, but the fight is only tested between them.

## Between two attacks

- It thinks for 1 to 2.5 seconds: watches, looks around, preens, takes slow steps aside, or catches its breath after POUNCE and SHARDS.
  Its body does not turn meanwhile; its head may.
- After a light attack, 1 time in 4 it chains instead, 0.6 seconds later; never twice in a row.
- Two long pauses (1.8 seconds or more) never follow each other. With a broken tail or leg it limps: pauses are 30 % longer and it never
  chains. If its target goes further than 11 blocks, it stops thinking after one second and comes.
- It turns by 3.5 degrees a tick at most, and has to turn towards its target before it attacks. When somebody stays behind it, 1 time in 2 it
  sweeps at once instead, and always after 2 seconds of trying.

## Attacks

| Move | From | Damage | Guard | Signal | Answer |
|---|---|---|---|---|---|
| KICK | in front, 4.3 blocks | 30 | weak | one leg rises | guard |
| SWEEP | around, 5.2 blocks | 35 | medium | crouches, tail to the side | roll |
| POUNCE | in front, 5.5 to 13 blocks | 55, heavy | strong | crouches on its tail, crystals turn red | roll or tackle |
| SHARDS | in front, 3.5 to 8.5 blocks | 25, and 15 of the void | medium | tail and head rise, sparks on the ground | step aside |

- KICK, SWEEP and SHARDS follow the difficulty, like the blows of the creatures of the game. POUNCE does not.
- Each move hurts a player once. Walls stop them. It no longer turns from `lockFrom` on.
- It never repeats an attack while another one suits the distance.

## Parts

- Five parts can be hit: `BeastPart` HEAD, BODY, LEFT_LEG, RIGHT_LEG, TAIL. Their order is sent to clients, and `Corvalith.position(part)`
  tells where the middle of each one is.
- Each can be aimed at with the wheel, see `aim-and-camera-contract.md`.
- They follow the pose: a blow that touches a part on screen touches it on the server. From the ground, the first vertical cleave and the
  level 1 charged one reach all five on every size.
- HEAD is the weak one, then TAIL for a blade. Legs and BODY resist. THUNDER is its weak element. See `hit_zones.json`.

| Part | Breaks after | What happens | What is seen from then on |
|---|---|---|---|
| TAIL | 130 | severed: it staggers for 70 ticks. No more POUNCE nor SHARDS, a short and weak sweep (15) | a stump; the tail lies on the ground |
| HEAD | 110 | the crest shatters, it staggers for 70 ticks | stubs of crystal |
| each leg | 80 | it falls on its side for 100 ticks. It limps | plumes gone, scars |

- What breaks a part counts more with `breaking()`, as for any creature. Damage and broken parts are saved (`PartDamage`).
- The loot of a part goes straight into the inventory of every hunter of its hunt who had hurt the beast and is within 64 blocks, one roll each, with a
  line on their screen. Only what does not fit falls at their feet. The severed tail gives nothing until it is carved.

## Severed tail (entity `wyverncraft:corvalith_tail`)

It has the size of its beast, falls, and lies on the ground. It stays for 5 minutes, or as long as the body once the beast is dead. Saved.

## Body

- Dead, it falls on its side and stays for 60 seconds (`Corvalith.CORPSE_TICKS`), then fades in 2. It gives 40 experience at once and drops
  nothing by itself.
- Nothing hurts it, targets it or bumps into it, and blades go through. Saved with what each player has already carved.
- `/kill` leaves a body like any death; on a body, it removes it. Peaceful removes a living beast, not a body.

## Carving

- Weapon on the back, look at the body or at the severed tail from up close and hold the use key for 1.5 seconds. The screen names the key, counts what is
  left, and says to sheathe when the weapon is out. Holding on goes on to the next one.
- In the back third person the hunter does not have to look right at it: the closest one within 2 blocks and 65 degrees of the view is enough, unless
  the eyes are on a door, a chest or a button.
- Each hunter who was rewarded for the hunt has their own share, and everybody for a beast that died free: 3 carvings of the body, 1 of the tail. Being hurt, letting go or going further than 1 block stops the
  current one; it is not lost.

| Loot table `wyverncraft:beast/…` | Gives |
|---|---|
| `corvalith_body` | plume 1–2 (6 in 10), talon (3 in 10) or crest shard (1 in 10); feathers 1–3; amethyst shards 1–2 |
| `corvalith_tail` | tail crystal 1–2, amethyst shards 2–3 |
| `corvalith_head` | crest shard 1–2, amethyst shards 1–2 |
| `corvalith_leg` | talon 1–2, plume 1 |

Materials: `corvalith_feather`, `corvalith_talon`, `corvalith_crest_shard`, `corvalith_tail_crystal`. No recipe uses them yet.

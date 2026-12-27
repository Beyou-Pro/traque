# Corvalith (entity `wyverncraft:corvalith`)

A tall raven on two legs, dark blue, with a crest and a tail of violet crystal. Its name, shape, textures, motions and texts are
original to Wyverncraft. `beast/rules/CorvalithMove` holds every number of its attacks.
Damage counts out of the 100 health of a hunter, before armour.

## Life

- 500 health, about 4 blocks high and 6 long. Only its spawn egg or a command makes it appear. It never despawns, except in peaceful.
- It attacks players on sight, and runs faster than they walk. No knockback, no fall damage.
- Below 30 % of its health it runs away for 6 seconds, once in its life, then comes back.
- It leaves feathers, amethyst shards and 40 experience. A broken tail drops 3 more shards at once.

## Attacks

| Move | From | Damage | Guard | Signal | Answer |
|---|---|---|---|---|---|
| KICK | in front, 3.4 blocks | 30 | weak | one leg rises | guard |
| SWEEP | around, 4 blocks | 35 | medium | crouches, tail to the side | roll |
| POUNCE | 4.5 to 11 blocks | 55, heavy | strong | crouches on its tail, crystals turn red | roll or tackle |
| SHARDS | in front, 2.5 to 6.5 blocks | 25, and 15 of the void | medium | tail and head rise, sparks on the ground | step aside |

- KICK, SWEEP and SHARDS follow the difficulty, like the blows of the creatures of the game. POUNCE does not.
- Each move hurts a player once. Walls stop them. It no longer turns from `lockFrom` on.
- It never repeats an attack while another one suits the distance.

## Parts

- HEAD is the weak one, then TAIL for a blade. LEG and BODY resist. THUNDER is its weak element. See `hit_zones.json`.
- 130 damage on the TAIL breaks the crystals: it staggers for 70 ticks, hurting nobody. From then on no POUNCE nor SHARDS, a short
  and weak sweep (15), slower legs, longer rests. The broken tail shows, and is saved.

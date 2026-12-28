# BloodClaw (entity `wyverncraft:bloodclaw`)

A long, lean, red predator on four legs, with six blades folded along each ankle and a tail that ends in bones. `beast/rules` holds every number:
`BloodClawMove` its attacks, `BloodClawMind` its choices, `BloodClawTemper` its moods, `beast/BloodClawBody` its parts; `harm/rules/Wounds` the
bleeding. Damage counts out of the 100 health of a hunter, before armour. Distances are those of an ordinary one, 2.6 blocks high and nearly
9 long; it goes from 2.35 to 3.1, and `/summon wyverncraft:bloodclaw ~ ~ ~ {Height:3f}` chooses.

550 health. Territory, hunt, appearing and carving are those of every beast: `hunt-contract.md`.

## Attacks

Prepares / strikes / recovers, in seconds. It follows its target only while it prepares.

| Move | Rhythm | Damage | What it does |
|---|---|---|---|
| SLASH | 0.4 / 0.5 / 0.5 | 14 + 14 | two slashes in front, a step with each; bleeding |
| BITE | 0.5 / 0.4 / 0.8 | 45 | straight rush over 8 blocks, pushes |
| FEINT | 0.3 / 0.9 / 0.7 | 30 | hops back 5 blocks, then bites whoever followed |
| POUNCE | 0.6 / 0.7 / 0.8 | 30 | leap up to 12 blocks, 3 around the landing; bleeding |
| RICOCHET | 2.3 / 0.5 / 1.2 | 60, throws | needs a wall 4 blocks high within 10: clings to it for 2 s, growls, then dives where its target was, 4 blocks around; bleeding |
| SWEEP | 0.5 / 0.5 / 0.9 | 45 | its tail goes all around at ground level, 6 blocks; can be jumped over |
| SLAM | 0.9 / 0.3 / 1.5 | 60, throws; 25 for the wave | falls on its claws, which stay stuck; bleeding for the direct hit |
| FLURRY | 0.8 / 2.5 / 2 | 4 x 14, 45, 45 | fury only: four slashes, a rush, the tail |
| ROAR | 0.4 / 0.5 / 0.6 | none | when the fight begins and with each fury: 0.8 seconds of stun within 10 blocks |

- Closer than 4.6 blocks: SLASH 45, FEINT 20, SWEEP 20 (40 with two hunters on its sides or behind), SLAM 15. Up to 8: BITE 50, POUNCE 30,
  RICOCHET 20. Up to 16: POUNCE 40, RICOCHET 40, zigzags closer 20. Further it only runs. Without a wall, POUNCE takes the place of RICOCHET.
- 6 times in 10 it goes on with a second attack: SLASH then BITE, FEINT then SLASH, POUNCE then SWEEP. Then it turns around its target for 1 to 2
  seconds. Never three times the same in a row.
- It prefers a target who bleeds, and waits half as long before it comes back to one.

## Moods

1. While it hunts nobody, meat on the ground (`#minecraft:meat`) draws it.
2. **Fury** at each quarter of its health lost, for 45 seconds: 25 % faster, 20 % stronger, preparations 25 % shorter (never under 0.3 seconds), takes
   15 % more damage. Always chains: SLASH SLASH BITE, RICOCHET SWEEP BITE, POUNCE SLASH FEINT SLAM.
3. **Exhaustion** after each fury, for 15 seconds: slow, only SLASH and BITE, no chain, recoveries twice as long.
4. **Feast**, once, after an exhaustion below 40 % of its health: runs to a piece of meat, or leaves with one of its own, and eats for 4 seconds. Any
   damage stops it. If it finishes, it is in fury again and FLURRY is twice as likely.
5. **Agony** below 10 %: limps home, and only attacks within 5 blocks.

## Bleeding

Three claws in 10 seconds (two in its fury, one more for each broken foreleg) open a wound for 12 seconds: 1.5 health each second, twice as much while
sprinting or attacking. It closes after 4 seconds crouched without moving, or with cooked meat (`#c:foods/cooked_meat`).

## Parts

| Part | Breaks after | Then |
|---|---|---|
| each foreleg | 80 | it falls on its side; SLAM 40 % weaker, more claws needed to bleed; gives claws |
| head | 110 | bites 20 % weaker; gives fangs |
| tail | 110 | its last two lengths fall and are carved on the ground, once by each hunter, for tail spurs; SWEEP reaches 4 blocks |

`{PartDamage:{head:200f,tail:200f,left_foreleg:200f,right_foreleg:200f}}` shows them broken, `{Temper:[I;1,900,3,0,0]}` its fury.

## What it is for

Hide, claws, fangs and tail spurs make its armour and its great sword at the Forge, and reinforce any armour: prices in `forge-contract.md`. The armour,
`armour-contract.md`, is stronger on a wounded hunter. The great sword, `damage-contract.md`, is a cleaver of its bone: raw 100, affinity +15 %.

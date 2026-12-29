# Galevolt (entity `wyverncraft:galevolt`)

A golden wyvern that lives on lightning: it walks on its hind legs and its wings, folds two long horns in front of its muzzle to aim, and flies for a part
of the fight. `beast/rules/GalevoltMove` holds its attacks, `beast/GalevoltBody` its parts, `beast/Fulgurite` the glass it leaves. Damage counts out of the
100 health of a hunter, before armour. Distances are those of an ordinary one, 7 blocks high; it goes from 6.3 to 8, and
`/summon wyverncraft:galevolt ~ ~ ~ {Height:7.5f}` chooses.

800 health. Territory, hunt, appearing and carving are those of every beast: `hunt-contract.md`. It lives in deserts, badlands and savannas
(`#wyverncraft:spawns_galevolt`): 5 on a clear day, 3 on a clear night, 5 in the rain, **14 in a storm**. Its contract has 4 stars.

## Attacks

Prepares / strikes / recovers, in seconds. It follows its target only while it prepares. "Thunder" adds the element to the blow.

| Move | Rhythm | Damage | What it does |
|---|---|---|---|
| LEFT_SWEEP, RIGHT_SWEEP | 0.9 / 0.2 / 1.1 | 35 | one wing mows the ground in front, 8.5 blocks |
| LEFT_SLAM, RIGHT_SLAM | 1.3 / 0.1 / 1.8 | 60, throws | one wing goes up, stays there, then falls; 8 blocks, narrow |
| HORN_CHARGE | 1.2 / 1 / 1.5 | 55 | horns folded, runs straight ahead |
| TAIL_SWEEP | 0.9 / 0.5 / 1.4 | 40 | its whole body turns once, 10 blocks; can be jumped over |
| LEAP | 1.9 / 0.1 / 1.5 | 60, throws | jumps, turns in the air and falls on one wing, 6.5 blocks around |
| PIN | 1 / 0.3 / 2.9 | 15, 25, then 20 | falls on its target with both wings and holds it: a bite, a shock, then lets go 1.9 seconds after the first hit began |
| DISCHARGE | 1 / 0.2 / 1.2 | 30, thunder | a burst all around, 7.5 blocks |
| BEAM | 4.6 / 2 / 1.8 | 55, thunder | the horns fold, lightning falls on it and gathers between them, then a straight beam of 32 blocks |
| ULTIMATE | 7.2 / 3 / 0.8 | 95, thunder, throws | always from the sky, without moving: the organs of the neck come out while it gathers. It aims 6.6 seconds in, when it has gathered everything, at where its target is, then a much larger beam of 40 blocks goes there and follows nobody |
| AIR_BEAM | 3.8 / 1.7 / 1.1 | 45, thunder | the beam, from the sky, 40 blocks |
| DIVE | 1.5 / 0.1 / 1.8 | 60, throws | falls from the sky on its target, 6.5 blocks around, and stays on the ground |
| SWOOP | 0.9 / 1.2 / 0.9 | 40 | glides low through its target, both blades out, then climbs again |

It also has moves that hurt nobody: ROAR 2.5 seconds, STAGGER 3 when a part breaks, TAKEOFF 1.8, LANDING 2, FALL as long as it takes, CRASH 6 on its side
once it has been shot down, EXHAUSTED 4 on the ground after the ULTIMATE, once it has landed. The last two are the best moments to strike: while EXHAUSTED, its head and its body take 30 % more damage.

## In the air

- It takes off by itself after 7 seconds on the ground, 3.5 more for each broken wing, flies for up to about 28 seconds, attacks five or six times from there, then lands. A DIVE
  brings it down too, never before its third attack. About 60 % of a fight is in the sky.
- With nobody to fight, it flies around its home for about a minute, rests for about 18 seconds on the ground, then leaves again: 70 % of its time in the sky.
- A part that breaks, or 8 % of its health lost in one flight, shoots it down: FALL, then CRASH.

## Its storm

Each of its beams raises a thunderstorm (`beast/BeastStorm`): the sky turns dark while it gathers, and the storm ends 10 seconds after the beam. The weather is that of
the whole server and comes back as it was. A storm that was already there is left alone. Its own storm neither charges it faster nor makes more of them appear.
The lightning that falls on it hurts nobody. `raises_storm` in the server settings turns it off.

## Charge

From 0 to 100. It grows during the fight; faster under a storm, when it drags its tail over sand, and with each thunder attack. Each broken part lowers the most it holds by 10 and takes 20.

| Level | From | What is seen, what it changes |
|---|---|---|
| NORMAL | 0 | nothing glows, the organs of its neck are hidden |
| CHARGING | 25 | small blue arcs, its horns begin to glow |
| CHARGED | 60 | fulgurite on its wings and tail; its strongest attacks |
| OVERCHARGED | 100 | the organs of its neck are out: the ULTIMATE is next: from the ground it takes off for it at once, except under a roof, where it keeps it. It spends everything, then it lands and EXHAUSTED follows |

**Rage** at 60 % and at 25 % of its health: preparations 20 % shorter, 15 % more damage, shorter pauses, up to three attacks in a row.

## Fulgurite

Charged wings or a tail dragged over sand (`#minecraft:sand`) melt it: a small block of blue glass, `wyverncraft:fulgurite`, that gives a little light and
stops nobody.

- A hunter shatters it by hand, or by running or rolling through it with the weapon out. Each one takes **8 of charge** from every Galevolt within
  32 blocks. The beast itself and other creatures do not break it.
- It gives one `galevolt_fulgurite` 1 time in 20, only to a player. It has no item of its own.
- It crumbles by itself after 60 to 70 seconds, also after a restart, and goes with the sand under it.
- `mobGriefing` off: none is left at all.

## Parts

| Part | Breaks after | Then |
|---|---|---|
| head | 150 | gives horns |
| each wing | 130 | it flies less; gives talons |
| tail | 150 | its end falls and is carved on the ground, once by each hunter, for fulgurite |

Each broken part lowers what it can hold, so the ULTIMATE is weaker: 95 for a full 100. The other beams stay as strong. Its body and its legs do not break. Hit zones, in `entity_type/hit_zones.json`: the head then the wings are its weak spots. Thunder does nothing to it; ice
is the best element, then water.

`{PartDamage:{head:200f,tail:200f,left_wing:200f,right_wing:200f}}` shows them broken.

## What it is for

Its body is carved 4 times: plates mostly, talons, rarely a horn. Plates, horns, talons and fulgurite reinforce any armour at the Forge, for the points of
`forge-contract.md`. They also make its armour and its great sword: `armour-contract.md`.

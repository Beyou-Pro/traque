# Damage

`damage/rules` is plain Java and holds the only formula:

    physical  = raw x motion x zone / 100 x critical
    elemental = element / 10 x element coefficient x zone / 100
    total     = physical + elemental, each rounded once to a tenth, so that the numbers shown add up

Sharpness is one more factor, see below. The skills of the weapon change `raw` first, see `armour-contract.md`:

    raw      = (raw of the weapon x raw_factor + raw of the skills) x power x scale
    element  = element of the weapon x element_factor + element of the skills, at most the greater of + 400 and x 2.3
    affinity = affinity of the weapon + affinity of the skills, between -100 and 100

`scale` is named by the weapon, `greatsword_v1` by default, and is 1: the numbers of the great swords are already true ones, so nothing
changes without a skill. Another family of weapons can have its own. Affinity adds up before the single draw of a blow. What the armour of a player takes away from a blow is in `armour-contract.md` too.

## Three features

1. **Formula and zones.** Every attack has a motion value, every weapon its raw strength and physical type, every body part
   its zones. With raw 100 and an ordinary zone of 50, every attack does exactly the damage it did in 0.4.1.
2. **Elements.** FIRE, WATER, THUNDER, ICE, VOID. Ember greatsword.
3. **Affinity.** Critical and feeble hits. Keen greatsword.

## Attacks

| Attack | Motion, by charge level |
|---|---|
| Cleaves | 20 32 48 72 % / 24 40 60 88 % / 36 64 100 150 % |
| Upswing | 24 38 56 84 % |
| Sweep, bound | 14 %, 30 % |
| Tackle, kick | 10 %, 4 %, always CRUSHING, without element |

Element coefficient of a blade attack: 0.4 + motion. A slow charged blow carries more of it than a tap, yet quick blows keep
a use. So a weapon that gives up 10 % of raw for an element is as good on an ordinary body, better on a sensitive one, worse
on a resistant one.

## Weapons

Data component `wyverncraft:weapon_stats` on the item (persistent, synchronised), so `/give` and data packs can change it.
A great sword is what is in the item tag `wyverncraft:greatswords`; no code compares with one given item any more.
A tagged item without stats counts as raw 100, SEVERING.
Putting another greatsword in the weapon slot while one is out puts it on the back: it has to be drawn. Stats are read when a blow lands.

| Item | Raw | Element | Affinity |
|---|---|---|---|
| `hunters_greatsword` | 100 | none | 0 |
| `ember_greatsword` "Grande épée de braise" | 90 | FIRE 300 | 0 |
| `keen_greatsword` "Grande épée effilée" | 90 | none | +40 % |
| `bloodclaw_greatsword` "Grande épée du BloodClaw" | 100 | none | +15 % |
| `galevolt_greatsword` "Grande épée du Galevolt" | 100 | THUNDER 350 | 0 |

The hammer of the same name (`ember_hammer`, `bloodclaw_hammer`...) has the same numbers, but it is CRUSHING.

Every great sword carries Attack 1 and two weapon sockets, so a new one hits with 103 or 93 of raw.

A critical hit multiplies the physical part by 1.25, more with Master's blow. It leaves the element as it is without Elemental critical.
A feeble one, x 0.75, is the same for everybody.

The tooltip shows raw, type, element with its colour, affinity when it is not 0.

## Creatures

- NeoForge data map `wyverncraft:hit_zones` on entity types, sent to clients for the wheel: for each creature, the zones of its parts by name (`head`, `body`,
  `arm`), `body` being used for a part that is not described and for creatures without parts. Reloads with `/reload`.
  Unknown names or values out of 0..100 are refused with a clear message.
  In any data pack, the file is `data/wyverncraft/data_maps/entity_type/hit_zones.json`:

      {"values": {"minecraft:cow": {"head": {"severing": 60, "fire": 20}, "body": {"severing": 50}}}}

  In a described part, a physical type left out is 50 and an element left out is 0. A wrong file is reported in the log and
  ignored as a whole; the others still count.
- Creatures that nobody described use `HitZones.DEFAULT`. One immune to fire in the game takes no FIRE damage.
- `BodyPart` no longer holds numbers. Sparring dummy: head 75, body 50, arm 30 for the three physical types;
  FIRE 30 on the head, 20 on the body, 5 on the arms; WATER 5, THUNDER 15, ICE 10, VOID 0 everywhere.
  Training dummy: ordinary, 15 for every element.
- A blow that is not ours (vanilla weapon, arrow) on a part: multiplied by the zone / 50; arrows PIERCING, axes and swords
  SEVERING, the rest CRUSHING.
- What the game does next (armour of vanilla mobs, resistance) applies to the total.
- Against another hunter the total counts five times, see `base-contract.md`.

## Shown to players

- Dummies tell nearby clients each blow: physical and elemental damage really dealt, element, part, critical, physical type
  and zone quality (weak from 60, hard below 40).
- Numbers: the physical one looks as in 0.4.1. The elemental one, smaller, in the colour of its element, right beside it.
  Critical: a distinct, stronger look. Feeble: a dull one. Recognisable without colour alone.
- Above the hotbar of the attacker, each blow on a dummy: `Tête : 101.3 tranchant + 17.1 Feu, critique`. The summary comes later
  as before.
- Impacts of an elemental blade: a few particles of the element, for everyone around. No burning yet, that is for the ailments.

## Sharpness (0.5.1)

    physical  = raw x motion x zone / 100 x sharpness x critical
    elemental = element / 10 x element coefficient x zone / 100 x sharpness (elemental)

| Level | Physical | Elemental |
|---|---|---|
| Red | 0.50 | 0.25 |
| Orange | 0.75 | 0.50 |
| Yellow | 1.00 | 0.75 |
| Green | 1.05 | 1.00 |
| Blue | 1.20 | 1.0625 |
| White | 1.32 | 1.15 |

- Not to be confused with the physical type SEVERING, called "coupant" / "cutting" for players from now on.
  "Tranchant" / "Sharpness" is only this.
- Only blows of the blade use it and wear it. The shoulder and the foot neither profit nor suffer.
- `Edge` on each weapon (component `wyverncraft:edge`, a list of points per level), points lost in `wyverncraft:edge_lost` (0 when absent).
  Hunter's: 30 30 40 50 (green at best). Ember: 30 30 40 40 20 (blue). Keen: 20 20 30 30 30 30 (white).
  BloodClaw: 20 30 40 30 20 (blue). Galevolt: 20 30 40 40 20 (blue).
- A blow costs one point however many creatures it hits, two if one of the parts hit is hard. Nothing on a miss, nothing when
  nothing was hurt. Creative players wear it too, or nobody could try it there.
- It never breaks: at worst, red.
- The level is read when the blow lands, before the wear.
- Longer edge: 10 to 50 points above those of the weapon, for the equipped one only. The component `wyverncraft:hidden_edge` lists them by level;
  what is beyond goes to its last level, and a weapon without it makes its best level longer. Hunter's and BloodClaw: 20 green, 30 blue. Elemental and Galevolt: 20 blue, 30
  white. The wear is counted apart, so taking the jewel out and putting it back gives nothing.

### Whetstone (`wyverncraft:whetstone`)

- Hold right click for 3 seconds with the stone, in either hand, weapon on the back: the equipped weapon is sharpened, and only it. Walking slowly is allowed; being hurt or letting go stops it, without gain.
- Quick sharpening: 2 seconds, then 1. Lasting polish: no wear for 30, 60 or 90 seconds after, for this weapon.
- Whole edge at once, the stone is not used up. Nothing happens on a sharp weapon. Stone sound while grinding, clear ring at the end.
- Recipe: one flint above one smooth stone.

### Shown to players

- Tooltip: `Tranchant : Vert (x1.05)` in its colour, and under it a bar with one coloured length per level, the lost part dark.
- Under the icon of the item, like the wear of a vanilla tool: the points left in the current level, in the colour of that level.
- Top left, under the stamina: a gauge while a weapon is equipped, drawn or not. Current level readable at a
  glance, how much of it is left, what comes after. A short signal when a level is lost, with a sound for its owner only.

## One great sword per element (0.5.1)

Same strength as the ember one, so that only the element makes the difference: raw 90, element 300, affinity 0,
edge 30 30 40 40 20.

| Item | Element | French name |
|---|---|---|
| `ember_greatsword` | FIRE | Grande épée de braise |
| `tide_greatsword` | WATER | Grande épée des marées |
| `storm_greatsword` | THUNDER | Grande épée d'orage |
| `frost_greatsword` | ICE | Grande épée de givre |
| `void_greatsword` | VOID | Grande épée du néant |

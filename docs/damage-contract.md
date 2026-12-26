# Damage

`damage/rules` is plain Java and holds the only formula:

    physical  = raw x motion x zone / 100 x critical
    elemental = element / 10 x element coefficient x zone / 100
    total     = physical + elemental, each rounded once to a tenth, so that the numbers shown add up

Sharpness, skills and buffs will be one more factor each, once they exist.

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

Data component `traque:weapon_stats` on the item (persistent, synchronised), so `/give` and data packs can change it.
A great sword is what is in the item tag `traque:greatswords`; no code compares with one given item any more.
A tagged item without stats counts as raw 100, SEVERING.
Taking another greatsword in hand while one is out puts it on the back: it has to be drawn. Stats are read when a blow lands.

| Item | Raw | Element | Affinity |
|---|---|---|---|
| `hunters_greatsword` | 100 | none | 0 |
| `ember_greatsword` "Grande épée de braise" | 90 | FIRE 300 | 0 |
| `keen_greatsword` "Grande épée effilée" | 90 | none | +40 % |

The tooltip shows raw, type, element with its colour, affinity when it is not 0.

## Creatures

- NeoForge data map `traque:hit_zones` on entity types: for each creature, the zones of its parts by name (`head`, `body`,
  `arm`), `body` being used for a part that is not described and for creatures without parts. Reloads with `/reload`.
  Unknown names or values out of 0..100 are refused with a clear message.
  In any data pack, the file is `data/traque/data_maps/entity_type/hit_zones.json`:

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

## Shown to players

- Dummies tell nearby clients each blow: physical and elemental damage really dealt, element, part, critical, physical type
  and zone quality (weak from 60, hard below 40).
- Numbers: the physical one looks as in 0.4.1. The elemental one, smaller, in the colour of its element, right beside it.
  Critical: a distinct, stronger look. Feeble: a dull one. Recognisable without colour alone.
- Above the hotbar of the attacker, each blow on a dummy: `Tête : 101.3 tranchant + 17.1 Feu, critique`. The summary comes later
  as before.
- Impacts of an elemental blade: a few particles of the element, for everyone around. No burning yet, that is for the ailments.

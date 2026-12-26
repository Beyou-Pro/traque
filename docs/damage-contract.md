# Damage

`damage/rules` is plain Java and holds the only formula:

    damage = raw x motion x zone / 100, rounded once to a tenth

Sharpness, skills and buffs will be one more factor each, once they exist.

## Feature

- **Formula and zones.** Every attack has a motion value, every weapon its raw strength and physical type, every body part
  its zones. With raw 100 and an ordinary zone of 50, every attack does exactly the damage it did in 0.4.1.

## Attacks

| Attack | Motion, by charge level |
|---|---|
| Cleaves | 20 32 48 72 % / 24 40 60 88 % / 36 64 100 150 % |
| Upswing | 24 38 56 84 % |
| Sweep, bound | 14 %, 30 % |
| Tackle, kick | 10 %, 4 %, always CRUSHING |

## Weapons

Data component `traque:weapon_stats` on the item (persistent, synchronised), so `/give` and data packs can change it.
A great sword is what is in the item tag `traque:greatswords`; no code compares with one given item any more.
A tagged item without stats counts as raw 100, SEVERING.

| Item | Raw |
|---|---|
| `hunters_greatsword` | 100 |

The tooltip shows raw and type.

## Creatures

- NeoForge data map `traque:hit_zones` on entity types: for each creature, the zones of its parts by name (`head`, `body`,
  `arm`), `body` being used for a part that is not described and for creatures without parts. Reloads with `/reload`.
  Unknown names or values out of 0..100 are refused with a clear message.
  In any data pack, the file is `data/traque/data_maps/entity_type/hit_zones.json`:

      {"values": {"minecraft:cow": {"head": {"severing": 60}, "body": {"severing": 50}}}}

  In a described part, a physical type left out is 50. A wrong file is reported in the log and
  ignored as a whole; the others still count.
- Creatures that nobody described use `HitZones.DEFAULT`.
- `BodyPart` no longer holds numbers. Sparring dummy: head 75, body 50, arm 30 for the three physical types.
  Training dummy: ordinary.
- A blow that is not ours (vanilla weapon, arrow) on a part: multiplied by the zone / 50; arrows PIERCING, axes and swords
  SEVERING, the rest CRUSHING.
- What the game does next (armour of vanilla mobs, resistance) applies to the total.

## Shown to players

- Dummies tell nearby clients each blow: damage really dealt, part, physical type
  and zone quality (weak from 60, hard below 40).
- Numbers: they look as in 0.4.1.
- Above the hotbar of the attacker, each blow on a dummy: `Tête : 101.3 tranchant`. The summary comes later
  as before.

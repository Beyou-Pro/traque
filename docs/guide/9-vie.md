# 9. Vie et dégâts reçus

Ce que le joueur doit constater est dans [base-contract.md](../base-contract.md).

## Qui fait quoi

| Fichier | Rôle |
|---|---|
| [HarmTaken](../../src/main/java/dev/wyverncraft/harm/HarmTaken.java) | **le seul endroit** où un coup reçu par un joueur est compté |
| [HarmProfile](../../src/main/java/dev/wyverncraft/harm/rules/HarmProfile.java) | ce qu'est un coup : échelle, éléments, garde |
| [HarmProfiles](../../src/main/java/dev/wyverncraft/harm/HarmProfiles.java) | trouve le profil d'une source |
| [harm.json](../../src/main/resources/data/wyverncraft/data_maps/damage_type/harm.json) | les profils de Minecraft |
| [Health](../../src/main/java/dev/wyverncraft/vitals/Health.java) | la vie maximum, et la conversion des anciennes sauvegardes |
| [Recovery](../../src/main/java/dev/wyverncraft/vitals/Recovery.java) | vie rouge, repas, usure de l'endurance, à chaque tick |
| [Remedies](../../src/main/java/dev/wyverncraft/vitals/Remedies.java) | ce que les talents changent aux soins, au poison, à ce qu'on mange et boit |
| [SupplyItem](../../src/main/java/dev/wyverncraft/vitals/SupplyItem.java) | ration, potion, repas |

## Le trajet d'un coup reçu

1. Un coup touche le joueur : `LivingIncomingDamageEvent`, écouté par `HarmTaken`.
2. `HarmProfiles.of` cherche son profil : la source elle-même (`HarmSource`, pour `Strike` et `BeastBlows`), puis le nom du type de
   dégât, puis ses tags, puis le profil inconnu.
3. Si Minecraft va ignorer le coup (trop tôt après un autre), rien d'autre ne se passe.
4. `Guards.through` donne la part qui passe la garde ou le tacle, et la fait payer.
5. `Protection.taken` multiplie par l'échelle et applique défense et résistances. Puis vient le tirage de Bonne étoile.
6. Minecraft continue avec ce nombre : ses propres réductions sont mises à zéro, puis viennent l'absorption, la vie, le totem ou la mort.
7. `Recovery.onDamaged` transforme en vie rouge la moitié de ce qui a vraiment été perdu.

## Les règles à garder

- **Ne multiplie jamais par 5 ailleurs.** L'échelle est dans le profil : 5 pour Minecraft, 1 pour nos créatures.
- **Ne change pas la vie maximum ailleurs que dans `Health`** : les autres modificateurs sont enlevés à chaque tick.
- Pour soigner un joueur : `player.heal`, en points sur 100. Le talent Récupération s'y ajoute seul, dans `Remedies`.
- Pour changer l'endurance hors d'une action : `Combat.changeStamina`, qui prévient le client.
- Un monstre appelle `Recovery.engage(joueur)` à chaque tick où il le chasse. `GreatBeast` le fait pour tous.

## Les tests

`HarmProfilesTest`, `ProtectionTest`, `StaminaTest`, `VitalsTest` pour les règles ; `VitalsGameTests`, `ArmourGameTests` et `GuardGameTests` en jeu.

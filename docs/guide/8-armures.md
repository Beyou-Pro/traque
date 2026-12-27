# 8. Armures

Ce que le joueur doit constater est dans [armour-contract.md](../armour-contract.md). La liste des talents, faits et proposés, est dans
[talents.md](../talents.md).

## Ce qui existe, ce qui n'existe pas encore

| En place | Pas encore |
|---|---|
| casque, plastron, jambières et bottes dans les cases de Minecraft ; ceinture et talisman dans les nôtres | des ensembles de monstres |
| défense et résistances, positives ou négatives | des coups élémentaires chez les monstres |
| talents d'arme et d'armure, ensembles à paliers, groupes | un ensemble ou un groupe livré qui donne un bonus |
| cinq talents : Attaque, Œil vif, Fil préservé, Souffle, Régénération d'endurance | les autres talents de la liste |
| emplacements, quatre joyaux de rang I, deux talismans, renforcement | des joyaux et des emplacements de rang II et plus |

## Qui fait quoi

| Fichier | Rôle |
|---|---|
| [Place](../../src/main/java/dev/wyverncraft/equipment/Place.java) | nos trois emplacements : arme, ceinture, talisman |
| [Equipment](../../src/main/java/dev/wyverncraft/equipment/Equipment.java) | ce qu'ils contiennent : sauvegarde, mort, messages aux autres joueurs |
| [OldArmour](../../src/main/java/dev/wyverncraft/equipment/OldArmour.java) | déplace l'armure des mondes de la 0.8.0 et de la 0.9.0 |
| [ArmourPiece](../../src/main/java/dev/wyverncraft/armour/rules/ArmourPiece.java) | les valeurs d'une pièce |
| [Skill](../../src/main/java/dev/wyverncraft/armour/rules/Skill.java), [SkillParameter](../../src/main/java/dev/wyverncraft/armour/rules/SkillParameter.java) | un talent et ce que ses niveaux changent |
| [ArmourSet](../../src/main/java/dev/wyverncraft/armour/rules/ArmourSet.java), [ArmourGroup](../../src/main/java/dev/wyverncraft/armour/rules/ArmourGroup.java) | les bonus d'un ensemble, d'un groupe |
| [Socket](../../src/main/java/dev/wyverncraft/armour/rules/Socket.java), [Jewel](../../src/main/java/dev/wyverncraft/armour/rules/Jewel.java), [Reinforcement](../../src/main/java/dev/wyverncraft/armour/rules/Reinforcement.java) | emplacement, joyau, renforcement |
| [Worn](../../src/main/java/dev/wyverncraft/armour/rules/Worn.java) | **l'addition de tout ce qui est porté** |
| [Protection](../../src/main/java/dev/wyverncraft/armour/rules/Protection.java) | la formule de défense, écrite à ce seul endroit |
| [ArmourData](../../src/main/java/dev/wyverncraft/armour/ArmourData.java) | comment tout cela s'écrit dans les fichiers, anciens formats compris |
| [Armour](../../src/main/java/dev/wyverncraft/armour/Armour.java) | les composants d'objet, et le total d'un joueur |
| [HarmTaken](../../src/main/java/dev/wyverncraft/harm/HarmTaken.java) | applique la formule aux dégâts reçus |
| [EquipmentTooltip](../../src/main/java/dev/wyverncraft/client/EquipmentTooltip.java) | l'infobulle |
| [ArmourModel](../../src/main/java/dev/wyverncraft/client/ArmourModel.java), [BeltLayer](../../src/main/java/dev/wyverncraft/client/BeltLayer.java) | l'armure sur le corps |

Partout dans le code, `Armour.worn(joueur)` donne le total : `.defence()`, `.resistance(Element.FIRE)`, `.level("wyverncraft:attack")`,
`.value(SkillParameter.AFFINITY)`. Il fonctionne sur le serveur et chez les clients qui voient ce joueur, et ne refait l'addition que si une
pièce a changé.

## La formule

```
part physique  = part x 80 / (80 + défense)
part d'élément = part x (1 - résistance / 100)
dégâts reçus   = dégâts x échelle x (parts réduites x garde + part directe)
```

| Défense portée | 0 | 20 | 37 | 80 | 160 | 240 |
|---|---|---|---|---|---|---|
| Dégâts reçus | 100 % | 80 % | 68 % | 50 % | 33 % | 25 % |

Le tableau vaut pour un coup entièrement physique.

**Exemple :** le bond du Corvalith fait 55. Avec l'ensemble d'arpenteur (37), il reste 55 x 80 / 117 = **37.6**. Ses éclats font 40,
dont 15 du néant : 25 x 80 / 117 + 15 = **32.1**.

- La résistance compte entre -100 (dégâts doublés) et 75 (un quart).
- L'armure de Minecraft ne réduit plus rien elle-même. Chaque pièce sans composant `wyverncraft:armour` donne une défense de
  2 x armure + robustesse. Une élytre ne donne rien.
- Chute, faim et noyade ignorent tout. Un feu entier ne regarde que la résistance au feu, pas la défense.
- Les enchantements de protection et l'effet Résistance ne comptent pas pour un joueur.

## Essayer sans recompiler

```
/give @s wyverncraft:wayfarer_chestplate[wyverncraft:armour={defence:30,resistances:{fire:25,ice:-20},skills:{"wyverncraft:constitution":3},sockets:[{kind:"armour",tier:1}]}]
```

## Les familles de talents

Chaque talent est d'arme ou d'armure. L'arme équipée ne donne que des talents d'arme ; les cinq pièces, les ensembles et les groupes que des
talents d'armure ; le talisman donne les deux. Un niveau posé sur le mauvais objet y reste écrit, l'infobulle le signale, et il ne fait rien :
c'est le cas d'une vieille armure avec Attaque.

## Ajouter une pièce

1. `Wyverncraft.java` : une ligne `armour("monset_helmet", ArmorItem.Type.HELMET, "helmet", défense, talents)`, puis l'ajouter à la liste
   `ARMOUR`. Le mot entre guillemets est la forme : `helmet`, `chest`, `leggings`, `boots` ou `gloves`. Les méthodes `armour` et `wayfarer` donnent les
   résistances, l'apparence et le nom de l'arpenteur : pour un deuxième ensemble, en faire des paramètres.
2. Une ceinture est un `BeltItem`, à ajouter au tag `data/wyverncraft/tags/item/belts.json`. **Sans cela, aucune case ne l'accepte.**
   Les autres pièces n'ont besoin d'aucun tag : leur type suffit à Minecraft.
3. `lang/en_us.json` et `lang/fr_fr.json` : `item.wyverncraft.monset_helmet`.
4. `models/item/monset_helmet.json`, copié d'une pièce de l'arpenteur.
5. Ses recettes de fabrication et de renforcement : voir [Forge](10-forge.md).
6. `AssetsTest` : l'ajouter à la liste.

## Ajouter un talisman ou un joyau

Une ligne `talisman(...)` ou `jewel(...)` dans `Wyverncraft.java`, puis les étapes 3 à 6. Un talisman va aussi dans `tags/item/talismans.json`. L'icône est
un dessin de [make_jewels.py](../../tools/make_jewels.py).

## Ajouter un ensemble ou un groupe

1. `data/wyverncraft/wyverncraft/armour_set/monset.json` (le nom du mod est bien là deux fois) :

   ```json
   {"version": 2, "tiers": [
     {"pieces": 2, "skills": {"wyverncraft:constitution": 1}},
     {"pieces": 4, "skills": {"wyverncraft:constitution": 2}}
   ]}
   ```

   Le palier le plus haut **remplace** les autres : avec quatre pièces, celui-ci donne 2 niveaux. L'ancien format, avec `bonuses`, se lit encore,
   et ses bonus s'ajoutent. Seules les cinq pièces d'armure comptent.
2. Un groupe : `armour_group/mongroupe.json`, `{"pieces": 3, "skills": {...}}`. Chaque pièce dit ses groupes dans son composant.
3. Les deux fichiers de langue : `armour_set.wyverncraft.monset`, `armour_group.wyverncraft.mongroupe`.
4. [make_armour.py](../../tools/make_armour.py) : une ligne dans `SETS` avec ses couleurs, puis `python3 tools/make_armour.py`. Il fabrique la texture portée et
   les icônes. Tous les ensembles partagent la même forme ; une autre forme demanderait une autre géométrie.
5. Ses pièces, comme ci-dessus.

Un bonus est toujours un talent d'armure. Un effet propre à un ensemble se fait donc avec un talent que seul cet ensemble donne.

## Ajouter un talent

1. `data/wyverncraft/wyverncraft/skill/montalent.json` :

   ```json
   {"family": "armour", "levels": [{"fixed_cost": 0.9}, {"fixed_cost": 0.8}]}
   ```

   Chaque niveau dit **tout** ce qu'il change, pas ce qu'il ajoute au précédent. Les mots possibles sont dans `SkillParameter`.
2. Les deux fichiers de langue : `skill.wyverncraft.montalent`.

Si un paramètre existant suffit, c'est fini : aucun code. Sinon :

3. `SkillParameter` : le nouveau paramètre et ses bornes.
4. L'effet, là où il agit : `Armour.worn(joueur).value(SkillParameter.MON_PARAMETRE)`. `Strike.of` et `Rolls.cost` montrent comment faire.
   [talents.md](../talents.md) dit où brancher chaque talent proposé.
5. S'il change une durée ou une règle de `CombatRules`, le client et le serveur doivent lire la même valeur, sinon l'anticipation se trompe : la passer
   en paramètre de la règle, comme `rollCost`.

Les fichiers de talents, d'ensembles et de groupes se lisent au chargement du monde : `/reload` ne suffit pas.

## Les tests

`WornTest` (addition, familles, maximum, paliers), `ReinforcementTest`, `ProtectionTest` (formule), `ArmourDataTest` (fichiers), `ArmourGameTests` (cases, mort, anciens
mondes, dégâts), `SkillGameTests` (effet réel de chaque talent). Les talents et bonus inventés pour les tests sont dans `src/probe/resources/data/probe` ; le cœur de
la mer y sert de talisman. Rien de cela n'est dans le jar.

# 8. Armures

Ce que le joueur doit constater est dans [armour-contract.md](../armour-contract.md). La liste des talents à valider est dans
[talents.md](../talents.md).

## Ce qui existe, ce qui n'existe pas encore

| En place | Pas encore |
|---|---|
| six emplacements : casque, plastron, gants, ceinture, jambières, talisman | un talisman à fabriquer |
| défense et résistances, positives ou négatives | des coups élémentaires chez les monstres |
| addition des talents, niveau maximum, bonus de set | des objets qui en donnent |
| le talent Attaque (7 niveaux, +3 % de puissance chacun) | les effets des autres talents |
| l'ensemble d'arpenteur, sans talent ni bonus | d'autres ensembles |

## Qui fait quoi

| Fichier | Rôle |
|---|---|
| [Place](../../src/main/java/dev/wyverncraft/equipment/Place.java) | la liste des emplacements, l'arme comprise |
| [Equipment](../../src/main/java/dev/wyverncraft/equipment/Equipment.java) | ce qui est porté : sauvegarde, mort, messages aux autres joueurs |
| [HunterSlot](../../src/main/java/dev/wyverncraft/equipment/HunterSlot.java) | une case dans l'inventaire |
| [ArmourPiece](../../src/main/java/dev/wyverncraft/armour/rules/ArmourPiece.java) | les valeurs d'une pièce |
| [ArmourSet](../../src/main/java/dev/wyverncraft/armour/rules/ArmourSet.java) | les bonus d'un ensemble |
| [Worn](../../src/main/java/dev/wyverncraft/armour/rules/Worn.java) | **l'addition de tout ce qui est porté** |
| [Protection](../../src/main/java/dev/wyverncraft/armour/rules/Protection.java) | la formule de défense, écrite à ce seul endroit |
| [SkillEffects](../../src/main/java/dev/wyverncraft/armour/rules/SkillEffects.java) | les chiffres des talents |
| [Armour](../../src/main/java/dev/wyverncraft/armour/Armour.java) | le composant d'objet, la lecture des talents et des ensembles |
| [HarmTaken](../../src/main/java/dev/wyverncraft/harm/HarmTaken.java) | applique la formule aux dégâts reçus |
| [ArmourTooltip](../../src/main/java/dev/wyverncraft/client/ArmourTooltip.java) | l'infobulle |
| [ArmourLayer](../../src/main/java/dev/wyverncraft/client/ArmourLayer.java) | l'armure sur le corps |
| [HunterSlotFrames](../../src/main/java/dev/wyverncraft/client/HunterSlotFrames.java) | le panneau et les cadres |

Partout dans le code, `Armour.worn(joueur)` donne le total : `.defence()`, `.resistance(Element.FIRE)`, `.level("wyverncraft:attack")`.
Il fonctionne sur le serveur et chez les clients qui voient ce joueur.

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
  2 x armure + robustesse, si nous n'avons pas de pièce au même endroit : nos gants remplacent ses bottes, notre ceinture n'a pas d'équivalent.
- Chute, faim et noyade ignorent tout. Un feu entier ne regarde que la résistance au feu, pas la défense.
- Les enchantements de protection et l'effet Résistance ne comptent pas pour un joueur.

## Essayer sans recompiler

```
/give @s wyverncraft:wayfarer_chestplate[wyverncraft:armour={defence:30,resistances:{fire:25,ice:-20},skills:{"wyverncraft:attack":2}}]
```

## Ajouter une pièce

1. `Wyverncraft.java` : une ligne `armour("monset_helmet", "monset", défense, résistances)`, puis l'ajouter à la liste `ARMOUR`.
   Pour donner des talents, remplacer le `Map.of()` de la méthode `armour` par un paramètre : aucune pièce n'en avait besoin jusqu'ici.
2. Le tag de son emplacement, dans `data/wyverncraft/tags/item/` : `helmets`, `chestplates`, `gloves`, `belts`, `leggings` ou `talismans`.
   **Sans cela, aucune case ne l'accepte.** `talismans.json` est à créer : il n'y a pas encore de talisman.
3. `lang/en_us.json` et `lang/fr_fr.json` : `item.wyverncraft.monset_helmet`.
4. `models/item/monset_helmet.json`, copié d'une pièce de l'arpenteur.
5. Sa recette dans `data/wyverncraft/recipe/`, et son nom dans une avancée comme `advancement/recipes/combat/wayfarer.json` pour qu'elle
   apparaisse dans le livre de recettes.
6. `AssetsTest` : l'ajouter à la liste.

Un talisman est un objet ordinaire avec le composant : il n'a pas besoin d'`ArmourItem`, qui ne sert qu'à se voir sur le corps.

## Ajouter un ensemble

1. `data/wyverncraft/wyverncraft/armour_set/monset.json` (le nom du mod est bien là deux fois) :

   ```json
   {"bonuses": [
     {"pieces": 2, "skills": {"wyverncraft:attack": 1}},
     {"pieces": 4, "skills": {"wyverncraft:attack": 2}}
   ]}
   ```

   Les bonus s'ajoutent : avec quatre pièces, celui-ci donne 3 niveaux. Sans bonus : `{"bonuses": []}`.
2. Les deux fichiers de langue : `armour_set.wyverncraft.monset`.
3. [make_armour.py](../../tools/make_armour.py) : une ligne dans `SETS` avec ses couleurs, puis `python3 tools/make_armour.py`. Il fabrique la texture portée et
   les cinq icônes. Tous les ensembles partagent la même forme ; une autre forme demanderait une autre géométrie.
4. Ses pièces, comme ci-dessus.

Un bonus de set est toujours un talent. Un effet propre à un ensemble se fait donc avec un talent que seul cet ensemble donne.

## Ajouter un talent

1. `data/wyverncraft/wyverncraft/skill/montalent.json` : `{"max_level": 5}`.
2. Les deux fichiers de langue : `skill.wyverncraft.montalent`.
3. `SkillEffects` : son identifiant et ses chiffres, avec un test dans `ProtectionTest`.
4. L'effet, là où il agit : `Armour.worn(joueur).level(SkillEffects.MON_TALENT)`. `Strike.of` montre comment Attaque le fait.
   [talents.md](../talents.md) dit où brancher chaque talent proposé.
5. S'il change une durée ou une règle de `CombatRules`, le client et le serveur doivent lire le même niveau, sinon l'anticipation se trompe.

Sans les étapes 3 et 4, le talent s'affiche mais ne fait rien. Les fichiers de talents et d'ensembles se lisent au chargement du monde :
`/reload` ne suffit pas.

## Les tests

`WornTest` (addition, maximum, seuils), `ProtectionTest` (formule), `ArmourDataTest` (fichiers), `ArmourGameTests` (cases, mort, messages, dégâts). Les talents
et bonus inventés pour les tests sont dans `src/probe/resources/data/probe` ; le cœur de la mer y sert de talisman. Rien de cela n'est dans le jar.

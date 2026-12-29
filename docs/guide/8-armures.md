# 8. Armures

Ce que le joueur doit constater est dans [armour-contract.md](../armour-contract.md). La liste des talents, faits et proposés, est dans
[talents.md](../talents.md).

## Ce qui existe, ce qui n'existe pas encore

| En place | Pas encore |
|---|---|
| casque, plastron, jambières et bottes dans les cases de Minecraft ; ceinture et talisman dans les nôtres, trois ensembles de monstres : le Corvalith, le BloodClaw et le Galevolt | des talents et des bonus pour les quatre [armures de métier](#les-armures-de-métier) (MHC-15) |
| défense et résistances, positives ou négatives ; des coups élémentaires chez le Corvalith (néant) et le Galevolt (foudre) | les fléaux que laisserait un élément (MHC-17) |
| talents d'arme et d'armure, conditions, ensembles à paliers, groupes | un groupe livré qui donne un bonus |
| 52 talents, tous faisables à la Forge : 49 en joyaux, Sillage avec l'ensemble du Corvalith, Fureur écarlate avec celui du BloodClaw, Survoltage avec celui du Galevolt | les suivants, prêts à faire ou en attente d'un système : voir [talents.md](../talents.md#plus-tard) |
| emplacements et joyaux de rang I et II, huit talismans, renforcement | des joyaux et des emplacements de rang III |

## Qui fait quoi

| Fichier | Rôle |
|---|---|
| [Place](../../src/main/java/dev/wyverncraft/equipment/Place.java) | nos trois emplacements : arme, ceinture, talisman |
| [Equipment](../../src/main/java/dev/wyverncraft/equipment/Equipment.java) | ce qu'ils contiennent : sauvegarde, mort, messages aux autres joueurs |
| [OldArmour](../../src/main/java/dev/wyverncraft/equipment/OldArmour.java) | déplace l'armure des mondes de la 0.8.0 et de la 0.9.0 |
| [ArmourPiece](../../src/main/java/dev/wyverncraft/armour/rules/ArmourPiece.java) | les valeurs d'une pièce |
| [Skill](../../src/main/java/dev/wyverncraft/armour/rules/Skill.java), [SkillParameter](../../src/main/java/dev/wyverncraft/armour/rules/SkillParameter.java) | un talent et ce que ses niveaux changent |
| [Condition](../../src/main/java/dev/wyverncraft/armour/rules/Condition.java), [SkillTimers](../../src/main/java/dev/wyverncraft/armour/rules/SkillTimers.java) | quand un talent compte, et combien de temps |
| [Skills](../../src/main/java/dev/wyverncraft/armour/Skills.java) | ce qui est vrai d'un joueur maintenant, et ce que ses talents changent à ses gestes |
| [HunterArmour](../../src/main/java/dev/wyverncraft/content/HunterArmour.java), [Talismans](../../src/main/java/dev/wyverncraft/content/Talismans.java), [Jewels](../../src/main/java/dev/wyverncraft/content/Jewels.java) | la liste de nos pièces, talismans et joyaux |
| [ArmourSetBuilder](../../src/main/java/dev/wyverncraft/api/ArmourSetBuilder.java) | déclare les cinq pièces d'un ensemble en une fois, pour nous et pour les addons |
| [ArmourSet](../../src/main/java/dev/wyverncraft/armour/rules/ArmourSet.java), [ArmourGroup](../../src/main/java/dev/wyverncraft/armour/rules/ArmourGroup.java) | les bonus d'un ensemble, d'un groupe |
| [Socket](../../src/main/java/dev/wyverncraft/armour/rules/Socket.java), [Jewel](../../src/main/java/dev/wyverncraft/armour/rules/Jewel.java), [Reinforcement](../../src/main/java/dev/wyverncraft/armour/rules/Reinforcement.java) | emplacement, joyau, renforcement |
| [Worn](../../src/main/java/dev/wyverncraft/armour/rules/Worn.java) | **l'addition de tout ce qui est porté** |
| [Protection](../../src/main/java/dev/wyverncraft/armour/rules/Protection.java) | la formule de défense, écrite à ce seul endroit |
| [ArmourData](../../src/main/java/dev/wyverncraft/armour/ArmourData.java) | comment tout cela s'écrit dans les fichiers, anciens formats compris |
| [Armour](../../src/main/java/dev/wyverncraft/armour/Armour.java) | les composants d'objet, et le total d'un joueur |
| [HarmTaken](../../src/main/java/dev/wyverncraft/harm/HarmTaken.java) | applique la formule aux dégâts reçus |
| [EquipmentTooltip](../../src/main/java/dev/wyverncraft/client/EquipmentTooltip.java) | l'infobulle |
| [ArmourModel](../../src/main/java/dev/wyverncraft/client/ArmourModel.java), [BeltLayer](../../src/main/java/dev/wyverncraft/client/BeltLayer.java) | l'armure sur le corps |

**Le trajet d'un talent.** Les objets portés donnent des niveaux ; `Worn.of` les additionne, les plafonne et range ce qu'ils changent par condition. Au moment
d'agir, le code demande `worn.value(PARAMETRE, conditions vraies)`. Il n'y a pas d'autre calcul : un talent ne peut donc pas compter deux fois.

Partout dans le code, `Armour.worn(joueur)` donne le total : `.defence()`, `.resistance(Element.FIRE)`, `.level("wyverncraft:attack")`,
`.value(SkillParameter.AFFINITY)`. `Skills.value(joueur, ...)` compte aussi les conditions vraies en ce moment. `Armour.worn` fonctionne sur le serveur et chez les clients qui voient ce joueur, et ne refait l'addition que si une
pièce a changé.

## La rareté

Chaque arme, pièce d'armure et talisman porte un nombre de R1 à R12, le composant `wyverncraft:rarity`. Il indique le palier de fabrication, ne bloque rien et ne
change aucune valeur. Le nombre se choisit dans `content/`, sur la ligne de l'objet.

- **[Rarity](../../src/main/java/dev/wyverncraft/equipment/Rarity.java) est le seul endroit qui connaît les couleurs.** Pour en changer une, c'est là, et tout suit.
- [RarityFrame](../../src/main/java/dev/wyverncraft/client/RarityFrame.java) dessine le cadre et le petit « R3 » autour de l'icône, partout où Minecraft dessine un objet.
- Renforcer garde la rareté. Transformer donne celle du résultat de la recette.
- Les places actuelles sont provisoires : voir le tableau du [contrat](../armour-contract.md#rarity).

Pour essayer une couleur : `/give @s wyverncraft:hunters_greatsword[wyverncraft:rarity=11]`.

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

## Les armures de métier

Quatre ensembles ont leurs propres formes : `edge_surveyor` (Arpenteur des lisières), `flood_warden` (Garde des crues), `ember_tiler` (Tuilier des braises) et
`spore_watcher` (Veilleur des spores). Leur demande est dans la référence du projet, leurs valeurs sont provisoires.

- **Un fichier par ensemble**, `tools/armour_<ensemble>.py` : boîtes, matières et icônes. [trade_armour.py](../../tools/trade_armour.py) contient ce qu'ils partagent, dont la
  distance au corps que chaque pièce doit respecter pour pouvoir être mélangée. `python3 tools/make_trade_armours.py flood_warden` refait un seul ensemble.
- [Look](../../src/main/java/dev/wyverncraft/armour/Look.java) relie un ensemble à sa géométrie et à sa texture.
- **Ce qui pend à la taille** (pans de manteau, tablier, sacoche) va dans un os `<pièce>_front_left`, `_front_right`, `_back_left` ou `_back_right`. `ArmourModel.follow` le pousse
  avec la jambe.
- **Ce qui brille** dans le noir va dans `helmet_glow`.
- Les valeurs, dans `HunterArmour`, valent pour les quatre ; seules la rareté et les résistances changent, dans `TRADE_ARMOUR`.

Un cinquième : copier un fichier `armour_*.py`, l'ajouter à `SETS` dans [make_trade_armours.py](../../tools/make_trade_armours.py), ajouter une ligne à `TRADE_ARMOUR`, puis les étapes 2 à 6 ci-dessous.

## L'armure du Corvalith

Même atelier que les armures de métier : `tools/armour_corvalith.py`. Les valeurs sont dans `CORVALITH_ARMOUR`, dans `HunterArmour` : c'est le modèle pour l'armure d'un autre
monstre.

- **La cape** est dans deux os, `chest_cloak` (du cou) et `chest_cloak_low` (de la taille). `ArmourModel.trail` les soulève avec la vitesse ; une épée dans le dos les plaque.
- `ArmourModel.hasCloak` écarte un peu plus l'épée du dos, et cache la cape du compte (`CapeLayerMixin`).
- **Sillage** attend la condition `dodge`. Un coup évité arrive par `Rolls.avoided` : depuis `BeastBlows` pour les bêtes, qui note dans [Reached](../../src/main/java/dev/wyverncraft/beast/Reached.java)
  qui l'a déjà évité, et depuis les dégâts annulés pour le reste.

## L'armure du BloodClaw

`tools/armour_bloodclaw.py`, et `HunterArmour.BLOODCLAW_ARMOUR` pour les valeurs. Elle ne demande aucun code à elle : la Fureur écarlate attend la condition `red_health`, qui existait.

- Trois petites fonctions y font les pointes, une boîte et un os par morceau : `spike` (cornes, éperons, griffes), `blade` (plaques plates des épaules, qui finissent en corne)
  et `lock` (mèches de la crinière). Elles servent aussi bien pour un autre monstre.
- Les glands, la cage à lucioles et la griffe pendent de `belt_front_<côté>` : ils suivent les jambes. Les yeux du masque sont dans `helmet_glow`.

## L'armure du Galevolt

`tools/armour_galevolt.py`, et `HunterArmour.GALEVOLT_ARMOUR` pour les valeurs. Le Survoltage attend `chain` puis `long_chain` : un talent qui n'attendrait que `long_chain` ne
marcherait pas seul, car `SkillTimers.hit` ne compte les coups que pour un talent qui attend déjà `chain`.

- `horn` fait les cornes et les épines, `cord` les tresses violettes, `net` les écailles cousues de la jupe. Le masque de la ceinture est dessiné en lettres dans `face`.

## Ajouter les pièces d'un ensemble

1. `content/HunterArmour` : `set("monset", rareté, résistances).defence(casque, plastron, ceinture, jambières, bottes)`, un `.skill(Piece.HELMET, ...)` par talent, puis
   `.register()`, et l'ajouter à la liste `ARMOUR`. Les objets s'appellent `monset_helmet`, `monset_chestplate`, `monset_belt`, `monset_leggings` et `monset_boots`.
   Depuis un autre mod : [Écrire un addon](15-addons.md#un-ensemble-darmure).
2. La ceinture est à ajouter au tag `data/wyverncraft/tags/item/belts.json`. **Sans cela, aucune case ne l'accepte.**
   Les autres pièces n'ont besoin d'aucun tag : leur type suffit à Minecraft.
3. `lang/en_us.json` et `lang/fr_fr.json` : `item.wyverncraft.monset_helmet`.
4. `models/item/monset_helmet.json`, copié d'une pièce de l'arpenteur.
5. Ses recettes de fabrication et de renforcement : voir [Forge](10-forge.md).
6. `AssetsTest` : l'ajouter à la liste.

## Ajouter un talisman ou un joyau

Un talisman : une ligne `talisman(...)`, avec sa rareté, dans la liste de `content/Talismans`, et son nom dans `tags/item/talismans.json`. Un joyau : le nom du talent dans la bonne liste de
[Jewels](../../src/main/java/dev/wyverncraft/content/Jewels.java). Puis les étapes 3 à 6. L'icône vient de [make_jewels.py](../../tools/make_jewels.py), qui met le dessin du talent sur une
gemme : il suffit d'y ajouter le nom et de le relancer.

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
   les icônes. Ces ensembles partagent la forme de l'arpenteur ; pour une autre forme, partir d'une armure de métier.
5. Ses pièces, comme ci-dessus.

Un bonus est toujours un talent d'armure. Un effet propre à un ensemble se fait donc avec un talent que seul cet ensemble donne.

## Ajouter un talent

1. `data/wyverncraft/wyverncraft/skill/montalent.json` :

   ```json
   {"family": "armour", "levels": [{"fixed_cost": 0.9}, {"fixed_cost": 0.8}]}
   ```

   Chaque niveau dit **tout** ce qu'il change, pas ce qu'il ajoute au précédent. Les mots possibles sont dans `SkillParameter`.
   Pour un effet qui ne compte pas toujours, l'écrire sous sa condition : `{"low_health": {"raw": 5}}`, ou `{"riposte": {"seconds": 12, "power": 1.05}}` pour une
   condition qui dure. Les conditions sont dans `Condition`.
2. Les deux fichiers de langue : `skill.wyverncraft.montalent`.
3. Son dessin de 7 x 7 et ses couleurs dans [skill_glyphs.py](../../tools/skill_glyphs.py), puis `python3 tools/make_jewels.py`.
4. De quoi l'obtenir : un joyau, un talisman ou une pièce, et sa recette. Un test en jeu refuse un talent que la Forge ne donne pas.

Si les paramètres et les conditions existants suffisent, c'est fini : aucun code. La liste des talents, les marques et les infobulles suivent seules. Sinon :

5. `SkillParameter` : une constante `own("mon_parametre", bornes, ...)`. Un addon crée les siens avec `sum` ou `factor`.
6. L'effet, là où il agit : `Skills.value(joueur, SkillParameter.MON_PARAMETRE)`. `Strike.of` et `Remedies` montrent comment faire.
7. Son texte : `skill_effect.wyverncraft.mon_parametre` dans les deux langues. `AssetsTest` le réclame.
8. S'il change une durée ou une règle de `CombatRules`, le client et le serveur doivent lire la même valeur, sinon l'anticipation se trompe : l'ajouter à
   `Handling`, et à `PlayerAnimations.keepPace` si l'animation doit suivre.

Une nouvelle condition : une constante de `Condition` (`own`, ou `earned` si elle dure ; un nouveau `PROTOCOL`), son texte `condition.wyverncraft.<nom>`, et l'endroit
où elle devient vraie : `Skills.now` si elle se lit sur le joueur, `Skills.begin` si elle dure, `Strike.conditions` si elle dépend du coup.

Les fichiers de talents, d'ensembles et de groupes se lisent au chargement du monde : `/reload` ne suffit pas.

## Les tests

`WornTest` (addition, familles, maximum, paliers), `ReinforcementTest`, `ProtectionTest` (formule), `ArmourDataTest` (fichiers), `RarityTest` (couleurs et limites), `ArmourGameTests` (cases, mort, anciens
mondes, dégâts), `SkillTimersTest` (durées et enchaînement), `ShippedSkillsTest` (chiffres des fichiers livrés),
`SkillGameTests` et `EffectGameTests` (effet réel de chaque talent, au niveau 1 et au maximum, et rien sans sa condition). Les talents et bonus inventés pour les tests sont dans `src/probe/resources/data/probe` ; le cœur de
la mer y sert de talisman. Rien de cela n'est dans le jar.

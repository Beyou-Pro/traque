# 3. Dégâts et armes

## La formule

Elle n'est écrite qu'à un endroit : [Damage.of](../../src/main/java/dev/wyverncraft/damage/rules/Damage.java).

```
physique   = puissance x motion x zone / 100 x tranchant x critique
élémentaire = élément / 10 x (0.4 + motion) x zone de l'élément / 100 x tranchant élémentaire
total      = physique + élémentaire
```

Chaque ligne est arrondie une seule fois, au dixième, pour que les nombres affichés s'additionnent.

**Exemple :** épée de braise neuve (puissance 90, feu 300, tranchant bleu), 3e frappe chargée à fond (motion 1.5), sur la tête du
mannequin de combat (75 en coupant, 30 en feu).

- physique : 90 x 1.5 x 0.75 x 1.2 = **121.5**
- élémentaire : 30 x 1.9 x 0.30 x 1.0625 = **18.2**
- total : **139.7**

Le tacle et le coup de pied sont contondants, n'ont pas d'élément, et ne dépendent pas du tranchant.

Les talents changent d'abord l'arme (`Worn.strengthen`) : `puissance = (puissance x facteur + bonus) x multiplicateur x échelle`, puis
`élément = élément x facteur + bonus`, plafonné à +400 ou x2.3, le plus grand des deux. L'échelle vaut 1 pour les
grandes épées (`greatsword_v1`) : sans talent, rien ne change. L'affinité s'additionne avant l'unique tirage du critique. Dans l'exemple,
l'épée de braise livrée a Attaque 1 : sa puissance est 93, et non 90.

Les potions de force et les attributs de dégâts de Minecraft n'entrent pas dans cette formule. En revanche, l'armure et les
résistances de la cible s'appliquent ensuite au total.

## Les facteurs

| Facteur | Où |
|---|---|
| motion | les pourcentages de chaque attaque dans [GreatswordMoves](../../src/main/java/dev/wyverncraft/combat/rules/GreatswordMoves.java), lus par `Attack.blow` |
| talents | leurs fichiers, dans [skill/](../../src/main/resources/data/wyverncraft/wyverncraft/skill), appliqués par `Strike.of` (voir [Armures](8-armures.md)) |
| puissance, élément, affinité | [WeaponStats](../../src/main/java/dev/wyverncraft/damage/rules/WeaponStats.java), porté par l'objet |
| zones | [hit_zones.json](../../src/main/resources/data/wyverncraft/data_maps/entity_type/hit_zones.json), par créature et par partie |
| tranchant | [Sharpness](../../src/main/java/dev/wyverncraft/damage/rules/Sharpness.java) |
| critique | [Critical](../../src/main/java/dev/wyverncraft/damage/rules/Critical.java) : x1.25, ou x0.75 avec une affinité négative ; physique seul. Coup de maître et Critique élémentaire y ajoutent |

## Les données d'une arme

Une épée lourde est un objet du tag [wyverncraft:greatswords](../../src/main/resources/data/wyverncraft/tags/item/greatswords.json). Aucun code ne
teste une épée précise : `WeaponFamilies.of(objet)` donne sa famille d'après les tags. Les nôtres sont dans [Greatswords](../../src/main/java/dev/wyverncraft/content/Greatswords.java), une ligne
[WeaponBuilder](../../src/main/java/dev/wyverncraft/api/WeaponBuilder.java) chacune. Leurs données sont des composants, déclarés dans [Weapons](../../src/main/java/dev/wyverncraft/damage/Weapons.java) :

| Composant | Contenu | S'il manque |
|---|---|---|
| `wyverncraft:weapon_stats` | puissance, type, élément, affinité | 100, coupant, sans élément, 0 |
| `wyverncraft:edge` | points de tranchant par niveau, du rouge au blanc | 30 30 40 50 |
| `wyverncraft:hidden_edge` | points que le talent Fil allongé peut révéler, par niveau | le meilleur niveau s'allonge |
| `wyverncraft:edge_lost` | points perdus depuis le dernier aiguisage | 0 |
| `wyverncraft:guard` | les deux seuils de sa garde | 25 et 50 |
| `wyverncraft:armour` | ses talents et ses emplacements de joyaux (voir [Armures](8-armures.md)) | aucun |

Passe toujours par `Weapons.stats`, `edge` et `edgeLost` : ils gèrent les composants absents ou aberrants. Pour l'arme équipée, donne-leur le
joueur et non l'objet : `Weapons.edge(player)` compte aussi Fil allongé. Pratique
pour essayer sans recompiler :

```
/give @s wyverncraft:hunters_greatsword[wyverncraft:weapon_stats={raw:200,element:{type:"ice",value:500},affinity:50}]
/give @s wyverncraft:hunters_greatsword[wyverncraft:edge_lost=48]
```

## Le tranchant

`Edge(30, 30, 40, 50)` : 30 points de rouge, 30 d'orange, 40 de jaune, 50 de vert. Une liste plus courte veut dire que l'arme ne va
jamais plus haut. On perd d'abord le meilleur niveau.

| Niveau | Physique | Élémentaire |
|---|---|---|
| Rouge | 0.50 | 0.25 |
| Orange | 0.75 | 0.50 |
| Jaune | 1.00 | 0.75 |
| Vert | 1.05 | 1.00 |
| Bleu | 1.20 | 1.0625 |
| Blanc | 1.32 | 1.15 |

- Une attaque de lame qui touche coûte 1 point, ou 2 si une des parties touchées est dure (zone sous 40).
- Le talent Fil préservé peut épargner toute l'attaque : un seul tirage, au premier impact (`Swing.spared`).
- Le prix est le même quel que soit le nombre de créatures touchées.
- Toute l'attaque utilise le niveau qu'elle avait à son premier impact.
- [WhetstoneItem](../../src/main/java/dev/wyverncraft/damage/WhetstoneItem.java) rend tout son tranchant à l'arme équipée,
  et à elle seule, après 60 ticks (40 ou 20 avec Affûtage rapide).

## Les zones

Une zone va de 0 (rien ne passe) à 100. 50 est un corps ordinaire. Une valeur physique absente vaut 50, une valeur d'élément
absente vaut 0. Les zones se rechargent avec `/reload`, et le client les
reçoit : la roue s'en sert pour écrire tendre, moyen ou dur.

[Zones.of](../../src/main/java/dev/wyverncraft/damage/Zones.java) cherche la partie, puis `body`, puis `HitZones.DEFAULT` (50 partout, 15 par
élément) pour les créatures que personne n'a décrites. Une créature insensible au feu dans Minecraft ne prend alors aucun
dégât de feu.

Une arme ordinaire de Minecraft qui touche une partie du corps voit ses dégâts multipliés par zone / 50.

## Strike

[Strike](../../src/main/java/dev/wyverncraft/damage/Strike.java) est notre source de dégâts. Pour le jeu, c'est une attaque normale de joueur : le
butin, les statistiques et les épines fonctionnent. Pour nous, elle garde le détail du coup (partie, zone, élément, critique), relu
par les mannequins pour afficher les chiffres.

Contre un autre joueur, le total est multiplié par 5, comme tous les dégâts de Minecraft (voir [Vie et dégâts reçus](9-vie.md)).

# 4. Créatures

## Les deux mannequins

[TrainingDummy](../../src/main/java/dev/wyverncraft/dummy/TrainingDummy.java) ne bouge pas, ne meurt pas et affiche les dégâts. Il se soigne à
chaque coup dans `onDamageTaken`. [HitSeries](../../src/main/java/dev/wyverncraft/dummy/HitSeries.java) fait le résumé après 60 ticks sans coup.

[SparringDummy](../../src/main/java/dev/wyverncraft/dummy/SparringDummy.java) en hérite, a quatre parties et rend les coups.

## Une attaque de créature

[BeastMove](../../src/main/java/dev/wyverncraft/beast/rules/BeastMove.java) décrit une attaque :

`BeastMove(ticks, lockFrom, hitsFrom, hitsTo, damage, harm, heavy, zone)`

- `lockFrom` : à partir de ce tick, la créature ne tourne plus vers sa cible. C'est ce qui rend l'esquive possible.
- `damage` : en points de vie du joueur, sur 100, avant son armure.
- `harm` : le profil du coup. `HarmProfile.blow(35)` est un coup physique qui pousse la garde de 35 ; `.with(Element.VOID, 0.375f)`
  en fait en partie un coup d'élément.
- `heavy` : met au sol.
- `Zone(reach, height, halfWidth, from, to)` : une part de disque autour de la créature, qui peut tourner de `from` à `to` pendant
  l'attaque. Angles en degrés, 0 devant, positif à gauche.

Les trois attaques du mannequin sont dans [SparringMove](../../src/main/java/dev/wyverncraft/beast/rules/SparringMove.java) :

| Attaque | Durée | Frappe | Dégâts | Parade prévue |
|---|---|---|---|---|
| `SLAM` | 44 | 24–26 | 30 | garde |
| `SPIN` | 52 | 30–35 | 25 | roulade ou tacle |
| `CRUSH` | 72 | 40–42 | 60, lourd | tacle ou roulade |

[SparringProgram](../../src/main/java/dev/wyverncraft/beast/rules/SparringProgram.java) donne leur ordre.

## Le cycle du mannequin de combat

1. Endormi jusqu'à ce qu'un joueur le touche : `onDamageTaken` appelle `wake`.
2. `fight()` tourne à chaque tick du serveur : repos de 26 ticks, `begin(attaque)`, coups avec `strike`, puis repos.
3. `strike` demande à `BeastMove.hurts` qui est dans la zone, vérifie les murs, et blesse chaque joueur une fois par attaque.
4. Un joueur invulnérable pendant sa roulade n'est pas compté comme touché : s'il reste dans la zone, il peut l'être ensuite.
5. Il se rendort si sa cible est morte, partie, ou à plus de 10 blocs pendant 60 ticks.

Le serveur n'envoie que le début des attaques (`SparringChanged`). Chaque client compte ensuite les ticks.

## Les parties du corps

[CreaturePart](../../src/main/java/dev/wyverncraft/beast/CreaturePart.java) est une boîte que l'on peut viser et toucher. La créature doit :

- implémenter `CreaturePart.Owner` : `hurt(partie, source, dégâts)`, `wheel()` (la liste de ce que l'on peut viser, vide si rien) et, si ses
  parties se cassent, `isBroken(partie)` ;
- renvoyer `true` dans `isMultipartEntity`, `false` dans `isPickable`, et ses boîtes dans `getParts` ;
- donner aux boîtes des identifiants qui suivent le sien, dans le constructeur **et** dans `setId`, sinon le client vise une partie
  que le serveur ne connaît pas ;
- déplacer ses boîtes quand elle bouge (`placeParts`).

[BodyPart](../../src/main/java/dev/wyverncraft/beast/rules/BodyPart.java) connaît `HEAD`, `BODY`, `ARM`, `TAIL` et `LEG`. Une nouvelle partie
s'ajoute **à la fin**, avec son texte `body_part.wyverncraft.<nom>` et un `PROTOCOL` de plus dans `TrainingDummies`.

## Deux tableaux de poses à garder d'accord

| Fichier | Rôle |
|---|---|
| [SparringPose](../../src/main/java/dev/wyverncraft/dummy/SparringPose.java) | où l'on peut **toucher** la tête et les bras ; client et serveur |
| [SparringPoses](../../src/main/java/dev/wyverncraft/client/dummy/SparringPoses.java) | ce que l'on **voit** ; client seul |

Ils sont écrits à la main, séparément. Si tu changes le rythme d'une attaque, change `SparringMove` et ces deux fichiers, puis les
constantes `SLAM_LANDS` et `CRUSH_LANDS` de [SparringMotion](../../src/main/java/dev/wyverncraft/client/dummy/SparringMotion.java).

## Le Corvalith

Le premier monstre. Le joueur l'obtient avec son œuf (onglet des œufs) ou `/summon wyverncraft:corvalith` ; il n'apparaît pas encore
dans le monde. Ce que le joueur doit constater, avec tous les chiffres, est dans [corvalith-contract.md](../corvalith-contract.md).

| Fichier | Rôle |
|---|---|
| [CorvalithMove](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithMove.java) | ses attaques, leurs chiffres et le choix de la suivante |
| [CorvalithThought](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithThought.java) | ses pauses entre deux attaques |
| [CorvalithSize](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithSize.java) | ses limites de taille et le tirage |
| [CorvalithBreaks](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithBreaks.java) | ce que ses parties supportent |
| [Corvalith](../../src/main/java/dev/wyverncraft/beast/Corvalith.java) | l'entité : état, bond, parties, corps, sauvegarde |
| [CorvalithHunt](../../src/main/java/dev/wyverncraft/beast/CorvalithHunt.java) | la décision de chaque tick : réfléchir, se tourner, approcher, attaquer, fuir |
| [CorvalithSteering](../../src/main/java/dev/wyverncraft/beast/CorvalithSteering.java) | la marche, qui respecte sa vitesse de rotation |
| [CorvalithTail](../../src/main/java/dev/wyverncraft/beast/CorvalithTail.java) | la queue tranchée |
| [CorvalithPoses](../../src/main/java/dev/wyverncraft/beast/CorvalithPoses.java) | toutes ses poses, en degrés : attaques, pauses, chute, mort |
| [CorvalithSkeleton](../../src/main/java/dev/wyverncraft/beast/CorvalithSkeleton.java) | où ces poses mettent chaque partie |
| [BeastBlows](../../src/main/java/dev/wyverncraft/beast/BeastBlows.java) | qui est touché par une attaque ; sert aussi au mannequin |
| [Beasts](../../src/main/java/dev/wyverncraft/beast/Beasts.java) | déclaration des entités, de l'œuf et des matériaux |
| [CorvalithModel](../../src/main/java/dev/wyverncraft/client/beast/CorvalithModel.java) | la marche, la respiration, et l'application des poses |
| [make_corvalith.py](../../tools/make_corvalith.py) | sa forme et ses textures |

- La forme n'est écrite qu'une fois, dans le script, qui produit `geometry/corvalith.json`. `Geometry` lit ce fichier pour l'affichage,
  `CorvalithSkeleton` pour placer les boîtes. GeckoLib n'est donc pas nécessaire.
- **Un seul tableau de poses**, contrairement au mannequin : ce que l'on voit est ce que l'on touche, sur le serveur aussi.
- L'attaque et la réflexion en cours sont des données synchronisées de l'entité : pas de message réseau. Le client compte ensuite les ticks.
- Si tu changes le rythme d'une attaque, change `CorvalithMove` **et** `CorvalithPoses`.
- Le bond règle sa vitesse pour finir devant la cible. `CorvalithMoveTest` vérifie qu'il retombe pendant que l'attaque blesse encore.

### Réfléchir

À la fin d'une attaque, `Corvalith.rest` demande une pause à `CorvalithThought.next`, qui connaît l'attaque finie, la pause d'avant et si le
monstre boite. Pendant la pause, son corps ne tourne plus : c'est là que ses flancs et sa queue sont à prendre. Il peut enchaîner, mais jamais
deux fois de suite.

Il tourne ensuite de 3,5 degrés par tick au plus. `CorvalithMove.choose` refuse une attaque de face si la cible n'est pas devant : il doit
donc se tourner d'abord, ou balayer si quelqu'un reste derrière lui.

### La taille

`CorvalithSize` compte en blocs, crête comprise. Pour changer les limites, change `SMALLEST` et `LARGEST`, c'est tout. L'attribut
`scale` du jeu porte la taille : 1 veut dire 5,8 blocs (`ORDINARY`). Les règles donnent toutes leurs distances pour cette taille ;
`BeastMove.scaled` et `getScale()` les convertissent. **Un nouveau chiffre en blocs doit donc être multiplié par `getScale()`.**

Pour essayer : `/summon wyverncraft:corvalith ~ ~ ~ {Height:6.5f}`.

### Casser une partie

`BeastPart` nomme les cinq parties, `Corvalith.position(partie)` donne leur place et `WHEEL` leur place sur la roue. `Corvalith.hurt`
ajoute les dégâts à la partie touchée, `CorvalithBreaks` dit quand elle cède. Le masque des parties cassées est synchronisé, et le modèle
montre ou cache des os (`crest` / `crest_broken`, `right_thigh` / `right_bare`...). Leur butin passe par
[Rewards](../../src/main/java/dev/wyverncraft/beast/carving/Rewards.java), droit dans l'inventaire des chasseurs qui ont blessé le monstre.

Pour voir une partie cassée sans combattre : `/summon wyverncraft:corvalith ~ ~ ~ {PartDamage:{head:110f,right_leg:80f}}`.

## Le corps et le dépeçage

| Fichier | Rôle |
|---|---|
| [Carcass](../../src/main/java/dev/wyverncraft/beast/carving/Carcass.java) | ce qu'une entité doit savoir dire pour être dépecée |
| [Carvings](../../src/main/java/dev/wyverncraft/beast/carving/Carvings.java) | ce que chaque joueur a déjà pris ; sauvegardé avec l'entité |
| [Carving](../../src/main/java/dev/wyverncraft/beast/carving/Carving.java) | le serveur compte le temps, vérifie la distance, interrompt |
| [ClientCarving](../../src/main/java/dev/wyverncraft/client/ClientCarving.java) | la touche, le texte à l'écran et la barre |

1. Le client envoie `CarveRequest` quand la touche s'enfonce, puis quand elle se relève. Rien d'autre.
2. Le serveur compte 30 ticks. Un coup reçu, un pas de plus d'un bloc ou l'arme sortie l'arrêtent.
3. Il décompte le dépeçage, tire la table `loot_table/beast/...`, donne les objets et répond `CarvingChanged`.

Un prochain monstre n'a qu'à implémenter `Carcass` et à donner sa table. Les tables sont des données : on peut les changer avec un
datapack et `/reload`.

## Ce qu'il reste à construire

Apparition dans le monde, meute, recettes et équipement propres au monstre, fatigue et colère. Les chiffres de dégâts ne
s'affichent que sur les mannequins : c'est `TrainingDummy` qui envoie `DamageShown`.

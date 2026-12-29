# 4. Créatures

Toutes les valeurs des monstres sont dans [Les monstres en chiffres](18-monstres.md).

## Les deux mannequins

[TrainingDummy](../../src/main/java/dev/wyverncraft/dummy/TrainingDummy.java) ne bouge pas, ne meurt pas et affiche les dégâts. Il se soigne à
chaque coup dans `onDamageTaken`. [HitSeries](../../src/main/java/dev/wyverncraft/dummy/HitSeries.java) fait le résumé après 60 ticks sans coup.
Un clic droit, main vide, lui donne une [blessure](19-blessures.md) qui revient toujours.

[SparringDummy](../../src/main/java/dev/wyverncraft/dummy/SparringDummy.java) en hérite, a quatre parties et rend les coups.

## Une attaque de créature

[BeastMove](../../src/main/java/dev/wyverncraft/beast/rules/BeastMove.java) décrit une attaque :

`BeastMove(ticks, lockFrom, hitsFrom, hitsTo, damage, harm, heavy, zone)`

- `lockFrom` : à partir de ce tick, la créature ne tourne plus vers sa cible. C'est ce qui rend l'esquive possible.
- `damage` : en points de vie du joueur, sur 100, avant son armure.
- `harm` : le profil du coup. `HarmProfile.blow(35)` est un coup physique qui pousse la garde de 35 ; `.with(Element.VOID, 0.375f)`
  en fait en partie un coup d'élément, et peut se répéter pour un deuxième.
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
   Un `GreatBeast` blesse tout ce qui vit : aussi les animaux, les villageois et les autres monstres.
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

[BodyPart](../../src/main/java/dev/wyverncraft/beast/rules/BodyPart.java) est le genre d'une partie, celui des zones de dégâts. `HEAD`, `BODY`, `ARM`, `TAIL` et `LEG` sont ceux que nous utilisons ;
`new BodyPart("horn")` en crée un autre. Un grand monstre n'a rien à faire de cette liste : `GreatBeast` s'en charge.

## Deux tableaux de poses à garder d'accord

| Fichier | Rôle |
|---|---|
| [SparringPose](../../src/main/java/dev/wyverncraft/dummy/SparringPose.java) | où l'on peut **toucher** la tête et les bras ; client et serveur |
| [SparringPoses](../../src/main/java/dev/wyverncraft/client/dummy/SparringPoses.java) | ce que l'on **voit** ; client seul |

Ils sont écrits à la main, séparément. Si tu changes le rythme d'une attaque, change `SparringMove` et ces deux fichiers, puis les
constantes `SLAM_LANDS` et `CRUSH_LANDS` de [SparringMotion](../../src/main/java/dev/wyverncraft/client/dummy/SparringMotion.java).

## Le Corvalith

Le premier monstre. Il [apparaît dans le monde](12-chasses.md) ; le joueur l'obtient aussi avec son œuf (onglet « Items ») ou `/summon wyverncraft:corvalith`. Ce que le joueur doit constater, avec tous les chiffres, est dans [corvalith-contract.md](../corvalith-contract.md).

| Fichier | Rôle |
|---|---|
| [CorvalithMove](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithMove.java) | ses attaques, leurs chiffres et le choix de la suivante |
| [CorvalithThought](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithThought.java) | ses pauses entre deux attaques |
| [CorvalithBody](../../src/main/java/dev/wyverncraft/beast/CorvalithBody.java) | son espèce : tailles, parties et ce qu'elles supportent, vitesses, corps |
| [Corvalith](../../src/main/java/dev/wyverncraft/beast/Corvalith.java) | l'entité : ce qui lui est propre, bond, cristaux, chute, cris |
| [CorvalithTail](../../src/main/java/dev/wyverncraft/beast/CorvalithTail.java) | la queue tranchée |
| [CorvalithPoses](../../src/main/java/dev/wyverncraft/beast/CorvalithPoses.java) | toutes ses poses, en degrés : attaques, pauses, chute, mort |
| [BeastBlows](../../src/main/java/dev/wyverncraft/beast/BeastBlows.java) | qui est touché par une attaque ; sert aussi au mannequin |
| [Beasts](../../src/main/java/dev/wyverncraft/beast/Beasts.java) | déclaration des entités, de l'œuf et des matériaux |
| [CorvalithModel](../../src/main/java/dev/wyverncraft/client/beast/CorvalithModel.java) | la marche, la respiration, et l'application des poses |
| [make_corvalith.py](../../tools/make_corvalith.py) | sa forme et ses textures |

Ce que tous les grands monstres partagent :

| Fichier | Rôle |
|---|---|
| [GreatBeast](../../src/main/java/dev/wyverncraft/beast/GreatBeast.java) | l'entité : état, attaques, taille, parties cassées, corps, sauvegarde |
| [BeastSpecies](../../src/main/java/dev/wyverncraft/beast/BeastSpecies.java), [BeastPart](../../src/main/java/dev/wyverncraft/beast/BeastPart.java) | ce qui est vrai d'une espèce ; une de ses parties |
| [BeastHunt](../../src/main/java/dev/wyverncraft/beast/BeastHunt.java) | la décision de chaque tick : réfléchir, se tourner, approcher, attaquer, fuir |
| [BeastSteering](../../src/main/java/dev/wyverncraft/beast/BeastSteering.java) | la marche, qui respecte sa vitesse de rotation |
| [BeastTerritory](../../src/main/java/dev/wyverncraft/beast/BeastTerritory.java) | son territoire, ceux qui l'ont blessé, son départ |
| [BeastSkeleton](../../src/main/java/dev/wyverncraft/beast/BeastSkeleton.java) | où les poses mettent chaque partie |
| [SeveredPart](../../src/main/java/dev/wyverncraft/beast/SeveredPart.java) | une partie coupée, au sol |
| [BeastModel](../../src/main/java/dev/wyverncraft/client/beast/BeastModel.java), [BeastRenderer](../../src/main/java/dev/wyverncraft/client/beast/BeastRenderer.java) | l'affichage : poses, parties cassées, taille, disparition du corps |

Pour un nouveau monstre, suivre [Écrire un addon](15-addons.md#un-monstre) : le Corvalith passe par la même porte.


- La forme n'est écrite qu'une fois, dans le script, qui produit `geometry/corvalith.json`. `Geometry` lit ce fichier pour l'affichage,
  `BeastSkeleton` pour placer les boîtes. GeckoLib n'est donc pas nécessaire.
- **Un seul tableau de poses**, contrairement au mannequin : ce que l'on voit est ce que l'on touche, sur le serveur aussi.
- L'attaque et la réflexion en cours sont des données synchronisées de l'entité : pas de message réseau. Le client compte ensuite les ticks.
- Si tu changes le rythme d'une attaque, change `CorvalithMove` **et** `CorvalithPoses`.
- Le bond règle sa vitesse pour finir devant la cible. `CorvalithMoveTest` vérifie qu'il retombe pendant que l'attaque blesse encore.

### Réfléchir

À la fin d'une attaque, `GreatBeast.rest` demande une pause à `pauseAfter`, donc ici à `CorvalithThought.next`, qui connaît l'attaque finie, la pause d'avant et si le
monstre boite. Pendant la pause, son corps ne tourne plus : c'est là que ses flancs et sa queue sont à prendre. Il peut enchaîner, mais jamais
deux fois de suite.

Il tourne ensuite de 3,5 degrés par tick au plus. `CorvalithMove.suits` refuse une attaque de face si la cible n'est pas devant : il doit
donc se tourner d'abord, ou balayer si quelqu'un reste derrière lui.

### La taille

`.height(5, 5.8f, 6.6f, 53.6f)`, dans `CorvalithBody`, donne en blocs, crête comprise, la plus petite taille, l'ordinaire et la plus grande, puis la hauteur du
modèle en pixels. L'attribut `scale` du jeu porte la taille : 1 veut dire 5,8 blocs. Les règles donnent toutes leurs distances pour cette taille ;
`BeastMove.scaled` et `getScale()` les convertissent. **Un nouveau chiffre en blocs doit donc être multiplié par `getScale()`.**

Pour essayer : `/summon wyverncraft:corvalith ~ ~ ~ {Height:6.5f}`.

### Casser une partie

`CorvalithBody` décrit les cinq parties : boîtes, place sur la roue, dégâts supportés, os cachés ou montrés. `GreatBeast.onDamageTaken`
ajoute les dégâts à la partie touchée, `BeastBreaks` dit quand elle cède. Le masque des parties cassées est synchronisé, et le modèle
montre ou cache des os (`crest` / `crest_broken`, `right_thigh` / `right_bare`...). Leur butin passe par
[Rewards](../../src/main/java/dev/wyverncraft/beast/carving/Rewards.java), droit dans l'inventaire des chasseurs qui ont blessé le monstre.

Pour voir une partie cassée sans combattre : `/summon wyverncraft:corvalith ~ ~ ~ {PartDamage:{head:110f,right_leg:80f}}`.

## Le BloodClaw

Le deuxième monstre : œuf ou `/summon wyverncraft:bloodclaw`, et il apparaît aussi dans le monde. Tous les chiffres sont dans
[bloodclaw-contract.md](../bloodclaw-contract.md).

| Fichier | Rôle |
|---|---|
| [BloodClawBody](../../src/main/java/dev/wyverncraft/beast/BloodClawBody.java) | ses parties, ses boîtes, sa taille |
| [BloodClawMove](../../src/main/java/dev/wyverncraft/beast/rules/BloodClawMove.java) | ses attaques et leur rythme |
| [BloodClawMind](../../src/main/java/dev/wyverncraft/beast/rules/BloodClawMind.java) | le choix de la suivante et les enchaînements |
| [BloodClawTemper](../../src/main/java/dev/wyverncraft/beast/rules/BloodClawTemper.java) | fureur, épuisement, festin |
| [BloodClaw](../../src/main/java/dev/wyverncraft/beast/BloodClaw.java) | l'entité : état, mouvements, coups, parois, viande |
| [BloodClawHunt](../../src/main/java/dev/wyverncraft/beast/BloodClawHunt.java) | ce qu'il fait entre deux attaques |
| [BloodClawPoses](../../src/main/java/dev/wyverncraft/beast/BloodClawPoses.java) | ses poses. Elles placent les pattes, et les articulations se plient seules pour les y amener |
| [Bleeding](../../src/main/java/dev/wyverncraft/harm/Bleeding.java) | le saignement |
| [make_bloodclaw.py](../../tools/make_bloodclaw.py) | sa forme et ses textures |

Il passe par le même `GreatBeast` que le Corvalith. Comme il ne se bat pas de la même façon, il en change quatre choses :

- `huntWith` met `BloodClawHunt` à la place de `BeastHunt` : il tourne autour de sa cible au lieu de réfléchir sur place. Il n'a donc aucune `BeastThought`.
- `perform` joue un tick d'attaque à sa manière : la fureur raccourcit la préparation, une attaque peut frapper plusieurs fois, et une autre peut la suivre.
- `leaves` est appelée quand une attaque commence ou finit, des deux côtés : il glisse alors d'une pose à l'autre en 5 ticks.
- `news` choisit le texte d'une partie brisée : chez lui, ce sont des crocs et des griffes.

Pour voir ses parties brisées : `/summon wyverncraft:bloodclaw ~ ~ ~ {PartDamage:{head:110f,left_foreleg:80f,tail:110f}}`.

## Le Galevolt

Le troisième monstre, et le premier qui vole : œuf ou `/summon wyverncraft:galevolt`. Il apparaît aussi dans le monde, surtout pendant un orage, dans les
déserts, les badlands et les savanes. Tous les chiffres sont dans [galevolt-contract.md](../galevolt-contract.md).

| Fichier | Rôle |
|---|---|
| [GalevoltBody](../../src/main/java/dev/wyverncraft/beast/GalevoltBody.java) | ses parties, ses boîtes, sa taille |
| [GalevoltMove](../../src/main/java/dev/wyverncraft/beast/rules/GalevoltMove.java) | ses attaques et leur rythme, au sol et en vol |
| [Galevolt](../../src/main/java/dev/wyverncraft/beast/Galevolt.java) | l'entité : état, vol, charge, coups |
| [GalevoltPoses](../../src/main/java/dev/wyverncraft/beast/GalevoltPoses.java) | ses poses |
| [Fulgurite](../../src/main/java/dev/wyverncraft/beast/Fulgurite.java) | le verre bleu qu'il laisse sur le sable |
| [BeastStorm](../../src/main/java/dev/wyverncraft/beast/BeastStorm.java) | l'orage qui accompagne ses rayons, puis le temps qui revient comme avant |
| [make_galevolt.py](../../tools/make_galevolt.py) | sa forme et ses textures |
| [make_fulgurite.py](../../tools/make_fulgurite.py) | les textures et les modèles de la fulgurite |

Trois choses le distinguent des autres :

- **Le vol.** Il décolle, reste jusqu'à une trentaine de secondes en l'air, attaque cinq ou six fois, puis se pose pour
  au moins 7 secondes. Sans proie, il tourne autour de son territoire et passe 70 % de son temps en vol. Une partie brisée ou assez de dégâts en vol le
  font tomber : il reste alors 6 secondes au sol.
- **La charge**, de 0 à 100. Plus elle monte, plus il brille et plus ses attaques sont fortes. À 100, il prépare son grand rayon, qui la vide et l'épuise.
- **La fulgurite.** Ses ailes et sa queue en laissent sur le sable. La briser à la main, ou courir dedans l'arme sortie, lui retire de la charge. Elle
  disparaît seule après une minute, et `mobGriefing` à `false` l'interdit.

Pour voir ses parties brisées : `/summon wyverncraft:galevolt ~ ~ ~ {PartDamage:{head:150f,left_wing:130f,right_wing:130f,tail:150f}}`.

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

Un `GreatBeast` est déjà un `Carcass` : il ne lui manque que sa table, `beast/<espèce>_body`. Les tables sont des données : on peut les changer avec un
datapack et `/reload`.

## Le bâton de dressage

`wyverncraft:beast_baton`, dans l'onglet « Items », pour vérifier les animations. Il faut être opérateur (ou avoir la triche en solo). Un clic droit sur un
`GreatBeast`, jusqu'à 64 blocs, ouvre à gauche de l'écran la liste de ses mouvements ; un clic en lance un tout de suite, sans pause. « N'agit que sur ordre »
le garde sur place entre deux, « Répète la dernière attaque » la rejoue en boucle.

À droite de l'écran :

- **Casse** : brise ou tranche la partie tout de suite, comme un coup.
- **Blesse** : ouvre ou referme une [blessure](19-blessures.md) sur la partie choisie.
- **Change son état** : comme neuf, 10 % de vie, et ce que l'espèce ajoute (Fureur, fatigue, foudre au maximum). Une espèce surcharge `conditions()`.
- **Infos au-dessus** : la vie, l'état, le mouvement en cours, la cible et les dégâts de chaque partie, au-dessus de tous les monstres. Une espèce ajoute ses
  lignes dans `describe()`.
- **Zones de coup au sol** : les carrés de sol où quelqu'un vient d'être touchable, jaunes à l'instant du coup puis rouges pendant deux secondes. C'est ce que le
  serveur a calculé, pas un dessin à part ; seul un mur entre le monstre et sa cible n'y est pas compté.

Les deux derniers restent allumés jusqu'à la déconnexion, même sans le bâton en main. Rien n'est sauvegardé : il redevient libre au rechargement du monde.
Pour voir au ralenti : `/tick rate 5`.

| Fichier | Rôle |
|---|---|
| [BeastBaton](../../src/main/java/dev/wyverncraft/beast/baton/BeastBaton.java) | l'objet, qui a le droit, et ce que le serveur vérifie |
| [BeastWatch](../../src/main/java/dev/wyverncraft/beast/baton/BeastWatch.java) | qui regarde, et ce que le serveur lui envoie |
| [BeastOverlay](../../src/main/java/dev/wyverncraft/client/beast/BeastOverlay.java) | le texte et les carrés dessinés |
| [BatonScreen](../../src/main/java/dev/wyverncraft/client/beast/BatonScreen.java) | le menu |
| `GreatBeast.direct` et `obey` | ce que le monstre en fait ; une espèce surcharge `obey` pour se placer d'abord, comme le Galevolt qui monte avant un piqué |

Un monstre d'addon marche sans rien faire. Le nom d'un mouvement est le texte `beast_move.<mod>.<espèce>.<mouvement>`, ou son nom dans le code.

## L'épée d'admin

`wyverncraft:admin_sword`, à la fin de l'onglet « Armes » : une épée du jeu, qui tue en un coup n'importe quel mob, monstres compris. Il faut être opérateur, comme
pour le bâton. Le joueur compte comme le tueur : le butin, le dépeçage et le contrat se testent donc sans se battre. Les joueurs, les mannequins et les
habitants du hub ne reçoivent qu'un coup d'épée ordinaire. Tout est dans [AdminSword](../../src/main/java/dev/wyverncraft/admin/AdminSword.java).

## Ce qu'il reste à construire

- **Les meutes** (MHC-20) : chaque monstre chasse seul.
- **La colère et la fatigue pour tous.** Le BloodClaw a les deux et le Galevolt a la colère, chacun dans son propre code. Le Corvalith n'a ni l'une ni l'autre, et
  `GreatBeast` n'offre rien de commun. L'épuisement dû au [marteau](17-marteau.md#ko-et-épuisement), lui, marche sur toutes les créatures.
- **Les chiffres de dégâts** ne s'affichent que sur les mannequins : c'est `TrainingDummy` qui envoie `DamageShown`.

Les numéros `MHC-…` sont ceux des tickets Jira de l'équipe.

# 4. Créatures

## Les deux mannequins

[TrainingDummy](../../src/main/java/dev/wyverncraft/dummy/TrainingDummy.java) ne bouge pas, ne meurt pas et affiche les dégâts. Il se soigne à
chaque coup dans `onDamageTaken`. [HitSeries](../../src/main/java/dev/wyverncraft/dummy/HitSeries.java) fait le résumé après 60 ticks sans coup.

[SparringDummy](../../src/main/java/dev/wyverncraft/dummy/SparringDummy.java) en hérite, a quatre parties et rend les coups. **C'est le modèle à
suivre pour le premier monstre.**

## Une attaque de créature

[BeastMove](../../src/main/java/dev/wyverncraft/beast/rules/BeastMove.java) décrit une attaque :

`BeastMove(ticks, lockFrom, hitsFrom, hitsTo, damage, heavy, zone)`

- `lockFrom` : à partir de ce tick, la créature ne tourne plus vers sa cible. C'est ce qui rend l'esquive possible.
- `heavy` : met au sol et traverse en partie la garde.
- `Zone(reach, height, halfWidth, from, to)` : une part de disque autour de la créature, qui peut tourner de `from` à `to` pendant
  l'attaque. Angles en degrés, 0 devant, positif à gauche.

Les trois attaques du mannequin sont dans [SparringMove](../../src/main/java/dev/wyverncraft/beast/rules/SparringMove.java) :

| Attaque | Durée | Frappe | Dégâts | Parade prévue |
|---|---|---|---|---|
| `SLAM` | 44 | 24–26 | 6 | garde |
| `SPIN` | 52 | 30–35 | 5 | roulade ou tacle |
| `CRUSH` | 72 | 40–42 | 12, lourd | tacle ou roulade |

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

- implémenter `CreaturePart.Owner` : `hurt(partie, source, dégâts)` ;
- renvoyer `true` dans `isMultipartEntity`, `false` dans `isPickable`, et ses boîtes dans `getParts` ;
- donner aux boîtes des identifiants qui suivent le sien, dans le constructeur **et** dans `setId`, sinon le client vise une partie
  que le serveur ne connaît pas ;
- déplacer ses boîtes quand elle bouge (`placeParts`).

[BodyPart](../../src/main/java/dev/wyverncraft/beast/rules/BodyPart.java) ne connaît que `HEAD`, `BODY` et `ARM`. Un monstre aura besoin
d'ajouter les siennes : queue, ailes, pattes.

## Deux tableaux de poses à garder d'accord

| Fichier | Rôle |
|---|---|
| [SparringPose](../../src/main/java/dev/wyverncraft/dummy/SparringPose.java) | où l'on peut **toucher** la tête et les bras ; client et serveur |
| [SparringPoses](../../src/main/java/dev/wyverncraft/client/dummy/SparringPoses.java) | ce que l'on **voit** ; client seul |

Ils sont écrits à la main, séparément. Si tu changes le rythme d'une attaque, change `SparringMove` et ces deux fichiers, puis les
constantes `SLAM_LANDS` et `CRUSH_LANDS` de [SparringMotion](../../src/main/java/dev/wyverncraft/client/dummy/SparringMotion.java).

## Pour le premier monstre

| Déjà prêt | À construire |
|---|---|
| parties du corps et zones de dégâts | déplacements et choix des attaques |
| zones d'attaque, coups lourds, mise au sol | vie, mort, butin |
| réaction de la garde, du tacle et de la roulade | parties qui se cassent, fatigue, colère |
| particules d'élément | modèle et animations (GeckoLib est prévu) |

Les chiffres de dégâts ne s'affichent aujourd'hui que sur les mannequins : c'est `TrainingDummy` qui envoie `DamageShown`.

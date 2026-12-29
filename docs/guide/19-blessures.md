# 19. Les blessures et l'attaque focus

À force de coups, une partie d'un monstre se blesse : elle brille en rouge, pour tous les chasseurs. L'attaque focus éclate la blessure : gros dégâts, et le
monstre reste étourdi. Une blessure n'est pas une partie cassée : elle peut revenir, et une partie qui ne casse pas, ou déjà cassée, peut se blesser aussi.

## Les règles

| Règle | Valeur | Dans `serverconfig/wyverncraft-wounds.toml` |
|---|---|---|
| Dégâts des joueurs sur une partie pour ouvrir sa première blessure | 12 % de la vie du monstre | `threshold` |
| Chaque blessure suivante de la même partie demande plus | ×1,5 à chaque fois | `growth` |
| Une blessure se referme seule | après 45 s | `seconds` |
| Dégâts d'une attaque normale de nos armes sur une blessure | ×1,5 | `damage` |
| Dégâts d'attaques normales qui font disparaître une blessure | 12 % de la vie du monstre | `holds` |
| Dégâts de la grande attaque focus, qui tient une blessure | ×2 | `focus_damage` |
| Une coupe de la lame, par rapport au coup final | 20 % | `focus_cut` |
| Étourdissement après la fin de l'attaque, en plus de la récupération | 3 s | `focus_stun_seconds` |

Avec leur vie ordinaire, une première blessure demande donc 60 dégâts au Corvalith, 66 au BloodClaw et 96 au Galevolt. Rien ne s'ajoute pendant qu'une blessure est
ouverte, sauf ce qui la fait disparaître. Une partie tranchée ne se blesse plus. Un monstre abandonné qui récupère, ou remis « comme neuf » avec le bâton, n'a plus de blessure.

## L'attaque focus

Touche **X** (réglable), arme en main. La grande épée et le marteau en ont une, avec les mêmes règles. Voici celle de la grande épée :

1. **Le petit coup** (`focus_strike`) : la touche ne donne que lui. C'est un balayage au ras du sol, 20 % de la puissance, 34 ticks, qu'une autre action peut suivre dès le
   tick 23. S'il ne trouve pas de blessure, c'est tout. Il **saisit** celle de la partie visée, sinon la plus proche, à 4 blocs du torse, jusqu'à 80 degrés de chaque côté, sans mur
   entre les deux : une tête est plus haute qu'un balayage bas.
2. **La grande attaque** (`focus_finish`) : elle suit seule, au tick 23, quand le petit coup a saisi une blessure. 57 ticks. Tous ses dégâts vont à la blessure, ×2 :
   - la lame **coupe** toutes les 5 ticks (0,25 s), sept fois au plus, si elle passe à moins d'un bloc du monstre : 12 % de la puissance à chaque fois, soit 24 % ;
   - le **coup final**, au tick 43 : 60 %, soit 120 %. Il touche toujours, à 12 blocs au plus. La blessure disparaît.
3. **L'étourdissement** : dès le coup final, et encore 3 s quand l'animation est finie : le temps de se relever ne compte pas (0,7 s à la grande épée, 2 s au marteau).
   Avant le coup final, le monstre est tenu : il ne bouge pas et n'attaque pas, mais n'est pas encore étourdi. Le Galevolt en vol tombe.

Au total 284 % de la puissance de l'arme quand tout touche, et 20 % de plus pour le petit coup. Seule une roulade interrompt la grande attaque : le monstre est libre aussitôt et la blessure est
perdue. Un seul chasseur saisit une blessure à la fois, et les coups des autres ne la font pas disparaître pendant ce temps.

### Au marteau

Le même déroulement, en 110 ticks (5,5 s), dans [hammer.json](../../src/main/resources/data/wyverncraft/moveset/hammer.json) :

| Attaque | Du tick au tick | Impact | Puissance | Sur la blessure |
|---|---|---|---|---|
| `focus_strike`, le petit coup | 0 à 26 (38 s'il est seul) | 21 | 20 % | 20 % |
| `focus_turn_1`, un tour à gauche | 26 à 42 | 34 | 30 % | 60 % |
| `focus_turn_2`, un tour plus fort | 42 à 56 | 46 | 44 % | 88 % |
| `focus_finish`, le coup au sol | 56 à 110 | 69 | 72 % | 144 % |

Soit 292 % pour la grande attaque, presque autant que la grande épée. Les deux tours ne blessent que si le marteau passe à moins d'un bloc du monstre. Le coup au sol touche toujours la
blessure, et sa secousse fait la moitié des dégâts aux autres, à 3 blocs. Ces coups ne remplissent pas la jauge de KO, pour que le monstre ne soit pas étourdi avant la fin.

## Pour essayer

- **Mannequin d'entraînement** : clic droit, main vide et arme rangée, pour lui donner une blessure. Elle revient 5 s après avoir disparu. Un autre clic droit l'enlève.
  Accroupi, le clic droit le ramasse toujours. Le mannequin de combat, lui, n'en a pas.
- **Bâton de dressage** : à droite de l'écran, l'onglet « Blesse » liste toutes les parties. Un clic ouvre une blessure, un autre la referme. « Infos au-dessus » montre
  où en est chaque partie.

## Le code

| Fichier | Rôle |
|---|---|
| [BeastWounds](../../src/main/java/dev/wyverncraft/beast/BeastWounds.java) | les règles et l'usure de chaque partie, sauvegardées avec le monstre |
| [WoundConfig](../../src/main/java/dev/wyverncraft/beast/WoundConfig.java) | les réglages du serveur |
| [Woundable](../../src/main/java/dev/wyverncraft/beast/Woundable.java) | ce qui peut avoir une blessure : `GreatBeast` et `TrainingDummy` |
| [Focus](../../src/main/java/dev/wyverncraft/combat/Focus.java) | saisir, tenir, éclater |
| `Attack.Focus` | dit quelle attaque saisit (`SEIZES`) et laquelle éclate (`BURSTS`). Entre les deux, `HOLDS` : un coup sur la blessure tenue, s'il touche. `Flow.every` donne le temps entre deux coupes |
| `Ailments.pin` et `stunFor` | tenir le monstre, puis l'étourdir au coup final |
| [WoundGlow](../../src/main/java/dev/wyverncraft/client/beast/WoundGlow.java) | la lueur : les os de la partie redessinés comme de la lumière |

Une autre arme a besoin d'au moins deux attaques à la suite, la première avec `.focus(SEIZES)` et `flow(…then…)`, la dernière avec `.focus(BURSTS)`, et de `.start(FOCUS, …)`. Dans un fichier d'attaques : `"focus": "seizes"`, `"holds"` ou `"bursts"`. Les mouvements
du joueur sont dans `tools/make_animations.py` (`FOCUS`) : une seule suite de poses, coupée au tick 23, et une fin courte pour le petit coup seul (`FOCUS_ALONE`). Le trajet de la lame dans
`GreatswordMoves.FOCUS_FINISH` suit ces poses : à refaire si elles changent. Celle du marteau est dans
`tools/make_hammer_animations.py` (`focus`) : un seul mouvement de 110 ticks, coupé en quatre (`FOCUS_CUTS`). Un monstre d'addon se blesse sans rien faire : sa lueur suit les os qui
portent les boîtes de chaque partie.

## Ce qu'il reste

- La part « blessure » des talents Point sensible et Briseur.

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
| Dernier coup de l'attaque focus sur une blessure | ×2 | `focus_damage` |
| Étourdissement après ce coup | 3 s | `focus_stun_seconds` |

Avec leur vie ordinaire, une première blessure demande donc 60 dégâts au Corvalith, 66 au BloodClaw et 96 au Galevolt. Rien ne s'ajoute pendant qu'une blessure est
ouverte, sauf ce qui la fait disparaître. Une partie tranchée ne se blesse plus. Un monstre abandonné qui récupère, ou remis « comme neuf » avec le bâton, n'a plus de blessure.

## L'attaque focus

Touche **X** (réglable), arme en main. Seule la grande épée en a une. Elle dure 80 ticks (4 s), en deux attaques jouées d'un trait :

1. `focus_strike`, un balayage au ras du sol (20 % de la puissance). Il **saisit** une blessure : celle de la partie visée, sinon la plus proche, à 4 blocs du torse,
   jusqu'à 80 degrés de chaque côté, sans mur entre les deux. La lame n'a pas besoin de la toucher : une tête est plus haute qu'un balayage bas. Le monstre saisi ne bouge
   plus jusqu'au dernier coup.
2. `focus_finish`, le grand coup (100 %, donc 200 % sur la blessure). Il touche la partie saisie où qu'elle soit, à 12 blocs au plus, puis la blessure disparaît et le
   monstre reste étourdi 3 s.

Sans blessure à portée, ce sont deux coups ordinaires, sans étourdissement. Rien n'interrompt le balayage ; ensuite, seule la roulade le fait. La blessure saisie est alors perdue.
Un seul chasseur saisit une blessure à la fois, et les coups des autres ne la font pas disparaître pendant ce temps.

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
| `Attack.Focus` | dit quelle attaque saisit (`SEIZES`) et laquelle éclate (`BURSTS`) |
| [WoundGlow](../../src/main/java/dev/wyverncraft/client/beast/WoundGlow.java) | la lueur : les os de la partie redessinés comme de la lumière |

Une autre arme a besoin de deux attaques à la suite, la première avec `.focus(SEIZES)` et `flow(…then…)`, la seconde avec `.focus(BURSTS)`, et de `.start(FOCUS, …)`. Les mouvements
du joueur sont dans `tools/make_animations.py` (`FOCUS`) : une seule suite de poses, coupée au tick 23. Un monstre d'addon se blesse sans rien faire : sa lueur suit les os qui
portent les boîtes de chaque partie.

## Ce qu'il reste

- L'attaque focus du marteau.
- La part « blessure » des talents Point sensible et Briseur.

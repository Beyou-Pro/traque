# Talents

**Cinq talents existent dans le jeu depuis la 0.10.0 : Attaque, Œil vif, Fil préservé, Souffle et Régénération d'endurance.** Tout le reste est une
proposition pour les versions suivantes ; les valeurs du cahier des charges y remplaceront celles d'ici quand elles diffèrent.

Un talent a des niveaux. Ceux de l'arme, des pièces, des joyaux, du talisman et des bonus de set s'additionnent, jusqu'au maximum du talent.

**Deux familles.** Un talent d'arme ne vient que de l'arme équipée, de ses joyaux ou du talisman ; un talent d'armure, que des cinq pièces, de leurs joyaux,
des bonus de set ou du talisman. Une vieille armure avec Attaque garde ce niveau écrit, mais il ne fait plus rien.

## Où les trouver

| Talent | Famille | Objets livrés |
|---|---|---|
| Attaque | arme | toutes les grandes épées : 1 |
| Œil vif | arme | joyau d'œil vif I : 1 |
| Fil préservé | arme | grande épée effilée : 1 ; joyau du fil I : 1 |
| Souffle | armure | plastron d'arpenteur : 1 ; talisman de chasseur I : 1, II : 2 ; joyau de souffle I : 1 |
| Régénération d'endurance | armure | bottes d'arpenteur : 1 ; joyau d'endurance I : 1 |

## La liste

**Colonne « État »**
- **Fait** : fonctionne.
- **Prêt** : tout ce qu'il faut existe, il reste à écrire l'effet.
- **Petit ajout** : il manque un compteur ou une donnée simple.
- **Plus tard** : dépend d'un système qui n'existe pas encore, nommé dans la case.

Les valeurs séparées par « / » vont du niveau 1 au maximum.

## Attaque

| Talent | Max | Effet par niveau | Où dans le code | État |
|---|---|---|---|---|
| Attaque | 5 | puissance +3 / +5 / +7 / x1.02 puis +8 / x1.04 puis +9 | `Strike.of` | **Fait** |
| Œil vif | 5 | affinité +4 / 8 / 12 / 16 / 20 % | `Strike.of`, affinité | **Fait** |
| Point sensible | 5 | affinité +6 / 12 / 18 / 24 / 30 % sur une zone fragile (60 ou plus) | `Strike.of`, zone | Prêt |
| Coup de maître | 5 | un critique fait x1.28 / 1.31 / 1.34 / 1.37 / 1.40 au lieu de x1.25 | `Critical` | Prêt |
| Pleine forme | 5 | puissance +2 / 4 / 6 / 8 / 10 % quand la vie est au maximum | `Strike.of` | Prêt |
| Dernier souffle | 5 | puissance +5 / 10 / 15 / 20 / 25 % sous 35 % de vie | `Strike.of` | Prêt |
| Force tranquille | 3 | affinité +10 / 20 / 30 % après 3 secondes d'endurance pleine | `Combat.tick`, `Strike.of` | Petit ajout : un compteur |
| Enchaînement | 5 | après 5 coups en 5 secondes, puissance +2 / 4 / 6 / 8 / 10 % | `Swings.strike` | Petit ajout : un compteur |
| Dégaine vive | 3 | affinité +30 / 60 / 100 % sur l'attaque lancée en dégainant | `Combat`, `Strike.of` | Petit ajout : retenir le dégainage |
| Riposte | 3 | après une garde parfaite, puissance +5 / 10 / 15 % pendant 10 secondes | `Guards`, `Strike.of` | Petit ajout : une durée |
| Revanche | 3 | après une mise au sol, puissance +10 / 15 / 25 % pendant 20 secondes | `Knockdowns`, `Strike.of` | Petit ajout : une durée |
| Briseur | 3 | dégâts +10 / 20 / 30 % pour casser une partie | `Corvalith`, queue | Prêt, mais seule la queue du Corvalith se casse |
| Fureur partagée | 5 | puissance +2 à +10 %, affinité +3 à +15 % contre un monstre enragé | `Strike.of` | Plus tard : colère des monstres |
| Rancune | 5 | puissance +2 à +10 % tant qu'il reste de la vie rouge | `Strike.of`, `Recovery` | Prêt |

## Éléments

| Talent | Max | Effet par niveau | Où dans le code | État |
|---|---|---|---|---|
| Attaque de feu, d'eau, de foudre, de glace, du néant (cinq talents) | 3 | élément de l'arme +40 / +50 et 10 % / +60 et 20 %. Rien sur une arme sans cet élément | `Strike.of`, élément | Prêt |
| Critique élémentaire | 3 | sur un critique, dégâts d'élément x1.05 / 1.10 / 1.15 | `Damage.of` | Prêt |
| Altérations (poison, paralysie, sommeil, explosion) | 3 | accumulation +5 / 10 / 20 % | | Plus tard : altérations des armes |

## Maniement de l'arme

| Talent | Max | Effet par niveau | Où dans le code | État |
|---|---|---|---|---|
| Concentration | 3 | charge plus rapide : le niveau 3 en 34 / 32 / 30 ticks au lieu de 36 | `Attacks`, niveaux de charge, client et serveur | Petit ajout : la règle doit recevoir le niveau, l'animation suivre |
| Fil préservé | 3 | 10 / 25 / 50 % de chances qu'une attaque n'use pas le tranchant | `Swings.wear` | **Fait** |
| Fil allongé | 5 | +10 points de tranchant au meilleur niveau de l'arme, par niveau | `Weapons.edge` | Petit ajout : le tranchant doit connaître le porteur |
| Affûtage rapide | 3 | aiguisoir en 45 / 30 / 15 ticks au lieu de 60 | `WhetstoneItem` | Prêt |
| Affûtage durable | 3 | aucune usure pendant 30 / 60 / 90 secondes après l'aiguisoir | `WhetstoneItem`, `Swings.wear` | Petit ajout : une durée |
| Lame obstinée | 3 | dégâts physiques +10 / 20 / 30 % sur une partie dure (moins de 40) | `Strike.of`, zone | Prêt |
| Rengaine vive | 3 | rengainer en 14 / 12 / 9 ticks au lieu de 16 | `CombatRules`, client et serveur | Petit ajout : l'animation doit suivre |

## Défense et garde

| Talent | Max | Effet par niveau | Où dans le code | État |
|---|---|---|---|---|
| Défense | 7 | défense +4 / 8 / 12 / 16 / 20 / 26 / 32 ; dès le niveau 4, +3 à toutes les résistances | `Worn` | Prêt |
| Résistance au feu, à l'eau, à la foudre, à la glace, au néant (cinq talents) | 3 | résistance +6 / 12 / 20 ; au niveau 3, défense +10 | `Worn` | Prêt. L'eau ne servira que contre d'autres joueurs pour l'instant |
| Bonne étoile | 3 | une fois sur quatre, dégâts reçus -15 / 30 / 50 % | `HarmTaken` | Prêt |
| Garde | 3 | endurance dépensée en garde -15 / 30 / 50 % | `Guards.through` | Prêt |
| Garde lourde | 3 | seuils de réaction de la garde +5 / 10 / 15 : plus de coups pris avec une réaction faible ou moyenne | `GuardStrength` | Prêt |
| Épaule d'acier | 3 | pendant le tacle, dégâts reçus x0.4 / 0.3 / 0.2 au lieu de x0.5 | `Guards.through` | Prêt |
| Pied ferme | 3 | recul des coups ordinaires -50 / 75 / 100 % | `Guards.onKnockback` | Prêt |
| Relevé rapide | 3 | au sol 38 / 32 / 26 ticks au lieu de 44 | `CombatRules`, client et serveur | Petit ajout : l'animation doit suivre |
| Récupération | 3 | soins reçus +10 / 20 / 30 % | `Recovery.heal` et l'événement de soin | Prêt |
| Résistance au poison | 3 | durée du poison -30 / -60 % / immunité | événement d'effet | Prêt |
| Résistance à l'étourdissement, à la paralysie, au sommeil | 3 | durée -30 / -60 % / immunité | | Plus tard : ces altérations |
| Sang-froid | 3 | résiste aux cris faibles / les ignore / ignore aussi les cris forts | | Plus tard : cris des monstres |
| Ancrage | 3 | même principe contre le vent et les secousses du sol | | Plus tard : vent et secousses |

## Endurance et roulade

| Talent | Max | Effet par niveau | Où dans le code | État |
|---|---|---|---|---|
| Souffle | 5 | la roulade coûte -10 / 20 / 30 / 40 / 50 % : 12.5 au lieu de 25 au maximum | `Rolls.cost` | **Fait** |
| Régénération d'endurance | 3 | l'endurance remonte 10 / 30 / 50 % plus vite ; le délai avant ne change pas | `Stamina.tick` | **Fait** |
| Second souffle | à définir | une réserve d'endurance derrière la barre | | Plus tard : la réserve |
| Esquive | 5 | invulnérable 6 / 7 / 8 / 9 / 10 ticks pendant la roulade, au lieu de 5 (sur 12) | `CombatRules.isInvulnerable` | Petit ajout : la règle doit recevoir le niveau |
| Longue roulade | 3 | distance de la roulade +10 / 20 / 30 % | `Rolls.push` | Prêt |
| Marathonien | 3 | actions qui vident l'endurance en continu -15 / 30 / 50 % | | Plus tard : aucune action de ce type |

## Confort

| Talent | Max | Effet par niveau | Où dans le code | État |
|---|---|---|---|---|
| Bon appétit | 3 | manger et boire 20 / 35 / 50 % plus vite | événement d'utilisation d'objet | Prêt |
| Restes | 3 | 10 / 25 / 45 % de chances de ne pas consommer la nourriture ou la potion | événement d'utilisation d'objet | Prêt |
| Longue potion | 3 | effets bénéfiques +10 / 25 / 50 % de durée | événement d'effet | Prêt |
| Dépeceur | 3 | 10 / 20 / 30 % de chances d'un matériau de monstre en plus | table de butin | Plus tard : matériaux propres aux monstres |

## Bonus de set : idées

À 2 pièces, le niveau 1 du talent propre à l'ensemble ; à 4 pièces, le niveau 2, qui remplace le premier. La cinquième pièce reste libre, par exemple
pour un groupe.

| Ensemble | 2 pièces | 4 pièces | État |
|---|---|---|---|
| Arpenteur (existe) | rien | rien | voulu : ses talents sont sur ses pièces |
| Corvalith | éviter un coup en roulant rend 10 d'endurance | en plus, affinité +15 % pendant 8 secondes | Petit ajout |
| Forge (feu) | dégâts de feu reçus -10 % | en plus, 15 % de chances qu'un coup enflamme la cible 3 secondes | Prêt |
| Rempart (garde) | une garde parfaite rend 5 points de vie, une fois toutes les 10 secondes | en plus, le prochain coup fait +15 % | Petit ajout |
| Marée (endurance) | sous 30 % d'endurance, elle remonte 25 % plus vite | en plus, puissance +5 % quand elle est pleine | Petit ajout |
| Veilleur (défense) | vie pleine : dégâts reçus -5 % | vie pleine : dégâts reçus -10 % | Prêt |

## Ce que je propose de faire ensuite

Point sensible, Défense, les cinq résistances, Garde et Affûtage rapide : tous « Prêt », chacun change clairement la façon de jouer, et avec
les cinq talents en place ils suffisent à rendre deux ensembles différents.

## Ce qui vient de Monster Hunter Wilds

Les mécanismes sont inspirés du jeu. Les noms des talents plus particuliers et toutes les descriptions sont les nôtres, et les chiffres sont
adaptés aux 100 points de vie du mod. Vitalité, qui augmentait la vie maximum, est retirée de la liste : seuls les repas la changent.

| Constat sur Wilds | Ici | Source |
|---|---|---|
| Les niveaux des pièces s'additionnent, une pièce en donne un ou deux, beaucoup de talents vont jusqu'à 3 ou 5 | pareil | [Gamer Guides](https://gamerguides.com/monster-hunter-wilds/guide/getting-started/gameplay/equipment-skills-monster-hunter-wilds) |
| Attaque a 5 niveaux dans Wilds, et 7 dans Monster Hunter Rise: Sunbreak | 5 : le cahier des charges a remplacé les 7 niveaux demandés d'abord | [Destructoid](https://www.destructoid.com/all-weapon-skills-in-monster-hunter-wilds/), [Monster Hunter Wiki](https://www.monsterhunterwiki.org/wiki/Attack_Boost_(MHRS)) |
| Les talents d'attaque de ce genre y sont classés comme talents d'arme, à part de ceux des armures | pareil depuis la 0.10.0 : deux familles | [Destructoid](https://www.destructoid.com/all-weapon-skills-in-monster-hunter-wilds/), [RPG Site](https://rpgsite.net/guide/16918-monster-hunter-wilds-equipment-skills-guide-all-armor-skills-detailed-what-they-do) |
| Bonus de set à 2 puis 4 pièces | pareil | [Game8](https://game8.co/games/Monster-Hunter-Wilds/archives/482548), [GameWith](https://gamewith.net/monster-hunter-wilds/53124) |
| Autre famille, les talents de groupe : 3 pièces, d'ensembles différents | le mécanisme existe, aucun groupe n'est livré | [GameWith](https://gamewith.net/monster-hunter-wilds/53122), [Game8](https://game8.co/games/Monster-Hunter-Wilds/archives/482545) |
| Un seul talisman, avec le plus souvent un talent de niveau 1 à 3 ou plus, amélioré à la forge ; d'autres sont tirés au hasard | un seul talisman, fixe, amélioré à la Forge | [Gamer Guides](https://www.gamerguides.com/monster-hunter-wilds/guide/getting-started/gameplay/talismans-monster-hunter-wilds), [Monster Hunter Wiki](https://monsterhunterwiki.org/wiki/MHWilds/Talismans) |
| Défense : dégâts x 80 / (80 + défense) | la même courbe, avec moins de défense par pièce | [Game8](https://game8.co/games/Monster-Hunter-Wilds/archives/500313) |
| Résistance : 25 enlève 25 % des dégâts, -25 en ajoute 25 % | pareil, limité entre -100 et 75 | [Game8](https://game8.co/games/Monster-Hunter-Wilds/archives/500333) |
| À 20 de résistance, immunité au fléau de cet élément | pas de fléaux pour l'instant | [Game8](https://game8.co/games/Monster-Hunter-Wilds/archives/500333) |
| Les premiers ensembles sont listés à 11 de défense, avec un ou deux points forts en résistance | l'esprit de l'ensemble d'arpenteur | [RPG Site](https://www.rpgsite.net/guide/16924-monster-hunter-wilds-all-armor-sets-all-low-rank-high-rank-craftable-armor-their-skills) |

**Limites de la recherche.** Ce sont des guides de joueurs, pas des documents de Capcom, et certaines pages datent peut-être d'avant une mise à jour :
deux sites donnent par exemple des chiffres différents pour un même bonus de set. Je n'ai pas trouvé de source pour une limite de résistance
dans Wilds : nos bornes sont un choix. Les variantes d'armure existent aussi dans Wilds ; elles restent à faire.

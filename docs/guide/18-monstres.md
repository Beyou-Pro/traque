# 18. Les monstres en chiffres

Toutes les valeurs des trois grands monstres, relevées dans le code de la **0.28.0**. Comment leur code marche est dans [Créatures](4-creatures.md). Si tu
changes un chiffre dans le code, change-le ici aussi ; [où changer chaque valeur](#où-changer-chaque-valeur) dit dans quel fichier.

À savoir pour lire les tableaux :

- **Dégâts** : sur les 100 points de vie d'un chasseur, avant son armure.
- **Distances** : en blocs, pour un monstre de taille normale. Elles grandissent avec lui ; sa vie et ses dégâts, non.
- **Temps** : en secondes, depuis le début de l'attaque. 1 seconde vaut 20 ticks.
- **Vitesse demandée** : au sol, le jeu la met au carré. x1,5 fait donc aller 2,25 fois plus vite. Les autres vitesses de cette page sont les vraies.

## Comparer les trois

| | Corvalith | BloodClaw | Galevolt |
|---|---|---|---|
| Points de vie | 500 | 550 | 800 |
| Hauteur : petite, normale, grande | 5 / 5,8 / 6,6 | 2,35 / 2,6 / 3,1 | 6,3 / 7 / 8 |
| Boîte de collision (largeur x hauteur) | 2,2 x 4 | 1,9 x 2,3 | 3,2 x 4,5 |
| Attribut de vitesse du jeu | 0,27 | 0,29 | 0,30 |
| Rotation par tick, en chasse | 3,5° | 8° (4° épuisé) | 5° |
| Voit un joueur à | 32 blocs | 32 blocs | 40 blocs |
| Attaque la plus forte | Bond, 55 | Saut du mur et Écrasement, 60 | Grand rayon, 95 |
| Élément de ses attaques | néant (une partie) | aucun, mais il fait saigner | foudre |
| Meilleur élément contre lui | foudre | glace | glace |
| Expérience | 40 | 50 | 80 |
| Points de chasseur, première fois puis ensuite | 100 / 80 | 130 / 100 | 170 / 130 |
| Étoiles du contrat | 2 | 3 | 4 |
| Dépeçages du corps par chasseur | 3 | 3 | 4 |

La taille est tirée au sort à l'apparition, le plus souvent près du milieu. `{Height:7.5f}` à la fin d'un `/summon` la choisit. Aucun des trois ne recule sous
les coups ni n'a d'armure.

## Les règles communes

### Ce que le chasseur fait au monstre

La formule est dans [Dégâts et armes](3-degats.md) :

```
physique    = puissance x motion x zone / 100 x tranchant x critique
élémentaire = élément / 10 x (0.4 + motion) x zone de l'élément / 100 x tranchant élémentaire
total       = physique + élémentaire
```

La **zone** est le chiffre des tableaux « Ce que ses parties laissent passer » : 70 veut dire que 70 % du coup passe. Une arme ordinaire de Minecraft fait ses
dégâts x zone / 50.

**Exemple :** puissance 90, feu 300, tranchant bleu, motion 1.5, sur la tête du Galevolt (70 en tranchant, 10 en feu).

- physique : 90 x 1.5 x 0.70 x 1.2 = 113,4
- élémentaire : 30 x 1.9 x 0.10 x 1.0625 = 6,1
- total : **119,5**, puis x1,3 si le Galevolt est épuisé, soit environ 155

### Ce que le monstre fait au chasseur

- Le chiffre des tableaux passe d'abord par les multiplicateurs du monstre (sa fureur, sa charge), puis par la garde et l'armure du chasseur.
- **Poussée** : ce que le coup fait à la garde. Les seuils d'une arme sont 25 et 50 si elle n'en a pas d'autres.
- **Met au sol** : ces coups ne dépendent pas de la difficulté. Les autres suivent la règle de Minecraft : x1,5 en difficile, moitié + 1 en facile.
- Une attaque blesse un chasseur une seule fois, sauf celles qui sont notées en plusieurs coups. Les murs l'arrêtent, une roulade l'évite.

### Points de vie selon le nombre de chasseurs

Seulement pour un monstre de contrat. Ses dégâts ne changent pas. Un monstre libre garde toujours sa vie de base.

| Chasseurs | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| Multiplicateur | x1 | x1,55 | x2 | x2,4 | x2,75 | x3,1 | x3,4 | x3,7 |
| Corvalith | 500 | 775 | 1000 | 1200 | 1375 | 1550 | 1700 | 1850 |
| BloodClaw | 550 | 852,5 | 1100 | 1320 | 1512,5 | 1705 | 1870 | 2035 |
| Galevolt | 800 | 1240 | 1600 | 1920 | 2200 | 2480 | 2720 | 2960 |

### Casser une partie

- Les dégâts faits à une partie s'ajoutent. Arrivée à sa résistance, elle cède. La résistance ne change pas avec le nombre de chasseurs.
- Le talent qui aide à casser ne multiplie que ce compte, pas les dégâts au monstre.
- Une queue se **tranche** : les coups donnés avec un marteau n'y comptent pas.
- Le butin d'une partie cassée va aux chasseurs qui avaient blessé le monstre. Une queue tranchée se dépèce au sol, une fois par chasseur.

### KO et épuisement au marteau

| | Pour un grand monstre | Durée | Effet |
|---|---|---|---|
| KO | 120, sur la tête seulement | 5 s | il tombe et ne fait plus rien |
| Épuisement | 180, n'importe où | 15 s | son attribut de vitesse est multiplié par 0,6, et il s'arrête par moments |

Chaque fois multiplie le seuil suivant par 1,5. La jauge perd 1 par seconde. Tout se règle dans `serverconfig/wyverncraft-ailments.toml`. Voir
[Le marteau](17-marteau.md#ko-et-épuisement).

### Apparition

Toutes les 30 secondes, une région qui a une bonne place tire au sort. Les chances sont dans la fiche de chaque monstre, sur 100. Les règles complètes sont
dans [hunt-contract.md](../hunt-contract.md).

### Les blessures

Une partie qui prend assez de dégâts se blesse et brille en rouge. Tout est expliqué dans [Les blessures et l'attaque focus](19-blessures.md).

| | Corvalith | BloodClaw | Galevolt |
|---|---|---|---|
| Dégâts pour ouvrir la première blessure d'une partie (12 % de la vie) | 60 | 66 | 96 |
| La deuxième, la troisième sur la même partie (×1,5 à chaque fois) | 90, 135 | 99, 148,5 | 144, 216 |
| Dégâts d'attaques normales qui font disparaître la blessure | 60 | 66 | 96 |

Une attaque normale sur une blessure fait **×1,5**. L'attaque focus fait **×2** et étourdit dès le coup final, jusqu'à 3 s après la fin de l'attaque. Une blessure se referme seule après 45 s.
Ces valeurs se changent dans `serverconfig/wyverncraft-wounds.toml`.

## Le Corvalith

### Ses attaques

| Attaque (nom dans le code) | Dégâts | Poussée | Portée | Il vise jusqu'à | Blesse | Fin | Pour l'éviter |
|---|---|---|---|---|---|---|---|
| Coup de patte (`KICK`) | 30 | 20 | 4,6 devant | 0,35 | 0,55 à 0,65 | 1,3 | garde |
| Balayage de queue (`SWEEP`) | 35 | 35 | 5,4 tout autour | 0,8 | 1 à 1,4 | 2,2 | roulade |
| Bond (`POUNCE`) | 55, met au sol | 60 | bond de 13 au plus, puis 3,1 autour | 1 | 1,2 à 1,85 | 3,1 | roulade ou tacle |
| Éclats de cristal (`SHARDS`) | 40, dont 15 de néant | 40 | 9 devant | 1,4 | 1,8 à 2 | 3,3 | pas de côté |
| Balayage du moignon (`STUMP_SWEEP`) | 15 | 15 | 3,9 tout autour | 0,8 | 1 à 1,4 | 2,2 | roulade ; seulement sans queue |

Il les choisit selon la distance : Coup de patte jusqu'à 4,3 blocs, Balayage jusqu'à 5,2 (moignon : 3,7), Éclats de 3,5 à 8,5, Bond de 5,5 à 13. Il ne répète pas la même si
une autre convient.

### Ses états et ses multiplicateurs

Il n'a **ni fureur ni fatigue** : aucun état ne change ses dégâts.

| Quand | Effet |
|---|---|
| Il court (cible à plus de 9 blocs) | vitesse demandée x1,5 |
| Sous 30 % de vie, une seule fois | il fuit 6 secondes, vitesse demandée x1,7 |
| Queue ou patte cassée | il boite : vitesse demandée x0,75, pauses x1,3, n'enchaîne plus |
| Après une attaque légère | 25 % de chances d'enchaîner, jamais deux fois de suite |
| Entre deux attaques | pause de 1 à 2,5 secondes, sans tourner le corps ; 1,5 seconde au moins après un Bond ou des Éclats |

### Ses parties

| Partie | Résistance | Une fois cassée |
|---|---|---|
| Tête | 110 | vacille 3,5 s |
| Queue | 130 | vacille 3,5 s ; plus de Bond, d'Éclats ni de grand Balayage ; il boite |
| Chaque patte | 80 | tombe 5 s ; il boite |
| Corps | ne casse pas | |

**Ce que ses parties laissent passer**

| Partie | Tranchant | Contondant | Perçant | Feu | Eau | Foudre | Glace | Néant |
|---|---|---|---|---|---|---|---|---|
| Tête | 70 | 75 | 60 | 15 | 10 | 30 | 10 | 5 |
| Corps | 45 | 45 | 50 | 15 | 5 | 20 | 10 | 5 |
| Queue | 60 | 45 | 35 | 10 | 5 | 25 | 5 | 0 |
| Pattes | 40 | 50 | 40 | 10 | 5 | 15 | 10 | 5 |

### Son butin

| D'où | Ce qu'on reçoit |
|---|---|
| Corps, à chaque dépeçage | plume x1-2 (60 %), griffe (30 %) ou éclat de crête (10 %) ; plus plumes de Minecraft x1-3 et éclats d'améthyste x1-2 |
| Tête cassée | éclat de crête x1-2, éclats d'améthyste x1-2 |
| Patte cassée | griffe x1-2, plume x1 |
| Queue dépecée | cristal de queue x1-2, éclats d'améthyste x2-3 |
| Contrat | griffe x1, plume x1-3, émeraudes x1-3 |

### Où il apparaît

Plaines, plaines de tournesols, prairies, cerisaies, pics rocheux, collines et forêts venteuses, savanes, forêts, forêts de bouleaux et forêts fleuries.
Jour clair **10**, nuit claire 4, pluie 3, orage 1.

## Le BloodClaw

### Ses attaques

| Attaque (nom dans le code) | Dégâts | Poussée | Portée | Il vise jusqu'à | Blesse à partir de | Fin | Pour l'éviter |
|---|---|---|---|---|---|---|---|
| Coups de griffes (`SLASH`) | 14 + 14, griffes | 20 | 4,5 devant | 0,4 | 0,4 et 0,65 | 1,4 | recule ou garde |
| Morsure (`BITE`) | 45 | 40 | ruée de 8 environ, gueule 4,2 | 0,5 | 0,6 | 1,7 | roulade sur le côté |
| Feinte (`FEINT`) | 30 | 30 | recule de 5, puis revient, 4,2 | 0,3 | 0,8 | 1,9 | ne le suis pas |
| Bond (`POUNCE`) | 30, griffes | 40 | bond de 12 au plus, puis 3 autour | 0,6 | 1,15 | 2,1 | roulade à l'arrivée |
| Saut du mur (`RICOCHET`) | 60, met au sol, griffes | 60 | 4 autour de l'arrivée | voir dessous | 2,65 | 4 | bouge dès qu'il quitte le mur |
| Coup de queue (`SWEEP`) | 45 | 40 | 6 tout autour, au ras du sol | 0,5 | 0,5 | 1,9 | saute |
| Écrasement (`SLAM`) | 60, met au sol, griffes | 60 | 4,4 devant | 0,9 | 1 | 2,7 | passe derrière |
| Onde de choc de l'Écrasement | 25, si le coup direct a raté | 35 | 6,4 devant, au sol | | 1,1 | | saute ou recule |
| Déchaînement (`FLURRY`) | 4 x 14 (griffes), 45, 45 | 20, 40, 40 | ruée puis queue | 0,8 | 0,8 | 5,3 | éloigne-toi ; seulement en Fureur |
| Rugissement (`ROAR`) | 0 | | 10 autour | | 0,4 | 1,5 | étourdit 0,8 s |

Le Saut du mur demande un mur de 4 blocs de haut à moins de 10 blocs. Il s'y accroche 2 secondes, grogne, puis plonge là où était sa cible.

**Ses chances de choisir chaque attaque**, en parts et non en pour cent :

| Distance | Attaques |
|---|---|
| Moins de 4,6 | Griffes 45, Feinte 20, Queue 20 (40 si deux chasseurs l'entourent), Écrasement 15 |
| De 4,6 à 8 | Morsure 50, Bond 30, Saut du mur 20 |
| De 8 à 16 | Bond 40, Saut du mur 40, approche en zigzag 20 |
| Jusqu'à 8, en Fureur | Déchaînement 25 en plus (50 après un festin) |

Entouré de deux chasseurs, il ajoute le Coup de queue (20) au-delà de 4,6 blocs. Sans mur, le Bond prend la part du Saut du mur. Jamais trois fois de suite la même.

**Ses enchaînements**, 60 % du temps, toujours en Fureur, jamais épuisé :

| Commence par | Calme | Fureur |
|---|---|---|
| Griffes | Morsure | Griffes, Morsure |
| Feinte | Griffes | rien |
| Bond | Queue | Griffes, Feinte, Écrasement |
| Saut du mur | rien | Queue, Morsure |

Il tourne ensuite autour de sa cible 1 à 2 secondes : moitié moins en Fureur ou si elle saigne, le double épuisé.

### Ses états et ses multiplicateurs

| État | Quand | Effet |
|---|---|---|
| **Fureur** | à 75, 50 et 25 % de vie, pendant 45 s | dégâts infligés **x1,2**, dégâts reçus **x1,15**, vitesse **x1,25**, préparations x0,75 (0,3 s au moins) |
| **Épuisement** | après chaque Fureur, pendant 15 s | vitesse x0,5, fins d'attaque x2, seulement Griffes et Morsure |
| **Festin** | une seule fois, après un épuisement sous 40 % de vie | mange 4 s ; tout dégât l'arrête ; s'il finit, nouvelle Fureur |
| **Agonie** | sous 10 % de vie | vitesse x0,35, rentre chez lui, n'attaque qu'à 5 blocs |

### Le saignement

- 3 coups de griffes en 10 secondes ouvrent la plaie : 2 pendant sa Fureur, et 1 de plus par patte avant cassée.
- Elle dure 12 secondes et retire 1,5 point de vie par seconde, **3** si le chasseur court ou attaque.
- Elle se ferme après 4 secondes accroupi sans bouger, ou avec de la viande cuite.

### Ses parties

| Partie | Résistance | Une fois cassée |
|---|---|---|
| Tête | 110 | vacille 2,2 s ; tous ses coups de gueule **x0,8** (Morsure, Feinte, ruée du Déchaînement) |
| Queue | 110 | vacille 2,2 s ; Coup de queue à 4 blocs au lieu de 6 |
| Chaque patte avant | 80 | tombe 4 s ; Écrasement **x0,6** et vitesse x0,8 dès la première ; un coup de griffes de plus pour saigner, à chaque patte |
| Corps, pattes arrière | ne cassent pas | |

**Ce que ses parties laissent passer**

| Partie | Tranchant | Contondant | Perçant | Feu | Eau | Foudre | Glace | Néant |
|---|---|---|---|---|---|---|---|---|
| Tête | 70 | 75 | 65 | 5 | 20 | 15 | 30 | 5 |
| Corps | 50 | 45 | 45 | 5 | 15 | 10 | 20 | 5 |
| Queue | 60 | 40 | 35 | 0 | 10 | 10 | 20 | 0 |
| Les quatre pattes | 45 | 55 | 40 | 5 | 10 | 10 | 25 | 5 |

### Son butin

| D'où | Ce qu'on reçoit |
|---|---|
| Corps, à chaque dépeçage | cuir x1-2 (60 %), griffe (30 %) ou croc (10 %) ; plus os x1-3 et bœuf cru x1-2 |
| Tête cassée | croc x1-2, os x1-2 |
| Patte avant cassée | griffe x1-2, cuir x1 |
| Queue dépecée | éperon de queue x1-2, os x2-3 |
| Contrat | griffe x1, cuir x1-3, émeraudes x2-5 |

### Où il apparaît

Badlands, taïgas, forêts sombres, jungles et côtes rocheuses. Jour clair 3, nuit claire 9, pluie 5, orage **10**.

## Le Galevolt

### Ses attaques

| Attaque (nom dans le code) | Dégâts | Poussée | Portée | Il vise jusqu'à | Blesse | Fin | Pour l'éviter |
|---|---|---|---|---|---|---|---|
| Fauche (`LEFT_SWEEP`, `RIGHT_SWEEP`) | 35 | 35 | 8,5 devant | 0,7 | 0,9 à 1,1 | 2,2 | roulade |
| Écrasement d'aile (`LEFT_SLAM`, `RIGHT_SLAM`) | 60, met au sol | 60 | 8, étroit | 1 | 1,3 à 1,35 | 3,1 | écarte-toi de l'aile levée |
| Charge cornue (`HORN_CHARGE`) | 55 | 50 | 7 devant lui, en courant | 1,1 | 1,2 à 2,2 | 3,7 | roulade sur le côté |
| Coup de queue (`TAIL_SWEEP`) | 40 | 40 | 10 tout autour | 0,7 | 0,9 à 1,35 | 2,7 | saute |
| Bond (`LEAP`) | 60, met au sol | 60 | 6,5 autour | 0,9 | 1,9 à 2 | 3,5 | roulade quand il touche le sol |
| Plaquage (`PIN`) | 15, puis 25 et 20 de foudre | 30, 30, 20 | 6,5 devant | 0,8 | 1 à 1,3, puis 1,8 et 2,4 | 4,2 | roulade sur le côté |
| Décharge (`DISCHARGE`) | 30 de foudre, ralentit 2 s | 20 | 7,5 autour | 0,8 | 1 à 1,15 | 2,3 | éloigne-toi |
| Rayon (`BEAM`) | 55 de foudre | 40 | 32 en ligne | 4,2 | 4,6 à 6,6 | 8,4 | écarte-toi juste avant le tir |
| Rayon en vol (`AIR_BEAM`) | 45 de foudre | 35 | 40 en ligne | 3,4 | 3,8 à 5,5 | 6,6 | pareil |
| Piqué (`DIVE`) | 60, met au sol | 60 | 6,5 autour | 0,8 | 1,5 à 1,6 | 3,4 | roulade au dernier moment |
| Passage en vol (`SWOOP`) | 40 | 40 | 6 devant, large | 0,7 | 0,9 à 2,1 | 3 | roulade |
| **Grand rayon** (`ULTIMATE`) | **95** de foudre, met au sol | 90 | 40 en ligne, très large | 6,6 | 7,2 à 10,2 | 11 | écarte-toi dès qu'il a fini de charger |
| Rugissement (`ROAR`) | 0, ralentit 2 s | | 11 autour | | 0,9 | 2,5 | |

Le Plaquage ne donne ses deux derniers coups qu'au chasseur attrapé, puis le lâche à 2,9 secondes.

### Ses états et ses multiplicateurs

| État | Quand | Effet |
|---|---|---|
| **Rage** | à 60 puis 25 % de vie, pendant 60 s | dégâts **x1,15**, préparations x0,8, pauses x0,6, jusqu'à trois attaques de suite |
| **Chargé** | charge de 60 ou plus | dégâts **x1,15** (sauf le Grand rayon), pauses x0,8. S'ajoute à la rage : **x1,32** |
| **Foudre au maximum** | charge pleine | prépare son Grand rayon |
| **Épuisé** | après le Grand rayon, une fois posé, pendant 4 s | ne bouge plus, prend **x1,3** sur la tête et le corps |
| **À terre** | abattu en vol, pendant 6 s | ne fait rien |

Grand rayon : 95 x charge maximum / 100, puis x1,15 en rage. Avec quatre parties cassées, il fait donc 57.

Entre deux attaques, il attend 0,9 à 1,6 seconde au sol, 1,3 à 2 secondes en vol.

### Sa charge, de 0 à 100

| Ce qui la change | Combien |
|---|---|
| En combat | +0,4 par seconde |
| Sous un vrai orage, à ciel ouvert | +1 par seconde |
| Sa queue traîne sur du sable | +0,8 par seconde |
| Un coup qui racle le sable | +4 |
| Rayon / Décharge ou Rayon en vol / Plaquage | +12 / +10 / +8 |
| Une fulgurite brisée par un chasseur à moins de 32 blocs | -8 |
| Une partie cassée | -20 d'un coup, et maximum réduit de 10 ; il se charge aussi plus lentement |
| Grand rayon | retombe à 0, et rien ne le charge pendant 10 secondes |

À partir de 25, il peut lancer ses rayons et laisse de la fulgurite.

### Son vol

- En combat : au sol 7 secondes au moins (+50 % par aile cassée), puis en l'air 28 secondes environ au plus, pour 5 ou 6 attaques.
- Sans proie : 45 à 60 secondes en l'air, 15 à 21 secondes au sol.
- Il tombe si une partie casse, ou s'il perd **8 % de sa vie totale** en un vol (64 points seul).

### Ses parties

| Partie | Résistance | Une fois cassée |
|---|---|---|
| Tête | 150 | rien de plus que les règles ci-dessous |
| Chaque aile | 130 | reste au sol plus longtemps avant de redécoller |
| Queue | 150 | son bout tombe et se dépèce |
| Corps, pattes | ne cassent pas | |

Toute partie cassée le fait vaciller 3 secondes (ou tomber s'il vole) et réduit sa charge, donc son Grand rayon. Les autres rayons gardent leurs dégâts.

**Ce que ses parties laissent passer**

| Partie | Tranchant | Contondant | Perçant | Feu | Eau | Foudre | Glace | Néant |
|---|---|---|---|---|---|---|---|---|
| Tête | 70 | 75 | 65 | 10 | 20 | 0 | 30 | 5 |
| Corps | 40 | 45 | 45 | 5 | 10 | 0 | 20 | 5 |
| Ailes | 65 | 55 | 60 | 10 | 15 | 0 | 25 | 5 |
| Pattes | 45 | 55 | 40 | 5 | 10 | 0 | 15 | 5 |
| Queue | 55 | 40 | 35 | 5 | 15 | 0 | 20 | 0 |

### Son butin

| D'où | Ce qu'on reçoit |
|---|---|
| Corps, à chaque dépeçage | plaque x1-2 (60 %), serre (30 %) ou corne (10 %) ; plus os x1-3 et bœuf cru x1-3 |
| Tête cassée | corne x1-2, plaque x1 |
| Aile cassée | serre x1-2, plaque x1 |
| Queue dépecée | fulgurite x1-2, plaque x1-2, os x2-3 |
| Contrat | serre x1, plaque x1-3, émeraudes x3-6 |

### Où il apparaît

Déserts, badlands et savanes. Jour clair 5, nuit claire 3, pluie 5, orage **14**.

### Ses réglages de serveur

Dans `wyverncraft-server.toml`, sans recompiler. Un monde déjà créé garde les siens.

| Réglage | Défaut | Effet |
|---|---|---|
| `damage` | 1 | multiplie tous ses dégâts |
| `speed` | 1 | marche, course et vol |
| `detection_range` | 40 | distance à laquelle il voit un joueur |
| `pauses` | 1 | attente entre deux attaques |
| `recovery` | 1 | durée de son épuisement |
| `seconds_on_the_ground` | 7 | temps au sol avant de redécoller |
| `flies` | true | s'il vole ; sans vol, pas de Grand rayon |
| `charge_gain` | 1 | vitesse de charge |
| `charging_from`, `charged_from` | 25, 60 | seuils de sa charge |
| `fulgurite_deposits` | true | s'il laisse de la fulgurite |
| `raises_storm` | true | si ses rayons lèvent l'orage |

## Où changer chaque valeur

| Valeur | Fichier |
|---|---|
| Points de vie, vitesse, expérience | [Corvalith](../../src/main/java/dev/wyverncraft/beast/Corvalith.java), [BloodClaw](../../src/main/java/dev/wyverncraft/beast/BloodClaw.java), [Galevolt](../../src/main/java/dev/wyverncraft/beast/Galevolt.java) |
| Taille, résistance des parties, rotation | [CorvalithBody](../../src/main/java/dev/wyverncraft/beast/CorvalithBody.java), [BloodClawBody](../../src/main/java/dev/wyverncraft/beast/BloodClawBody.java), [GalevoltBody](../../src/main/java/dev/wyverncraft/beast/GalevoltBody.java) |
| Dégâts, portée et rythme des attaques | [CorvalithMove](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithMove.java), [BloodClawMove](../../src/main/java/dev/wyverncraft/beast/rules/BloodClawMove.java), [GalevoltMove](../../src/main/java/dev/wyverncraft/beast/rules/GalevoltMove.java) ; le rythme change aussi les poses |
| Choix des attaques, pauses | [CorvalithThought](../../src/main/java/dev/wyverncraft/beast/rules/CorvalithThought.java), [BloodClawMind](../../src/main/java/dev/wyverncraft/beast/rules/BloodClawMind.java), [GalevoltMind](../../src/main/java/dev/wyverncraft/beast/rules/GalevoltMind.java) |
| Fureur, rage, charge | [BloodClawTemper](../../src/main/java/dev/wyverncraft/beast/rules/BloodClawTemper.java) (ses multiplicateurs sont dans `BloodClawMove`), [GalevoltTemper](../../src/main/java/dev/wyverncraft/beast/rules/GalevoltTemper.java), [GalevoltCharge](../../src/main/java/dev/wyverncraft/beast/rules/GalevoltCharge.java) |
| Saignement | [Wounds](../../src/main/java/dev/wyverncraft/harm/rules/Wounds.java) |
| Ce que les parties laissent passer | [hit_zones.json](../../src/main/resources/data/wyverncraft/data_maps/entity_type/hit_zones.json) |
| Biomes et chances | [habitat.json](../../src/main/resources/data/wyverncraft/data_maps/entity_type/habitat.json) et les tags [biome](../../src/main/resources/data/wyverncraft/tags/worldgen/biome) |
| Points de chasseur | [hunter_points.json](../../src/main/resources/data/wyverncraft/data_maps/entity_type/hunter_points.json) |
| Butin | [loot_table/beast](../../src/main/resources/data/wyverncraft/loot_table/beast) et [loot_table/contract](../../src/main/resources/data/wyverncraft/loot_table/contract) |
| Vie selon le nombre de chasseurs | [Order](../../src/main/java/dev/wyverncraft/hunt/rules/Order.java) |
| Étoiles, durée et échecs d'un contrat | [contract](../../src/main/resources/data/wyverncraft/wyverncraft/contract) |

Les fichiers `.json` se rechargent avec `/reload` ; le reste demande de recompiler.

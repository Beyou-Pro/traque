# 2. Combat

Ce qui est commun à toutes les armes est dans [CombatRules](../../src/main/java/dev/wyverncraft/combat/rules/CombatRules.java) (postures, endurance, garde). Ce qui est propre
aux grandes épées (durées, puissance, trajet et suite des attaques) est dans [GreatswordMoves](../../src/main/java/dev/wyverncraft/combat/rules/GreatswordMoves.java). Une autre famille
d'armes a son propre [Moveset](../../src/main/java/dev/wyverncraft/combat/rules/Moveset.java) : voir [Écrire un addon](15-addons.md#une-famille-darmes).
Celui du [marteau](17-marteau.md) est écrit dans un fichier.

## L'arme équipée

**L'arme est celle de l'emplacement, partout :** `Equipment.weapon(player)`. Une épée lourde tenue en main ou rangée dans la barre
d'objets n'est qu'un bagage.

[Equipment](../../src/main/java/dev/wyverncraft/equipment/Equipment.java) est un petit inventaire attaché au joueur : l'arme,
puis l'armure et le talisman (voir [Armures](8-armures.md)).
[HunterSlot](../../src/main/java/dev/wyverncraft/equipment/HunterSlot.java) est la case que l'on voit dans l'écran d'inventaire.

- **Changer l'arme :** `Equipment.setWeapon(joueur, arme)`.
- **Modifier l'arme elle-même** (son usure, par exemple) : appeler ensuite `Equipment.of(joueur).setChanged()`, sinon les autres
  joueurs ne le sauront pas.
- **Autre arme, arme cassée ou retirée :** `setChanged` et `tick` le voient, et `Combat.onWeaponTaken` la range aussitôt. Il n'y a donc
  jamais de coup sans arme.
- **Mort :** elle tombe avec le reste, ou reste avec `keepInventory`.

**Arme sortie.** `Equipment.isHotbarLocked(joueur)` répond oui. Alors :

- la main principale tient l'arme pour tout le jeu, autres mods compris : `getMainHandItem()` la renvoie
  ([PlayerMixin](../../src/main/java/dev/wyverncraft/mixin/PlayerMixin.java)). L'objet de la barre est mis de côté, intact ;
- la barre d'objets est bloquée deux fois : chez le client ([HotbarLock](../../src/main/java/dev/wyverncraft/client/HotbarLock.java)) pour que rien ne bouge à
  l'écran, et sur le serveur ([ServerGamePacketListenerImplMixin](../../src/main/java/dev/wyverncraft/mixin/ServerGamePacketListenerImplMixin.java)), qui ne fait pas
  confiance au client ;
- l'arme ne peut pas être retirée de sa case à la main (`HunterSlot.mayPickup`) : ce serait plus rapide que de rengainer.

**Arme dans le dos.** La barre et les mains fonctionnent comme dans Minecraft. Le clic gauche ne dégaine que si la main est vide et
qu'aucun bloc n'est visé (`ClientSwings.drawsByClick`).

## L'état

`CombatState(stance, ticks, stamina, armed, moves, move, charge, opening, fresh, handling)`

| Champ | Sens |
|---|---|
| `stance` | la posture, une seule à la fois |
| `ticks` | temps passé dans cette posture |
| `stamina` | une [Stamina](../../src/main/java/dev/wyverncraft/combat/rules/Stamina.java) : ce qui reste, le plafond usé par la chasse, le plafond normal (100, ou 150 avec un repas), la pause |
| `armed` | l'arme sera-t-elle sortie à la fin de cette posture ? |
| `moves` | le `Moveset` de l'arme sortie ; `Moveset.NONE` quand elle est rangée |
| `move` | le nom de l'attaque ou de la charge en cours, vide dans les autres postures |
| `charge` | niveau de charge du coup en cours, 0 à 3 |
| `opening` | ticks restants pour profiter d'une garde parfaite |
| `fresh` | l'arme vient d'être dégainée, ou cette attaque est la première depuis (talent Dégaine vive) |
| `handling` | un [Handling](../../src/main/java/dev/wyverncraft/combat/rules/Handling.java) : ce que les talents changent à cette posture |

**`Handling` est lu une fois, au début de la posture** (`Skills.handling(player)`), et gardé jusqu'à sa fin : prix et distance de la roulade, ticks
d'invulnérabilité, temps de charge, rengainage, temps au sol. Changer d'armure au milieu d'un geste n'y change donc rien. Il voyage avec
l'état, si bien que les autres joueurs voient le geste à la bonne vitesse.

Quand la durée d'une posture est écoulée, `CombatRules.tick` passe à `DRAWN` si `armed` est vrai, sinon à `SHEATHED`. Une charge
trop longue (70 ticks) lance le coup toute seule.

## Les postures

| Posture | Durée | Sens |
|---|---|---|
| `SHEATHED` | sans fin | arme dans le dos |
| `DRAWING`, `SHEATHING` | 8, 16 (moins avec Rengaine vive) | dégainer, rengainer |
| `DRAWN` | sans fin | arme prête |
| `ROLLING` | 12 | roulade, invulnérable des ticks 2 à 6 (plus longtemps avec Esquive) |
| `CHARGING` | jusqu'à 70 | une charge ; `move` dit laquelle |
| `ATTACKING` | celle de l'attaque | une attaque ; `move` dit laquelle |
| `GUARDING` | sans fin | garde levée, au moins 10 ticks |
| `DOWNED` | 44 (moins avec Relevé rapide) | au sol, puis se relève |

## De l'action à la posture

`CombatRules.tryStart(state, action, handling, weapon)` contient toutes les transitions. « Libre » veut dire `DRAWN`, ou une attaque arrivée à
son tick `cancelFrom`. Ce que font les trois boutons d'attaque vient du `Moveset` ; le tableau donne celui de la grande épée.

| Action | Condition | Résultat |
|---|---|---|
| `DRAW` | `SHEATHED` | `DRAWING` |
| `SHEATHE` | `DRAWN` | `SHEATHING` |
| `ROLL` | 25 d'endurance (moins avec le talent Souffle), et libre, en charge, en garde, arme rangée ou en train de l'être | `ROLLING` |
| `PRIMARY` | libre | charge `charge`, puis `heavy_charge` et `last_charge` à la suite |
| `PRIMARY` | en garde | `kick` |
| `PRIMARY` | après une garde parfaite | charge `last_charge`, directement |
| `RELEASE` | en charge | l'attaque que cette charge relâche : `cleave`, `heavy_cleave`, `mountainfall` ou `upswing` |
| `SECONDARY` | en charge d'une frappe, ou libre après un balayage | `tackle` (`late_tackle` depuis les deux dernières charges) |
| `SECONDARY` | libre après un tacle | `bound` |
| `SECONDARY` | libre | `sweep` |
| `BOTH` | libre, ou début d'une attaque (3 ticks) | charge `upswing_charge` |
| `GUARD` | libre | `GUARDING` |
| `LOWER` | en garde depuis 10 ticks | `DRAWN` |

`CombatRules` ignore Minecraft. Les conditions liées au monde sont ajoutées autour : `Combat.canFight` (vivant, arme équipée),
`Rolls.start` (au sol, hors de l'eau, sans monture) et `Swings.start`.

## Les attaques

Une attaque est un `Move(ticks, hitsFrom, hitsTo, cancelFrom)` : durée totale, premier et dernier tick qui frappent, tick à partir
duquel on peut enchaîner. Avec sa puissance, son trajet et son avancée, il forme une [Attack](../../src/main/java/dev/wyverncraft/combat/rules/Attack.java).

| Attaque | Durée | Frappe | Enchaîne dès |
|---|---|---|---|
| Frappe 1, 2, 3 | 26, 30, 48 | 5–8, 7–10, 17–20 | 14, 18, 34 |
| Balayage | 18 | 4–8 | 11 |
| Tacle | 18 | 3–7 | 10 |
| Balayage en avançant | 26 | 7–11 | 17 |
| Attaque montante | 24 | 6–10 | 15 |
| Coup de pied | 14 | 4–6 | 9 |
| [Attaque focus](19-blessures.md), petit coup, puis grande attaque s'il touche une blessure | 34, 57 | 12–16, 4–43 | 23, seulement une roulade |

**Charge :** niveaux 1, 2 et 3 après 12, 24 et 36 ticks. Au-delà de 48, elle retombe au niveau 2. Concentration
raccourcit chaque niveau (`Handling.chargeTime`) ; il reste toujours 12 ticks pour profiter du dernier. Ces durées sont un `Hold`.

**Avancée :** `Attack.advance` donne les blocs parcourus à chaque tick. Une créature devant le joueur l'arrête
(`Swings.isBodyAhead`).

## Trouver ce que la lame touche

1. `Attack.blade(ticks)` donne la garde et la pointe de la lame à un instant, par rapport aux pieds du joueur, d'après son `BladePath`.
2. `Swings.path` échantillonne le trajet entre deux ticks, assez finement pour ne rien laisser passer entre deux positions.
3. `Swings.strike` prend les créatures proches, vérifie qu'une position de la lame traverse leur boîte et qu'aucun mur ne sépare
   le torse du joueur du point de contact.
4. Une créature n'est touchée qu'une fois par attaque (`Swing.touched`). Si elle a plusieurs parties, `firstPart` choisit la
   première rencontrée et, à égalité, la plus fragile. Une partie visée passe avant : voir [Viser et caméra](11-viser-et-camera.md).

`Swings.canHurt` exclut les animaux apprivoisés du joueur, ses alliés, et les autres joueurs quand le PvP est coupé.

## La garde

`HarmTaken` demande une seule fois à [Guards](../../src/main/java/dev/wyverncraft/combat/Guards.java) la part du coup qui passe (`Guards.through`).
Voir [Vie et dégâts reçus](9-vie.md).

- Elle couvre 120 degrés devant, et seulement les coups dont le profil dit `blocking: ordinary`. Avec Garde lourde, aussi ceux qui disent `guard_up`.
- Le talent Garde relève les seuils, puis réduit le prix de la réaction obtenue (`Worn.guardCost`). Souffle n'y touche pas.
- **La poussée** (`impact`) du coup décide de la réaction, pas ses dégâts. Les seuils appartiennent à l'arme (`GuardStrength`,
  composant `wyverncraft:guard`), 25 et 50 par défaut, bornes comprises.

| Réaction | Poussée | Endurance | Part qui passe |
|---|---|---|---|
| faible | jusqu'à 25 | 10 | rien |
| moyenne | jusqu'à 50 | 25 | 10 % |
| forte | au-delà | 40 | 20 %, recul doublé |

- **Garde parfaite :** coup reçu avant le 5e tick. La réaction devient faible, la garde ne peut pas
  tomber, et `opening` vaut 40 ticks. Contre une explosion (`firm`), elle reste moyenne.
- **Endurance insuffisante :** la garde tombe et le coup passe en entier.
- **Tacle :** pendant ses 10 premiers ticks (`Attack.bracedTo`, lu par `isBraced`), dégâts divisés par deux (davantage avec Épaule d'acier), ni recul ni mise au sol.

Après un coup payé, les suivants dont la réaction n'est pas plus forte sont gratuits pendant 10 ticks ; un plus fort ne coûte que
la différence. Sans cela, une créature qui blesse
en continu viderait l'endurance en une seconde.

## La mise au sol

Un type de dégât présent dans le tag [wyverncraft:heavy](../../src/main/resources/data/wyverncraft/tags/damage_type/heavy.json) est un coup
lourd : il met au sol. Ce qu'il fait à la garde dépend de sa poussée, comme pour les autres. Une fois les dégâts réellement pris, `Knockdowns.knockDown` passe le joueur en `DOWNED`, sauf si sa garde ou son tacle a
tenu, s'il est dans l'eau, sur une monture ou en vol. Il est invulnérable jusqu'à ce qu'il soit debout.

## La mémoire des touches

[ClientActions](../../src/main/java/dev/wyverncraft/client/ClientActions.java) rend les contrôles agréables :

- Une touche pressée trop tôt est retenue 8 ticks, ou 40 pendant qu'on dégaine.
- Un bouton maintenu relance l'attaque suivante (`leftUnused`), une garde maintenue se relève (`guardWanted`).
- Deux clics à 2 ticks d'écart ou moins deviennent `BOTH`. Le serveur en accepte 3, pour absorber le décalage des horloges.

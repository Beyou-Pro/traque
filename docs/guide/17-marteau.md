# 17. Le marteau

La deuxième famille d'armes : elle écrase, ne garde pas, ne coupe pas les queues, étourdit et épuise.

Chaque marteau vaut la grande épée du même nom : mêmes chiffres, mêmes talents, même prix à la Forge à partir du marteau du chasseur. Seul le type de dégâts change.

| Marteau | Allure |
|---|---|
| `hunters_hammer` | ardoise et cuivre |
| `ember_hammer` | un fourneau qui brûle derrière ses barreaux |
| `tide_hammer` | une pieuvre de corail, ses bras autour d'un bloc de pierre |
| `storm_hammer` | une grosse bobine de cuivre, des éclairs autour de sa tige |
| `frost_hammer` | un bloc de glace tenu par des griffes de métal |
| `void_hammer` | un bloc brisé, tenu par la faille |
| `keen_hammer` | une masse polie, et un bec courbe derrière |
| `bloodclaw_hammer` | un bloc d'os serré par la chair rouge de la bête |
| `galevolt_hammer` | deux faces violettes dans des écailles dorées |

Pour en ajouter un : une ligne dans `Hammers`, son nom dans le tag `hammers.json`, sa recette, ses deux noms et son script `make_<nom>_hammer.py`. Il doit avoir un modèle `<nom>_power`, que
montre la charge puissante ; `write_hammer` l'écrit.

| Fichier | Rôle |
|---|---|
| [hammer.json](../../src/main/resources/data/wyverncraft/moveset/hammer.json) | **tous les chiffres et toutes les suites** du marteau |
| [HammerMoves](../../src/main/java/dev/wyverncraft/combat/rules/HammerMoves.java), [MovesetFile](../../src/main/java/dev/wyverncraft/combat/rules/MovesetFile.java) | lisent ce fichier et en font un `Moveset` ; Java pur |
| [When](../../src/main/java/dev/wyverncraft/combat/rules/When.java), [Footing](../../src/main/java/dev/wyverncraft/combat/rules/Footing.java) | les conditions d'une suite ; Java pur |
| [Hammers](../../src/main/java/dev/wyverncraft/content/Hammers.java) | la famille, ses bruits et les objets |
| [Slopes](../../src/main/java/dev/wyverncraft/combat/Slopes.java) | où descend le sol, pour la glissade |
| [Ailments](../../src/main/java/dev/wyverncraft/ailment/Ailments.java), [Gauge](../../src/main/java/dev/wyverncraft/ailment/rules/Gauge.java), [AilmentConfig](../../src/main/java/dev/wyverncraft/ailment/AilmentConfig.java) | KO et épuisement : l'effet, la jauge, les réglages |
| [EffectsConfig](../../src/main/java/dev/wyverncraft/client/EffectsConfig.java) | couper l'arrêt sur impact ou la secousse de la caméra |
| `tools/make_<nom>_hammer.py` et [hammer_parts.py](../../tools/hammer_parts.py), [make_hammer_animations.py](../../tools/make_hammer_animations.py) | les modèles et les textures ; les animations |

## Les touches

| Touche | Arme sortie |
|---|---|
| Clic gauche maintenu | charge : on marche, l'endurance baisse. Un clic bref donne un petit coup de côté |
| Clic droit | attaque de base et ses suites. Sur une porte ou un coffre, il l'ouvre comme avant |
| R | Big Bang. Pendant une charge : charge puissante |
| X | [attaque focus](19-blessures.md#au-marteau) : un petit coup, puis deux tours et un coup au sol s'il touche une blessure |
| Sprint, pendant une charge et sur une pente | glissade |
| Alt gauche, E | rouler, rengainer, comme avec la grande épée |

R est la touche de la garde (`CombatAction.SPECIAL` au lieu de `GUARD` quand `Moveset.usesSpecial()`).

En bas à droite, [l'aide des combos](5-affichage.md#laide-des-combos) dit à chaque instant ce que fait chaque touche. J la cache.

## Le fichier des attaques

Il est lu au démarrage, des deux côtés : il faut **relancer le jeu** pour voir un changement, et le serveur doit avoir le même. Une faute (nom inconnu, clé
inconnue, ticks dans le désordre) arrête le jeu avec le nom de l'attaque.

`base_damage` : ce que vaut `damage: 1.0`, en pour cent de la puissance de l'arme. `power` : la charge puissante, son bouton et ses facteurs. `start` : ce que fait
chaque bouton quand rien n'est en cours.

**Une attaque**

| Clé | Sens |
|---|---|
| `ticks`, `hits`, `follow` | durée ; premier et dernier tick qui frappent ; tick à partir duquel on enchaîne |
| `path` | `falling`, `rising`, `["level", angle]`, `["backhand", angle]`, `["turning", tours]`, `["rolling", tours]` |
| `damage` | facteur de `base_damage`, ou une liste, un par niveau de charge |
| `stun`, `exhaust` | ce que le coup ajoute au KO (tête seulement) et à l'épuisement |
| `lift`, `push`, `shock` | soulève les petites créatures ; repousse ; rayon de l'onde de choc, qui fait la moitié des dégâts |
| `advance` | `[du tick, au tick, blocs par tick]` |
| `every`, `steer` | attaque à plusieurs coups : ticks entre deux ; degrés par tick dont on peut la tourner |
| `leap`, `then` | quitte le sol au départ ; attaque qui suit toute seule |
| `focus` | `seizes`, `holds` ou `bursts` : ce que l'attaque fait à une [blessure](19-blessures.md) |
| `after` | par bouton, l'attaque suivante. **Un bouton absent ne fait rien** jusqu'à la fin de l'attaque ; la roulade reste possible |

**Une charge** : `button`, `ticks_per_level`, `levels`, `longest`, `speed` (part de la marche), `stamina` (par tick), `slide` (blocs par tick sur une pente), `landing` (la charge
qui continue en bas), `releases` et `after`.

**Une suite** est un nom, ou une liste où la première qui convient est prise :
`{"move": "big_bang_2", "landed": true}`. Conditions : `level`, `footing` (`standing`, `moving`, `airborne`), `landed` (le coup d'avant a touché), `fresh` (arme tout juste sortie),
`power`, `from` et `to` (ticks de l'attaque d'avant).

Après un changement de durée, relance `python3 tools/make_hammer_animations.py` : il lit les durées dans ce fichier.

## KO et épuisement

- **KO :** les coups sur la tête remplissent une jauge. Pleine, la créature ne bouge plus et des étoiles tournent au-dessus d'elle. Un grand monstre joue sa chute et reste au sol
  (`GreatBeast.daze()` dit laquelle). Une créature sans parties a une tête estimée : le haut de sa boîte.
- **Épuisement :** tous les coups comptent. La créature est ralentie.
- Chaque fois rend la suivante plus longue à obtenir, et la jauge baisse avec le temps. Les joueurs ne sont ni étourdis ni épuisés.
- Les seuils, durées et facteurs sont dans `serverconfig/wyverncraft-ailments.toml` du monde. Le bâton de dressage affiche les deux jauges.

## Dégâts comparés à la grande épée

En pour cent de la puissance de l'arme par seconde, tout touche, même tranchant, sans talent. Une suite est comptée jusqu'au moment où l'on peut enchaîner.

| Suite | %/s |
|---|---|
| Grande épée, trois frappes chargées au niveau 3 | 36 |
| Grande épée, clics droits | 28 |
| Marteau, Big Bang complet | 34 |
| Marteau, les deux coups du dessus puis le coup montant | 28 |
| Marteau, charge 1 et sa suite | 20 |
| Marteau, charge 2 (puissante) | 15 (19) |
| Marteau, charge 3 sur place (puissante) | 12 (15) |
| Marteau, rotation complète | 12 à 14 |

Les suites valent la grande épée ; les **charges rapportent deux à trois fois moins** qu'elle. En échange on marche en chargeant, et l'on étourdit.

## Ce qui est provisoire

- Dégainer, rengainer, tenir, marcher et tomber : les animations de la grande épée.
- La plupart des coups reprennent des poses de la grande épée à un autre rythme. Seuls le revers, les rotations, la roue, la charge, la glissade, les coups en l'air et l'attaque focus ont les leurs.
- Les bruits sont ceux de Minecraft.

## Liste d'essais en jeu

`/give @s wyverncraft:hunters_hammer`, clic droit pour l'équiper, `/summon iron_golem ~ ~ ~4 {NoAI:1b,Health:100f}` pour cible. **G** = clic gauche, **D** = clic droit.
[HammerMovesTest](../../src/test/java/dev/wyverncraft/combat/rules/HammerMovesTest.java) vérifie les mêmes suites sans le jeu.

**Attaques de base**

- [ ] Juste après avoir dégainé, D : balancement. Puis D : revers. Puis D : coup du dessus 1.
- [ ] Juste après avoir dégainé, G bref : balancement.
- [ ] Immobile, D D D : coup du dessus 1, coup du dessus 2, coup montant.
- [ ] En marchant, D : coup de côté en avançant. Puis D : coup du dessus 2.
- [ ] Après chacune de ces attaques, G maintenu : charge.
- [ ] Après chacune, R : Big Bang 1.
- [ ] Après le coup montant, D ne fait rien avant la fin.
- [ ] D sur une porte ou un coffre l'ouvre.

**Big Bang**

- [ ] R cinq fois sur une cible : 1, 2, 3, 4, puis le coup final.
- [ ] R dans le vide, puis R : la suite ne part pas, il faut attendre et elle reprend au 1.
- [ ] Le 1, le 2, le 3 ou le 4 raté, puis G maintenu : charge. Réussi, G ne coupe pas la suite.
- [ ] Après le coup final, G maintenu : charge.

**Charge**

- [ ] G bref : petit coup de côté. Puis D : suite de charge. Ou R : coup de côté en avançant. Ou G maintenu : charge.
- [ ] Niveau 1 : coup de côté chargé. Puis D : suite de charge. Ou R : coup de côté en avançant. Ou G : charge.
- [ ] Suite de charge, puis D : coup du dessus 1. Ou R : Big Bang 1.
- [ ] Niveau 2 : coup montant chargé. Puis D : coup de côté en avançant. Ou R : Big Bang 1. Ou G : charge.
- [ ] Niveau 3 immobile : grand coup au sol avec onde de choc. Rien ne le suit, sauf la roulade.
- [ ] R pendant la charge : lueur sur le marteau. Au niveau 2 puis 3 : versions plus fortes. Après la version 2 : D, R et G comme ci-dessus.
- [ ] La lueur reste après une attaque, et disparaît en rengainant.
- [ ] Rouler pendant la charge l'arrête.

**Rotation**

- [ ] Niveau 3 en marchant : rotation, que la souris fait tourner.
- [ ] D au début (premier tour) : coup de côté. Puis D : coup du dessus 2. Ou R : Big Bang 1.
- [ ] D au milieu (tours 2 et 3) : suite de rotation. Puis D : coup du dessus 1. Ou R : Big Bang 1.
- [ ] D à la fin : fort coup montant. Rien ne le suit.
- [ ] Sans rien faire : elle finit seule par un balancement. Rien ne le suit.

**En l'air et sur une pente**

- [ ] Tomber d'un bloc et D : coup sauté. Puis D : coup du dessus 2.
- [ ] Charger, sauter d'un rebord et relâcher au niveau 1, 2 ou 3 : trois coups différents.
- [ ] Après le 1, D : suite de charge. Après le 2, D : coup montant chargé. Après le 3, D : fort coup montant.
- [ ] Charger en haut d'une pente et tenir Sprint : glissade. En bas, la charge continue.
- [ ] Pendant la glissade, relâcher G ou sauter : roue en l'air. Puis D : coup du dessus 2.
- [ ] Pendant la glissade, D : coup sauté de niveau 3.

**KO, épuisement et cas limites**

- [ ] Frapper la tête d'un golem : étoiles, il ne bouge plus. Frapper les jambes : pas d'étoiles.
- [ ] Frapper la tête du Corvalith, du BloodClaw et du Galevolt : ils tombent, puis se relèvent. Le Galevolt en vol descend d'abord.
- [ ] Frapper longtemps le corps : la créature ralentit.
- [ ] Le marteau ne coupe aucune queue.
- [ ] Endurance vide pendant une charge : le coup part seul, au niveau atteint.
- [ ] Se faire toucher avec la lueur : elle disparaît.
- [ ] Changer d'arme au milieu d'une suite, mourir, se déconnecter, changer de dimension : rien ne reste en cours.
- [ ] Deux joueurs sur la même cible : chacun voit les coups de l'autre, les deux remplissent la même jauge.
- [ ] `hit_stop` et `camera_shake` à `false` dans `config/wyverncraft-effects.toml` : plus d'arrêt, plus de secousse.
- [ ] La grande épée se manie exactement comme avant.

# 14. Activités du hub

Le tonneau de bras de fer, le tabouret et le banc. Le code est dans `hub/social`, ses règles et ses chiffres dans `hub/rules`, l'affichage dans
`client/hub/social`. La pêche n'a pas de code : la canne du jeu suffit.

## Le bras de fer

| Fichier | Rôle |
|---|---|
| [Bout](../../src/main/java/dev/wyverncraft/hub/rules/Bout.java) | une partie : décompte, balance, limite de vitesse, fin ; Java pur |
| [Rival](../../src/main/java/dev/wyverncraft/hub/rules/Rival.java) | la vitesse de l'ordinateur, irrégulière, sur trois niveaux ; Java pur |
| [ArmWrestling](../../src/main/java/dev/wyverncraft/hub/social/ArmWrestling.java) | qui prend place, ce qui est interdit pendant la partie, `challenge` |
| [Match](../../src/main/java/dev/wyverncraft/hub/social/Match.java) | la partie dans le monde : places, abandon, sons, résultat |
| [ClientWrestling](../../src/main/java/dev/wyverncraft/client/hub/social/ClientWrestling.java) | les touches, la pose des deux joueurs |
| [BalanceBar](../../src/main/java/dev/wyverncraft/client/hub/social/BalanceBar.java) | la barre et le décompte |

- **Une pression = un message `PullRequest`, sans contenu.** Le serveur en compte 10 par seconde au plus (`MOST_PER_SECOND`) : au-delà, elles sont
  perdues. 20 pressions d'avance (`FULL_TILT`) plaquent la main de l'autre.
- **`ArmWrestling.isHeld(joueur)`** est vrai des deux côtés pendant une partie. Il répond à `HunterBusyEvent`, et `Combat.canFight` dit alors non : l'arme est rangée, et ni attaque, ni
  garde, ni roulade ne partent.
- **`BoutShown` dit tout, dix fois par seconde.** Qui arrive en cours de partie n'a donc rien à demander. Sans nouvelles pendant une seconde, le client
  oublie la partie.
- Le résultat s'affiche au-dessus de la barre d'objets, à 16 blocs à la ronde.

**Contre l'ordinateur :** `ArmWrestling.challenge(joueur, adversaire)` prend le tonneau le plus proche de l'adversaire (à 2 blocs au plus) ; une
variante reçoit la place du tonneau. L'adversaire n'est pas déplacé, seulement tourné : il doit se tenir contre le tonneau. Il devient plus fort après chaque victoire de suite du joueur (`nextLevel`). Pour que
son bras suive, son modèle appelle `ClientWrestling.pose(entité, this)` à la fin de `setupAnim`.

**La pose** est une animation par cran de la balance, `arm_wrestling_0` à `arm_wrestling_12`, fabriquées par `make_animations.py`. Les deux mains se
rejoignent parce que les joueurs sont à 0,9 bloc du centre du tonneau : ce chiffre est dans `Match` et dans le script.

## S'asseoir

Le joueur monte sur une entité invisible, [Seat](../../src/main/java/dev/wyverncraft/hub/social/Seat.java), qui disparaît dès qu'il se lève ou que le bloc
n'est plus là. Elle n'est jamais sauvegardée.

Le banc a trois propriétés : `axis` (`x` ou `z`), `joined_low` (un banc suit à l'ouest ou au nord) et `joined_high` (à l'est ou au sud). Le jeu les règle
quand on pose le bloc ; une structure doit les écrire elle-même.

**Ne pas traverser les murs.** [Footing](../../src/main/java/dev/wyverncraft/hub/social/Footing.java) vérifie que le joueur aurait pu marcher jusqu'à
la place. En se levant, il revient du côté d'où il est venu.

## Textures et essais

`tools/make_social.py` fabrique les modèles et les textures. `BoutTest` teste les règles, `SocialGameTests` le reste. Les salles de test sont proches : un
chasseur y reçoit aussi les `BoutShown` des parties voisines. `PhotoHunters` ajoute aux photos des commandes `photo` pour faire venir et jouer d'autres joueurs.

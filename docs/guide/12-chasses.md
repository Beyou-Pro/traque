# 12. Chasses, groupes, contrats et apparitions

Le contrat est [hunt-contract.md](../hunt-contract.md) (en anglais). Tout se décide sur le serveur.

| Classe | Rôle |
|---|---|
| [HuntBook](../../src/main/java/dev/wyverncraft/hunt/HuntBook.java) | Ce qui est enregistré avec le monde : chasseurs et points, groupes, chasses en cours |
| [Hunts](../../src/main/java/dev/wyverncraft/hunt/Hunts.java) | Le cycle d'une chasse : filtre des coups, réservation, fin, points |
| [Parties](../../src/main/java/dev/wyverncraft/hunt/Parties.java) et [HuntCommand](../../src/main/java/dev/wyverncraft/hunt/HuntCommand.java) | Les groupes et `/hunt` |
| [Quarry](../../src/main/java/dev/wyverncraft/hunt/Quarry.java) | Ce qu'un monstre doit savoir faire pour être réservé |
| [BeastSpawning](../../src/main/java/dev/wyverncraft/beast/BeastSpawning.java) et [Dwellers](../../src/main/java/dev/wyverncraft/beast/Dwellers.java) | Les apparitions, et la place des monstres, même non chargés |
| [Contract](../../src/main/java/dev/wyverncraft/hunt/Contract.java) et [Contracts](../../src/main/java/dev/wyverncraft/hunt/Contracts.java) | Un contrat (fichier de données), et tout son déroulement jusqu'à la récompense |
| [Sites](../../src/main/java/dev/wyverncraft/hunt/Sites.java) | Trouver un lieu lointain sans rien charger, puis une bonne place une fois sur zone |
| [Board](../../src/main/java/dev/wyverncraft/hunt/Board.java) | Le Tableau de chasse, qui ouvre seulement l'écran des contrats |
| [ClientHunts](../../src/main/java/dev/wyverncraft/client/hunt/ClientHunts.java) et [HuntScreen](../../src/main/java/dev/wyverncraft/client/hunt/HuntScreen.java) | Le chrono et la flèche ; les contrats, rangés par difficulté (H), et le groupe |
| [RankStrip](../../src/main/java/dev/wyverncraft/client/hunt/RankStrip.java) | Le rang de chasseur au-dessus de l'inventaire |

## Une chasse

1. `Hunts.onIncoming` refuse les coups de ceux qui n'ont pas le droit, avant toute autre règle.
2. `GreatBeast.onDamageTaken` appelle `Hunts.onStruck` avec les points de vie vraiment retirés. `Engagement` les compte par groupe.
3. À 5 %, `open` crée la chasse. Les participants ne changent plus.
4. `GreatBeast.die` appelle `onKilled` : la chasse est retirée **avant** de donner les points, un second appel ne donne donc rien.
5. Abandonnée, la chasse disparaît seulement du `HuntBook`. Le monstre s'en rend compte à son tick suivant (`recover`), même s'il n'était pas chargé.

## Un contrat

1. Le Tableau et le livre envoient `/hunt contract <id>`. `Contracts.take` vérifie tout, choisit le lieu et range un `Order` dans le `HuntBook`.
2. Chaque seconde, `Contracts.tick` regarde si un chasseur approche. Une bonne place trouvée, `begin` crée le monstre et ouvre la chasse avec ses `Hunt.Terms`.
3. À partir de là, c'est une chasse comme les autres. `Hunts.onKilled` appelle `Contracts.won`, qui note la récompense dans le livre **avant** de la donner.

Un contrat de plus : un fichier dans `data/wyverncraft/wyverncraft/contract/`, une table dans `loot_table/contract/`, et deux textes par langue.

## Ajouter un monstre

Il étend `GreatBeast`, qui fait tout ce qui précède. Il ne reste que des données : ses points dans `hunter_points.json`, ses biomes et ses chances selon le
moment dans `habitat.json`. Le reste est dans [Écrire un addon](15-addons.md#un-monstre).

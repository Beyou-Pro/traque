# 12. Chasses, groupes et apparitions

Le contrat est [hunt-contract.md](../hunt-contract.md) (en anglais). Tout se décide sur le serveur.

| Classe | Rôle |
|---|---|
| [HuntBook](../../src/main/java/dev/wyverncraft/hunt/HuntBook.java) | Ce qui est enregistré avec le monde : chasseurs et points, groupes, chasses en cours |
| [Hunts](../../src/main/java/dev/wyverncraft/hunt/Hunts.java) | Le cycle d'une chasse : filtre des coups, réservation, fin, points |
| [Parties](../../src/main/java/dev/wyverncraft/hunt/Parties.java) et [HuntCommand](../../src/main/java/dev/wyverncraft/hunt/HuntCommand.java) | Les groupes et `/hunt` |
| [Quarry](../../src/main/java/dev/wyverncraft/hunt/Quarry.java) | Ce qu'un monstre doit savoir faire pour être réservé |
| [BeastSpawning](../../src/main/java/dev/wyverncraft/beast/BeastSpawning.java) et [Dwellers](../../src/main/java/dev/wyverncraft/beast/Dwellers.java) | Les apparitions, et la place des monstres, même non chargés |
| [ClientHunts](../../src/main/java/dev/wyverncraft/client/hunt/ClientHunts.java) et [HuntScreen](../../src/main/java/dev/wyverncraft/client/hunt/HuntScreen.java) | Le chrono à l'écran et le livre de chasse (H) |

## Une chasse

1. `Hunts.onIncoming` refuse les coups de ceux qui n'ont pas le droit, avant toute autre règle.
2. `Corvalith.onDamageTaken` appelle `Hunts.onStruck` avec les points de vie vraiment retirés. `Engagement` les compte par groupe.
3. À 5 %, `open` crée la chasse. Les participants ne changent plus.
4. `die` appelle `onKilled` : la chasse est retirée **avant** de donner les points, un second appel ne donne donc rien.
5. Abandonnée, la chasse disparaît seulement du `HuntBook`. Le monstre s'en rend compte à son tick suivant (`recover`), même s'il n'était pas chargé.

## Ajouter un monstre

Il implémente `Quarry`, appelle `Hunts.onStruck`, `onKilled` et `onLost` aux mêmes endroits que le Corvalith, et `Dwellers.see` et `gone`. Ses points
vont dans `hunter_points.json`, ses biomes et ses chances selon le moment dans `habitat.json`.

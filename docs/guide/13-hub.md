# 13. Hub

Ce que le joueur doit constater est dans [hub-contract.md](../hub-contract.md). Cette page parle des habitants, puis du bâti.

## Qui fait quoi

| Fichier | Rôle |
|---|---|
| [Folk](../../src/main/java/dev/wyverncraft/hub/folk/Folk.java) | déclare l'entité, un œuf par rôle, la soupe de poisson, le menu du cuisinier |
| [Townsfolk](../../src/main/java/dev/wyverncraft/hub/folk/Townsfolk.java) | **l'habitant** : son rôle, ce que fait le clic droit, son regard, tout ce qui ne peut pas lui arriver |
| [Shop](../../src/main/java/dev/wyverncraft/hub/folk/Shop.java), [ShopMenu](../../src/main/java/dev/wyverncraft/hub/folk/ShopMenu.java) | les échanges du marchand et du pêcheur, dans le menu d'échange du jeu |
| [CookMenu](../../src/main/java/dev/wyverncraft/hub/folk/CookMenu.java), [CookScreen](../../src/main/java/dev/wyverncraft/client/hub/CookScreen.java) | le menu du cuisinier, et son écran |
| [Kitchen](../../src/main/java/dev/wyverncraft/hub/folk/Kitchen.java) | le paiement et le service d'un plat |
| [Dish](../../src/main/java/dev/wyverncraft/hub/folk/rules/Dish.java), [Order](../../src/main/java/dev/wyverncraft/hub/folk/rules/Order.java), [Gaze](../../src/main/java/dev/wyverncraft/hub/folk/rules/Gaze.java) | prix, commande, mouvement de la tête ; Java pur |
| [TownsfolkModel](../../src/main/java/dev/wyverncraft/client/hub/TownsfolkModel.java) | le corps d'un joueur, plus les pièces de chaque rôle ; peint par `tools/make_townsfolk.py` |

## Placer un habitant

```
/summon wyverncraft:townsfolk ~ ~ ~ {Role:"cook",Rotation:[180f,0f]}
```

Les rôles : `smith`, `merchant`, `cook`, `angler`, `champion`. Il garde la direction de `Rotation` (0 sud, 90 ouest, 180 nord, -90 est) : seule sa tête
suit les joueurs. Avec un œuf, il se tourne vers celui qui le pose. Pour l'enlever : `/kill`, ou un coup en mode créatif.

Le clic droit ne marche qu'avec l'arme rangée, comme pour toute créature.

## Changer un échange

Un fichier par rôle, `data/wyverncraft/wyverncraft/shop/merchant.json` ou `angler.json`. Le stock est sans fin.

```json
{"pays": {"id": "minecraft:emerald", "count": 1}, "gets": {"id": "wyverncraft:hunting_potion", "count": 2}}
```

Il est lu à l'ouverture du monde : `/reload` ne suffit pas, il faut quitter le monde et y revenir. Un fichier faux empêche le monde de s'ouvrir.

## Le trajet d'une commande

1. Le bouton d'un plat envoie le message de bouton du jeu, avec le numéro du menu. Le jeu vérifie ce numéro et la distance.
2. `CookMenu` se ferme, quelle que soit la réponse. Le même message envoyé une deuxième fois ne trouve plus de menu.
3. `Order.answer` accepte ou refuse : une commande par chasseur, une par cuisinier, assez d'émeraudes.
4. Les émeraudes partent et la commande est posée **sur le joueur** (`Folk.ORDER`). Elle est sauvegardée dans le même fichier que son inventaire :
   une déconnexion ou un plantage ne peut donc ni perdre le plat, ni donner le plat et les émeraudes.
5. Après 60 ticks de ce joueur, le plat arrive dans son inventaire, ou à ses pieds. Loin, déconnecté ou mort, il l'aura quand même : le compte reprend à son retour.

Le cuisinier ne fait que l'animation. S'il disparaît, le plat est servi.

**Ajouter un plat** : une valeur à la fin de `Dish`, son objet dans `Kitchen.dish`.

## Le champion

Son clic droit appelle un `Challenge`, vide pour l'instant. Le bras de fer donne le sien une fois, au chargement du mod :

```java
Townsfolk.onChallenge((hunter, champion) -> ...); // côté serveur
```

## Les tests

`FolkRulesTest` pour les règles, `FolkGameTests` en jeu.

## Le bâti

`python3 tools/hub/make_hub.py` écrit `data/wyverncraft/structure/hub.nbt` (56 x 40 x 56, sol à y = 6), puis lance `check_hub.py` : blocs flottants, fuites, trajets à
pied, lumière. Une ligne `WRONG` dit quoi et où.

- **Déplacer un lieu** : `PLAN` et `PAVING`, en haut du script.
- **Changer de style** : une autre classe avec les méthodes de `Bones`, donnée à `build`.
- **Voir le résultat** : `tools/hub/photos.sh`. Commencer par une vue très loin du hub : en revenant, le jeu renvoie la lumière, sinon la nuit paraît noire.

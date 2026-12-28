# 10. Forge

Ce que le joueur doit constater, et tous les coûts, sont dans [forge-contract.md](../forge-contract.md).

## Qui fait quoi

| Fichier | Rôle |
|---|---|
| [Forge](../../src/main/java/dev/wyverncraft/forge/Forge.java) | déclare le bloc, le menu, le type de recette, les messages |
| [ForgeRecipe](../../src/main/java/dev/wyverncraft/forge/ForgeRecipe.java) | une recette et ses vérifications |
| [Reservation](../../src/main/java/dev/wyverncraft/forge/rules/Reservation.java) | quel objet paie quelle ligne du prix ; Java pur |
| [ForgeWork](../../src/main/java/dev/wyverncraft/forge/ForgeWork.java) | **un ordre calculé en entier, sur des copies** ; le client s'en sert pour montrer l'avant et l'après |
| [ForgeMenu](../../src/main/java/dev/wyverncraft/forge/ForgeMenu.java) | le menu ouvert : reçoit les ordres et y répond |
| [ForgeCatalogue](../../src/main/java/dev/wyverncraft/client/forge/ForgeCatalogue.java) | la liste de gauche : onglets, recherche, « Fabricables », ensembles |
| [SetGrid](../../src/main/java/dev/wyverncraft/client/rules/SetGrid.java) | une ligne par ensemble, une colonne par emplacement ; Java pur |
| [ForgeSheet](../../src/main/java/dev/wyverncraft/client/forge/ForgeSheet.java) | la fiche de droite |
| [HunterStatus](../../src/main/java/dev/wyverncraft/client/HunterStatus.java) | les pages « Talents » et « Statut » : avant et après ; l'inventaire s'en sert aussi |
| [Mannequin](../../src/main/java/dev/wyverncraft/client/forge/Mannequin.java) | **le chasseur qui essaie** : un joueur que seul cet écran connaît, habillé autrement |
| [PanelLine](../../src/main/java/dev/wyverncraft/client/PanelLine.java) | une ligne de la partie droite, et comment elle se dessine |
| [ForgeScreen](../../src/main/java/dev/wyverncraft/client/forge/ForgeScreen.java) | l'écran : assemble les parties ci-dessous, envoie les ordres |
| [CatalogueView](../../src/main/java/dev/wyverncraft/client/forge/CatalogueView.java), [SheetView](../../src/main/java/dev/wyverncraft/client/forge/SheetView.java) | dessinent la gauche, et les lignes de la droite |
| [FittingRoom](../../src/main/java/dev/wyverncraft/client/forge/FittingRoom.java), [WishBanner](../../src/main/java/dev/wyverncraft/client/forge/WishBanner.java) | le chasseur au milieu ; la wishlist en bas |
| [Basis](../../src/main/java/dev/wyverncraft/client/forge/Basis.java) | dit quand il faut tout recalculer |
| [Wishlist](../../src/main/java/dev/wyverncraft/forge/Wishlist.java) | les recettes que le joueur veut retenir, côté serveur : sauvegarde et messages |
| [ClientWishes](../../src/main/java/dev/wyverncraft/client/forge/ClientWishes.java), [WishlistScreen](../../src/main/java/dev/wyverncraft/client/forge/WishlistScreen.java) | sa copie chez le joueur, et sa page dans le menu G |

## Le trajet d'un ordre

1. Le client affiche ce que `ForgeWork` lui répond. Le bouton n'est actif que si l'ordre est possible.
2. Il envoie `ForgeRequest` (recette, objet choisi, matériau) ou `JewelRequest` (objet, emplacement, joyau), avec le numéro du menu et celui de l'ordre.
3. `ForgeMenu.of` ignore l'ordre si ce menu n'est plus ouvert, si le joueur est trop loin, ou si le numéro est ancien : un message envoyé deux fois
   n'agit donc qu'une fois.
4. Le serveur relit **sa** recette et refait le même `ForgeWork` avec ses propres objets. Il travaille sur des copies des 36 cases.
5. Accepté : `apply` écrit tout d'un coup. Refusé : rien n'a été touché.
6. `ForgeAnswer` donne le résultat et le numéro suivant.

Le menu a ses propres cases, invisibles et bloquées : elles ne servent qu'à tenir le client au courant de l'inventaire et de ce qui est porté. Les
numéros des objets choisis sont ceux de ces cases : 0 à 35 l'inventaire, puis casque, plastron, jambières, bottes, arme, ceinture, talisman.

## Essayer avant de forger

Le `Mannequin` copie ce que porte le joueur, puis met l'objet choisi à sa place. Comme c'est un joueur comme un autre, `Armour.worn(mannequin)` donne ses
talents et sa défense avec les règles du jeu : rien n'est recalculé à part pour l'écran. Il n'est dans aucun monde, et le serveur ne le connaît pas.

Une nouvelle pièce apparaît seule dans la grille, à la ligne de son ensemble (`set`) et à la colonne de son emplacement, dès que sa recette existe.
Une ligne de plus dans « Statut » s'ajoute dans `HunterStatus.status` : elle apparaît à la Forge et dans l'inventaire.

## Écrire une recette

Un fichier dans `data/wyverncraft/recipe/forge/`, ou dans `data/<mod>/recipe/` pour un autre mod. `/reload` suffit pour l'essayer.

**Fabriquer :**

```json
{"type": "wyverncraft:forge", "category": "armour",
 "ingredients": [{"item": "minecraft:leather", "count": 2}, {"tag": "minecraft:logs", "count": 1}],
 "result": {"id": "wyverncraft:monset_helmet"}}
```

**Transformer** un objet en un autre, par exemple une branche d'arme. Il garde son nom, ses enchantements, ses joyaux et son renforcement ; `reset` dit
ce qu'il perd. Il prend la rareté de `result`. Si un joyau en place n'entre plus dans le nouvel objet, la Forge refuse.

```json
{"type": "wyverncraft:forge", "category": "weapons", "operation": "transform",
 "base": {"item": "wyverncraft:hunters_greatsword"},
 "ingredients": [{"item": "minecraft:blaze_rod", "count": 3}],
 "result": {"id": "wyverncraft:ember_greatsword"}, "reset": ["wyverncraft:edge_lost"]}
```

**Renforcer.** Pas de prix ni de résultat : les seuils sont sur la pièce (`.reinforcement(...)` dans `content/HunterArmour`), les points des matériaux dans
`data/wyverncraft/data_maps/item/forge_points.json`.

```json
{"type": "wyverncraft:forge", "category": "upgrades", "operation": "reinforce", "base": {"item": "wyverncraft:monset_helmet"}}
```

- `category` choisit seulement l'onglet : `weapons`, `armour`, `talismans`, `jewels` ou `upgrades`.
- `"requires": "minecraft:story/enter_the_nether"` verrouille la recette tant que le joueur n'a pas cette avancée. Elle reste visible, avec le nom de l'avancée.
- Une recette fausse est ignorée, et le journal dit quel champ corriger.
- Un seau dans un prix est perdu avec son contenu : la Forge ne rend pas les récipients.

## Les tests

`ReservationTest` compare la répartition à la meilleure possible. `ForgeGameTests` fabrique toutes les recettes livrées, puis envoie des demandes fausses, rejouées, hors de
portée, avec un inventaire plein, et des milliers au hasard en comptant les objets.

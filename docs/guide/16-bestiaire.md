# 16. Bestiaire et jumelles

Ce que le joueur doit obtenir est dans [bestiary-contract.md](../bestiary-contract.md).

| Fichier | Rôle |
|---|---|
| [Bestiary](../../src/main/java/dev/wyverncraft/bestiary/Bestiary.java) | les deux objets, les espèces connues de chaque joueur, leur sauvegarde et leur envoi au client |
| [BinocularsItem](../../src/main/java/dev/wyverncraft/bestiary/BinocularsItem.java) | la longue-vue du jeu, qui compte en plus le temps passé sur un monstre |
| [Observation](../../src/main/java/dev/wyverncraft/bestiary/rules/Observation.java) | les cinq secondes, et le temps qu'un monstre peut sortir du viseur ; Java pur |
| [Weakness](../../src/main/java/dev/wyverncraft/bestiary/rules/Weakness.java) | combien de marques vaut une faiblesse ; Java pur |
| [Sight](../../src/main/java/dev/wyverncraft/beast/Sight.java) | le monstre au milieu de la vue ; le bâton de dressage s'en sert aussi |
| [BinocularsView](../../src/main/java/dev/wyverncraft/client/bestiary/BinocularsView.java) | le zoom, les deux lentilles et l'anneau |
| [BestiaryScreen](../../src/main/java/dev/wyverncraft/client/bestiary/BestiaryScreen.java) | le livre ouvert : sommaire, puis deux pages par espèce |
| [Subject](../../src/main/java/dev/wyverncraft/client/bestiary/Subject.java) | ce que le livre dit d'une espèce, et son dessin |
| [make_bestiary.py](../../tools/make_bestiary.py) | toutes les images |

Le client et le serveur comptent chacun les ticks, avec le même code. Le client s'en sert pour l'anneau ; seul le serveur écrit dans le bestiaire, puis envoie
`BestiaryChanged`.

## Ajouter un monstre

Rien à faire : un `GreatBeast` qui a un [habitat](12-chasses.md) est au sommaire. Ses pages lisent son `BeastSpecies`, ses zones de dégâts, ses points de
chasseur et ses contrats.

`left_x` et `right_x` tiennent sur une seule ligne si les deux se ressemblent et si le texte `beast_part.<mod>.<x>s` existe (`beast_part.wyverncraft.wings`).

## Ajouter une information

Les pages de gauche et de droite sont dessinées par `portrait`, `elements` et `parts` dans `BestiaryScreen`. Les tables de butin ne sont connues que du serveur :
montrer les matériaux demanderait de les envoyer.

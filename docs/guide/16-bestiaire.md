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
| [BestiaryScreen](../../src/main/java/dev/wyverncraft/client/bestiary/BestiaryScreen.java) | le livre ouvert : sommaire, puis quatre pages par espèce |
| [FieldNotes](../../src/main/java/dev/wyverncraft/client/bestiary/FieldNotes.java) | les deux dernières : attaques, matériaux, chasses du joueur |
| [BeastPage](../../src/main/java/dev/wyverncraft/bestiary/BeastPage.java) | ce que seul le serveur sait d'une espèce : son butin et les chasses du joueur |
| [Materials](../../src/main/java/dev/wyverncraft/bestiary/Materials.java) | les chances de chaque matériau, en essayant les tables de butin |
| [Tally](../../src/main/java/dev/wyverncraft/hunt/rules/Tally.java) | nombre de chasses et plus grand monstre, gardés dans le [HuntBook](12-chasses.md) ; Java pur |
| [Subject](../../src/main/java/dev/wyverncraft/client/bestiary/Subject.java) | ce que le livre dit d'une espèce, et son dessin |
| [make_bestiary.py](../../tools/make_bestiary.py) | toutes les images |

Le client et le serveur comptent chacun les ticks, avec le même code. Le client s'en sert pour l'anneau ; seul le serveur écrit dans le bestiaire, puis envoie
`BestiaryChanged`. Ce message repart aussi à la connexion, après une chasse gagnée et après `/reload`.

## Ajouter un monstre

Rien à faire : un `GreatBeast` qui a un [habitat](12-chasses.md) est au sommaire. Ses pages lisent son `BeastSpecies`, ses zones de dégâts, ses points de
chasseur et ses contrats.

`left_x` et `right_x` tiennent sur une seule ligne si les deux se ressemblent et si le texte `beast_part.<mod>.<x>s` existe (`beast_part.wyverncraft.wings`).

Les conseils des attaques sont les textes `beast_move.<mod>.<espèce>.<mouvement>.advice`, trois lignes de 23 lettres au plus. Dès qu'une espèce en a un, seules
ses attaques qui en ont un sont montrées. `left_x` et `right_x` n'en font qu'une si le texte `beast_move.<mod>.<espèce>.<x>` existe. Une attaque en plusieurs
coups, ou dont les dégâts ne sont pas dans `move()`, surcharge `BeastAction.strikes`.

## Ajouter une information

Les pages de gauche et de droite sont dessinées par `portrait`, `elements` et `parts` dans `BestiaryScreen`, les suivantes par `FieldNotes`. Ce que le client
ne connaît pas s'ajoute à `BeastPage`.

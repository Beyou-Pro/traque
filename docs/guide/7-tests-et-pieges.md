# 7. Tests et pièges

## Trois niveaux de tests

| Niveau | Où | Commande | Pour |
|---|---|---|---|
| Unitaires | `src/test` | `./gradlew test` | règles, formule, messages réseau, fichiers |
| En jeu | `src/probe/*GameTests` | `./gradlew runGameTestServer` | ce qui se passe dans un vrai monde |
| Deux joueurs | `ProbeServer`, `ProbeClient` | `runProbeServer`, puis `runProbeHunter` et `runProbeWatcher` | anticipation, synchronisation, affichage |

**Commence toujours par une règle et son test unitaire.** Ils sont rapides et trouvent la plupart des erreurs.

Pour l'essai à deux joueurs, `run/probe-server/` doit contenir un `server.properties` avec `online-mode=false`, `server-port=25590` et un
monde plat. Chaque client écrit des lignes `PROBE ... ok` puis `PROBE PASS`.

**Sur GitHub.** Les deux premiers niveaux se lancent seuls, sur chaque pull request et à chaque changement de `main`
([tests.yml](../../.github/workflows/tests.yml)). En cas d'échec, les rapports sont gardés 7 jours, en bas de la page de l'exécution.
L'essai à deux joueurs reste à faire à la main.

- Les jars d'une pull request sont au même endroit pendant 7 jours (`jars`), pour l'essayer dans Prism sans rien compiler.
- Le contrôle `version` échoue si la pull request prend une `mod_version` déjà prise par une release, par `main` ou par une autre pull request
  ouverte ([check_version.sh](../../.github/scripts/check_version.sh)). Il ne se relance pas quand une autre pull request change : relance-le avant de fusionner.
- Quand `main` reçoit une `mod_version` qui n'a pas encore son tag, et que les tests passent, la release `vX.Y.Z` est publiée avec ses jars.
- Si `tools/`, les assets ou le hub changent, [assets.yml](../../.github/workflows/assets.yml) lance `python tools/check_assets.py` : ce que
  dessinent les scripts doit être ce qui est dans le dépôt. Il ne modifie aucun fichier, lance-le aussi chez toi.

L'[addon d'exemple](15-addons.md) a ses tests en jeu dans `src/exampleProbe`, lancés avec les autres. `ExampleAddonTest` vérifie qu'il n'utilise que ce qui est
promis aux addons : `dev.wyverncraft.api` et les classes marquées `@AddonApi`. Chaque `runGameTestServer` commence dans un monde neuf.

## Écrire un test en jeu

[TestHunter](../../src/probe/java/dev/wyverncraft/probe/TestHunter.java) crée un vrai joueur de serveur avec une fausse connexion.

```java
@GameTest(template = "room")
public static void sweepHurtsAGolem(GameTestHelper helper) {
    var hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 2)); // arme sortie
    var golem = hunter.golem(4.5, 4.5);
    hunter.asks(CombatAction.SECONDARY);                          // comme un client
    hunter.ticks(30);
    helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "the golem must be hurt");
    hunter.succeed();
}
```

Son épée est équipée, ses mains sont vides : `hunter.weapon()` la lit, `hunter.equip(arme)` la change. Elle a un tranchant spécial qui ne change pas les dégâts physiques et ne s'use pas, pour que les tests de combat restent
simples. [EdgeGameTests](../../src/probe/java/dev/wyverncraft/probe/EdgeGameTests.java) teste les vrais tranchants. La classe de test doit porter
`@GameTestHolder(Wyverncraft.ID)` et `@PrefixGameTestTemplate(false)`.

`src/probe/resources` contient aussi des talents, des ensembles, un groupe, un talisman et des recettes de Forge inventés pour les tests. Ils existent dans `runClient`, pas dans le jar. `TestHunter.jewel("keen_eye")` donne un joyau.

## Les pièges déjà rencontrés

**Comparer avec `==`.** Une règle renvoie la même instance pour dire non. Reconstruire un `CombatState` identique ferait croire à une
action acceptée.

**Répondre à toutes les demandes.** `Swings.answer` et `Rolls.answer` doivent toujours envoyer une réponse, même un refus.

**L'ordre des enums passe sur le réseau.** `Stance`, `CombatAction`, `Element`, etc. sont envoyés par leur position. Ajoute à la fin et
augmente `PROTOCOL`. Les attaques, elles, voyagent par leur nom.

**Tous les `switch` ne sont pas vérifiés.** Le compilateur exige tous les cas d'un `switch` qui renvoie une valeur, pas d'un `switch`
fait d'instructions. Après l'ajout d'une valeur, cherche ses voisines dans tout le projet.

**Une classe de `client/` ne doit pas être chargée par le serveur.** Le jeu solo ne montre pas cette erreur ; un serveur dédié
s'arrête. Le test en jeu et l'essai à deux joueurs la révèlent.

**Les ticks commencent à 0.** Juste après l'entrée dans une posture, `ticks` vaut 0. « Des ticks 5 à 8 » inclut les deux bornes.

**Les nombres à virgule.** 7 x 1.05 donne un peu moins que 7.35. L'arrondi de `Damage.tenth` en tient compte : ne refais pas ce calcul
ailleurs.

**Les textes à trous.** Si une traduction attend deux valeurs (`%s`) et qu'on lui en donne une, le jeu affiche le texte brut avec ses
`%s`, sans erreur.

**Les animations et les durées sont séparées.** Changer une durée dans `GreatswordMoves` ne change pas l'animation.

**Un fichier de `src/probe/resources` cache celui du jeu qui a le même chemin.** Le tag des talismans des tests doit donc aussi citer les vrais,
sinon ils ne vont plus dans leur case dans `runClient`. Le jar n'est pas touché.

**Une condition et un paramètre ne peuvent pas porter le même nom.** Dans un niveau de talent, les deux s'écrivent à la même place.

**L'arme n'est pas l'objet tenu.** Utilise `Equipment.weapon(player)`. `getMainHandItem()` ne la renvoie que lorsqu'elle est sortie.

**Prévenir après avoir modifié l'arme.** Changer un composant de l'arme équipée sans appeler `setChanged` laisse les autres joueurs avec
l'ancienne valeur.

**Les composants d'objet sont partagés.** Ne modifie jamais une valeur lue sur un `ItemStack` : remplace-la avec `set`.

**Un paquet n'est pas une promesse.** La Forge refait tout le calcul sur le serveur, sur des copies, et n'écrit qu'à la fin : c'est ce qui empêche une
copie ou une perte. `ForgeGameTests` lui envoie des demandes fausses, rejouées et tirées au hasard ; tout nouvel ordre doit y passer.

**Les composants des objets se lisent tard.** Dans les classes de `content/`, un composant n'existe pas encore quand la ligne est lue : le donner dans la
fonction passée à `registerItem`, pas avant.

**`invulnerableTime` ne baisse pas dans les tests.** `TestHunter` ne fait avancer que `doTick()`. Deux coups de suite sur le même joueur
demandent de le remettre à 0.

**Une grande vie n'est pas une invulnérabilité.** Juste après un coup, Minecraft ignore le suivant s'il n'est pas plus fort.
`HarmTaken` le vérifie avant la garde, pour qu'un coup ignoré ne coûte pas d'endurance.

**`EntityDimensions.fixed` ignore l'attribut de taille.** Les boîtes d'une créature qui change de taille se font avec `scalable`.

**Une salle de test a des murs et un plafond invisibles.** Un grand monstre s'y cogne, et ils cachent sa cible. `skyAccess = true` dans
`@GameTest` enlève le plafond ; pour un long combat, remets le monstre à sa place à chaque tick, ou place-le bien au-dessus de la salle.

**Un corps est une entité morte, mais présente.** `isAlive()` est faux et le jeu l'enlève après 20 ticks : `GreatBeast.tickDeath` remplace ce compte.
Tout ce qui cherche des ennemis doit demander `isAlive()`.

**Une créature et un joueur se poussent.** Dans un test, un chasseur placé contre un monstre est déplacé avant la fin de son coup :
`AimGameTests` le remet à sa place à chaque tick.

**La gauche d'un monstre n'est pas celle de l'écran.** Un monstre tourné vers -z a sa patte gauche du côté de -x. La roue donne la gauche du
**monstre** : face à lui, elle est à droite.

**Le jeu relit le fichier de réglages après l'avoir écrit.** `CameraConfig` ignore cette lecture tant qu'un changement n'est pas enregistré.

**Compter avant de donner.** `Carving` enlève un dépeçage au joueur avant de lui remettre le butin : une sauvegarde entre les deux peut faire
perdre un objet, jamais en créer deux.

## Avant de livrer

1. `./gradlew build` et `./gradlew runGameTestServer`.
2. Augmenter `mod_version` dans `gradle.properties` : une fois sur `main`, la release se publie seule.
3. Essayer dans Prism, avec le jar de Wyverncraft et celui de Player Animation Library.
4. Un commit par fonctionnalité, après l'essai en jeu.

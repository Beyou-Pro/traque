# Guide du code de Wyverncraft

Ce guide décrit le code de la **0.28.0**. Il explique comment le mod fonctionne et où intervenir pour le faire évoluer.
Les fichiers `docs/*-contract.md` (en anglais) disent ce que le joueur doit obtenir. Ce guide dit comment le code le fait.

| Page | À lire pour |
|---|---|
| [1. Architecture](1-architecture.md) | Comprendre le découpage et suivre un clic jusqu'aux dégâts. **Commence ici.** |
| [2. Combat](2-combat.md) | L'arme équipée, les postures, les attaques, la garde, la roulade, la mise au sol |
| [3. Dégâts et armes](3-degats.md) | La formule, les zones, le tranchant, les données des armes |
| [4. Créatures](4-creatures.md) | Les mannequins, les parties du corps, les trois monstres, le dépeçage, le bâton de dressage |
| [5. Affichage](5-affichage.md) | Animations, arme dans le dos, jauges, particules, scripts Python |
| [6. Recettes](6-recettes.md) | Ajouter une épée, un élément, une attaque, un message réseau, etc. |
| [7. Tests et pièges](7-tests-et-pieges.md) | Vérifier son travail, et les erreurs déjà rencontrées |
| [8. Armures](8-armures.md) | Les pièces, le talisman, la défense, les talents et leurs conditions, les joyaux |
| [9. Vie et dégâts reçus](9-vie.md) | Les 100 points de vie, ce qui blesse le joueur, la vie rouge, les repas |
| [10. Forge](10-forge.md) | Fabriquer, améliorer, renforcer, sertir ; écrire une recette |
| [11. Viser et caméra](11-viser-et-camera.md) | La roue, la partie visée, la caméra de chasse et ses réglages |
| [12. Chasses](12-chasses.md) | Le rang, les groupes, la réservation, les contrats, le territoire, les apparitions |
| [13. Hub](13-hub.md) | Les habitants, les échanges, la cuisine, le bâti, sa place dans le monde et sa paix |
| [14. Activités du hub](14-activites.md) | Le bras de fer, le tabouret et le banc |
| [15. Écrire un addon](15-addons.md) | Ajouter armes, armures, monstres, etc. **depuis un autre mod**, sujet par sujet |
| [16. Bestiaire](16-bestiaire.md) | Les jumelles, ce que chaque joueur a observé, le livre et ses pages |
| [17. Le marteau](17-marteau.md) | Ses attaques, le fichier qui les décrit, le KO et l'épuisement, la liste d'essais |
| [18. Les monstres en chiffres](18-monstres.md) | Vie, taille, dégâts, multiplicateurs, parties, butin des trois monstres, et où changer chaque valeur |
| [19. Les blessures et l'attaque focus](19-blessures.md) | Quand une partie se blesse, ce que fait l'attaque focus, les réglages, comment essayer |

## Démarrer

- Minecraft 1.21.1, NeoForge 21.1.268, **Java 21**. Gradle télécharge ce qu'il lui faut.
- Une seule dépendance : Player Animation Library 1.1.7, pour animer les joueurs.
- Dans IntelliJ, tout se lance depuis la fenêtre Gradle. Dans un terminal WSL, à la racine du projet :

| Commande | Effet |
|---|---|
| `./gradlew build` | Compile, lance les tests unitaires, produit `build/libs/wyverncraft-<version>.jar` |
| `./gradlew test` | Tests unitaires seuls |
| `./gradlew runGameTestServer` | Tests dans un vrai serveur Minecraft, sans fenêtre |
| `./gradlew runClient` | Ouvre le jeu avec le mod |
| `./gradlew runExampleClient` | Pareil, avec l'[addon d'exemple](15-addons.md) en plus |

La version du mod est `mod_version` dans [gradle.properties](../../gradle.properties).

## Où se trouve quoi

```
src/main/java/dev/wyverncraft/
  Wyverncraft.java   point d'entrée : appelle chaque partie du mod
  HunterData.java    les états attachés aux joueurs
  api/               ce que les autres mods peuvent utiliser, avec les classes marquées @AddonApi
  content/           nos objets : épées, armures, talismans, joyaux, provisions
  combat/            le combat côté serveur (et ce que les deux côtés partagent)
    rules/           ses règles et ses chiffres, sans aucune classe Minecraft
  damage/            armes, zones, coups, aiguisoir
    rules/           la formule de dégâts, sans aucune classe Minecraft
  ailment/           étourdir et épuiser les créatures
    rules/           la jauge, sans aucune classe Minecraft
  armour/            pièces d'armure, talents, ensembles, joyaux
    rules/           addition et formule de défense, sans aucune classe Minecraft
  forge/             la Forge : bloc, recettes, ordres du joueur
    rules/           répartition des matériaux, sans aucune classe Minecraft
  harm/              tout ce qui blesse un joueur, compté à un seul endroit
    rules/           le profil d'un coup, sans aucune classe Minecraft
  vitals/            vie maximum, vie rouge, repas, rations, potions
    rules/           leurs règles, sans aucune classe Minecraft
  equipment/         nos emplacements de l'inventaire : arme, ceinture, talisman; rareté
  beast/             les monstres, et les parties du corps des créatures
    rules/           attaques, pauses, tailles et parties des créatures, sans aucune classe Minecraft
    carving/         dépecer un corps, et donner le butin aux joueurs
  bestiary/          les jumelles, et les espèces que chaque joueur a observées
    rules/           le temps à regarder, les marques de faiblesse, sans aucune classe Minecraft
  hunt/              rang de chasseur, groupes, chasses réservées, contrats
    rules/           leurs règles, sans aucune classe Minecraft
  hub/folk/          les habitants du hub : rôles, échanges, cuisine
    rules/           commande, regard, sans aucune classe Minecraft
  hub/               le hub : sa place, sa paix
    folk/            ses habitants : marchand, cuisinier, forgeron, pêcheur, champion
    social/          bras de fer, tabouret, banc
    rules/           leurs règles, sans aucune classe Minecraft
  dummy/             les deux mannequins
  net/               les messages entre client et serveur
  client/            touches, animations, jauges, effets : jamais chargé par un serveur
    rules/           roue, caméra et suivi, sans aucune classe Minecraft
    camera/          la caméra de chasse, son écran et ses réglages enregistrés
    aim/             la roue, le cadre jaune, la partie visée
    beast/           apparence des monstres
    bestiary/        ce qu'on voit dans les jumelles, le livre ouvert
    dummy/           apparence des mannequins, chiffres de dégâts
    forge/           l'écran de la Forge
  mixin/             petites modifications du jeu, faute d'événement
src/main/resources/  textures, modèles, animations, textes, données
src/test/            tests unitaires (JUnit)
src/probe/           tests en jeu ; jamais dans le jar
src/example/         un addon complet, et ses tests en jeu dans src/exampleProbe ; jamais dans le jar
tools/               scripts Python qui fabriquent textures, modèles et animations
```

## Vocabulaire

| Mot du code | Sens |
|---|---|
| tick | 1/20 de seconde, le battement du jeu |
| `Stance` | posture : ce que le joueur est en train de faire avec l'arme |
| `Moveset`, `Attack`, `Hold` | ce qu'une famille d'armes sait faire ; une de ses attaques ; une de ses charges |
| `WeaponFamily` | famille d'armes : son `Moveset`, ses bruits et le tag de ses objets |
| `CombatState` | posture, plus endurance (`Stamina`), nom de l'attaque en cours et niveau de charge |
| motion | part de la puissance de l'arme utilisée par une attaque (valeur de mouvement) |
| `Equipment` | ce que le joueur porte hors des cases de Minecraft : arme, ceinture, talisman |
| `Place` | un emplacement de `Equipment` |
| `Worn` | total de l'armure portée : défense, résistances, talents |
| skill, set, group | talent, ensemble d'armure, groupe à cheval sur plusieurs ensembles |
| `Condition` | ce qui doit être vrai pour qu'une partie d'un talent compte |
| `SkillTimers` | les conditions gagnées en combattant, et le temps qu'il leur reste |
| `Handling` | ce que les talents changent à une posture, lu quand elle commence |
| family, `Carrier` | famille d'un talent (arme ou armure), et ce que porte l'objet qui le donne |
| socket, jewel | emplacement de joyau, joyau |
| reinforcement | renforcement : la défense gagnée à la Forge |
| `ForgeWork` | un ordre à la Forge, calculé en entier avant d'être appliqué |
| `HarmProfile` | ce qu'une source de dégâts fait à un joueur : échelle, éléments, poussée sur la garde |
| `GuardReaction` | réaction de la garde : faible, moyenne ou forte ; elle fixe l'endurance dépensée et ce qui passe |
| `Vitals` | vie rouge, temps du repas, durée de la chasse |
| red health | vie rouge : la part perdue qui revient seule |
| supply | ration, repas ou potion |
| `Edge` | réserve de tranchant d'une arme ; `Sharpness` est son niveau actuel |
| cleave | attaque chargée du combo principal ; la 3e s'appelle « mountainfall » dans le code |
| bound | large balayage en avançant, après un tacle |
| `BeastPart` | une partie précise d'un monstre (`left_leg`) ; `BodyPart` est son genre (`leg`), celui des zones de dégâts |
| `BeastSpecies` | tout ce qui est vrai d'une espèce : attaques, poses, tailles, parties |
| `Aim`, `WheelPart` | ce que le joueur vise : une créature et un numéro de partie ; une partie de la roue |
| `CameraView` | une place de la caméra : distance, hauteur, côté |
| thought | réflexion : ce que fait un monstre entre deux attaques |
| `Carcass`, carving | ce que l'on peut dépecer, un dépeçage |
| probe | tests en jeu |

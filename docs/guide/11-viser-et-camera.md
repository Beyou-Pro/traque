# 11. Viser et caméra

Ce que le joueur doit obtenir, avec tous les chiffres, est dans [aim-and-camera-contract.md](../aim-and-camera-contract.md).

## Choisir une partie

| Fichier | Rôle |
|---|---|
| [WheelPart](../../src/main/java/dev/wyverncraft/beast/rules/WheelPart.java) | une partie et sa place sur la roue ; chaque créature donne sa liste |
| [Wheel](../../src/main/java/dev/wyverncraft/client/rules/Wheel.java) | quelle partie la souris désigne |
| [Prey](../../src/main/java/dev/wyverncraft/client/rules/Prey.java) | de quel monstre il s'agit |
| [PartWheel](../../src/main/java/dev/wyverncraft/client/aim/PartWheel.java) | la touche, le dessin de la roue, les textes |
| [ClientAims](../../src/main/java/dev/wyverncraft/client/aim/ClientAims.java) | le choix du joueur, envoyé au serveur |
| [AimMark](../../src/main/java/dev/wyverncraft/client/aim/AimMark.java) | le cadre jaune, le nom en haut à droite, le point blanc |

La roue n'est **pas un écran** : un écran relâcherait toutes les touches et le combat s'arrêterait. Elle prend seulement le mouvement de la souris, dans
`CalculatePlayerTurnEvent`, et rend au jeu une rotation nulle.

Le client garde un `Aim` : le numéro de la créature et la position de la partie dans sa liste. `Aims.of(player)` le relit à chaque usage et renvoie
`null` dès que la créature est morte, partie ou trop loin. Rien n'est donc à effacer.

## Frapper cette partie

1. **La direction.** `Swings.aim` la demande à `Aims.yaw` au départ du coup, et encore quand une charge est lâchée. Le client fait le même calcul
   pour ne pas attendre ; la réponse du serveur porte la vraie direction, et `ClientSwings.onAnswer` corrige si besoin.
2. **L'avancée.** `Swings.advance` raccourcit le pas pour ne pas dépasser la partie.
3. **Le contact.** `Swings.preferAimed` intervient après la recherche habituelle, à chaque tick qui frappe :
   - la lame touche la partie visée : c'est elle qui est blessée ;
   - elle touche une autre partie, mais `willReach` prévoit que la visée viendra dans ce même coup : on attend, et l'autre est notée dans
     `Swing.passed` ;
   - la partie visée ne viendra pas : l'autre est blessée comme d'habitude, tout de suite ou à la fin.

La portée, les murs et les alliés sont vérifiés par les mêmes fonctions que sans visée. Viser ne permet donc jamais de toucher plus loin.

Un coup ne tourne qu'à l'horizontale. `AimGameTests` vérifie que les cinq parties se touchent de huit côtés, sur trois tailles de Corvalith. Si un
futur monstre est trop haut, ce test le dira.

## La caméra

| Fichier | Rôle |
|---|---|
| [CameraSettings](../../src/main/java/dev/wyverncraft/client/rules/CameraSettings.java) | les réglages, leurs limites, les trois vues |
| [CameraView](../../src/main/java/dev/wyverncraft/client/rules/CameraView.java) | une place derrière le chasseur, le passage de l'une à l'autre |
| [Slack](../../src/main/java/dev/wyverncraft/client/rules/Slack.java) | la place que laissent les murs : perdue d'un coup, retrouvée doucement |
| [ViewSwitch](../../src/main/java/dev/wyverncraft/client/rules/ViewSwitch.java) | quelle vue montrer quand l'arme sort ou rentre |
| [HuntingCamera](../../src/main/java/dev/wyverncraft/client/camera/HuntingCamera.java) | applique le tout au jeu |
| [Following](../../src/main/java/dev/wyverncraft/client/rules/Following.java), [PartFollower](../../src/main/java/dev/wyverncraft/client/camera/PartFollower.java) | tourner vers la partie visée |
| [CameraConfig](../../src/main/java/dev/wyverncraft/client/camera/CameraConfig.java), [CameraScreen](../../src/main/java/dev/wyverncraft/client/camera/CameraScreen.java) | le fichier et l'écran des réglages |

À chaque image :

1. `onAngles` rapproche la vue montrée de la vue voulue et incline un peu la caméra vers le bas, d'autant plus qu'elle est haute. La secousse d'un coup et
   l'inclinaison d'une chute s'ajoutent ensuite.
2. `CameraMixin` remplace le recul du jeu par `place` : un pas de côté depuis les yeux, puis un recul, puis un peu de hauteur s'il manque de place. Chacun
   s'arrête aux murs, avec une marge de 0,17 bloc. Comme on part toujours des yeux, aucun mur ne peut se trouver entre le chasseur et la caméra.

- **`Ease` rend le mouvement indépendant du nombre d'images par seconde.** N'écris jamais `valeur += (but - valeur) * 0.1f` dans un rendu.
- La caméra ne change ni la position ni le regard du joueur. Seul le suivi de la partie visée tourne vraiment le regard, comme la souris.
- Le jeu agit sur ce que voient **les yeux**, pas le centre de l'écran. D'où le point blanc, et le dépeçage plus tolérant à la troisième personne
  (`Carving.inFrontOf`).

# 6. Recettes

## Changer l'équilibrage

| Pour changer | Va dans |
|---|---|
| durée ou puissance d'une attaque | `combat/rules/Attacks` |
| endurance, garde, roulade, mise au sol | constantes en haut de `combat/rules/CombatRules` |
| puissance ou tranchant d'une épée | `Wyverncraft.java` |
| multiplicateurs du tranchant | `damage/rules/Sharpness` |
| usure par coup | `damage/rules/Edge.cost` |
| résistances d'une créature | `data/wyverncraft/data_maps/entity_type/hit_zones.json` |
| courbe de défense, limites des résistances | `armour/rules/Protection` |
| défense et résistances d'une pièce | `Wyverncraft.java` |
| effet d'un talent | `armour/rules/SkillEffects` |
| attaques du mannequin | `beast/rules/SparringMove` |

Relance `./gradlew test` : plusieurs tests vérifient ces chiffres. Un test qui échoue après un changement voulu se met à jour ; les
autres signalent un vrai problème.

## Ajouter une épée

1. `Wyverncraft.java` : une ligne `greatsword("mon_epee", ...)`, puis l'ajouter à la liste `GREATSWORDS`.
2. `data/wyverncraft/tags/item/greatswords.json` : ajouter `wyverncraft:mon_epee`. **Sans cela, l'objet existe mais ne combat pas.**
3. `lang/en_us.json` et `lang/fr_fr.json` : `item.wyverncraft.mon_epee`.
4. L'apparence : copier un `tools/make_..._greatsword.py`, changer le nom et le dessin, le lancer.
5. `AssetsTest` : ajouter `mon_epee` à la liste.

L'emplacement d'arme, l'infobulle, les jauges, l'usure et l'aiguisoir fonctionnent alors sans rien ajouter.

## Ajouter une pièce d'armure, un ensemble ou un talent

Voir [8. Armures](8-armures.md).

## Ajouter un emplacement d'équipement

1. `Place` : une valeur **à la fin**, avec le nom de son tag d'objets. Son nom sert dans la sauvegarde : ne le renomme plus ensuite.
2. `HunterSlot` et `HunterSlotFrames` : la colonne de survie s'allonge seule ; vérifier qu'il reste de la place dans l'écran créatif.
3. `tools/make_empty_slot.py` : son contour, `empty_slot_<nom>`.
4. S'il se voit sur le corps : `ArmourLayer.COVERED` et `tools/make_armour.py`.
5. Augmenter `PROTOCOL` dans `WyverncraftNetwork`.

La sauvegarde, la mort, `/clear`, le Maj + clic, le mode créatif et l'envoi aux autres joueurs suivent sans rien ajouter. `ArmourGameTests`
vérifie qu'aucun objet n'apparaît ni ne disparaît.

## Ajouter un élément

1. `damage/rules/Element` : l'ajouter **à la fin** (c'est sa position dans la liste qui passe sur le réseau).
2. Compiler : `ElementColors` et `ElementEffects.playNear` refusent de compiler tant que le nouveau cas manque.
3. `ElementEffects.play` : ajouter aussi son cas. Ici, **le compilateur ne dira rien** et l'effet serait simplement absent.
4. `HitZones.DEFAULT` : sa valeur sur les créatures non décrites.
5. `hit_zones.json` : sa valeur sur chaque partie, sinon 0.
6. Les deux fichiers de langue : `element.wyverncraft.<nom>`.
7. Pour que l'armure y résiste : `tags/damage_type/element/<nom>.json`.
8. Augmenter `PROTOCOL` dans `WyverncraftNetwork` et `TrainingDummies`.

## Ajouter une attaque du joueur

1. `Stance` : la nouvelle posture, **à la fin**.
2. `Attacks` : son `Move`, puis un cas dans `move`, `blow`, `blade` et, si elle avance, `advance`.
3. `CombatRules` : la transition dans `tryStart`, la durée dans `duration`.
4. Nouveau bouton ? `CombatAction` à la fin, puis `Swings.isAttack`.
5. Client : `ClientActions` pour la touche et `isLocked`, `PlayerAnimations.playFor` pour l'animation.
6. `SwingEffects.swing` pour le son.
7. L'animation dans `tools/make_animations.py`.
8. Tests : `CombatRulesTest` pour les enchaînements, `AttacksTest` pour les chiffres, un test en jeu pour les dégâts.
9. Augmenter `PROTOCOL` dans `WyverncraftNetwork`.

Le joueur est immobilisé, tourné et poussé automatiquement : tout cela dépend de `Attacks.move(state) != null`.

## Ajouter une attaque au mannequin

1. `SparringMove` : la nouvelle attaque, puis l'ajouter à un `SparringProgram`.
2. `SparringPose` : où sont les parties. `SparringPoses` : ce que l'on voit.
3. `SparringDummy.begin` : le son d'annonce. `landingSound` : le son de l'impact.

## Décrire une créature d'un autre mod

Aucun code. Dans un datapack, `data/wyverncraft/data_maps/entity_type/hit_zones.json` :

```json
{"values": {"minecraft:cow": {"body": {"severing": 60, "fire": 25}}}}
```

## Donner un élément à un coup de créature

Ajoute son type de dégât au tag `data/wyverncraft/tags/damage_type/element/<élément>.json`. Les résistances des joueurs suivent.

## Ajouter un coup lourd

Ajoute le type de dégât au tag `data/wyverncraft/tags/damage_type/heavy.json`. Garde, tacle et mise au sol suivent.

## Ajouter un message réseau

1. Un `record` dans `net/` qui implémente `CustomPacketPayload`, avec `TYPE` et `CODEC`. `Impact` est un bon modèle court.
2. L'enregistrer dans `WyverncraftNetwork`. Pour un message vers le client, garder la forme `(message, context) -> ...` : écrire
   `MaClasse::methode` ferait charger la classe du client par un serveur dédié.
3. Augmenter `PROTOCOL` : un client et un serveur de versions différentes refusent alors de se connecter, au lieu de mal se
   comprendre.
4. Venant d'un client, ne jamais croire son contenu : vérifier les nombres (`Float.isFinite`) et laisser les règles décider.

## Ajouter une jauge à l'écran

Une classe avec `render(GuiGraphics, DeltaTracker)`, enregistrée dans `WyverncraftClient.onRegisterLayers`. `StaminaBar` est le modèle le plus
simple. Penser à `hideGui` et au mode spectateur.

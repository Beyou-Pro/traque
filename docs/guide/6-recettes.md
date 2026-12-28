# 6. Recettes

Cette page parle du code de Wyverncraft lui-même. Depuis un autre mod : [Écrire un addon](15-addons.md).

## Changer l'équilibrage

| Pour changer | Va dans |
|---|---|
| durée, puissance, charge ou suite d'une attaque | `combat/rules/GreatswordMoves` |
| endurance, garde, roulade, mise au sol | constantes en haut de `combat/rules/CombatRules` |
| réactions de la garde, seuils par défaut | `combat/rules/GuardReaction`, `GuardStrength` |
| plafond, usure et retour de l'endurance | `combat/rules/Stamina` |
| vie maximum, apport d'un repas, vie rouge | `vitals/rules/Vitals`, `RedHealth` |
| soin ou durée d'une potion, d'un repas | `content/Supplies` ; la soupe de poisson, `hub/folk/Folk` |
| ce qu'une source de dégâts fait au joueur | `data/wyverncraft/data_maps/damage_type/harm.json` |
| puissance ou tranchant d'une épée | `content/Greatswords` |
| multiplicateurs du tranchant | `damage/rules/Sharpness` |
| usure par coup | `damage/rules/Edge.cost` |
| résistances d'une créature | `data/wyverncraft/data_maps/entity_type/hit_zones.json` |
| courbe de défense, limites des résistances | `armour/rules/Protection` |
| défense et résistances d'une pièce | `content/HunterArmour` |
| chiffres d'un talent, niveau par niveau | `data/wyverncraft/wyverncraft/skill/<talent>.json` |
| conditions d'un talent : vie basse, zone fragile, durées de Force tranquille | `armour/rules/Condition`, `SkillTimers` |
| ce que donne un joyau, et son rang | `content/Jewels` |
| emplacements de joyau d'une épée ou d'une pièce | `content/Greatswords`, `content/HunterArmour` |
| coût d'une fabrication, d'une amélioration | `data/wyverncraft/recipe/forge/` |
| points d'un matériau de renforcement | `data/wyverncraft/data_maps/item/forge_points.json` |
| attaques du mannequin | `beast/rules/SparringMove` |
| attaques du Corvalith, distances où il les choisit | `beast/rules/CorvalithMove` |
| ses pauses : durées, fréquence | `beast/rules/CorvalithThought` |
| ses tailles (`height`), les dégâts qui cassent ses parties, le temps du corps et le nombre de dépeçages (`body`), la vitesse à laquelle il tourne (`turns`) | `beast/CorvalithBody` |
| sa vie, sa vitesse | `beast/Corvalith.createAttributes` |
| durée d'un dépeçage | `beast/carving/Carving` |
| les trois vues, les limites des réglages, l'écart à l'épaule | `client/rules/CameraSettings` |
| vitesse des changements de vue, hauteur dos au mur | `client/rules/CameraView`, `Slack` |
| suivi de la partie visée | `client/rules/Following` |
| sensibilité de la roue | `client/rules/Wheel` |
| distances de visée | `combat/rules/Aiming`, `client/rules/Prey` |
| butin d'un corps ou d'une partie | `data/wyverncraft/loot_table/beast/` |

Relance `./gradlew test` : plusieurs tests vérifient ces chiffres. Un test qui échoue après un changement voulu se met à jour ; les
autres signalent un vrai problème.

## Ajouter une épée

1. `content/Greatswords` : une ligne `new WeaponBuilder(100)...register(ITEMS, "mon_epee")`, puis l'ajouter à la liste `GREATSWORDS`.
2. `data/wyverncraft/tags/item/greatswords.json` : ajouter `wyverncraft:mon_epee`. **Sans cela, l'objet existe mais ne combat pas.**
3. `lang/en_us.json` et `lang/fr_fr.json` : `item.wyverncraft.mon_epee`.
4. L'apparence : copier un `tools/make_..._greatsword.py`, changer le nom et le dessin, le lancer.
5. `AssetsTest` : ajouter `mon_epee` à la liste.
6. Sa recette à la [Forge](10-forge.md).

L'emplacement d'arme, l'infobulle, les jauges, l'usure et l'aiguisoir fonctionnent alors sans rien ajouter.

## Ajouter une pièce d'armure, un ensemble, un talent ou un joyau

Voir [8. Armures](8-armures.md). Pour une recette, [10. Forge](10-forge.md).

## Ajouter un emplacement d'équipement

1. `Place` : une valeur **à la fin**, avec le nom de son tag d'objets. Son nom sert dans la sauvegarde : ne le renomme plus ensuite.
2. `HunterSlot` et `CreativeModeInventoryScreenMixin` : sa position en survie, puis en créatif.
3. `tools/make_empty_slot.py` : son contour, `empty_slot_<nom>`.
4. S'il se voit sur le corps : une couche comme `BeltLayer`, et `tools/make_armour.py`.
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

Pour la grande épée :

1. `GreatswordMoves` : une ligne `.attack("mon_coup", ...)`, puis `start` ou `after` pour dire quel bouton la lance, et après quoi.
2. `WeaponLooks` : `.move("mon_coup", ours("mon_coup"), 3)`, son animation. Elle vient de `tools/make_animations.py`.
3. `content/Greatswords` : `.swing("mon_coup", ...)` ou `.impact(...)`, si le bruit d'usage ne convient pas.
4. Tests : `CombatRulesTest` pour les enchaînements, `AttacksTest` pour les chiffres, un test en jeu pour les dégâts.
5. Augmenter `PROTOCOL` dans `WyverncraftNetwork` : les deux côtés doivent connaître les mêmes noms.

Le joueur est immobilisé, tourné et poussé automatiquement. Aucune posture ni aucun `switch` à compléter.

Un nouveau bouton est plus long : `CombatAction` à la fin, `CombatRules.start`, `Moveset`, `Swings.isAttack`, puis `ClientActions` pour la touche.

Pour une autre famille d'armes : [Écrire un addon](15-addons.md#une-famille-darmes). La nôtre se déclare de la même façon, dans `Greatswords`.

## Ajouter une attaque au mannequin

1. `SparringMove` : la nouvelle attaque, puis l'ajouter à un `SparringProgram`.
2. `SparringPose` : où sont les parties. `SparringPoses` : ce que l'on voit.
3. `SparringDummy.begin` : le son d'annonce. `landingSound` : le son de l'impact.

## Mettre les parties d'une créature sur la roue

Un `GreatBeast` le fait déjà, avec les `BeastPart` de son espèce. Pour une autre créature :

1. La créature implémente `CreaturePart.Owner`. Chaque boîte reçoit, dans son constructeur, le nom de la partie qu'elle couvre.
2. `wheel()` renvoie une liste **fixe** de `WheelPart(nom, genre, angle, sort)` : 0 degré en haut, puis dans le sens des aiguilles, `CENTRE` au milieu.
   Les angles n'ont pas à être réguliers et il peut y en avoir plus de quatre. La position dans la liste passe sur le réseau.
3. Les deux fichiers de langue : `beast_part.<mod>.<nom>`. Sans lui, c'est `beast_part.wyverncraft.<nom>` qui sert.
4. Un test comme `AimGameTests` : chaque partie peut-elle être touchée de tous les côtés ?

## Décrire une créature d'un autre mod

Aucun code. Dans un datapack, `data/wyverncraft/data_maps/entity_type/hit_zones.json` :

```json
{"values": {"minecraft:cow": {"body": {"severing": 60, "fire": 25}}}}
```

## Donner un élément à un coup de créature

Pour une attaque de nos créatures : `.with(Element.FIRE, 0.4f)` sur son `HarmProfile`, dans son enum d'attaques. Un deuxième `.with` ajoute un autre élément.

Pour un type de dégât de Minecraft ou d'un autre mod : le tag `data/wyverncraft/tags/damage_type/element/<élément>.json` si tout le coup est
de cet élément, sinon une ligne à son nom dans `harm.json`, qui l'emporte sur les tags :

```json
"autre_mod:flamme": {"elements": {"fire": 0.5}, "blocking": "ordinary", "impact": 40, "recoverable": true}
```

Le reste du coup est physique. Sans ligne ni tag, le coup est physique, multiplié par 5, impossible à garder, et noté une fois dans
le journal.

## Ajouter un coup lourd

Ajoute le type de dégât au tag `data/wyverncraft/tags/damage_type/heavy.json`. La mise au sol suit. Pour
que la garde soit bousculée, donne-lui aussi un `impact` de plus de 50.

## Ajouter une ration, un repas ou une potion

1. `content/Supplies` : une ligne avec `SupplyItem.potion(...)`, `meal(...)` ou `ration(...)`, et son nom dans `SUPPLIES`.
2. Une recette dans `data/wyverncraft/recipe/`, et la recette dans une avancée de `advancement/recipes/food/` pour qu'elle apparaisse dans le livre.
3. Les deux fichiers de langue : `item.wyverncraft.<nom>`.
4. L'icône : un dessin dans [make_supplies.py](../../tools/make_supplies.py), puis `python3 tools/make_supplies.py`.

## Ajouter un message réseau

1. Un `record` dans `net/` qui implémente `CustomPacketPayload`, avec `TYPE` et `CODEC`. `Impact` est un bon modèle court.
2. L'enregistrer dans `WyverncraftNetwork`. Pour un message vers le client, garder la forme `(message, context) -> ...` : écrire
   `MaClasse::methode` ferait charger la classe du client par un serveur dédié.
3. Augmenter `PROTOCOL` : un client et un serveur de versions différentes refusent alors de se connecter, au lieu de mal se
   comprendre.
4. Venant d'un client, ne jamais croire son contenu : vérifier les nombres (`Float.isFinite`) et laisser les règles décider.

## Ajouter une jauge à l'écran

Une classe avec `render(GuiGraphics, DeltaTracker)`, enregistrée dans `WyverncraftClient.onRegisterLayers`. `SharpnessBar` est le modèle le plus
simple. Penser à `hideGui` et au mode spectateur.

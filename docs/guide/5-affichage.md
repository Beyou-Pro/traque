# 5. Affichage

Tout est dans `client/` et ne tourne que chez le joueur. [WyverncraftClient](../../src/main/java/dev/wyverncraft/client/WyverncraftClient.java) branche les
touches, les jauges et les couches de rendu.

## Les animations du joueur

[PlayerAnimations](../../src/main/java/dev/wyverncraft/client/PlayerAnimations.java) joue l'animation de chaque posture (`playFor(player, state)`). Laquelle
dépend de la famille d'armes : [WeaponLooks](../../src/main/java/dev/wyverncraft/client/WeaponLooks.java) contient celles de la grande épée, qui servent aussi à toute famille qui n'en donne pas. Une animation absente est ignorée sans erreur ; une faute de frappe dans son nom se
voit donc seulement en jeu.

`keepPace` accélère une animation quand un talent raccourcit le geste : charge, rengainage, relevé. Il lit le `Handling` de l'état, pour tous les
joueurs. L'aiguisoir n'en a pas besoin : ses coups durent 10 ticks et se répètent.

[PoseFade](../../src/main/java/dev/wyverncraft/client/PoseFade.java) fait la transition depuis la pose visible à l'écran, par le plus court chemin.
Celle de la bibliothèque pouvait faire tourner un bras dans le mauvais sens.

[RollFacing](../../src/main/java/dev/wyverncraft/client/RollFacing.java) tourne le corps dans la direction de l'attaque, seulement pendant le dessin.
La caméra et la vraie rotation ne changent pas : avec une partie visée, le corps frappe d'un côté et la vue regarde de l'autre.

## Les autres éléments

| Fichier | Affiche |
|---|---|
| [SheathedWeaponLayer](../../src/main/java/dev/wyverncraft/client/SheathedWeaponLayer.java) | l'arme dans le dos, à la place que dit `WeaponLooks` |
| [ShownHands](../../src/main/java/dev/wyverncraft/client/ShownHands.java) | ce que les mains **semblent** tenir |
| [ArmourModel](../../src/main/java/dev/wyverncraft/client/ArmourModel.java) | la forme de nos pièces, sur tout ce qui porte une armure |
| [BeltLayer](../../src/main/java/dev/wyverncraft/client/BeltLayer.java) | la ceinture, que Minecraft ne connaît pas |
| [HunterSlotFrames](../../src/main/java/dev/wyverncraft/client/HunterSlotFrames.java) | les cadres de nos emplacements, et le panneau des pièces en attente |
| [InventoryPanels](../../src/main/java/dev/wyverncraft/client/InventoryPanels.java) | à côté de l'inventaire : la tenue et les talents à gauche, le statut à droite |
| [PanelRoom](../../src/main/java/dev/wyverncraft/client/rules/PanelRoom.java) | la place de ces panneaux selon la fenêtre, le livre de recettes et les effets ; Java pur |
| [EquipmentTooltip](../../src/main/java/dev/wyverncraft/client/EquipmentTooltip.java) | ce qu'une arme, une pièce, un talisman ou un joyau apporte ; la Forge s'en sert aussi |
| [ForgeScreen](../../src/main/java/dev/wyverncraft/client/forge/ForgeScreen.java) | l'écran de la [Forge](10-forge.md) |
| [MenuScreen](../../src/main/java/dev/wyverncraft/client/MenuScreen.java) | le menu du chasseur (touche G), qui mène à tous les écrans du mod. Une entrée de plus : une ligne `ours(...)` et ses textes `menu.wyverncraft.<nom>` et `.help` (`.not_now` si elle peut être grisée) |
| [SkillsScreen](../../src/main/java/dev/wyverncraft/client/SkillsScreen.java) | la liste des talents actifs : touche K, ou bouton de l'inventaire |
| [SkillMarks](../../src/main/java/dev/wyverncraft/client/SkillMarks.java) | sous les jauges, les talents à condition qui comptent maintenant |
| [SkillText](../../src/main/java/dev/wyverncraft/client/SkillText.java) | l'effet d'un talent en toutes lettres, fabriqué à partir de son fichier |
| [Panel](../../src/main/java/dev/wyverncraft/client/Panel.java) | le cadre et les couleurs communs aux écrans du mod |
| [ShownEdge](../../src/main/java/dev/wyverncraft/client/ShownEdge.java) | le tranchant d'une arme tel qu'on le montre, et la petite barre sous son icône |
| [RarityFrame](../../src/main/java/dev/wyverncraft/client/RarityFrame.java) | le cadre de [rareté](8-armures.md#la-rareté) autour des icônes |
| [HotbarDimming](../../src/main/java/dev/wyverncraft/client/HotbarDimming.java) | la barre d'objets assombrie quand elle est bloquée |
| [ChargeAura](../../src/main/java/dev/wyverncraft/client/ChargeAura.java) | la lueur blanche, jaune puis rouge |
| [HuntingBars](../../src/main/java/dev/wyverncraft/client/HuntingBars.java) | la vie à la place des cœurs, l'endurance, le temps du repas |
| [SharpnessBar](../../src/main/java/dev/wyverncraft/client/SharpnessBar.java) | la jauge de tranchant |
| [SharpnessTooltip](../../src/main/java/dev/wyverncraft/client/SharpnessTooltip.java) | la barre de couleur sous la ligne « Tranchant » |
| [Sharpening](../../src/main/java/dev/wyverncraft/client/Sharpening.java) | le geste de l'aiguisoir |
| [CameraKick](../../src/main/java/dev/wyverncraft/client/CameraKick.java) | la secousse d'un coup (`camera_shake` dans `wyverncraft-effects.toml`), l'inclinaison d'une chute |
| [HuntingCamera](../../src/main/java/dev/wyverncraft/client/camera/HuntingCamera.java), [CameraScreen](../../src/main/java/dev/wyverncraft/client/camera/CameraScreen.java) | la [caméra de chasse](11-viser-et-camera.md) et ses réglages |
| [PartWheel](../../src/main/java/dev/wyverncraft/client/aim/PartWheel.java), [AimMark](../../src/main/java/dev/wyverncraft/client/aim/AimMark.java) | la roue, le cadre jaune et le nom de la partie visée |
| [ElementEffects](../../src/main/java/dev/wyverncraft/client/ElementEffects.java) | les particules d'élément |
| [GroundDust](../../src/main/java/dev/wyverncraft/client/GroundDust.java) | la poussière au sol |
| [DamageNumbers](../../src/main/java/dev/wyverncraft/client/dummy/DamageNumbers.java) | les chiffres de dégâts |

Les couleurs sont dans [SharpnessColors](../../src/main/java/dev/wyverncraft/damage/SharpnessColors.java) et
[ElementColors](../../src/main/java/dev/wyverncraft/damage/ElementColors.java), hors de `client/` : le serveur s'en sert aussi pour ses textes.

## L'aide des combos

En bas à droite, arme en main : le coup en cours, puis ce que chaque touche peut faire ensuite. Une ligne pâle attend que le coup soit assez avancé.

- [ComboStep](../../src/main/java/dev/wyverncraft/combat/rules/ComboStep.java) essaie chaque bouton dans `CombatRules`, sans rien connaître d'une arme : une nouvelle famille
  n'a rien à faire. Pour une charge, il donne l'attaque de ce niveau et celle du suivant. Tant qu'une attaque n'a pas raté, elle compte comme réussie. Java pur.
- [ComboHelp](../../src/main/java/dev/wyverncraft/client/ComboHelp.java) le dessine, avec les touches choisies par le joueur. J l'affiche ou le cache (`combo_help` dans
  `wyverncraft-effects.toml`).
- Le nom d'un coup est `move.<mod>.<famille>.<coup>` dans les fichiers de langue, et celui de la charge puissante `...power`. Sans traduction, `big_swing` s'affiche « Big swing ».

## Les mixins

Un mixin modifie directement le code de Minecraft. À n'utiliser que si aucun événement NeoForge ne convient.
Leur liste est dans [wyverncraft.mixins.json](../../src/main/resources/wyverncraft.mixins.json) ; un mixin absent de cette liste ne fait rien.

**Des deux côtés**

| Mixin | Effet |
|---|---|
| `MobMixin` | une créature étourdie ne réfléchit plus |
| `PlayerMixin` | la main principale tient l'arme sortie |
| `InventoryMenuMixin` | ajoute nos emplacements à l'inventaire, et le Maj + clic qui y mène |
| `InventoryMixin` | la commande `/clear` compte aussi l'arme, la ceinture, le talisman et les pièces en attente |
| `ItemStackMixin` | manger et boire plus vite (`Remedies.useTicks`) |
| `LivingEntityMixin` | change la durée d'un effet quand il arrive (`Remedies.felt`) |
| `ServerGamePacketListenerImplMixin` | refuse les changements de la barre bloquée ; accepte nos emplacements en mode créatif |

**Chez le joueur seulement**

| Mixin | Effet |
|---|---|
| `CameraMixin` | place la caméra de chasse là où le jeu reculerait de 4 blocs |
| `LocalPlayerMixin` | empêche de commencer un sprint, arme sortie |
| `KeyMappingMixin` | évite un faux conflit entre « Rengainer » et l'inventaire, tous deux sur E |
| `CreativeModeInventoryScreenMixin` | place nos emplacements dans l'écran créatif ; un clic sur nos panneaux ne jette pas l'objet tenu |
| `InventoryScreenMixin` | un clic sur nos panneaux ou sur le rang ne jette pas l'objet tenu |
| `ItemInHandLayerMixin`, `PlayerRendererMixin` | dessinent `ShownHands` à la troisième personne |
| `ItemInHandRendererMixin` | dessine `ShownHands` à la première personne |

## Les textures, modèles et animations sont fabriqués par des scripts

**Ne retouche pas à la main un fichier produit par un script : la prochaine exécution l'effacerait.** Modifie le script, puis
relance-le depuis la racine du projet. Il faut Python avec Pillow et numpy.

```
python3 tools/make_animations.py
python3 tools/make_tide_greatsword.py
```

| Script | Produit |
|---|---|
| `make_animations.py` | toutes les animations du joueur |
| `make_greatsword.py` | l'épée du chasseur, et les fonctions communes aux autres |
| `make_<nom>_greatsword.py` | une épée : un modèle et une texture |
| `make_<nom>_hammer.py`, avec les fonctions de `hammer_parts.py` | un marteau, et le même avec la charge puissante ; ses couleurs viennent de l'épée du même nom |
| `make_hammer_animations.py` | les animations du marteau, aux durées de `hammer.json` |
| `make_empty_slot.py` | les contours affichés dans nos emplacements vides |
| `make_armour.py` | la forme de l'armure portée, la texture et les icônes de chaque ensemble |
| `make_whetstone.py` | l'aiguisoir |
| `make_forge.py` | le modèle et la texture de la Forge |
| `make_social.py` | le tonneau de bras de fer, le tabouret et le banc |
| `make_jewels.py`, avec les dessins de `skill_glyphs.py` | les icônes des talents, des joyaux et des talismans |
| `make_supplies.py` | les icônes de la ration, des repas et de la potion |
| `make_dummy.py`, `make_sparring_dummy.py` | les mannequins |
| `make_corvalith.py` | la forme et les textures du Corvalith, de ses blessures et de sa queue coupée |
| `make_beast_materials.py` | les icônes des matériaux de monstre |
| `make_aura.py`, `make_damage_marks.py` | la lueur de charge, les marques des critiques |

Dans `make_animations.py`, une pose dit où sont les mains et la lame ; le script en déduit les angles du corps. Unités : pixels du
modèle, x vers la gauche du joueur, y vers le bas, z vers l'arrière.

Les durées des animations doivent suivre celles de `GreatswordMoves` et de `CombatRules`, sans talent. Rien ne les relie automatiquement ; `keepPace` ne fait
que suivre les talents.

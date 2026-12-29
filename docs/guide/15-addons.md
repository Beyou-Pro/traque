# 15. Écrire un addon

Un addon est un autre mod, dans un autre projet, qui ajoute des choses à Wyverncraft sans toucher à son code. Cette page dit comment, sujet par sujet.
Tous les exemples viennent d'un addon complet que tu peux copier : [src/example](../../src/example) (mod `huntaddon`, version 0.28.0 de Wyverncraft).

| Je veux ajouter | Il faut |
|---|---|
| [un matériau](#un-matériau), [une recette de Forge](#une-recette-de-forge) | un objet ordinaire ; un fichier |
| [une grande épée](#une-grande-épée), [une famille d'armes](#une-famille-darmes) | du Java, un tag |
| [un ensemble d'armure](#un-ensemble-darmure), [un talisman](#un-talisman), [un joyau](#un-joyau) | du Java, des fichiers |
| [une potion, un repas](#une-potion-ou-un-repas) | une ligne de Java |
| [un talent](#un-talent) | un fichier, et du Java pour un effet nouveau |
| [un monstre](#un-monstre) | du Java, une forme, des fichiers |
| [un contrat](#un-contrat), [une apparition naturelle](#une-apparition-naturelle), [un échange](#un-échange), [un plat](#un-plat) | des fichiers seulement |
| [un habitant du hub](#un-habitant-du-hub), [une ligne du menu](#une-ligne-du-menu) | du Java |
| [occuper le chasseur](#occuper-le-chasseur) | du Java |

Avant de commencer un gros projet, lis [ce qui n'est pas possible](#ce-qui-nest-pas-possible).

## Préparer le projet

1. Pars d'un projet NeoForge vide pour Minecraft 1.21.1 (le modèle « MDK » de NeoForge, avec ModDevGradle) : **Java 21**, NeoForge **21.1.268** ou plus récent.
2. Prends `wyverncraft-0.28.0.jar` dans les [releases](https://github.com/Beyou-Pro/traque/releases) (ou lance `./gradlew build` dans Wyverncraft :
   il est dans `build/libs/`). Copie-le dans un dossier `libs/` de ton projet. Le fichier
   `wyverncraft-0.28.0-sources.jar`, à côté, permet à ton éditeur de montrer le code et ses commentaires ; il ne se met pas dans le jeu.
3. Dans ton `build.gradle` :

   ```gradle
   repositories {
       exclusiveContent {
           forRepository { maven { url = 'https://api.modrinth.com/maven' } }
           filter { includeGroup 'maven.modrinth' }
       }
   }

   dependencies {
       implementation files('libs/wyverncraft-0.28.0.jar')
       // Player Animation Library 1.1.7 : Wyverncraft ne démarre pas sans elle.
       runtimeOnly 'maven.modrinth:player-animation-library:ohz9nn2P'
   }
   ```

   Au lieu de copier le jar, `./gradlew publishToMavenLocal` dans Wyverncraft le dépose dans le Maven de ton ordinateur. Ajoute alors `mavenLocal()` aux
   `repositories`, et dépends de `dev.wyverncraft:wyverncraft:0.28.0`.
4. Dans ton `neoforge.mods.toml`, pour que le jeu réclame Wyverncraft et le charge avant toi :

   ```toml
   [[dependencies.huntaddon]]
   modId="wyverncraft"
   type="required"
   versionRange="[0.25.0,)"
   ordering="AFTER"
   side="BOTH"
   ```
5. La classe principale, la même que pour n'importe quel mod :

   ```java
   @Mod(HuntAddon.ID)
   public final class HuntAddon {
       public static final String ID = "huntaddon";
       static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);

       public HuntAddon(IEventBus modBus) {
           ITEMS.register(modBus);
       }

       public static ResourceLocation id(String path) {
           return ResourceLocation.fromNamespaceAndPath(ID, path);
       }
   }
   ```

Dans la suite, `ITEMS` est ce registre, et `huntaddon` est à remplacer par le nom de ton mod. Une classe qui déclare des objets dans des champs `static` doit être
chargée pendant ce constructeur : appelle une de ses méthodes, comme le fait [HuntAddon](../../src/example/java/com/example/huntaddon/HuntAddon.java).

Pour voir l'exemple tourner, dans le projet Wyverncraft : `./gradlew runExampleClient`. `./gradlew exampleJar` en fait un jar à mettre dans `mods/`. Ses tests en jeu passent avec ceux du mod, dans `./gradlew runGameTestServer`.

## Ce qui est stable

- Le paquet `dev.wyverncraft.api`, en entier.
- Ailleurs, les classes qui portent **`@AddonApi`**.

Elles ne changent qu'avec un mot dans [Changements de l'API](#changements-de-lapi). Tout le reste est visible en Java, mais peut changer à n'importe quelle version.

## Où vont les fichiers

Deux règles expliquent presque toutes les erreurs :

- **Tes propres fichiers** vont sous ton nom : `assets/huntaddon/...` et `data/huntaddon/...`. Les données de Wyverncraft (talents, ensembles, contrats, échanges,
  plats) ont un dossier de plus : `data/huntaddon/wyverncraft/skill/...`.
- **Les tags et les tableaux de Wyverncraft** s'écrivent dans `data/wyverncraft/...`, **même depuis ton mod**. Le jeu additionne les fichiers de tous les mods, tu ne
  remplaces donc rien :

| Fichier, dans ton mod | Contient |
|---|---|
| `data/wyverncraft/tags/item/greatswords.json` | ce qui est une grande épée |
| `data/wyverncraft/tags/item/belts.json`, `talismans.json` | ce qui va dans ces deux cases |
| `data/wyverncraft/data_maps/item/forge_points.json` | les matériaux de renforcement |
| `data/wyverncraft/data_maps/entity_type/hit_zones.json` | les zones de dégâts des créatures |
| `data/wyverncraft/data_maps/entity_type/habitat.json` | où et quand un monstre apparaît |
| `data/wyverncraft/data_maps/entity_type/hunter_points.json` | les points de rang qu'il donne |
| `data/wyverncraft/data_maps/damage_type/harm.json` | ce qu'un type de dégât fait au joueur |

`/reload` suffit pour les recettes, les tags, les butins et ces tableaux. Les talents, les ensembles, les contrats, les échanges et les plats se lisent
**à l'ouverture du monde** : quitte-le et reviens. Une erreur dans l'un d'eux empêche le monde de s'ouvrir ; le journal dit laquelle.

Les textes sont dans `assets/huntaddon/lang/en_us.json` et `fr_fr.json`. Une clé affichée telle quelle dans le jeu est un texte oublié.

Tout objet a aussi besoin d'un modèle, `assets/huntaddon/models/item/<nom>.json`, d'une image si le modèle en demande une, et d'une place dans un onglet créatif
(`BuildCreativeModeTabContentsEvent`). Les nôtres sont dans `HunterTabs` : `WEAPONS`, `ARMOUR` (avec les talismans), `ITEMS`, `LOOT`, `JEWELS` et `EGGS`. C'est du Minecraft ordinaire, la suite ne le répète pas.

## Un matériau

Un objet sans rien de particulier :

```java
public static final DeferredItem<Item> SHARD = ITEMS.registerSimpleItem("cairnhorn_shard");
```

Texte : `item.huntaddon.cairnhorn_shard`. Pour qu'il serve à renforcer l'armure, `data/wyverncraft/data_maps/item/forge_points.json` :

```json
{"values": {"huntaddon:cairnhorn_shard": 10}}
```

## Une recette de Forge

Un fichier `data/huntaddon/recipe/<nom>.json`, sans code :

```json
{
  "type": "wyverncraft:forge",
  "category": "armour",
  "ingredients": [
    {"item": "minecraft:iron_ingot", "count": 2},
    {"tag": "minecraft:planks", "count": 6}
  ],
  "result": {"id": "minecraft:shield", "count": 1}
}
```

`category` est l'onglet : `weapons`, `armour`, `talismans`, `jewels` ou `upgrades`. Neuf lignes d'ingrédients au plus. Transformer un objet, renforcer une pièce ou
verrouiller une recette : voir [Forge](10-forge.md#écrire-une-recette).

## Une grande épée

```java
public static final DeferredItem<Item> QUARRY_GREATSWORD = new WeaponBuilder(110).affinity(-10).edge(20, 60, 50).hiddenEdge(0, 0, 0, 20)
        .guard(30, 60).skill("wyverncraft:guard", 1).sockets(2, 1).rarity(2).register(ITEMS, "quarry_greatsword");
```

Seule la puissance est obligatoire : 100 pour une première arme, 90 pour une arme à élément (`.element(Element.FIRE, 300)`). Le reste :

| Méthode | Sens |
|---|---|
| `type` | `SEVERING` (par défaut), `CRUSHING` ou `PIERCING` |
| `affinity` | pour cent de chances de critique ; négatif, de coups faibles |
| `edge` | points de tranchant, du rouge au blanc ; on s'arrête au meilleur niveau de l'arme |
| `hiddenEdge` | ce que le talent Fil allongé révèle en plus |
| `guard` | les deux seuils de la garde, 25 et 50 par défaut |
| `skill`, `sockets`, `rarity` | talents d'arme, taille des emplacements (1 à 3), rareté (1 à 12) |

1. **Le tag, sans lequel elle ne combat pas** : `data/wyverncraft/tags/item/greatswords.json`, `{"values": ["huntaddon:quarry_greatsword"]}`.
2. Le modèle. Le plus court reprend celui du chasseur : `{"parent": "wyverncraft:item/hunters_greatsword"}`.
3. Le texte `item.huntaddon.quarry_greatsword`.

## Une famille d'armes

Des armes qui se manient autrement. L'exemple ajoute les masses : elles écrasent, ne gardent pas, et se chargent au clic droit
([ExampleWeapons](../../src/example/java/com/example/huntaddon/ExampleWeapons.java)). Dégainer, rouler, tomber sont les mêmes pour toutes les familles.

**1. Les attaques.** Chacune a un nom à toi. `Move(durée, frappe de, à, enchaîne dès)` est en ticks ; le trajet de la lame est un `BladePath` ; les derniers nombres sont
la puissance en pour cent, un par niveau de charge.

```java
private static final Moveset MAUL_MOVES = Moveset.builder()
        .attack("swing", Attack.blade(new Move(20, 4, 8, 12), BladePath.level(70), 18).push(0.4))
        .attack("slam", Attack.blade(new Move(30, 7, 10, 20), BladePath.falling(), 30))
        .start(PRIMARY, "swing").after("swing", PRIMARY, "slam")
        .charge("wind_up", SECONDARY, new Hold(15, 2, 10, 60), "crush")
        .attack("crush", Attack.blade(new Move(48, 17, 20, 34), BladePath.falling(), 40, 75, 120).advance(9, 14, 0.2))
        .start(SECONDARY, "wind_up")
        .build();
```

- `start` : ce que fait un bouton (`PRIMARY`, `SECONDARY` ou `BOTH`, de `CombatAction`). `after` : ce qu'il fait à la suite d'une attaque ou pendant une charge.
- `Hold(ticks par niveau, niveaux, ticks avant de retomber d'un niveau, ticks avant de partir seul)`. Au relâchement, la charge lance l'attaque nommée.
- `guard()` permet la garde ; `whileGuarding` et `afterPerfectGuard` disent ce que font les boutons ensuite. Un exemple complet :
  [GreatswordMoves](../../src/main/java/dev/wyverncraft/combat/rules/GreatswordMoves.java).
- `Attack.body` est un coup sans la lame (épaule, pied) ; `bracedTo` encaisse la moitié d'un coup sans broncher jusqu'à ce tick.
- Un nom inconnu ou des ticks dans le désordre arrêtent le jeu au démarrage, avec l'explication.

**2. La famille**, avec ses bruits si ceux d'usage ne conviennent pas :

```java
private static final DeferredRegister<WeaponFamily> FAMILIES = DeferredRegister.create(WeaponFamilies.KEY, HuntAddon.ID);

public static final DeferredHolder<WeaponFamily, WeaponFamily> MAUL = FAMILIES.register("maul",
        () -> new WeaponFamily(MAUL_MOVES, TagKey.create(Registries.ITEM, HuntAddon.id("mauls")))
                .impact("crush", Noise.of(SoundEvents.MACE_SMASH_GROUND, 0.6f, 0.7f).perCharge(0.2f, 0)));
```

N'oublie pas `FAMILIES.register(modBus)`.

**3. Ses armes** : un `WeaponBuilder`, comme pour une grande épée, et **ton** tag, `data/huntaddon/tags/item/mauls.json`, `{"values": ["huntaddon:quarry_maul"]}`.

**4. Son apparence**, dans une classe chargée par le client seul :

```java
@EventBusSubscriber(modid = HuntAddon.ID, value = Dist.CLIENT)
final class ExampleLooks {
    @SubscribeEvent
    static void onRegister(RegisterWeaponLooksEvent event) {
        event.register(ExampleWeapons.MAUL, new WeaponLook()
                .move("swing", borrowed("sweep"), 3).move("slam", borrowed("cleave_heavy"), 3)
                .move("wind_up", borrowed("charge_fall"), 5).move("crush", borrowed("cleave_fall"), 2).shake("crush", 1.6f)
                .onBack(0.5f, 6.5f, 4.6f, 34, 0));
    }

    private static ResourceLocation borrowed(String animation) {
        return ResourceLocation.fromNamespaceAndPath("wyverncraft", "great_sword_" + animation);
    }
}
```

Le nombre après l'animation est la durée du passage, en ticks. `onBack` place l'arme dans le dos, `shake` règle la secousse. Ici les animations sont empruntées ; les
tiennes seraient des fichiers de Player Animation Library, `assets/huntaddon/player_animations/<nom>.json`. Une animation doit durer autant que son attaque : rien ne les
relie. Ce que tu ne dis pas ressemble à une grande épée.

## Un ensemble d'armure

Les cinq pièces d'un coup : `bramble_helmet`, `_chestplate`, `_belt`, `_leggings` et `_boots`. Les nombres se lisent dans cet ordre.

```java
public static final ArmourPieces SET = new ArmourSetBuilder(ITEMS, "bramble").rarity(3).defence(8, 12, 7, 9, 7)
        .resistances(Map.of(Element.FIRE, -4, Element.WATER, 2)).skill(Piece.CHESTPLATE, HuntAddon.id("bramble"), 1).sockets(1, 2, 1, 1, 0)
        .reinforcement(1, 20, 60).register();
```

- `resistances` vaut pour **chaque** pièce. `sockets` : la taille de l'unique emplacement de chaque pièce, 0 pour aucun.
- `reinforcement(1, 20, 60)` : +1 de défense par niveau, à 20 puis 60 points. Il faut aussi, par pièce, une recette `"operation": "reinforce"` (voir [Forge](10-forge.md)).

Les fichiers :

1. **La ceinture dans le tag** `data/wyverncraft/tags/item/belts.json`, sinon aucune case ne l'accepte. Les autres pièces n'ont besoin de rien.
2. Le bonus, `data/huntaddon/wyverncraft/armour_set/bramble.json`. Le palier le plus haut remplace les autres :

   ```json
   {"version": 2, "tiers": [{"pieces": 3, "skills": {"huntaddon:bramble": 1}}]}
   ```
3. Les textes : `armour_set.huntaddon.bramble`, et un `item.huntaddon.bramble_...` par pièce.
4. La forme, `assets/huntaddon/geometry/armour/bramble.json`, et sa texture carrée, `assets/huntaddon/textures/entity/armour/bramble.png`.

**La forme** est une liste d'os, et chaque os une liste de boîtes, en pixels. `x` va vers la gauche de celui qui la porte, `y` vers le bas, `z` vers l'arrière :

```json
{"texture": 64, "bones": [
  {"name": "helmet_head", "at": [0, 0, 0], "turn": [0, 0, 0], "boxes": [
    {"from": [-4, -8, -4], "size": [8, 8, 8], "uv": [0, 0], "grow": 1.0}]},
  {"name": "helmet_horn_right", "parent": "helmet_head", "at": [-3, -8, -1], "turn": [-20, 0, -25], "boxes": [
    {"from": [-1, -6, -1], "size": [2, 6, 2], "uv": [56, 0], "grow": 0}]}
]}
```

| Pièce | Ses os |
|---|---|
| casque | `helmet_head` |
| plastron | `chest_body`, `chest_right_arm`, `chest_left_arm` |
| ceinture | `belt_body` |
| jambières | `leggings_right_leg`, `leggings_left_leg` |
| bottes | `boots_right_leg`, `boots_left_leg` |

Ces os suivent le corps tout seuls. Accroche-leur ce que tu veux avec `parent` ; un os s'écrit après celui qui le porte. `helmet_glow` brille dans le noir, et ce qui pend à la
taille ou une cape a ses propres noms : voir [Armures](8-armures.md#les-armures-de-métier). Une forme absente ou fausse n'arrête pas le jeu : la pièce est invisible et le
journal dit pourquoi. Pour partager la forme ou la texture d'un autre ensemble : `.look(new Look(géométrie, texture))`.

## Un talisman

```java
public static final DeferredItem<Item> TALISMAN = HunterItems.talisman(ITEMS, "bramble_talisman", 2, HuntAddon.id("bramble"), 1);
```

Dans l'ordre : son nom, sa rareté, le talent (d'arme ou d'armure), les niveaux. **Son tag** : `data/wyverncraft/tags/item/talismans.json`. Son texte :
`item.huntaddon.bramble_talisman`.

## Un joyau

```java
public static final DeferredItem<Item> JEWEL = HunterItems.jewel(ITEMS, "bramble_jewel", SkillFamily.ARMOUR, 2, HuntAddon.id("bramble"), 1);
```

`SkillFamily` est celle de son talent, et des emplacements qui l'acceptent. Puis la taille (1 à 3), le talent, les niveaux. Aucun tag.

## Une potion ou un repas

Trois modèles tout faits, dans la fonction passée à `registerItem` : `SupplyItem.ration(properties)`, `SupplyItem.potion(properties, 35)` (points de vie) et
`SupplyItem.meal(properties, 50)` (minutes). Pour un autre effet :

```java
public static final DeferredItem<Item> TEA = ITEMS.registerItem("nettle_tea", properties -> new SupplyItem(properties, UseAnim.DRINK,
        player -> true, player -> Skills.begin(player, WARMED), Component.translatable("tooltip.huntaddon.nettle_tea")));
```

La première fonction dit si boire servirait à quelque chose, et tourne des deux côtés. La seconde est l'effet, sur le serveur, une fois l'objet fini. Ici, elle réveille
[une condition de talent](#un-talent). Il ne se consomme qu'arme rangée.

## Un talent

**Avec les effets qui existent : aucun code.** `data/huntaddon/wyverncraft/skill/<nom>.json` :

```json
{"family": "weapon", "levels": [{"raw": 4}, {"raw": 8, "full_health": {"affinity": 10}}]}
```

`family` est `weapon` ou `armour`. Chaque niveau dit **tout** ce qu'il change. Les mots possibles sont dans
[SkillParameter](../../src/main/java/dev/wyverncraft/armour/rules/SkillParameter.java), les conditions dans
[Condition](../../src/main/java/dev/wyverncraft/armour/rules/Condition.java), et expliqués dans [armour-contract.md](../armour-contract.md#what-a-level-can-change).

Il faut encore son texte `skill.huntaddon.<nom>`, son dessin de 9 x 9 pixels `assets/huntaddon/textures/gui/skill/<nom>.png`, et un objet qui le donne.

**Avec un effet nouveau**, déclare un paramètre et, si besoin, une condition :

```java
public static final SkillParameter THORNS = SkillParameter.sum("huntaddon:thorns", 0, 100);
public static final Condition WARMED = Condition.timed("huntaddon:warmed");
```

`sum` additionne des points (0 sans talent), `factor` multiplie (1 sans talent). Les deux nombres bornent ce qu'un niveau peut écrire. Le fichier les nomme ensuite comme les
autres :

```json
{
  "family": "armour",
  "levels": [
    {"huntaddon:thorns": 3, "huntaddon:warmed": {"seconds": 20, "huntaddon:thorns": 2}},
    {"huntaddon:thorns": 6, "huntaddon:warmed": {"seconds": 30, "huntaddon:thorns": 4}}
  ]
}
```

Wyverncraft additionne les niveaux, affiche et compte le temps. **C'est à toi d'appliquer l'effet**, là où il agit :

```java
private static void onHurt(LivingDamageEvent.Post event) {
    if (event.getEntity() instanceof Player player && event.getSource().getDirectEntity() instanceof LivingEntity attacker
            && !event.getSource().is(DamageTypes.THORNS)) {
        float thorns = Skills.value(player, THORNS);
        if (thorns > 0) {
            attacker.hurt(player.damageSources().thorns(player), thorns);
        }
    }
}
```

- `Skills.begin(joueur, WARMED)`, sur le serveur, fait commencer la condition pour les `seconds` écrites dans le fichier, qui sont obligatoires.
- Les deux se déclarent pendant la construction du mod, des deux côtés, avec le nom de ton mod devant. Une condition et un paramètre ne peuvent pas porter le même nom.
- Textes : `skill_effect.huntaddon.thorns`, où `%s` est la valeur avec son signe (« %s dégâts à qui vous frappe »), et `condition.huntaddon.warmed`.

## Un monstre

L'exemple est le Cairncorne ([beast/](../../src/example/java/com/example/huntaddon/beast)). `GreatBeast` fait déjà tout ce que les monstres partagent : approcher, réfléchir,
fuir, casser ses parties, défendre un territoire, être réservé, mourir et se laisser dépecer. Tu écris six choses.

**1. Ses attaques**, une énumération. Les nombres de `BeastMove` sont expliqués dans [Créatures](4-creatures.md#une-attaque-de-créature) : durée, tick où il cesse de tourner,
premier et dernier tick qui blessent, dégâts sur 100, poussée sur la garde, met au sol ou non, zone.

```java
public enum CairnhornMove implements BeastAction {
    BUTT(new BeastMove(30, 8, 12, 14, 25, HarmProfile.blow(20), false, new Zone(3.4, 2.5, 35, 0, 0))),
    CHARGE(new BeastMove(60, 20, 22, 36, 45, HarmProfile.blow(50), true, new Zone(2.6, 2.5, 70, 0, 0))),
    DAZED(BeastMove.harmless(60));
    // ... un champ, et move() qui le renvoie
}
```

Pour un coup en partie élémentaire : `HarmProfile.blow(50).with(Element.FIRE, 0.4f)`.

**2. Ses pauses** entre deux attaques, une énumération qui implémente `BeastThought`. Une seule valeur suffit.

**3. Sa forme**, `assets/huntaddon/geometry/cairnhorn.json`, écrite comme celle d'une armure, le sol à `y` = 24. Le serveur la lit aussi : **ce que l'on voit est ce que l'on touche**.

**4. Ses poses**, une classe qui implémente `BeastPoses`. Une pose est une liste de nombres dont toi seul connais le sens ; `KeyFrames` les fait passer de l'une à
l'autre, et `apply` les donne aux os. Copie [CairnhornPoses](../../src/example/java/com/example/huntaddon/beast/CairnhornPoses.java) : elles doivent suivre les ticks des attaques.

**5. L'entité** : ses parties, son espèce, et ses décisions. Le début de [Cairnhorn](../../src/example/java/com/example/huntaddon/beast/Cairnhorn.java) :

```java
public final class Cairnhorn extends GreatBeast<CairnhornMove, CairnhornThought> {
    public static final BeastPart
            HORN = BeastPart.breaking("horn", new BodyPart("horn"), 0, 60)
                    .boxes(new Box(1.2f, 1.7f, "head", 0, -4, -4)).loses("horn").bares("horn_stub"),
            BODY = BeastPart.solid("body", BodyPart.BODY, BeastPart.CENTRE)
                    .boxes(new Box(1.7f, 2.2f, "body", 0, 5, -4), new Box(1.7f, 2.2f, "body", 0, 5, 6)),
            TAIL = BeastPart.breaking("tail", BodyPart.TAIL, 180, 80).boxes(new Box(1.1f, 1.1f, "tail", 0, 0, 12).onceBroken("body", 0, -2, 11))
                    .loses("tail").bares("tail_stump").falls(ExampleBeasts.CAIRNHORN_TAIL, "tail", 0, 0, 9, "tail_cut");

    public static final BeastSpecies<CairnhornMove, CairnhornThought> SPECIES = BeastSpecies
            .of(HuntAddon.id("cairnhorn"), CairnhornMove.values(), CairnhornThought.values(), new CairnhornPoses())
            .height(2.6f, 3, 3.4f, 30)
            .parts(HORN, BODY, TAIL)
            .comes(2.6, 8).turns(3, 5).shoulder(1.6).flees(0.2f).body(2, 40 * 20)
            .build();
```

- `BeastPart.breaking(nom, genre, angle sur la roue, dégâts qui la cassent)` ; `solid` ne casse jamais. Les boîtes suivent un os. `loses` cache des os une fois la partie
  cassée, `bares` en montre d'autres, `falls` fait tomber la partie au sol. Le nom d'une partie est dans les sauvegardes : ne le change plus.
- `height(plus petite taille, ordinaire, plus grande, pixels du modèle)`. **Tous les autres nombres valent pour la taille ordinaire**, et grandissent avec le monstre.
- `comes` : il s'approche jusqu'à, et court au-delà de. `turns` : degrés par tick, en chasse puis en fuite. `flees` : sous cette part de sa vie, une fois.
  `body` : dépeçages par chasseur, et ticks avant que le corps disparaisse.
- À écrire : `suits` (cette attaque convient-elle à cette distance et à cet angle ?) et `pauseAfter`. À volonté : `act` (sons, bond, à chaque tick d'une attaque),
  `onBroken`, `whenBroken`, `isLimping`, `flees`, `call`, `dying`, `news` (le texte d'une partie brisée).
- Pour un monstre qui se bat tout autrement : `huntWith` remplace la chasse commune, et `perform` joue lui-même chaque tick d'une attaque. Le BloodClaw fait les deux.

**6. L'enregistrement**, dans [ExampleBeasts](../../src/example/java/com/example/huntaddon/ExampleBeasts.java) : le type d'entité, celui de la partie coupée (`SeveredPart` sert
tel quel), l'œuf, et `GreatBeast.attributes(vie, vitesse)` dans `EntityAttributeCreationEvent`. L'affichage est dans
[ExampleBeastsClient](../../src/example/java/com/example/huntaddon/client/ExampleBeastsClient.java) : `Geometry.read` pour la couche, puis `BeastModel`, `BeastRenderer` et
`SeveredPartRenderer`. La marche et la respiration s'ajoutent dans le modèle ; elles ne déplacent pas ce que l'on touche.

Les fichiers :

| Fichier ou texte | Contient |
|---|---|
| `data/wyverncraft/data_maps/entity_type/hit_zones.json` | ses zones, par **genre** de partie |
| `data/huntaddon/loot_table/beast/cairnhorn_body.json` | un dépeçage du corps |
| `.../beast/cairnhorn_horn.json` | une partie cassée : `<espèce>_<genre>` |
| `.../beast/cairnhorn_tail.json` | un dépeçage de la partie coupée : le nom de son entité |
| `entity.huntaddon.cairnhorn`, `entity.huntaddon.cairnhorn_tail` | leurs noms |
| `beast_part.huntaddon.horn` | une partie sur la roue, par son **nom** ; sinon celui de Wyverncraft (`body`, `head`, `tail`, `left_leg`...) |
| `message.huntaddon.broken_horn`, `broken_tail` | la partie cède, par **genre** |

```json
{"values": {"huntaddon:cairnhorn": {
  "horn": {"severing": 40, "crushing": 80, "piercing": 45, "thunder": 20},
  "body": {"severing": 35, "crushing": 50, "piercing": 40, "water": 20, "ice": 15},
  "tail": {"severing": 65, "crushing": 40, "piercing": 40, "water": 20}
}}}
```

Les tables de butin ont le type `minecraft:gift`. Pour donner des points de rang, `data/wyverncraft/data_maps/entity_type/hunter_points.json` :
`{"values": {"huntaddon:cairnhorn": {"first": 60, "again": 40}}}`.

Pour essayer : `/summon huntaddon:cairnhorn ~ ~ ~ {Height:3.4f}`, ou avec une partie presque cassée, `{PartDamage:{horn:59f}}`.

## Une apparition naturelle

`data/wyverncraft/data_maps/entity_type/habitat.json` :

```json
{"values": {"huntaddon:cairnhorn": {"biomes": "#huntaddon:spawns_cairnhorn", "clear_day": 8, "clear_night": 3}}}
```

Les nombres sont des chances sur 100 à chaque essai ; il y a aussi `rain` et `thunder`, et ce qui manque vaut 0. `biomes` est un tag à toi,
`data/huntaddon/tags/worldgen/biome/spawns_cairnhorn.json` :

```json
{"values": ["#minecraft:is_badlands", "minecraft:desert"]}
```

Le texte `biome_tag.huntaddon.spawns_cairnhorn` (« Déserts et badlands ») s'affiche sur les contrats. Les autres règles sont dans [Chasses](12-chasses.md).

## Un contrat

`data/huntaddon/wyverncraft/contract/cairnhorn.json` :

```json
{"species": "huntaddon:cairnhorn", "stars": 1, "ticks": 24000, "faints": 3, "reward": "huntaddon:contract/cairnhorn"}
```

`stars` va de 1 à 10. `reward` est une table de butin, ici `data/huntaddon/loot_table/contract/cairnhorn.json`. Sans `ticks` : 30000 ; sans `faints` : 2. Le monstre doit
être un `GreatBeast` et avoir un [habitat](#une-apparition-naturelle), où son lieu est cherché.

Textes : `contract.huntaddon.cairnhorn` et `contract.huntaddon.cairnhorn.reward`.

## Un échange

`data/huntaddon/wyverncraft/shop/explorer.json` :

```json
{
  "role": "wyverncraft:merchant",
  "trades": [
    {"pays": {"id": "minecraft:emerald", "count": 2}, "gets": {"id": "minecraft:spyglass", "count": 1}}
  ]
}
```

`role` est l'habitant à qui l'ajouter : `wyverncraft:merchant`, `wyverncraft:angler`, ou l'un des tiens. Sans `role`, c'est le rôle de ton mod qui a le nom du fichier.

## Un plat

`data/huntaddon/wyverncraft/dish/pumpkin_pie.json`, pour le cuisinier. Le prix est en émeraudes :

```json
{"item": {"id": "minecraft:pumpkin_pie", "count": 2}, "price": 1}
```

## Un habitant du hub

Un rôle dit ce que fait le clic droit, sur le serveur ([ExampleTown](../../src/example/java/com/example/huntaddon/ExampleTown.java)) :

```java
private static final DeferredRegister<TownRole> ROLES = DeferredRegister.create(TownRole.REGISTRY, HuntAddon.ID);

public static final DeferredHolder<TownRole, TownRole> HEALER = ROLES.register("healer", () -> new TownRole((hunter, healer) -> {
    hunter.heal(hunter.getMaxHealth());
    hunter.displayClientMessage(Component.translatable("message.huntaddon.healed"), true);
}));
public static final DeferredItem<Item> HEALER_EGG = TownRole.egg(ITEMS, HEALER, 0xF0F0F0, 0xC03030);
```

- Pour un marchand : `ROLES.register("...", TownRole::trader)`, puis ses [échanges](#un-échange).
- L'œuf s'appelle `healer_spawn_egg` et va seul dans notre onglet « Œufs ». Son modèle : `{"parent": "minecraft:item/template_spawn_egg"}`.
- Sa peau : `assets/huntaddon/textures/entity/townsfolk/healer.png`, 64 x 64, comme celle d'un joueur. Textes : `role.huntaddon.healer`, `item.huntaddon.healer_spawn_egg`.
- Sans œuf : `/summon wyverncraft:townsfolk ~ ~ ~ {Role:"huntaddon:healer"}`.

Pour lui ajouter un chapeau ou un outil, côté client, `RegisterTownsfolkLooksEvent`. La peau est libre sous `y` = 32 :

```java
@SubscribeEvent
static void onLooks(RegisterTownsfolkLooksEvent event) {
    event.register(ExampleTown.HEALER.getId(), body -> body.getChild("head")
            .addOrReplaceChild("hat", CubeListBuilder.create().texOffs(0, 32).addBox(-3, -11, -3, 6, 3, 6), PartPose.ZERO));
}
```

## Une ligne du menu

Le menu du chasseur (touche G). Dans une classe `@EventBusSubscriber(modid = HuntAddon.ID, value = Dist.CLIENT)` :

```java
@SubscribeEvent
static void onMenu(HunterMenuEvent event) {
    event.add(new HunterMenuEvent.Entry(HunterMenuEvent.Category.HUNT, HuntAddon.id("advancements"), () -> Items.KNOWLEDGE_BOOK, null, () -> true,
            menu -> menu.getMinecraft().setScreen(new AdvancementsScreen(menu.getMinecraft().player.connection.getAdvancements(), menu))));
}
```

Dans l'ordre : l'onglet (`HUNT`, `EQUIPMENT` ou `SETTINGS`), le nom, l'icône, la touche qui fait la même chose ou `null`, si elle est utilisable maintenant, ce qu'elle ouvre.
Textes : `menu.huntaddon.advancements` et `.help`, plus `.not_now` si elle peut être grisée.

## Occuper le chasseur

Pendant une scène ou un jeu à toi, `HunterBusyEvent` range l'arme et empêche de combattre. L'annuler veut dire « oui, il est occupé » :

```java
NeoForge.EVENT_BUS.addListener((HunterBusyEvent event) -> {
    if (isInMyScene(event.getEntity())) {
        event.setCanceled(true);
    }
});
```

`isInMyScene` est ta méthode. L'événement part plusieurs fois par tick, sur le client et sur le serveur : réponds vite, et **la même chose des deux côtés**. Il n'empêche ni de
marcher ni d'utiliser un objet. Il n'est pas dans l'exemple ; `ArmWrestling.onAsked` s'en sert.

## Ce qui n'est pas possible

Pour l'instant, sans modifier Wyverncraft :

- un nouvel **élément** ou un nouveau **type physique** : les deux listes sont fermées ;
- un nouvel **onglet de la Forge** : les catégories de recettes sont fermées ;
- un monstre qui **nage**, ou qui a plus de **32 parties**. Un monstre qui **vole** écrit lui-même son vol, comme le Galevolt : `GreatBeast` ne connaît que le sol ;
- un **projectile**, d'une arme comme d'un monstre : les attaques sont le trajet d'une lame ou une zone autour du monstre ;
- une durée propre à une famille pour **dégainer, rengainer ou rouler** (les animations pour dégainer et rengainer, elles, changent) ;
- une condition de talent qui se **lit** sur le joueur, comme « vie pleine » : seulement des conditions qui commencent et durent (`Condition.timed`) ;
- un **bâtiment** du hub, ou une place dans le hub pour ton habitant : il se pose avec son œuf ou une commande ;
- changer les échanges, les plats, les contrats, les talents ou les ensembles **sans rouvrir le monde** ;
- changer une **forme** (`geometry/`) avec un pack de ressources : elle est lue dans le jar, car elle dit aussi où l'on touche ;
- jouer avec un addon présent d'**un seul côté** : le client et le serveur doivent avoir le même, dans la même version.

## Changements de l'API

### Prochaine version

Une famille faite avec `Moveset.builder()` et `Attack.blade` ou `body` marche sans changement. En plus, tout ce dont le [marteau](17-marteau.md) se sert :

- `MovesetFile.read` : un `Moveset` écrit dans un fichier de ton mod ;
- `CombatAction.SPECIAL`, la touche de la garde pour une arme qui ne garde pas, et `SLIDE`, pour une charge qui glisse sur une pente ;
- `Moveset.Builder` : `start` et `after` avec un choix (`Option`, `When`, `Footing`), `closed`, `power`, et une `Charge` où l'on marche ;
- `Attack.heft` (KO, épuisement, onde de choc) et `Attack.flow` (plusieurs coups, saut, suite automatique) ;
- `BladePath.backhand`, `turning` et `rolling` ;
- `WeaponLook.stop`, l'arrêt sur impact ;
- l'aide des combos, en bas à droite, marche aussi avec tes armes : ajoute `move.<ton mod>.<famille>.<coup>` à tes fichiers de langue pour nommer les coups ;
- `GreatBeast.daze`, la chute de ton monstre étourdi. Sans elle, il s'arrête sur place.

À changer seulement si ton code appelle directement le constructeur d'`Attack` ou de `Moveset.Charge` avec tous ses champs, ou fait un `switch` complet sur `CombatAction`.

### 0.26.0

Rien à changer dans un addon de la 0.25.0. En plus dans `GreatBeast` :

- `huntWith`, `perform`, `rest`, `leaves` et `news`, pour un monstre qui se bat à sa manière ;
- `obey`, pour le placer avant un mouvement demandé avec le bâton de dressage ;
- `BeastPoses.Bones.move` prend aussi la profondeur.

### 0.25.0

Première version de l'API.

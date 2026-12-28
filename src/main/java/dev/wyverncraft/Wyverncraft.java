package dev.wyverncraft;

import com.mojang.logging.LogUtils;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.BeltItem;
import dev.wyverncraft.armour.Look;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swing;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.damage.GreatswordItem;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.WhetstoneItem;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.hub.folk.Folk;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.social.ArmWrestling;
import dev.wyverncraft.hub.social.Social;
import dev.wyverncraft.hunt.Board;
import dev.wyverncraft.hunt.HunterPoints;
import dev.wyverncraft.net.WyverncraftNetwork;
import dev.wyverncraft.vitals.Health;
import dev.wyverncraft.vitals.Recovery;
import dev.wyverncraft.vitals.SupplyItem;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

@Mod(Wyverncraft.ID)
public final class Wyverncraft {
    public static final String ID = "wyverncraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    /** The skills of our own items. What they do is in {@code data/wyverncraft/wyverncraft/skill}. */
    private static final String ATTACK = ID + ":attack", KEEN_EYE = ID + ":keen_eye", LASTING_EDGE = ID + ":lasting_edge", CONSTITUTION = ID + ":constitution",
            STAMINA_REGENERATION = ID + ":stamina_regeneration", EVASION = ID + ":evasion", LONGER_ROLL = ID + ":longer_roll",
            WEAK_POINT = ID + ":weak_point", GUARD = ID + ":guard",
            QUIET_STRENGTH = ID + ":quiet_strength";

    /** Edge of the weapons that give up some strength for an element. */
    private static final Edge ELEMENTAL_EDGE = new Edge(List.of(30, 30, 40, 40, 20));
    /** What a skill can reveal of them, see {@link Weapons#HIDDEN_EDGE}. */
    private static final List<Integer> ELEMENTAL_HIDDEN_EDGE = List.of(0, 0, 0, 0, 20, 30), HUNTERS_HIDDEN_EDGE = List.of(0, 0, 0, 20, 30);
    private static final List<Socket> SMALL_SOCKETS = List.of(new Socket(SkillFamily.WEAPON, 1), new Socket(SkillFamily.WEAPON, 1)),
            LARGE_SOCKETS = List.of(new Socket(SkillFamily.WEAPON, 2), new Socket(SkillFamily.WEAPON, 1));

    public static final DeferredItem<Item> HUNTERS_GREATSWORD = greatsword("hunters_greatsword", 1, Weapons.ORDINARY, Edge.ORDINARY, HUNTERS_HIDDEN_EDGE,
            Map.of(ATTACK, 1), SMALL_SOCKETS);
    public static final DeferredItem<Item> EMBER_GREATSWORD = greatsword("ember_greatsword", Element.FIRE);
    public static final DeferredItem<Item> TIDE_GREATSWORD = greatsword("tide_greatsword", Element.WATER);
    public static final DeferredItem<Item> STORM_GREATSWORD = greatsword("storm_greatsword", Element.THUNDER);
    public static final DeferredItem<Item> FROST_GREATSWORD = greatsword("frost_greatsword", Element.ICE);
    public static final DeferredItem<Item> VOID_GREATSWORD = greatsword("void_greatsword", Element.VOID);
    public static final DeferredItem<Item> KEEN_GREATSWORD = greatsword("keen_greatsword", 2,
            new WeaponStats(90, PhysicalType.SEVERING, Optional.empty(), 40), new Edge(List.of(20, 20, 30, 30, 30, 30)),
            List.of(), Map.of(ATTACK, 1, LASTING_EDGE, 1), LARGE_SOCKETS);
    public static final List<DeferredItem<Item>> GREATSWORDS = List.of(HUNTERS_GREATSWORD, EMBER_GREATSWORD, TIDE_GREATSWORD,
            STORM_GREATSWORD, FROST_GREATSWORD, VOID_GREATSWORD, KEEN_GREATSWORD);
    public static final DeferredItem<Item> WHETSTONE =
            ITEMS.registerItem("whetstone", properties -> new WhetstoneItem(properties.stacksTo(1)));

    public static final DeferredItem<Item> HUNTING_RATION = ITEMS.registerItem("hunting_ration", SupplyItem::ration);
    public static final DeferredItem<Item> HUNTING_POTION =
            ITEMS.registerItem("hunting_potion", properties -> SupplyItem.potion(properties.stacksTo(10), 35));
    public static final DeferredItem<Item> CAMP_MEAL =
            ITEMS.registerItem("camp_meal", properties -> SupplyItem.meal(properties.stacksTo(4), 50));
    public static final DeferredItem<Item> HEARTY_MEAL =
            ITEMS.registerItem("hearty_meal", properties -> SupplyItem.meal(properties.stacksTo(4), 70));
    public static final List<DeferredItem<Item>> SUPPLIES = List.of(HUNTING_RATION, HUNTING_POTION, CAMP_MEAL, HEARTY_MEAL);

    /** First armour: a coat of leather and cloth under a few plates. Warm, but it burns, and the iron draws the lightning. */
    private static final Map<Element, Integer> WAYFARER = Map.of(Element.FIRE, -2, Element.WATER, 2, Element.THUNDER, -1, Element.ICE, 3);
    private static final Reinforcement WAYFARER_REINFORCEMENT = new Reinforcement(1, List.of(10, 30, 60));
    private static final Look WAYFARER_LOOK = Look.of("armour", "wayfarer");
    public static final DeferredItem<Item> WAYFARER_HELMET = armour("wayfarer_helmet", ArmorItem.Type.HELMET, "helmet", 7, Map.of(), 1);
    public static final DeferredItem<Item> WAYFARER_CHESTPLATE = armour("wayfarer_chestplate", ArmorItem.Type.CHESTPLATE, "chest", 10, Map.of(CONSTITUTION, 1), 2);
    public static final DeferredItem<Item> WAYFARER_BELT = ITEMS.registerItem("wayfarer_belt",
            properties -> new BeltItem(WAYFARER_LOOK, wayfarer(properties, 6, Map.of(), 1)));
    public static final DeferredItem<Item> WAYFARER_LEGGINGS = armour("wayfarer_leggings", ArmorItem.Type.LEGGINGS, "leggings", 8, Map.of(), 1);
    public static final DeferredItem<Item> WAYFARER_BOOTS = armour("wayfarer_boots", ArmorItem.Type.BOOTS, "boots", 6, Map.of(STAMINA_REGENERATION, 1), 1);
    /** Of 0.8.0 and 0.9.0, when the hands had a slot. Nobody makes them any more, but the old ones take the place of the boots. */
    public static final DeferredItem<Item> WAYFARER_GLOVES = armour("wayfarer_gloves", ArmorItem.Type.BOOTS, "gloves", 6, Map.of(), 0);
    /**
     * What people wear for their trade, made by tools/make_trade_armours.py. Worth as much as the first armour, without its skills: they only differ
     * by their rarity and their resistances until their place in the progression is settled.
     */
    public static final List<DeferredItem<Item>> TRADE_ARMOUR = Stream.of(
            trade("edge_surveyor", 1, Map.of(Element.WATER, 1, Element.THUNDER, 1, Element.ICE, 1)),
            trade("flood_warden", 2, Map.of(Element.WATER, 4, Element.ICE, 1, Element.THUNDER, -3)),
            trade("ember_tiler", 2, Map.of(Element.FIRE, 4, Element.WATER, -2)),
            trade("spore_watcher", 3, Map.of(Element.VOID, 2, Element.WATER, 2, Element.FIRE, -2))).flatMap(List::stream).toList();
    /** What the materials of a beast make: more defence, a skill on each piece, and a bonus for those who wear several. */
    public static final List<DeferredItem<Item>> CORVALITH_ARMOUR = hunted("corvalith", 2,
            Map.of(Element.FIRE, -1, Element.WATER, 1, Element.THUNDER, -3, Element.ICE, 1, Element.VOID, 3),
            new int[] {9, 13, 8, 10, 8}, List.of(WEAK_POINT, STAMINA_REGENERATION, CONSTITUTION, EVASION, LONGER_ROLL));
    public static final List<DeferredItem<Item>> ARMOUR = Stream.of(
            List.of(WAYFARER_HELMET, WAYFARER_CHESTPLATE, WAYFARER_BELT, WAYFARER_LEGGINGS, WAYFARER_BOOTS, WAYFARER_GLOVES),
            TRADE_ARMOUR, CORVALITH_ARMOUR).flatMap(List::stream).toList();

    public static final DeferredItem<Item> HUNTERS_TALISMAN = talisman("hunters_talisman", 1, Map.of(CONSTITUTION, 1));
    public static final DeferredItem<Item> HUNTERS_TALISMAN_II = talisman("hunters_talisman_ii", 2, Map.of(CONSTITUTION, 2));
    public static final List<DeferredItem<Item>> TALISMANS = List.of(HUNTERS_TALISMAN, HUNTERS_TALISMAN_II,
            talisman("lookouts_talisman", 1, Map.of(WEAK_POINT, 1)), talisman("lookouts_talisman_ii", 2, Map.of(WEAK_POINT, 2)),
            talisman("bulwark_talisman", 1, Map.of(GUARD, 1)), talisman("bulwark_talisman_ii", 2, Map.of(GUARD, 2)),
            talisman("serene_talisman", 1, Map.of(QUIET_STRENGTH, 1)), talisman("serene_talisman_ii", 2, Map.of(QUIET_STRENGTH, 2)));

    public static final List<DeferredItem<Item>> JEWELS = Jewels.register(ITEMS);

    /** What the player wears besides armour. Copied after a death only when the game keeps the inventory. */
    public static final Supplier<AttachmentType<Equipment>> EQUIPMENT =
            ATTACHMENTS.register("equipment", () -> AttachmentType.builder(Equipment::new).serialize(Equipment.SAVED).build());

    /** Back to full stamina after a death. */
    public static final Supplier<AttachmentType<CombatState>> COMBAT =
            ATTACHMENTS.register("combat", () -> AttachmentType.builder(() -> CombatState.INITIAL)
                    .serialize(Combat.SAVED, state -> !state.stamina().equals(Stamina.FULL)).build());

    /** Red health, meal and hunt. Lost at death. */
    public static final Supplier<AttachmentType<Vitals>> VITALS =
            ATTACHMENTS.register("vitals", () -> AttachmentType.builder(() -> Vitals.RESTED)
                    .serialize(Recovery.CODEC, vitals -> !vitals.equals(Vitals.RESTED)).build());

    /** Flat unit vector of the last roll, zero before the first one. Not saved. */
    public static final Supplier<AttachmentType<Vec3>> ROLL_DIRECTION =
            ATTACHMENTS.register("roll_direction", () -> AttachmentType.builder(() -> Vec3.ZERO).build());

    /** The last attack. Not saved. */
    public static final Supplier<AttachmentType<Swing>> SWING =
            ATTACHMENTS.register("swing", () -> AttachmentType.builder(() -> new Swing(0)).build());

    /** The part the player aims at. Not saved. */
    public static final Supplier<AttachmentType<Aim>> AIM =
            ATTACHMENTS.register("aim", () -> AttachmentType.builder(() -> Aim.NONE).build());

    /** What the player is carving. Not saved. */
    public static final Supplier<AttachmentType<Carving.Work>> CARVING =
            ATTACHMENTS.register("carving", () -> AttachmentType.builder(() -> Carving.Work.NONE).build());

    /** All that is worn, added up. Not saved: see {@link Armour#worn}. */
    public static final Supplier<AttachmentType<Armour.Known>> WORN =
            ATTACHMENTS.register("worn", () -> AttachmentType.builder(() -> Armour.Known.NOTHING).build());

    /** What the player earned for the skills that wait for it. Lost at death, and not saved. */
    public static final Supplier<AttachmentType<SkillTimers>> SKILL_TIMERS =
            ATTACHMENTS.register("skill_timers", () -> AttachmentType.builder(() -> SkillTimers.NONE).build());

    public Wyverncraft(IEventBus modBus) {
        Weapons.register(modBus);
        Armour.register(modBus);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        TrainingDummies.register(modBus);
        Forge.register(modBus);
        Beasts.register(modBus);
        Board.register(modBus);
        Folk.register(modBus);
        Social.register(modBus);
        Townsfolk.onChallenge(ArmWrestling::challenge);
        modBus.addListener(WyverncraftNetwork::register);
        modBus.addListener(Zones::register);
        modBus.addListener(HarmProfiles::register);
        modBus.addListener(HunterPoints::register);
        modBus.addListener(Health::giveBase);
        modBus.addListener(Wyverncraft::fillCreativeTabs);
    }

    private static DeferredItem<Item> greatsword(String name, Element element) {
        return greatsword(name, 2, new WeaponStats(90, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(element, 300)), 0), ELEMENTAL_EDGE,
                ELEMENTAL_HIDDEN_EDGE, Map.of(ATTACK, 1), LARGE_SOCKETS);
    }

    private static DeferredItem<Item> greatsword(String name, int rarity, WeaponStats stats, Edge edge, List<Integer> hiddenEdge, Map<String, Integer> skills,
                                                 List<Socket> sockets) {
        var gives = new ArmourPiece(0, Map.of(), skills, Optional.empty(), List.of(), sockets);
        return ITEMS.registerItem(name, properties -> new GreatswordItem(properties.stacksTo(1)
                .component(Weapons.STATS, stats).component(Weapons.EDGE, edge).component(Weapons.HIDDEN_EDGE, hiddenEdge)
                .component(Armour.PIECE, gives).component(Armour.RARITY, rarity)));
    }

    /** @param socket tier of its only socket, 0 for none */
    private static Item.Properties wayfarer(Item.Properties properties, int defence, Map<String, Integer> skills, int socket) {
        return piece(properties, "wayfarer", 1, WAYFARER, defence, skills, socket);
    }

    private static Item.Properties piece(Item.Properties properties, String set, int rarity, Map<Element, Integer> resistances, int defence,
                                         Map<String, Integer> skills, int socket) {
        return properties.stacksTo(1).component(Armour.PIECE,
                new ArmourPiece(defence, resistances, skills, Optional.of(id(set).toString()), List.of(),
                        socket == 0 ? List.of() : List.of(new Socket(SkillFamily.ARMOUR, socket))))
                .component(Armour.REINFORCEMENT, WAYFARER_REINFORCEMENT).component(Armour.RARITY, rarity);
    }

    /** @param shape see {@link ArmourItem#shape} */
    private static DeferredItem<Item> armour(String name, ArmorItem.Type type, String shape, int defence, Map<String, Integer> skills,
                                             int socket) {
        return ITEMS.registerItem(name, properties -> new ArmourItem(type, shape, WAYFARER_LOOK, wayfarer(properties, defence, skills, socket)));
    }

    private static List<DeferredItem<Item>> trade(String set, int rarity, Map<Element, Integer> resistances) {
        return whole(set, rarity, resistances, new int[] {7, 10, 6, 8, 6}, Collections.nCopies(5, Map.of()));
    }

    /** @param skills of which each piece gives one level */
    private static List<DeferredItem<Item>> hunted(String set, int rarity, Map<Element, Integer> resistances, int[] defence, List<String> skills) {
        return whole(set, rarity, resistances, defence, skills.stream().map(skill -> Map.of(skill, 1)).toList());
    }

    /**
     * A helmet, a chestplate, a belt, leggings and boots, with a look of their own. {@code defence} and {@code skills} follow that order.
     *
     * @param resistances of each piece
     */
    private static List<DeferredItem<Item>> whole(String set, int rarity, Map<Element, Integer> resistances, int[] defence, List<Map<String, Integer>> skills) {
        var look = Look.of("armour/" + set, set);
        IntFunction<UnaryOperator<Item.Properties>> worth = i -> p -> piece(p, set, rarity, resistances, defence[i], skills.get(i), i == 1 ? 2 : 1);
        return List.of(
                ITEMS.registerItem(set + "_helmet", p -> new ArmourItem(ArmorItem.Type.HELMET, "helmet", look, worth.apply(0).apply(p))),
                ITEMS.registerItem(set + "_chestplate", p -> new ArmourItem(ArmorItem.Type.CHESTPLATE, "chest", look, worth.apply(1).apply(p))),
                ITEMS.registerItem(set + "_belt", p -> new BeltItem(look, worth.apply(2).apply(p))),
                ITEMS.registerItem(set + "_leggings", p -> new ArmourItem(ArmorItem.Type.LEGGINGS, "leggings", look, worth.apply(3).apply(p))),
                ITEMS.registerItem(set + "_boots", p -> new ArmourItem(ArmorItem.Type.BOOTS, "boots", look, worth.apply(4).apply(p))));
    }

    private static DeferredItem<Item> talisman(String name, int rarity, Map<String, Integer> skills) {
        return ITEMS.registerItem(name, properties -> new Item(properties.stacksTo(1)
                .component(Armour.PIECE, new ArmourPiece(0, Map.of(), skills, Optional.empty())).component(Armour.RARITY, rarity)));
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            GREATSWORDS.forEach(event::accept);
            event.accept(WHETSTONE);
            ARMOUR.stream().filter(piece -> piece != WAYFARER_GLOVES).forEach(event::accept);
            TALISMANS.forEach(event::accept);
            JEWELS.forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            SUPPLIES.forEach(event::accept);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}

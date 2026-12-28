package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.BeltItem;
import dev.wyverncraft.armour.Look;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.damage.rules.Element;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Our armour, and what it is worth. */
public final class HunterArmour {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    /** First armour: a coat of leather and cloth under a few plates. Warm, but it burns, and the iron draws the lightning. */
    private static final Map<Element, Integer> WAYFARER = Map.of(Element.FIRE, -2, Element.WATER, 2, Element.THUNDER, -1, Element.ICE, 3);
    private static final Reinforcement WAYFARER_REINFORCEMENT = new Reinforcement(1, List.of(10, 30, 60));
    private static final Look WAYFARER_LOOK = new Look(Wyverncraft.id("armour"), Look.of(Wyverncraft.id("wayfarer")).texture());
    public static final DeferredItem<Item> WAYFARER_HELMET = armour("wayfarer_helmet", ArmorItem.Type.HELMET, "helmet", 7, Map.of(), 1);
    public static final DeferredItem<Item> WAYFARER_CHESTPLATE = armour("wayfarer_chestplate", ArmorItem.Type.CHESTPLATE, "chest", 10, Map.of(OwnSkills.CONSTITUTION, 1), 2);
    public static final DeferredItem<Item> WAYFARER_BELT = ITEMS.registerItem("wayfarer_belt",
            properties -> new BeltItem(WAYFARER_LOOK, wayfarer(properties, 6, Map.of(), 1)));
    public static final DeferredItem<Item> WAYFARER_LEGGINGS = armour("wayfarer_leggings", ArmorItem.Type.LEGGINGS, "leggings", 8, Map.of(), 1);
    public static final DeferredItem<Item> WAYFARER_BOOTS = armour("wayfarer_boots", ArmorItem.Type.BOOTS, "boots", 6, Map.of(OwnSkills.STAMINA_REGENERATION, 1), 1);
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
            new int[] {9, 13, 8, 10, 8}, List.of(OwnSkills.WEAK_POINT, OwnSkills.STAMINA_REGENERATION, OwnSkills.CONSTITUTION, OwnSkills.EVASION, OwnSkills.LONGER_ROLL));
    public static final List<DeferredItem<Item>> ARMOUR = Stream.of(
            List.of(WAYFARER_HELMET, WAYFARER_CHESTPLATE, WAYFARER_BELT, WAYFARER_LEGGINGS, WAYFARER_BOOTS, WAYFARER_GLOVES),
            TRADE_ARMOUR, CORVALITH_ARMOUR).flatMap(List::stream).toList();

    private HunterArmour() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(HunterArmour::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            ARMOUR.stream().filter(piece -> piece != WAYFARER_GLOVES).forEach(event::accept);
        }
    }

    /** @param socket tier of its only socket, 0 for none */
    private static Item.Properties wayfarer(Item.Properties properties, int defence, Map<String, Integer> skills, int socket) {
        return piece(properties, "wayfarer", 1, WAYFARER, defence, skills, socket);
    }

    private static Item.Properties piece(Item.Properties properties, String set, int rarity, Map<Element, Integer> resistances, int defence,
                                         Map<String, Integer> skills, int socket) {
        return properties.stacksTo(1).component(Armour.PIECE,
                new ArmourPiece(defence, resistances, skills, Optional.of(Wyverncraft.id(set).toString()), List.of(),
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
        var look = Look.of(Wyverncraft.id(set));
        IntFunction<UnaryOperator<Item.Properties>> worth = i -> p -> piece(p, set, rarity, resistances, defence[i], skills.get(i), i == 1 ? 2 : 1);
        return List.of(
                ITEMS.registerItem(set + "_helmet", p -> new ArmourItem(ArmorItem.Type.HELMET, "helmet", look, worth.apply(0).apply(p))),
                ITEMS.registerItem(set + "_chestplate", p -> new ArmourItem(ArmorItem.Type.CHESTPLATE, "chest", look, worth.apply(1).apply(p))),
                ITEMS.registerItem(set + "_belt", p -> new BeltItem(look, worth.apply(2).apply(p))),
                ITEMS.registerItem(set + "_leggings", p -> new ArmourItem(ArmorItem.Type.LEGGINGS, "leggings", look, worth.apply(3).apply(p))),
                ITEMS.registerItem(set + "_boots", p -> new ArmourItem(ArmorItem.Type.BOOTS, "boots", look, worth.apply(4).apply(p))));
    }
}

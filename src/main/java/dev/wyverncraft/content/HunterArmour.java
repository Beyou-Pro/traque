package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.ArmourPieces;
import dev.wyverncraft.api.ArmourSetBuilder;
import dev.wyverncraft.api.ArmourSetBuilder.Piece;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.Look;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.damage.rules.Element;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Our armour, and what it is worth. */
public final class HunterArmour {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    /** First armour: a coat of leather and cloth under a few plates. Warm, but it burns, and the iron draws the lightning. */
    private static final Map<Element, Integer> WAYFARER_RESISTANCES = Map.of(Element.FIRE, -2, Element.WATER, 2, Element.THUNDER, -1, Element.ICE, 3);
    /** Its boxes are older than the others. */
    private static final Look WAYFARER_LOOK = new Look(Wyverncraft.id("armour"), Look.of(Wyverncraft.id("wayfarer")).texture());
    private static final ArmourPieces WAYFARER = set("wayfarer", 1, WAYFARER_RESISTANCES).defence(7, 10, 6, 8, 6).look(WAYFARER_LOOK)
            .skill(Piece.CHESTPLATE, Wyverncraft.id("constitution"), 1).skill(Piece.BOOTS, Wyverncraft.id("stamina_regeneration"), 1).register();
    public static final DeferredItem<Item> WAYFARER_HELMET = WAYFARER.helmet(), WAYFARER_CHESTPLATE = WAYFARER.chestplate(), WAYFARER_BELT = WAYFARER.belt(),
            WAYFARER_LEGGINGS = WAYFARER.leggings(), WAYFARER_BOOTS = WAYFARER.boots();
    /** Of 0.8.0 and 0.9.0, when the hands had a slot. Nobody makes them any more, but the old ones take the place of the boots. */
    public static final DeferredItem<Item> WAYFARER_GLOVES = ITEMS.registerItem("wayfarer_gloves",
            properties -> new ArmourItem(ArmorItem.Type.BOOTS, "gloves", WAYFARER_LOOK, properties.stacksTo(1).component(Armour.RARITY, 1)
                    .component(Armour.PIECE, new ArmourPiece(6, WAYFARER_RESISTANCES, Map.of(), Optional.of(Wyverncraft.id("wayfarer").toString())))
                    .component(Armour.REINFORCEMENT, new Reinforcement(1, List.of(10, 30, 60)))));

    /**
     * What people wear for their trade, made by tools/make_trade_armours.py. Worth as much as the first armour, without its skills: they only differ
     * by their rarity and their resistances until their place in the progression is settled.
     */
    public static final List<DeferredItem<Item>> TRADE_ARMOUR = Stream.of(
            set("edge_surveyor", 1, Map.of(Element.WATER, 1, Element.THUNDER, 1, Element.ICE, 1)),
            set("flood_warden", 2, Map.of(Element.WATER, 4, Element.ICE, 1, Element.THUNDER, -3)),
            set("ember_tiler", 2, Map.of(Element.FIRE, 4, Element.WATER, -2)),
            set("spore_watcher", 3, Map.of(Element.VOID, 2, Element.WATER, 2, Element.FIRE, -2)))
            .flatMap(set -> set.defence(7, 10, 6, 8, 6).register().all().stream()).toList();
    /** What the materials of a beast make: more defence, a skill on each piece, and a bonus for those who wear several. */
    public static final List<DeferredItem<Item>> CORVALITH_ARMOUR =
            set("corvalith", 2, Map.of(Element.FIRE, -1, Element.WATER, 1, Element.THUNDER, -3, Element.ICE, 1, Element.VOID, 3)).defence(9, 13, 8, 10, 8)
            .skill(Piece.HELMET, Wyverncraft.id("weak_point"), 1).skill(Piece.CHESTPLATE, Wyverncraft.id("stamina_regeneration"), 1)
            .skill(Piece.BELT, Wyverncraft.id("constitution"), 1).skill(Piece.LEGGINGS, Wyverncraft.id("evasion"), 1)
            .skill(Piece.BOOTS, Wyverncraft.id("longer_roll"), 1).register().all();
    /** For those who keep striking although they are hurt. */
    public static final List<DeferredItem<Item>> BLOODCLAW_ARMOUR =
            set("bloodclaw", 3, Map.of(Element.FIRE, 3, Element.WATER, -1, Element.ICE, -3, Element.VOID, 1)).defence(10, 14, 9, 11, 9)
            .skill(Piece.HELMET, Wyverncraft.id("chain"), 1).skill(Piece.CHESTPLATE, Wyverncraft.id("grudge"), 1)
            .skill(Piece.BELT, Wyverncraft.id("constitution"), 1).skill(Piece.LEGGINGS, Wyverncraft.id("evasion"), 1)
            .skill(Piece.BOOTS, Wyverncraft.id("payback"), 1).register().all();
    /** For those who do not stop striking: the lightning builds up. */
    public static final List<DeferredItem<Item>> GALEVOLT_ARMOUR =
            set("galevolt", 4, Map.of(Element.FIRE, 1, Element.WATER, -2, Element.THUNDER, 4, Element.ICE, -3)).defence(11, 15, 10, 12, 10)
            .skill(Piece.HELMET, Wyverncraft.id("weak_point"), 1).skill(Piece.CHESTPLATE, Wyverncraft.id("chain"), 1)
            .skill(Piece.BELT, Wyverncraft.id("stamina_regeneration"), 1).skill(Piece.LEGGINGS, Wyverncraft.id("evasion"), 1)
            .skill(Piece.BOOTS, Wyverncraft.id("longer_roll"), 1).register().all();
    public static final List<DeferredItem<Item>> ARMOUR = Stream.of(WAYFARER.all(), List.of(WAYFARER_GLOVES), TRADE_ARMOUR, CORVALITH_ARMOUR, BLOODCLAW_ARMOUR, GALEVOLT_ARMOUR)
            .flatMap(List::stream).toList();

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

    /** What all our sets have in common. */
    private static ArmourSetBuilder set(String name, int rarity, Map<Element, Integer> resistances) {
        return new ArmourSetBuilder(ITEMS, name).rarity(rarity).resistances(resistances).sockets(1, 2, 1, 1, 1).reinforcement(1, 10, 30, 60);
    }
}

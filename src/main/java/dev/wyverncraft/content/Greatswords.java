package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.damage.GreatswordItem;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Our greatswords, and what they are worth. */
public final class Greatswords {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    /** Edge of the weapons that give up some strength for an element. */
    private static final Edge ELEMENTAL_EDGE = new Edge(List.of(30, 30, 40, 40, 20));
    /** What a skill can reveal of them, see {@link Weapons#HIDDEN_EDGE}. */
    private static final List<Integer> ELEMENTAL_HIDDEN_EDGE = List.of(0, 0, 0, 0, 20, 30), HUNTERS_HIDDEN_EDGE = List.of(0, 0, 0, 20, 30);
    private static final List<Socket> SMALL_SOCKETS = List.of(new Socket(SkillFamily.WEAPON, 1), new Socket(SkillFamily.WEAPON, 1)),
            LARGE_SOCKETS = List.of(new Socket(SkillFamily.WEAPON, 2), new Socket(SkillFamily.WEAPON, 1));

    public static final DeferredItem<Item> HUNTERS_GREATSWORD = greatsword("hunters_greatsword", 1, Weapons.ORDINARY, Edge.ORDINARY, HUNTERS_HIDDEN_EDGE,
            Map.of(OwnSkills.ATTACK, 1), SMALL_SOCKETS);
    public static final DeferredItem<Item> EMBER_GREATSWORD = greatsword("ember_greatsword", Element.FIRE);
    public static final DeferredItem<Item> TIDE_GREATSWORD = greatsword("tide_greatsword", Element.WATER);
    public static final DeferredItem<Item> STORM_GREATSWORD = greatsword("storm_greatsword", Element.THUNDER);
    public static final DeferredItem<Item> FROST_GREATSWORD = greatsword("frost_greatsword", Element.ICE);
    public static final DeferredItem<Item> VOID_GREATSWORD = greatsword("void_greatsword", Element.VOID);
    public static final DeferredItem<Item> KEEN_GREATSWORD = greatsword("keen_greatsword", 2,
            new WeaponStats(90, PhysicalType.SEVERING, Optional.empty(), 40), new Edge(List.of(20, 20, 30, 30, 30, 30)),
            List.of(), Map.of(OwnSkills.ATTACK, 1, OwnSkills.LASTING_EDGE, 1), LARGE_SOCKETS);
    public static final List<DeferredItem<Item>> GREATSWORDS = List.of(HUNTERS_GREATSWORD, EMBER_GREATSWORD, TIDE_GREATSWORD,
            STORM_GREATSWORD, FROST_GREATSWORD, VOID_GREATSWORD, KEEN_GREATSWORD);

    private Greatswords() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(Greatswords::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            GREATSWORDS.forEach(event::accept);
        }
    }

    private static DeferredItem<Item> greatsword(String name, Element element) {
        return greatsword(name, 2, new WeaponStats(90, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(element, 300)), 0), ELEMENTAL_EDGE,
                ELEMENTAL_HIDDEN_EDGE, Map.of(OwnSkills.ATTACK, 1), LARGE_SOCKETS);
    }

    private static DeferredItem<Item> greatsword(String name, int rarity, WeaponStats stats, Edge edge, List<Integer> hiddenEdge, Map<String, Integer> skills,
                                                 List<Socket> sockets) {
        var gives = new ArmourPiece(0, Map.of(), skills, Optional.empty(), List.of(), sockets);
        return ITEMS.registerItem(name, properties -> new GreatswordItem(properties.stacksTo(1)
                .component(Weapons.STATS, stats).component(Weapons.EDGE, edge).component(Weapons.HIDDEN_EDGE, hiddenEdge)
                .component(Armour.PIECE, gives).component(Armour.RARITY, rarity)));
    }
}

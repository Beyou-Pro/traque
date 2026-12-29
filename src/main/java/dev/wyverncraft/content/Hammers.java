package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.HunterTabs;
import dev.wyverncraft.api.Noise;
import dev.wyverncraft.api.WeaponBuilder;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.combat.rules.HammerMoves;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Set;

/** The family of the hammers, ours, and what they are worth. What they can do is in {@link HammerMoves}. */
public final class Hammers {
    private static final DeferredRegister<WeaponFamily> FAMILIES = DeferredRegister.create(WeaponFamilies.KEY, Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    /** What sounds, and shakes, more than the rest. */
    public static final Set<String> HEAVY = Set.of("upswing", "big_bang_finisher", "charged_upswing", "charged_brutal_upswing", "charged_big_bang",
            "charged_brutal_big_bang", "spinning_strong_upswing", "jumping_charge_3", "focus_turn_2", "focus_finish");

    /** Anything in the tag {@code wyverncraft:hammers} is one, whoever made it. */
    public static final DeferredHolder<WeaponFamily, WeaponFamily> FAMILY = FAMILIES.register("hammer", Hammers::family);

    public static final DeferredItem<Item> HUNTERS_HAMMER = new WeaponBuilder(100).type(PhysicalType.CRUSHING).hiddenEdge(0, 0, 0, 20, 30)
            .skill(OwnSkills.ATTACK, 1).sockets(1, 1).register(ITEMS, "hunters_hammer");
    // Worth the great sword of the same name.
    public static final DeferredItem<Item> EMBER_HAMMER = elemental("ember_hammer", Element.FIRE);
    public static final DeferredItem<Item> TIDE_HAMMER = elemental("tide_hammer", Element.WATER);
    public static final DeferredItem<Item> STORM_HAMMER = elemental("storm_hammer", Element.THUNDER);
    public static final DeferredItem<Item> FROST_HAMMER = elemental("frost_hammer", Element.ICE);
    public static final DeferredItem<Item> VOID_HAMMER = elemental("void_hammer", Element.VOID);
    public static final DeferredItem<Item> KEEN_HAMMER = new WeaponBuilder(90).type(PhysicalType.CRUSHING).affinity(40).edge(20, 20, 30, 30, 30, 30)
            .skill(OwnSkills.ATTACK, 1).skill(OwnSkills.LASTING_EDGE, 1).sockets(2, 1).rarity(2).register(ITEMS, "keen_hammer");
    public static final DeferredItem<Item> BLOODCLAW_HAMMER = new WeaponBuilder(100).type(PhysicalType.CRUSHING).affinity(15).edge(20, 30, 40, 30, 20)
            .hiddenEdge(0, 0, 0, 20, 30).skill(OwnSkills.ATTACK, 1).skill(OwnSkills.MASTERS_BLOW, 1).sockets(2, 1).rarity(3).register(ITEMS, "bloodclaw_hammer");
    public static final DeferredItem<Item> GALEVOLT_HAMMER = new WeaponBuilder(100).type(PhysicalType.CRUSHING).element(Element.THUNDER, 350)
            .edge(20, 30, 40, 40, 20).hiddenEdge(0, 0, 0, 0, 20, 30).skill(OwnSkills.ATTACK, 1).skill(OwnSkills.ELEMENTAL_CRITICAL, 1).sockets(2, 1).rarity(4)
            .register(ITEMS, "galevolt_hammer");
    public static final List<DeferredItem<Item>> HAMMERS = List.of(HUNTERS_HAMMER, EMBER_HAMMER, TIDE_HAMMER, STORM_HAMMER, FROST_HAMMER, VOID_HAMMER,
            KEEN_HAMMER, BLOODCLAW_HAMMER, GALEVOLT_HAMMER);

    private Hammers() {}

    public static void register(IEventBus modBus) {
        FAMILIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(Hammers::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == HunterTabs.WEAPONS) {
            HAMMERS.forEach(event::accept);
        }
    }

    /** Gives up some strength for an element, and for a sharper edge. */
    private static DeferredItem<Item> elemental(String name, Element element) {
        return new WeaponBuilder(90).type(PhysicalType.CRUSHING).element(element, 300).edge(30, 30, 40, 40, 20).hiddenEdge(0, 0, 0, 0, 20, 30)
                .skill(OwnSkills.ATTACK, 1).sockets(2, 1).rarity(2).register(ITEMS, name);
    }

    private static WeaponFamily family() {
        var family = new WeaponFamily(HammerMoves.MOVES, TagKey.create(Registries.ITEM, Wyverncraft.id("hammers")));
        for (String attack : HammerMoves.MOVES.attacks()) {
            if (HEAVY.contains(attack)) {
                family.swing(attack, Noise.of(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.5f), Noise.of(SoundEvents.MACE_SMASH_AIR, 0.6f, 0.7f))
                        .impact(attack, Noise.of(SoundEvents.MACE_SMASH_GROUND, 1, 0.7f), Noise.of(SoundEvents.PLAYER_ATTACK_CRIT, 0.7f, 0.6f));
            } else {
                family.swing(attack, Noise.of(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.65f))
                        .impact(attack, Noise.of(SoundEvents.MACE_SMASH_GROUND, 0.6f, 1), Noise.of(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.6f, 0.7f));
            }
        }
        return family;
    }
}

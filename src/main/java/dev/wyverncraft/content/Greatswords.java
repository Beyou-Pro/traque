package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.Noise;
import dev.wyverncraft.api.WeaponBuilder;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.combat.rules.GreatswordMoves;
import dev.wyverncraft.damage.rules.Element;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** The family of the greatswords, ours, and what they are worth. What they can do is in {@link GreatswordMoves}. */
public final class Greatswords {
    private static final DeferredRegister<WeaponFamily> FAMILIES = DeferredRegister.create(WeaponFamilies.KEY, Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    /** Anything in the tag {@code wyverncraft:greatswords} is one, whoever made it. */
    public static final DeferredHolder<WeaponFamily, WeaponFamily> FAMILY = FAMILIES.register("greatsword",
            () -> new WeaponFamily(GreatswordMoves.MOVES, TagKey.create(Registries.ITEM, Wyverncraft.id("greatswords")))
                    .swing("cleave", flap(1.5f))
                    .swing("heavy_cleave", flap(1.35f))
                    .swing("mountainfall", flap(1.2f), Noise.of(SoundEvents.MACE_SMASH_AIR, 0.6f, 0.7f))
                    .impact("mountainfall", Noise.of(SoundEvents.PLAYER_ATTACK_CRIT, 0.7f, 0.9f).perCharge(0.1f, -0.12f),
                            Noise.of(SoundEvents.MACE_SMASH_GROUND, 0.5f, 0.8f).perCharge(0.15f, 0))
                    .swing("bound", Noise.of(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.5f))
                    .swing("upswing", Noise.of(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.1f).perCharge(0, -0.1f))
                    .swing("tackle", Noise.of(SoundEvents.ARMOR_EQUIP_IRON, 0.9f, 0.7f))
                    .swing("late_tackle", Noise.of(SoundEvents.ARMOR_EQUIP_IRON, 0.9f, 0.7f))
                    .swing("focus_strike", flap(1))
                    .impact("focus_strike", Noise.of(SoundEvents.PLAYER_ATTACK_CRIT, 0.6f, 0.7f))
                    .swing("focus_finish", flap(1.2f), Noise.of(SoundEvents.MACE_SMASH_AIR, 0.8f, 0.6f))
                    .impact("focus_finish", Noise.of(SoundEvents.PLAYER_ATTACK_CRIT, 0.9f, 0.6f), Noise.of(SoundEvents.MACE_SMASH_GROUND, 0.7f, 0.7f))
                    .swing("kick", Noise.of(SoundEvents.PLAYER_ATTACK_WEAK, 0.8f, 0.8f))
                    .impact("kick", Noise.of(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.1f)));

    public static final DeferredItem<Item> HUNTERS_GREATSWORD = new WeaponBuilder(100).hiddenEdge(0, 0, 0, 20, 30)
            .skill(OwnSkills.ATTACK, 1).sockets(1, 1).register(ITEMS, "hunters_greatsword");
    public static final DeferredItem<Item> EMBER_GREATSWORD = elemental("ember_greatsword", Element.FIRE);
    public static final DeferredItem<Item> TIDE_GREATSWORD = elemental("tide_greatsword", Element.WATER);
    public static final DeferredItem<Item> STORM_GREATSWORD = elemental("storm_greatsword", Element.THUNDER);
    public static final DeferredItem<Item> FROST_GREATSWORD = elemental("frost_greatsword", Element.ICE);
    public static final DeferredItem<Item> VOID_GREATSWORD = elemental("void_greatsword", Element.VOID);
    public static final DeferredItem<Item> KEEN_GREATSWORD = new WeaponBuilder(90).affinity(40).edge(20, 20, 30, 30, 30, 30)
            .skill(OwnSkills.ATTACK, 1).skill(OwnSkills.LASTING_EDGE, 1).sockets(2, 1).rarity(2).register(ITEMS, "keen_greatsword");
    /** Made from the beast: heavier, without an element, and its edge does not last. */
    public static final DeferredItem<Item> BLOODCLAW_GREATSWORD = new WeaponBuilder(100).affinity(15).edge(20, 30, 40, 30, 20).hiddenEdge(0, 0, 0, 20, 30)
            .skill(OwnSkills.ATTACK, 1).skill(OwnSkills.MASTERS_BLOW, 1).sockets(2, 1).rarity(3).register(ITEMS, "bloodclaw_greatsword");
    /** Made from the wyvern: as heavy, full of its lightning. */
    public static final DeferredItem<Item> GALEVOLT_GREATSWORD = new WeaponBuilder(100).element(Element.THUNDER, 350).edge(20, 30, 40, 40, 20).hiddenEdge(0, 0, 0, 0, 20, 30)
            .skill(OwnSkills.ATTACK, 1).skill(OwnSkills.ELEMENTAL_CRITICAL, 1).sockets(2, 1).rarity(4).register(ITEMS, "galevolt_greatsword");
    public static final List<DeferredItem<Item>> GREATSWORDS = List.of(HUNTERS_GREATSWORD, EMBER_GREATSWORD, TIDE_GREATSWORD,
            STORM_GREATSWORD, FROST_GREATSWORD, VOID_GREATSWORD, KEEN_GREATSWORD, BLOODCLAW_GREATSWORD, GALEVOLT_GREATSWORD);

    private Greatswords() {}

    public static void register(IEventBus modBus) {
        FAMILIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(Greatswords::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            GREATSWORDS.forEach(event::accept);
        }
    }

    /** Gives up some strength for an element, and for a sharper edge. */
    private static DeferredItem<Item> elemental(String name, Element element) {
        return new WeaponBuilder(90).element(element, 300).edge(30, 30, 40, 40, 20).hiddenEdge(0, 0, 0, 0, 20, 30)
                .skill(OwnSkills.ATTACK, 1).sockets(2, 1).rarity(2).register(ITEMS, name);
    }

    /** Deeper and deeper with the charge. */
    private static Noise flap(float pitch) {
        return Noise.of(SoundEvents.ENDER_DRAGON_FLAP, 0.4f, pitch).perCharge(0, -0.15f);
    }
}

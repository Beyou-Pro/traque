package com.example.huntaddon;

import dev.wyverncraft.api.Noise;
import dev.wyverncraft.api.WeaponBuilder;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.combat.rules.Attack;
import dev.wyverncraft.combat.rules.BladePath;
import dev.wyverncraft.combat.rules.Hold;
import dev.wyverncraft.combat.rules.Move;
import dev.wyverncraft.combat.rules.Moveset;
import dev.wyverncraft.damage.rules.PhysicalType;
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

import static dev.wyverncraft.combat.rules.CombatAction.PRIMARY;
import static dev.wyverncraft.combat.rules.CombatAction.SECONDARY;

/** One more greatsword, and a family of our own: the mauls, that crush, never guard, and charge under the right button. */
public final class ExampleWeapons {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HuntAddon.ID);
    private static final DeferredRegister<WeaponFamily> FAMILIES = DeferredRegister.create(WeaponFamilies.KEY, HuntAddon.ID);

    /** Ticks: how long, hurts from, to, can be followed from. Then the way of the head, and its strength at each level of the charge. */
    private static final Moveset MAUL_MOVES = Moveset.builder()
            .attack("swing", Attack.blade(new Move(20, 4, 8, 12), BladePath.level(70), 18).push(0.4))
            .attack("slam", Attack.blade(new Move(30, 7, 10, 20), BladePath.falling(), 30))
            .start(PRIMARY, "swing").after("swing", PRIMARY, "slam")
            .charge("wind_up", SECONDARY, new Hold(15, 2, 10, 60), "crush")
            .attack("crush", Attack.blade(new Move(48, 17, 20, 34), BladePath.falling(), 40, 75, 120).advance(9, 14, 0.2))
            .start(SECONDARY, "wind_up")
            .build();

    /** Its weapons are in data/huntaddon/tags/item/mauls.json, its look in {@link com.example.huntaddon.client.ExampleLooks}. */
    public static final DeferredHolder<WeaponFamily, WeaponFamily> MAUL = FAMILIES.register("maul",
            () -> new WeaponFamily(MAUL_MOVES, TagKey.create(Registries.ITEM, HuntAddon.id("mauls")))
                    .impact("crush", Noise.of(SoundEvents.MACE_SMASH_GROUND, 0.6f, 0.7f).perCharge(0.2f, 0)));

    public static final DeferredItem<Item> QUARRY_MAUL = new WeaponBuilder(120).type(PhysicalType.CRUSHING).sockets(1).register(ITEMS, "quarry_maul");

    /** A greatsword because data/wyverncraft/tags/item/greatswords.json says so. */
    public static final DeferredItem<Item> QUARRY_GREATSWORD = new WeaponBuilder(110).affinity(-10).edge(20, 60, 50).hiddenEdge(0, 0, 0, 20)
            .guard(30, 60).skill("wyverncraft:guard", 1).sockets(2, 1).rarity(2).register(ITEMS, "quarry_greatsword");

    private ExampleWeapons() {}

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        FAMILIES.register(modBus);
        modBus.addListener(ExampleWeapons::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(QUARRY_MAUL);
            event.accept(QUARRY_GREATSWORD);
        }
    }
}

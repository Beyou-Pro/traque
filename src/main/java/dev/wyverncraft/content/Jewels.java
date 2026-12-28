package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.HunterItems;
import dev.wyverncraft.armour.rules.SkillFamily;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/**
 * The jewels. Those of tier I give one level. Those of tier II give one level of a skill that needs a larger socket, or two of one that
 * already has a small jewel. What the skills do is in {@code data/wyverncraft/wyverncraft/skill}.
 */
public final class Jewels {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    private static final List<String> WEAPON = List.of("riposte", "fire_attack", "water_attack", "thunder_attack", "ice_attack", "void_attack",
            "elemental_critical", "quick_sharpening", "lasting_polish", "stubborn_blade", "guard", "heavy_guard");
    private static final List<String> LARGE_WEAPON = List.of("attack", "masters_blow", "swift_draw", "concentration", "longer_edge");
    private static final List<String> ARMOUR = List.of("defence", "fire_resistance", "water_resistance", "thunder_resistance", "ice_resistance",
            "void_resistance", "recovery", "red_recovery", "poison_resistance", "firm_footing", "steel_shoulder", "quick_rise", "quick_sheathe",
            "longer_roll", "hunger_resistance", "hearty_appetite", "leftovers", "long_potion", "part_breaker");
    private static final List<String> LARGE_ARMOUR = List.of("weak_point", "full_health", "last_breath", "quiet_strength", "chain", "grudge",
            "payback", "lucky_star", "evasion");

    public static final List<DeferredItem<Item>> JEWELS = all();

    private Jewels() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(Jewels::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            JEWELS.forEach(event::accept);
        }
    }

    private static List<DeferredItem<Item>> all() {
        List<DeferredItem<Item>> all = new ArrayList<>();
        all.add(jewel("keen_eye_jewel", SkillFamily.WEAPON, 1, "keen_eye", 1));
        all.add(jewel("lasting_edge_jewel", SkillFamily.WEAPON, 1, "lasting_edge", 1));
        WEAPON.forEach(skill -> all.add(jewel(skill + "_jewel", SkillFamily.WEAPON, 1, skill, 1)));
        LARGE_WEAPON.forEach(skill -> all.add(jewel(skill + "_jewel", SkillFamily.WEAPON, 2, skill, 1)));
        List.of("keen_eye", "guard").forEach(skill -> all.add(jewel(skill + "_jewel_ii", SkillFamily.WEAPON, 2, skill, 2)));
        all.add(jewel("constitution_jewel", SkillFamily.ARMOUR, 1, "constitution", 1));
        all.add(jewel("stamina_jewel", SkillFamily.ARMOUR, 1, "stamina_regeneration", 1));
        ARMOUR.forEach(skill -> all.add(jewel(skill + "_jewel", SkillFamily.ARMOUR, 1, skill, 1)));
        LARGE_ARMOUR.forEach(skill -> all.add(jewel(skill + "_jewel", SkillFamily.ARMOUR, 2, skill, 1)));
        List.of("constitution", "defence").forEach(skill -> all.add(jewel(skill + "_jewel_ii", SkillFamily.ARMOUR, 2, skill, 2)));
        return List.copyOf(all);
    }

    private static DeferredItem<Item> jewel(String name, SkillFamily kind, int tier, String skill, int levels) {
        return HunterItems.jewel(ITEMS, name, kind, tier, Wyverncraft.id(skill), levels);
    }
}

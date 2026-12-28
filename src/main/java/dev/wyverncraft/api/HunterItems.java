package dev.wyverncraft.api;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.SkillFamily;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;
import java.util.Optional;

/** The small equipment, one line for each. What is eaten or drunk is a {@link dev.wyverncraft.vitals.SupplyItem}. */
public final class HunterItems {
    private HunterItems() {}

    /**
     * It also has to be in {@code data/wyverncraft/tags/item/talismans.json}, or no slot takes it.
     *
     * @param rarity from 1 to 12
     * @param skill  of a weapon or of armour, a talisman gives both
     */
    public static DeferredItem<Item> talisman(DeferredRegister.Items items, String name, int rarity, ResourceLocation skill, int levels) {
        var worth = new ArmourPiece(0, Map.of(), Map.of(skill.toString(), levels), Optional.empty());
        return items.registerItem(name, properties -> new Item(properties.stacksTo(1).component(Armour.PIECE, worth).component(Armour.RARITY, rarity)));
    }

    /**
     * @param kind that of its skill. It goes in the sockets of the same kind.
     * @param tier from 1 to 3, that of the smallest socket that takes it
     */
    public static DeferredItem<Item> jewel(DeferredRegister.Items items, String name, SkillFamily kind, int tier, ResourceLocation skill, int levels) {
        var worth = new Jewel(kind, tier, Map.of(skill.toString(), levels));
        return items.registerItem(name, properties -> new Item(properties.component(Armour.JEWEL, worth)));
    }
}

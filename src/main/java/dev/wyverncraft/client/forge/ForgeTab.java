package dev.wyverncraft.client.forge;

import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.content.Jewels;
import dev.wyverncraft.content.Talismans;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.rules.ForgeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** What the catalogue can be open at, in this order: the recipes of one category, or the items of the player that have sockets. */
enum ForgeTab {
    WEAPONS(ForgeCategory.WEAPONS, false, Greatswords.HUNTERS_GREATSWORD),
    ARMOUR(ForgeCategory.ARMOUR, true, HunterArmour.WAYFARER_CHESTPLATE),
    TALISMANS(ForgeCategory.TALISMANS, false, Talismans.HUNTERS_TALISMAN),
    JEWELS(ForgeCategory.JEWELS, false, Jewels.JEWELS.getFirst()),
    UPGRADES(ForgeCategory.UPGRADES, true, Items.ANVIL),
    SOCKETS(null, false, Items.AMETHYST_CLUSTER);

    @Nullable
    final ForgeCategory category;
    /** Whether it shows sets side by side instead of a list of names. */
    final boolean isGrid;
    private final ItemLike icon;

    ForgeTab(@Nullable ForgeCategory category, boolean isGrid, ItemLike icon) {
        this.category = category;
        this.isGrid = isGrid;
        this.icon = icon;
    }

    static ForgeTab of(ForgeCategory category) {
        return Arrays.stream(values()).filter(tab -> tab.category == category).findFirst().orElseThrow();
    }

    Component title() {
        return Component.translatable("forge.wyverncraft.tab." + Names.of(this));
    }

    ItemStack icon() {
        return new ItemStack(icon);
    }
}

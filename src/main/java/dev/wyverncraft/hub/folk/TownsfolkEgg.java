package dev.wyverncraft.hub.folk;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

import java.util.stream.Stream;

/** An egg for one role. Made with {@link TownRole#egg}. */
final class TownsfolkEgg extends DeferredSpawnEggItem {
    final ResourceLocation role;

    TownsfolkEgg(ResourceLocation role, int shell, int spots, Properties properties) {
        super(Folk.TOWNSFOLK, shell, spots, properties.component(DataComponents.ENTITY_DATA, CustomData.of(entity(role))));
        this.role = role;
    }

    private static CompoundTag entity(ResourceLocation role) {
        var tag = new CompoundTag();
        tag.putString("id", Folk.TOWNSFOLK.getId().toString());
        tag.putString(Townsfolk.ROLE_TAG, role.toString());
        return tag;
    }

    /** From every mod, ours first. */
    static Stream<TownsfolkEgg> all() {
        return BuiltInRegistries.ITEM.stream().filter(TownsfolkEgg.class::isInstance).map(TownsfolkEgg.class::cast);
    }
}

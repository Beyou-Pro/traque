package dev.wyverncraft.client.bestiary;

import dev.wyverncraft.bestiary.BestiaryChanged;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.Set;

/** The bestiary of this player as the server last told it. */
public final class ClientBestiary {
    private static Set<ResourceLocation> known = Set.of();

    private ClientBestiary() {}

    public static void follow(BestiaryChanged message) {
        known = Set.copyOf(message.known());
    }

    static boolean knows(EntityType<?> species) {
        return known.contains(BuiltInRegistries.ENTITY_TYPE.getKey(species));
    }
}

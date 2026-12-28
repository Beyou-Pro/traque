package dev.wyverncraft.client.bestiary;

import dev.wyverncraft.bestiary.BeastPage;
import dev.wyverncraft.bestiary.BestiaryChanged;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The bestiary of this player as the server last told it. */
public final class ClientBestiary {
    private static Map<ResourceLocation, BeastPage> known = Map.of();

    private ClientBestiary() {}

    public static void follow(BestiaryChanged message) {
        known = message.known().stream().collect(Collectors.toUnmodifiableMap(BeastPage::species, Function.identity()));
    }

    static boolean knows(EntityType<?> species) {
        return page(species) != null;
    }

    /** Null for a species that was never observed. */
    @Nullable
    static BeastPage page(EntityType<?> species) {
        return known.get(BuiltInRegistries.ENTITY_TYPE.getKey(species));
    }
}

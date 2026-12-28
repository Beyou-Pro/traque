package dev.wyverncraft.hub.folk;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.AddonApi;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What somebody of the hub does there. Any mod can register one, with {@code DeferredRegister.create(TownRole.REGISTRY, "mymod")}. The role
 * {@code mymod:healer} is called {@code role.mymod.healer} in the language files, and wears the skin
 * {@code assets/mymod/textures/entity/townsfolk/healer.png}, 64 by 64 like that of a player.
 *
 * @param service what a right click does
 */
@AddonApi
public record TownRole(Service service) {
    public static final ResourceKey<Registry<TownRole>> REGISTRY = ResourceKey.createRegistryKey(Wyverncraft.id("town_role"));

    /** Called on the server. */
    @FunctionalInterface
    public interface Service {
        void serve(ServerPlayer hunter, Townsfolk one);
    }

    /** Buys and sells what the files of the shop say for this role, see {@link Shop}. */
    public static TownRole trader() {
        return new TownRole(ShopMenu::open);
    }

    /** An egg that puts somebody with this role in the world: {@code <role>_spawn_egg}. It goes in the creative tab of the eggs by itself. */
    public static DeferredItem<Item> egg(DeferredRegister.Items items, DeferredHolder<TownRole, ?> role, int shell, int spots) {
        return items.registerItem(role.getId().getPath() + "_spawn_egg", properties -> new TownsfolkEgg(role.getId(), shell, spots, properties));
    }
}

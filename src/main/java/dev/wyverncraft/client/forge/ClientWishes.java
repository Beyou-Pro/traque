package dev.wyverncraft.client.forge;

import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.WishRequest;
import dev.wyverncraft.forge.WishlistChanged;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Objects;

/** The wishlist as the server last told it. */
public final class ClientWishes {
    private static List<ResourceLocation> wishes = List.of();

    private ClientWishes() {}

    public static void follow(WishlistChanged message) {
        wishes = message.recipes();
    }

    static boolean has(ResourceLocation recipe) {
        return wishes.contains(recipe);
    }

    static void ask(ResourceLocation recipe, boolean wanted) {
        PacketDistributor.sendToServer(new WishRequest(recipe, wanted));
    }

    static List<RecipeHolder<ForgeRecipe>> recipes() {
        return wishes.stream().map(ForgeCatalogue::recipe).filter(Objects::nonNull).toList();
    }
}

package dev.wyverncraft.forge;

import com.mojang.serialization.Codec;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The recipes of the forge that a player wants to remember. The server keeps them, the client gets a copy to show anywhere. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Wishlist {
    /** Up to 0.20.0 a player followed a single recipe, written alone. */
    private static final Codec<List<ResourceLocation>> CODEC = Codec.withAlternative(ResourceLocation.CODEC.listOf(), ResourceLocation.CODEC, List::of);

    private Wishlist() {}

    static AttachmentType<List<ResourceLocation>> type() {
        return AttachmentType.<List<ResourceLocation>>builder(() -> List.of()).serialize(CODEC, wishes -> !wishes.isEmpty()).copyOnDeath().build();
    }

    public static List<ResourceLocation> of(ServerPlayer player) {
        return player.getData(Forge.WISHES);
    }

    /** Only for a recipe that exists, so the list never holds more than there is to make. */
    public static void answer(ServerPlayer player, WishRequest request) {
        if (!request.wanted() || Forge.recipe(player.serverLevel().getRecipeManager(), request.recipe()) != null) {
            wish(player, request.recipe(), request.wanted());
        }
        // Even when nothing changed: the client had another idea of it.
        tell(player);
    }

    /** What was wished for has just been made. */
    static void fulfil(ServerPlayer player, ResourceLocation recipe) {
        if (of(player).contains(recipe)) {
            wish(player, recipe, false);
            tell(player);
        }
    }

    private static void wish(ServerPlayer player, ResourceLocation recipe, boolean wanted) {
        List<ResourceLocation> wishes = new ArrayList<>(of(player));
        if (!wanted) {
            wishes.remove(recipe);
        } else if (!wishes.contains(recipe)) {
            wishes.add(recipe);
        }
        player.setData(Forge.WISHES, List.copyOf(wishes));
    }

    /** When a player joins, and when the data packs are read again: what they took away is forgotten. */
    @SubscribeEvent
    static void onRecipesSent(OnDatapackSyncEvent event) {
        event.getRelevantPlayers().forEach(player -> {
            var recipes = player.serverLevel().getRecipeManager();
            player.setData(Forge.WISHES, of(player).stream().filter(id -> Forge.recipe(recipes, id) != null).toList());
            tell(player);
        });
    }

    private static void tell(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new WishlistChanged(of(player)));
    }
}

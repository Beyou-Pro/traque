package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Server to client: the recipes this player wishes for, the oldest wish first. */
public record WishlistChanged(List<ResourceLocation> recipes) implements CustomPacketPayload {
    public static final Type<WishlistChanged> TYPE = new Type<>(Wyverncraft.id("wishlist_changed"));
    public static final StreamCodec<ByteBuf, WishlistChanged> CODEC = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(WishlistChanged::new, WishlistChanged::recipes);

    @Override
    public Type<WishlistChanged> type() {
        return TYPE;
    }
}

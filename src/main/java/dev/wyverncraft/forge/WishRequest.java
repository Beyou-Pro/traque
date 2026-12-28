package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: put this recipe in the wishlist, or take it out. */
public record WishRequest(ResourceLocation recipe, boolean wanted) implements CustomPacketPayload {
    public static final Type<WishRequest> TYPE = new Type<>(Wyverncraft.id("wish_request"));
    public static final StreamCodec<ByteBuf, WishRequest> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, WishRequest::recipe,
            ByteBufCodecs.BOOL, WishRequest::wanted, WishRequest::new);

    @Override
    public Type<WishRequest> type() {
        return TYPE;
    }
}

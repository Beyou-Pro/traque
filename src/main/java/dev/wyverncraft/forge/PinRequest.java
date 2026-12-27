package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Client to server: follow this recipe, or none. */
public record PinRequest(int menu, Optional<ResourceLocation> recipe) implements CustomPacketPayload {
    public static final Type<PinRequest> TYPE = new Type<>(Wyverncraft.id("pin_request"));
    public static final StreamCodec<ByteBuf, PinRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PinRequest::menu,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), PinRequest::recipe, PinRequest::new);

    @Override
    public Type<PinRequest> type() {
        return TYPE;
    }
}

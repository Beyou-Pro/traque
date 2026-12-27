package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: "I want to roll that way". Not trusted: the server checks the vector. */
public record RollRequest(float x, float z) implements CustomPacketPayload {
    public static final Type<RollRequest> TYPE = new Type<>(Wyverncraft.id("roll_request"));
    public static final StreamCodec<ByteBuf, RollRequest> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, RollRequest::x,
            ByteBufCodecs.FLOAT, RollRequest::z,
            RollRequest::new);

    @Override
    public Type<RollRequest> type() {
        return TYPE;
    }
}

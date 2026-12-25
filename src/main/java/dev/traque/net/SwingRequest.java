package dev.traque.net;

import dev.traque.Traque;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: "I want to swing". The server decides. */
public record SwingRequest() implements CustomPacketPayload {
    public static final Type<SwingRequest> TYPE = new Type<>(Traque.id("swing_request"));
    public static final StreamCodec<ByteBuf, SwingRequest> CODEC = StreamCodec.unit(new SwingRequest());

    @Override
    public Type<SwingRequest> type() {
        return TYPE;
    }
}

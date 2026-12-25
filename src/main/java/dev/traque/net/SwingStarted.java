package dev.traque.net;

import dev.traque.Traque;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to clients: this player's swing was accepted, show it. */
public record SwingStarted(int playerId) implements CustomPacketPayload {
    public static final Type<SwingStarted> TYPE = new Type<>(Traque.id("swing_started"));
    public static final StreamCodec<ByteBuf, SwingStarted> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SwingStarted::playerId, SwingStarted::new);

    @Override
    public Type<SwingStarted> type() {
        return TYPE;
    }
}

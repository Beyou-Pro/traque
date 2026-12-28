package dev.wyverncraft.hub.social;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: one press. It says nothing else, the server knows who wrestles whom and how many presses count. */
public record PullRequest() implements CustomPacketPayload {
    public static final Type<PullRequest> TYPE = new Type<>(Wyverncraft.id("arm_wrestling_pull"));
    public static final StreamCodec<ByteBuf, PullRequest> CODEC = StreamCodec.unit(new PullRequest());

    @Override
    public Type<PullRequest> type() {
        return TYPE;
    }
}

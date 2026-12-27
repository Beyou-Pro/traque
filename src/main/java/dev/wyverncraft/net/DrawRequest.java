package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: "I want to draw", or to sheathe when {@code draw} is false. The server decides. */
public record DrawRequest(boolean draw) implements CustomPacketPayload {
    public static final Type<DrawRequest> TYPE = new Type<>(Wyverncraft.id("draw_request"));
    public static final StreamCodec<ByteBuf, DrawRequest> CODEC =
            ByteBufCodecs.BOOL.map(DrawRequest::new, DrawRequest::draw);

    @Override
    public Type<DrawRequest> type() {
        return TYPE;
    }
}

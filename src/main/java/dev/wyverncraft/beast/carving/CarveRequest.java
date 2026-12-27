package dev.wyverncraft.beast.carving;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: I hold the key on this carcass, or I let it go. */
public record CarveRequest(int targetId, boolean held) implements CustomPacketPayload {
    public static final Type<CarveRequest> TYPE = new Type<>(Wyverncraft.id("carve"));
    public static final StreamCodec<ByteBuf, CarveRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CarveRequest::targetId,
            ByteBufCodecs.BOOL, CarveRequest::held, CarveRequest::new);

    @Override
    public Type<CarveRequest> type() {
        return TYPE;
    }
}

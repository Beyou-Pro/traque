package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to the attacker: your blade hit something, with this charge. */
public record Impact(int charge) implements CustomPacketPayload {
    public static final Type<Impact> TYPE = new Type<>(Wyverncraft.id("impact"));
    public static final StreamCodec<ByteBuf, Impact> CODEC =
            ByteBufCodecs.VAR_INT.map(Impact::new, Impact::charge);

    @Override
    public Type<Impact> type() {
        return TYPE;
    }
}

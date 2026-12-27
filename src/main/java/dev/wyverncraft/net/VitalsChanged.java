package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to one client: its own red health, and the time left to its meal. */
public record VitalsChanged(float red, int mealTicks) implements CustomPacketPayload {
    public static final Type<VitalsChanged> TYPE = new Type<>(Wyverncraft.id("vitals_changed"));
    public static final StreamCodec<ByteBuf, VitalsChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, VitalsChanged::red,
            ByteBufCodecs.VAR_INT, VitalsChanged::mealTicks,
            VitalsChanged::new);

    @Override
    public Type<VitalsChanged> type() {
        return TYPE;
    }
}

package dev.traque.dummy;

import dev.traque.Traque;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to nearby clients: this dummy just took that much damage. */
public record DamageShown(int dummyId, float damage) implements CustomPacketPayload {
    public static final Type<DamageShown> TYPE = new Type<>(Traque.id("damage_shown"));
    public static final StreamCodec<ByteBuf, DamageShown> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DamageShown::dummyId,
            ByteBufCodecs.FLOAT, DamageShown::damage,
            DamageShown::new);

    @Override
    public Type<DamageShown> type() {
        return TYPE;
    }
}

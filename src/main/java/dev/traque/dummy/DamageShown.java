package dev.traque.dummy;

import dev.traque.Traque;
import dev.traque.beast.rules.BodyPart;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;

/** Server to nearby clients: this dummy just took that much damage, on that part of its body. */
public record DamageShown(int dummyId, float damage, BodyPart part) implements CustomPacketPayload {
    public static final Type<DamageShown> TYPE = new Type<>(Traque.id("damage_shown"));
    private static final StreamCodec<ByteBuf, BodyPart> PART = ByteBufCodecs.idMapper(
            ByIdMap.continuous(BodyPart::ordinal, BodyPart.values(), ByIdMap.OutOfBoundsStrategy.ZERO), BodyPart::ordinal);
    public static final StreamCodec<ByteBuf, DamageShown> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DamageShown::dummyId,
            ByteBufCodecs.FLOAT, DamageShown::damage,
            PART, DamageShown::part,
            DamageShown::new);

    @Override
    public Type<DamageShown> type() {
        return TYPE;
    }
}

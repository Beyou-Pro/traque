package dev.traque.dummy;

import dev.traque.Traque;
import dev.traque.beast.rules.BodyPart;
import dev.traque.damage.Names;
import dev.traque.damage.rules.PhysicalType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to nearby clients: this dummy just took that blow.
 *
 * @param zone   value of the physical zone that was hit
 * @param damage really dealt
 */
public record DamageShown(int dummyId, BodyPart part, PhysicalType physicalType, float zone, float damage) implements CustomPacketPayload {
    public static final Type<DamageShown> TYPE = new Type<>(Traque.id("damage_shown"));
    private static final StreamCodec<ByteBuf, BodyPart> PART = Names.streamCodec(BodyPart.values());
    private static final StreamCodec<ByteBuf, PhysicalType> PHYSICAL_TYPE = Names.streamCodec(PhysicalType.values());
    public static final StreamCodec<ByteBuf, DamageShown> CODEC = StreamCodec.ofMember(DamageShown::write, DamageShown::read);

    private void write(ByteBuf buffer) {
        VarInt.write(buffer, dummyId);
        PART.encode(buffer, part);
        PHYSICAL_TYPE.encode(buffer, physicalType);
        buffer.writeFloat(zone).writeFloat(damage);
    }

    private static DamageShown read(ByteBuf buffer) {
        int dummyId = VarInt.read(buffer);
        BodyPart part = PART.decode(buffer);
        PhysicalType type = PHYSICAL_TYPE.decode(buffer);
        float zone = buffer.readFloat(), damage = buffer.readFloat();
        return new DamageShown(dummyId, part, type, zone, damage);
    }

    @Override
    public Type<DamageShown> type() {
        return TYPE;
    }
}

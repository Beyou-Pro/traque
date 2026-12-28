package dev.wyverncraft.dummy;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

/**
 * Server to nearby clients: this dummy just took that blow.
 *
 * @param zone      value of the physical zone that was hit
 * @param physical  damage really dealt, like {@code elemental}
 * @param element   null without elemental damage
 */
public record DamageShown(int dummyId, BodyPart part, PhysicalType physicalType, float zone, float physical,
                          @Nullable Element element, float elemental, Critical critical) implements CustomPacketPayload {
    public static final Type<DamageShown> TYPE = new Type<>(Wyverncraft.id("damage_shown"));
    private static final StreamCodec<ByteBuf, BodyPart> PART = ByteBufCodecs.STRING_UTF8.map(BodyPart::new, BodyPart::name);
    private static final StreamCodec<ByteBuf, PhysicalType> PHYSICAL_TYPE = Names.streamCodec(PhysicalType.values());
    private static final StreamCodec<ByteBuf, Element> ELEMENT = Names.streamCodec(Element.values());
    private static final StreamCodec<ByteBuf, Critical> CRITICAL = Names.streamCodec(Critical.values());
    public static final StreamCodec<ByteBuf, DamageShown> CODEC = StreamCodec.ofMember(DamageShown::write, DamageShown::read);

    private void write(ByteBuf buffer) {
        VarInt.write(buffer, dummyId);
        PART.encode(buffer, part);
        PHYSICAL_TYPE.encode(buffer, physicalType);
        buffer.writeFloat(zone).writeFloat(physical);
        CRITICAL.encode(buffer, critical);
        buffer.writeBoolean(element != null);
        if (element != null) {
            ELEMENT.encode(buffer, element);
            buffer.writeFloat(elemental);
        }
    }

    private static DamageShown read(ByteBuf buffer) {
        int dummyId = VarInt.read(buffer);
        BodyPart part = PART.decode(buffer);
        PhysicalType type = PHYSICAL_TYPE.decode(buffer);
        float zone = buffer.readFloat(), physical = buffer.readFloat();
        Critical critical = CRITICAL.decode(buffer);
        Element element = buffer.readBoolean() ? ELEMENT.decode(buffer) : null;
        return new DamageShown(dummyId, part, type, zone, physical, element, element == null ? 0 : buffer.readFloat(), critical);
    }

    @Override
    public Type<DamageShown> type() {
        return TYPE;
    }
}

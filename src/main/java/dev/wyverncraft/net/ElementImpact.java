package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Element;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server to everyone near: a blade just did elemental damage there.
 *
 * @param strong whether the body hit there is sensitive to this element
 */
public record ElementImpact(Vec3 at, Element element, boolean strong) implements CustomPacketPayload {
    public static final Type<ElementImpact> TYPE = new Type<>(Wyverncraft.id("element_impact"));
    public static final StreamCodec<ByteBuf, ElementImpact> CODEC = StreamCodec.composite(
            ByteBufCodecs.VECTOR3F.map(Vec3::new, Vec3::toVector3f), ElementImpact::at,
            Names.streamCodec(Element.values()), ElementImpact::element,
            ByteBufCodecs.BOOL, ElementImpact::strong,
            ElementImpact::new);

    @Override
    public Type<ElementImpact> type() {
        return TYPE;
    }
}

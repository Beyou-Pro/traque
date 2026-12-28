package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server to client: a blow has just covered this straight ray, {@code radius} blocks around it. */
public record RayShown(Vec3 from, Vec3 to, float radius) implements CustomPacketPayload {
    public static final Type<RayShown> TYPE = new Type<>(Wyverncraft.id("ray_shown"));
    public static final StreamCodec<ByteBuf, RayShown> CODEC = StreamCodec.composite(
            SliceShown.PLACE, RayShown::from,
            SliceShown.PLACE, RayShown::to,
            ByteBufCodecs.FLOAT, RayShown::radius,
            RayShown::new);

    @Override
    public Type<RayShown> type() {
        return TYPE;
    }
}

package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client: a blow has just covered this slice of a disc.
 *
 * @param below how far it goes under {@code at}, {@code above} over it
 * @param yaw   of its middle, {@code half} of its angle on each side, in degrees
 */
public record SliceShown(Vec3 at, float reach, float above, float below, float yaw, float half) implements CustomPacketPayload {
    /** In doubles: far from the middle of the world a float is not precise enough. */
    static final StreamCodec<ByteBuf, Vec3> PLACE = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y,
            ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

    public static final Type<SliceShown> TYPE = new Type<>(Wyverncraft.id("slice_shown"));
    public static final StreamCodec<ByteBuf, SliceShown> CODEC = StreamCodec.composite(
            PLACE, SliceShown::at,
            ByteBufCodecs.FLOAT, SliceShown::reach,
            ByteBufCodecs.FLOAT, SliceShown::above,
            ByteBufCodecs.FLOAT, SliceShown::below,
            ByteBufCodecs.FLOAT, SliceShown::yaw,
            ByteBufCodecs.FLOAT, SliceShown::half,
            SliceShown::new);

    @Override
    public Type<SliceShown> type() {
        return TYPE;
    }
}

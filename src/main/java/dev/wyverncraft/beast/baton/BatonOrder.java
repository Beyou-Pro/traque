package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: what somebody asks of a beast with the baton. Not trusted, see {@link BeastBaton#answer}.
 *
 * @param move    its place among those of the species, or {@link #NONE}
 * @param held    it only does what it is told
 * @param repeats it does the last one again and again
 */
public record BatonOrder(int beast, int move, boolean held, boolean repeats) implements CustomPacketPayload {
    public static final int NONE = -1;
    public static final Type<BatonOrder> TYPE = new Type<>(Wyverncraft.id("baton_order"));
    public static final StreamCodec<ByteBuf, BatonOrder> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BatonOrder::beast,
            ByteBufCodecs.VAR_INT, BatonOrder::move,
            ByteBufCodecs.BOOL, BatonOrder::held,
            ByteBufCodecs.BOOL, BatonOrder::repeats,
            BatonOrder::new);

    @Override
    public Type<BatonOrder> type() {
        return TYPE;
    }
}

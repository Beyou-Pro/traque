package dev.wyverncraft.beast.carving;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to one player.
 *
 * @param left    how many carvings this player still has on this carcass
 * @param running whether one of them has just begun; otherwise it is over, or was interrupted
 */
public record CarvingChanged(int targetId, int left, boolean running) implements CustomPacketPayload {
    public static final Type<CarvingChanged> TYPE = new Type<>(Wyverncraft.id("carving_changed"));
    public static final StreamCodec<ByteBuf, CarvingChanged> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CarvingChanged::targetId,
            ByteBufCodecs.VAR_INT, CarvingChanged::left, ByteBufCodecs.BOOL, CarvingChanged::running, CarvingChanged::new);

    @Override
    public Type<CarvingChanged> type() {
        return TYPE;
    }
}

package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What somebody wants to see of all the beasts around. Client to server to choose it, see {@link BeastWatch}.
 *
 * @param reports the state of each beast, above it
 * @param blows   the ground that each attack covers
 */
public record Watched(boolean reports, boolean blows) implements CustomPacketPayload {
    public static final Watched NOTHING = new Watched(false, false);
    public static final Type<Watched> TYPE = new Type<>(Wyverncraft.id("watched"));
    public static final StreamCodec<ByteBuf, Watched> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, Watched::reports,
            ByteBufCodecs.BOOL, Watched::blows,
            Watched::new);

    @Override
    public Type<Watched> type() {
        return TYPE;
    }
}

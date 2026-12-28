package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: shows the menu of the baton for this beast, as it is directed now. */
public record BatonOpened(int beast, boolean held, boolean repeats, Watched watched) implements CustomPacketPayload {
    public static final Type<BatonOpened> TYPE = new Type<>(Wyverncraft.id("baton_opened"));
    public static final StreamCodec<ByteBuf, BatonOpened> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BatonOpened::beast,
            ByteBufCodecs.BOOL, BatonOpened::held,
            ByteBufCodecs.BOOL, BatonOpened::repeats,
            Watched.CODEC, BatonOpened::watched,
            BatonOpened::new);

    @Override
    public Type<BatonOpened> type() {
        return TYPE;
    }
}

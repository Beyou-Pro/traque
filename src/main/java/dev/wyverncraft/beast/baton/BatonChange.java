package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: breaks a part of a beast or changes its state, with the baton. Not trusted, see {@link BeastBaton#change}.
 *
 * @param part   whether {@code chosen} is a part, or else a condition
 * @param chosen its place among those of the beast
 */
public record BatonChange(int beast, boolean part, int chosen) implements CustomPacketPayload {
    public static final Type<BatonChange> TYPE = new Type<>(Wyverncraft.id("baton_change"));
    public static final StreamCodec<ByteBuf, BatonChange> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BatonChange::beast,
            ByteBufCodecs.BOOL, BatonChange::part,
            ByteBufCodecs.VAR_INT, BatonChange::chosen,
            BatonChange::new);

    @Override
    public Type<BatonChange> type() {
        return TYPE;
    }
}

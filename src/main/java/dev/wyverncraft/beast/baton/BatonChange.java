package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;

/**
 * Client to server: breaks or wounds a part of a beast, or changes its state, with the baton. Not trusted, see {@link BeastBaton#change}.
 *
 * @param chosen the place of the part, or of the condition, among those of the beast
 */
public record BatonChange(int beast, Kind kind, int chosen) implements CustomPacketPayload {
    public enum Kind { BREAK, WOUND, CONDITION }

    public static final Type<BatonChange> TYPE = new Type<>(Wyverncraft.id("baton_change"));
    public static final StreamCodec<ByteBuf, BatonChange> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BatonChange::beast,
            ByteBufCodecs.idMapper(ByIdMap.continuous(Kind::ordinal, Kind.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal), BatonChange::kind,
            ByteBufCodecs.VAR_INT, BatonChange::chosen,
            BatonChange::new);

    @Override
    public Type<BatonChange> type() {
        return TYPE;
    }
}

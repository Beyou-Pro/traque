package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to clients: this player rolls that way. For the player itself, it accepts the request. */
public record RollStarted(int playerId, float x, float z, CombatState state) implements CustomPacketPayload {
    public static final Type<RollStarted> TYPE = new Type<>(Wyverncraft.id("roll_started"));
    public static final StreamCodec<ByteBuf, RollStarted> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RollStarted::playerId,
            ByteBufCodecs.FLOAT, RollStarted::x,
            ByteBufCodecs.FLOAT, RollStarted::z,
            CombatCodecs.STATE, RollStarted::state,
            RollStarted::new);

    @Override
    public Type<RollStarted> type() {
        return TYPE;
    }
}

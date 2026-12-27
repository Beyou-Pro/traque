package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to clients: the guard of this player stopped a blow. A perfect guard shows as an opening in the state. */
public record GuardHit(int playerId, CombatState state) implements CustomPacketPayload {
    public static final Type<GuardHit> TYPE = new Type<>(Wyverncraft.id("guard_hit"));
    public static final StreamCodec<ByteBuf, GuardHit> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GuardHit::playerId,
            CombatCodecs.STATE, GuardHit::state,
            GuardHit::new);

    @Override
    public Type<GuardHit> type() {
        return TYPE;
    }
}

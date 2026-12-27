package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to clients: this player has a new stance. {@code yaw} is where the body faces during an attack or a fall. */
public record StanceChanged(int playerId, float yaw, CombatState state) implements CustomPacketPayload {
    public static final Type<StanceChanged> TYPE = new Type<>(Wyverncraft.id("stance_changed"));
    public static final StreamCodec<ByteBuf, StanceChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StanceChanged::playerId,
            ByteBufCodecs.FLOAT, StanceChanged::yaw,
            CombatCodecs.STATE, StanceChanged::state,
            StanceChanged::new);

    @Override
    public Type<StanceChanged> type() {
        return TYPE;
    }
}

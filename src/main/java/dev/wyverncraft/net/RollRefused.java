package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to the requesting client: no roll, here is your real state. */
public record RollRefused(CombatState state) implements CustomPacketPayload {
    public static final Type<RollRefused> TYPE = new Type<>(Wyverncraft.id("roll_refused"));
    public static final StreamCodec<ByteBuf, RollRefused> CODEC =
            CombatCodecs.STATE.map(RollRefused::new, RollRefused::state);

    @Override
    public Type<RollRefused> type() {
        return TYPE;
    }
}

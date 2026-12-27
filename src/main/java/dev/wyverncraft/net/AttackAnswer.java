package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to the requesting client: whether the attack action was accepted, the real state after it, and the way it goes. */
public record AttackAnswer(boolean accepted, CombatState state, float yaw) implements CustomPacketPayload {
    public static final Type<AttackAnswer> TYPE = new Type<>(Wyverncraft.id("attack_answer"));
    public static final StreamCodec<ByteBuf, AttackAnswer> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, AttackAnswer::accepted,
            CombatCodecs.STATE, AttackAnswer::state,
            ByteBufCodecs.FLOAT, AttackAnswer::yaw,
            AttackAnswer::new);

    @Override
    public Type<AttackAnswer> type() {
        return TYPE;
    }
}

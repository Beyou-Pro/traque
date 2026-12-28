package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: "I press or let go of this, facing that way". Not trusted: the server decides.
 *
 * @param moving whether the keys that walk are down. It only chooses between two moves, and anybody can walk.
 */
public record AttackRequest(CombatAction action, float yaw, boolean moving) implements CustomPacketPayload {
    public AttackRequest(CombatAction action, float yaw) {
        this(action, yaw, false);
    }

    public static final Type<AttackRequest> TYPE = new Type<>(Wyverncraft.id("attack_request"));
    public static final StreamCodec<ByteBuf, AttackRequest> CODEC = StreamCodec.composite(
            CombatCodecs.ACTION, AttackRequest::action,
            ByteBufCodecs.FLOAT, AttackRequest::yaw,
            ByteBufCodecs.BOOL, AttackRequest::moving,
            AttackRequest::new);

    @Override
    public Type<AttackRequest> type() {
        return TYPE;
    }
}

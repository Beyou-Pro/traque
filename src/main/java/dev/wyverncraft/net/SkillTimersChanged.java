package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.damage.Names;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;

/** Server to one client: the conditions of its skills that its player has just met or lost. */
public record SkillTimersChanged(SkillTimers timers) implements CustomPacketPayload {
    public static final Type<SkillTimersChanged> TYPE = new Type<>(Wyverncraft.id("skill_timers_changed"));
    public static final StreamCodec<ByteBuf, SkillTimersChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, Names.streamCodec(Condition.values()), ByteBufCodecs.VAR_INT), SkillTimers::left,
            ByteBufCodecs.VAR_INT, SkillTimers::hits,
            ByteBufCodecs.VAR_INT, SkillTimers::rest,
            ByteBufCodecs.VAR_INT, SkillTimers::recharge,
            SkillTimers::new).map(SkillTimersChanged::new, SkillTimersChanged::timers);

    @Override
    public Type<SkillTimersChanged> type() {
        return TYPE;
    }
}

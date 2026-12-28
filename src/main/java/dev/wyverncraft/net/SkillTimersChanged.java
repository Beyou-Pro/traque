package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillTimers;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;

/** Server to one client: the conditions of its skills that its player has just met or lost. */
public record SkillTimersChanged(SkillTimers timers) implements CustomPacketPayload {
    public static final Type<SkillTimersChanged> TYPE = new Type<>(Wyverncraft.id("skill_timers_changed"));
    /** By its place in the list, which is the same in every game that has the same mods. */
    private static final StreamCodec<ByteBuf, Condition> CONDITION = ByteBufCodecs.idMapper(id -> Condition.all().get(id),
            condition -> Condition.all().indexOf(condition));
    public static final StreamCodec<ByteBuf, SkillTimersChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, CONDITION, ByteBufCodecs.VAR_INT), SkillTimers::left,
            ByteBufCodecs.VAR_INT, SkillTimers::hits,
            ByteBufCodecs.VAR_INT, SkillTimers::rest,
            ByteBufCodecs.VAR_INT, SkillTimers::recharge,
            SkillTimers::new).map(SkillTimersChanged::new, SkillTimersChanged::timers);

    @Override
    public Type<SkillTimersChanged> type() {
        return TYPE;
    }
}

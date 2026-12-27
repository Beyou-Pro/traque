package dev.wyverncraft.net;

import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

final class CombatCodecs {
    private static final StreamCodec<ByteBuf, Stance> STANCE = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Stance::ordinal, Stance.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Stance::ordinal);

    static final StreamCodec<ByteBuf, CombatAction> ACTION = ByteBufCodecs.idMapper(
            ByIdMap.continuous(CombatAction::ordinal, CombatAction.values(), ByIdMap.OutOfBoundsStrategy.ZERO),
            CombatAction::ordinal);

    static final StreamCodec<ByteBuf, Stamina> STAMINA = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Stamina::current,
            ByteBufCodecs.FLOAT, Stamina::cap,
            ByteBufCodecs.FLOAT, Stamina::nominal,
            ByteBufCodecs.VAR_INT, Stamina::pause,
            Stamina::new);

    static final StreamCodec<ByteBuf, CombatState> STATE = StreamCodec.composite(
            STANCE, CombatState::stance,
            ByteBufCodecs.VAR_INT, CombatState::ticks,
            STAMINA, CombatState::stamina,
            ByteBufCodecs.BOOL, CombatState::armed,
            // One number for both: composite() takes six fields at most.
            ByteBufCodecs.VAR_INT, state -> state.charge() + 4 * state.combo(),
            ByteBufCodecs.VAR_INT, CombatState::opening,
            (stance, ticks, stamina, armed, steps, opening) ->
                    new CombatState(stance, ticks, stamina, armed, steps & 3, steps >> 2, opening));

    private CombatCodecs() {}
}

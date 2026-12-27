package dev.wyverncraft.net;

import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Handling;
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

    private static final StreamCodec<ByteBuf, Handling> HANDLING = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Handling::rollCost,
            ByteBufCodecs.VAR_INT, Handling::rollSafe,
            ByteBufCodecs.FLOAT, Handling::rollDistance,
            ByteBufCodecs.FLOAT, Handling::chargeTime,
            ByteBufCodecs.VAR_INT, Handling::sheatheTicks,
            ByteBufCodecs.VAR_INT, Handling::downedTicks,
            Handling::new);

    static final StreamCodec<ByteBuf, CombatState> STATE = StreamCodec.composite(
            STANCE, CombatState::stance,
            ByteBufCodecs.VAR_INT, CombatState::ticks,
            STAMINA, CombatState::stamina,
            // One number for these: composite() takes six fields at most.
            ByteBufCodecs.VAR_INT, state -> (state.armed() ? 1 : 0) + (state.fresh() ? 2 : 0) + 4 * state.charge() + 16 * state.combo(),
            ByteBufCodecs.VAR_INT, CombatState::opening,
            HANDLING, CombatState::handling,
            (stance, ticks, stamina, steps, opening, handling) -> new CombatState(stance, ticks, stamina, (steps & 1) != 0, steps >> 2 & 3,
                    steps >> 4, opening, (steps & 2) != 0, handling));

    private CombatCodecs() {}
}

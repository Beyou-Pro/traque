package dev.traque.net;

import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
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

    static final StreamCodec<ByteBuf, CombatState> STATE = StreamCodec.composite(
            STANCE, CombatState::stance,
            ByteBufCodecs.VAR_INT, CombatState::ticks,
            ByteBufCodecs.FLOAT, CombatState::stamina,
            ByteBufCodecs.BOOL, CombatState::armed,
            ByteBufCodecs.VAR_INT, CombatState::charge,
            CombatState::new);

    private CombatCodecs() {}
}

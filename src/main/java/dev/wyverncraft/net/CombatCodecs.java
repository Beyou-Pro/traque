package dev.wyverncraft.net;

import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Handling;
import dev.wyverncraft.combat.rules.Moveset;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

import java.util.Optional;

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

    /** Which weapon this is, by the number of its family in the registry, the same on both sides. Nothing while no weapon is out. */
    private static final StreamCodec<ByteBuf, Moveset> MOVES = ByteBufCodecs.optional(ByteBufCodecs.idMapper(WeaponFamilies.REGISTRY)).map(
            family -> family.map(WeaponFamily::moves).orElse(Moveset.NONE), CombatCodecs::family);

    static final StreamCodec<ByteBuf, CombatState> STATE = StreamCodec.of((buffer, state) -> {
        STANCE.encode(buffer, state.stance());
        ByteBufCodecs.VAR_INT.encode(buffer, state.ticks());
        STAMINA.encode(buffer, state.stamina());
        buffer.writeBoolean(state.armed());
        MOVES.encode(buffer, state.moves());
        ByteBufCodecs.STRING_UTF8.encode(buffer, state.move());
        ByteBufCodecs.VAR_INT.encode(buffer, state.charge());
        ByteBufCodecs.VAR_INT.encode(buffer, state.opening());
        buffer.writeBoolean(state.fresh());
        HANDLING.encode(buffer, state.handling());
        buffer.writeBoolean(state.landed());
        buffer.writeBoolean(state.power());
    }, buffer -> new CombatState(STANCE.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer), STAMINA.decode(buffer), buffer.readBoolean(),
            MOVES.decode(buffer), ByteBufCodecs.STRING_UTF8.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer),
            buffer.readBoolean(), HANDLING.decode(buffer), buffer.readBoolean(), buffer.readBoolean()));

    /** Any family that has these moves will do: it is only a way to name them. */
    private static Optional<WeaponFamily> family(Moveset moves) {
        return moves == Moveset.NONE ? Optional.empty()
                : Optional.of(WeaponFamilies.REGISTRY.stream().filter(family -> family.moves() == moves).findFirst().orElseThrow());
    }

    private CombatCodecs() {}
}

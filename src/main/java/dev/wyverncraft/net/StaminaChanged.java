package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.Stamina;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to one client: something else than an action of its player changed the stamina. */
public record StaminaChanged(Stamina stamina) implements CustomPacketPayload {
    public static final Type<StaminaChanged> TYPE = new Type<>(Wyverncraft.id("stamina_changed"));
    public static final StreamCodec<ByteBuf, StaminaChanged> CODEC = CombatCodecs.STAMINA.map(StaminaChanged::new, StaminaChanged::stamina);

    @Override
    public Type<StaminaChanged> type() {
        return TYPE;
    }
}

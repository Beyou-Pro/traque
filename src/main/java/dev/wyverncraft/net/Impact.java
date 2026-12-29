package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to the attacker: this attack of yours hit something, with this charge.
 *
 * @param move the attack that landed. Empty for one that was looking for a wound and only met something else.
 */
public record Impact(int charge, String move) implements CustomPacketPayload {
    public Impact(int charge) {
        this(charge, "");
    }

    public static final Type<Impact> TYPE = new Type<>(Wyverncraft.id("impact"));
    public static final StreamCodec<ByteBuf, Impact> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Impact::charge, ByteBufCodecs.STRING_UTF8, Impact::move, Impact::new);

    @Override
    public Type<Impact> type() {
        return TYPE;
    }
}

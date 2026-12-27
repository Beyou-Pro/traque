package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: what became of an order. The inventory is already up to date.
 *
 * @param next number for the next order
 */
public record ForgeAnswer(int menu, int next, ForgeOutcome outcome) implements CustomPacketPayload {
    public static final Type<ForgeAnswer> TYPE = new Type<>(Wyverncraft.id("forge_answer"));
    public static final StreamCodec<ByteBuf, ForgeAnswer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ForgeAnswer::menu,
            ByteBufCodecs.VAR_INT, ForgeAnswer::next, Names.streamCodec(ForgeOutcome.values()), ForgeAnswer::outcome, ForgeAnswer::new);

    @Override
    public Type<ForgeAnswer> type() {
        return TYPE;
    }
}

package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: what to write above this beast, see {@link BeastWatch}. */
public record BeastReport(int beast, List<Component> lines) implements CustomPacketPayload {
    public static final Type<BeastReport> TYPE = new Type<>(Wyverncraft.id("beast_report"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BeastReport> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BeastReport::beast,
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), BeastReport::lines,
            BeastReport::new);

    @Override
    public Type<BeastReport> type() {
        return TYPE;
    }
}

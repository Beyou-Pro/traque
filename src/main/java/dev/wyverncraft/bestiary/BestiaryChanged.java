package dev.wyverncraft.bestiary;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Server to client: all the species in the bestiary of this player. */
public record BestiaryChanged(List<ResourceLocation> known) implements CustomPacketPayload {
    public static final Type<BestiaryChanged> TYPE = new Type<>(Wyverncraft.id("bestiary_changed"));
    public static final StreamCodec<ByteBuf, BestiaryChanged> CODEC = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(BestiaryChanged::new, BestiaryChanged::known);

    @Override
    public Type<BestiaryChanged> type() {
        return TYPE;
    }
}

package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Server to client: what the recipes themselves do not say.
 *
 * @param pinned the recipe that the player follows
 * @param locked those out of reach, with the name of what they require
 */
public record ForgeStatus(int menu, Optional<ResourceLocation> pinned, Map<ResourceLocation, Component> locked) implements CustomPacketPayload {
    public static final Type<ForgeStatus> TYPE = new Type<>(Wyverncraft.id("forge_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ForgeStatus> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ForgeStatus::menu,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), ForgeStatus::pinned,
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ComponentSerialization.STREAM_CODEC), ForgeStatus::locked, ForgeStatus::new);

    @Override
    public Type<ForgeStatus> type() {
        return TYPE;
    }
}

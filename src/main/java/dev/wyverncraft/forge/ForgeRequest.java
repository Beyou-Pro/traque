package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server: "carry out this recipe". What it costs and gives, the server works out from its own copy.
 *
 * @param number   of the order, see {@link ForgeMenu#next}
 * @param target   slot of the menu with the item to change, or -1
 * @param material id of the item that pays for a reinforcement
 */
public record ForgeRequest(int menu, int number, ResourceLocation recipe, int target, ResourceLocation material) implements CustomPacketPayload {
    public static final Type<ForgeRequest> TYPE = new Type<>(Wyverncraft.id("forge_request"));
    public static final StreamCodec<ByteBuf, ForgeRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ForgeRequest::menu,
            ByteBufCodecs.VAR_INT, ForgeRequest::number, ResourceLocation.STREAM_CODEC, ForgeRequest::recipe, ByteBufCodecs.VAR_INT, ForgeRequest::target,
            ResourceLocation.STREAM_CODEC, ForgeRequest::material, ForgeRequest::new);

    @Override
    public Type<ForgeRequest> type() {
        return TYPE;
    }
}

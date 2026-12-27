package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: put a jewel in a socket, or take it back.
 *
 * @param target slot of the menu with the item that has the socket
 * @param jewel  slot of the inventory with the jewel, or {@link #REMOVE}
 */
public record JewelRequest(int menu, int number, int target, int socket, int jewel) implements CustomPacketPayload {
    public static final Type<JewelRequest> TYPE = new Type<>(Wyverncraft.id("jewel_request"));
    public static final int REMOVE = -1;
    public static final StreamCodec<ByteBuf, JewelRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, JewelRequest::menu,
            ByteBufCodecs.VAR_INT, JewelRequest::number, ByteBufCodecs.VAR_INT, JewelRequest::target, ByteBufCodecs.VAR_INT, JewelRequest::socket,
            ByteBufCodecs.VAR_INT, JewelRequest::jewel, JewelRequest::new);

    @Override
    public Type<JewelRequest> type() {
        return TYPE;
    }
}

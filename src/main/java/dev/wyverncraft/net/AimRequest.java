package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Aim;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: "my blows are for that part", or for none with {@link Aim#NONE}. Not trusted: the server checks it at each blow. */
public record AimRequest(Aim aim) implements CustomPacketPayload {
    public static final Type<AimRequest> TYPE = new Type<>(Wyverncraft.id("aim_request"));
    public static final StreamCodec<ByteBuf, AimRequest> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Aim::creatureId,
            ByteBufCodecs.VAR_INT, Aim::part,
            Aim::new).map(AimRequest::new, AimRequest::aim);

    @Override
    public Type<AimRequest> type() {
        return TYPE;
    }
}

package dev.wyverncraft.hub.social;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.Bout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to the clients around: all there is to know of a match, several times a second, so that whoever comes later needs nothing else.
 *
 * @param facing  where the first one looks, the second one looks at them
 * @param balance see {@link Bout#balance}
 * @param left    ticks before the end of the phase
 * @param held    false once both hunters are free again
 */
public record BoutShown(BlockPos barrel, int firstId, int secondId, Direction facing, Bout.Phase phase, int balance, int left, boolean held)
        implements CustomPacketPayload {
    public static final Type<BoutShown> TYPE = new Type<>(Wyverncraft.id("arm_wrestling"));
    public static final StreamCodec<FriendlyByteBuf, BoutShown> CODEC = StreamCodec.ofMember(BoutShown::write, BoutShown::read);

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(barrel).writeVarInt(firstId).writeVarInt(secondId).writeEnum(facing).writeEnum(phase).writeByte(balance).writeShort(left);
        buffer.writeBoolean(held);
    }

    private static BoutShown read(FriendlyByteBuf buffer) {
        return new BoutShown(buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt(), buffer.readEnum(Direction.class),
                buffer.readEnum(Bout.Phase.class), buffer.readByte(), buffer.readShort(), buffer.readBoolean());
    }

    @Override
    public Type<BoutShown> type() {
        return TYPE;
    }
}

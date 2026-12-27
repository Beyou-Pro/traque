package dev.wyverncraft.dummy;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.SparringMove;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

/** Server to clients: this dummy woke up, started an attack or fell asleep. Clients count the ticks from there. */
public record SparringChanged(int dummyId, boolean awake, @Nullable SparringMove move, int ticks) implements CustomPacketPayload {
    public static final Type<SparringChanged> TYPE = new Type<>(Wyverncraft.id("sparring_changed"));
    public static final StreamCodec<ByteBuf, SparringChanged> CODEC = StreamCodec.of(SparringChanged::write, SparringChanged::read);

    private static final int ASLEEP = 0, RESTING = 1, FIRST_MOVE = 2;
    private static final SparringMove[] MOVES = SparringMove.values();

    private static void write(ByteBuf buffer, SparringChanged message) {
        VarInt.write(buffer, message.dummyId);
        buffer.writeByte(!message.awake ? ASLEEP : message.move == null ? RESTING : FIRST_MOVE + message.move.ordinal());
        VarInt.write(buffer, message.ticks);
    }

    private static SparringChanged read(ByteBuf buffer) {
        int dummyId = VarInt.read(buffer), what = buffer.readUnsignedByte(), ticks = VarInt.read(buffer);
        int move = what - FIRST_MOVE;
        return new SparringChanged(dummyId, what != ASLEEP, move >= 0 && move < MOVES.length ? MOVES[move] : null, ticks);
    }

    @Override
    public Type<SparringChanged> type() {
        return TYPE;
    }
}

package dev.wyverncraft.dummy;

import dev.wyverncraft.beast.rules.SparringMove;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SparringChangedTest {
    @ParameterizedTest
    @CsvSource({"1, false, , 0", "70000, true, , 12", "3, true, SLAM, 0", "3, true, SPIN, 51", "2147483647, true, CRUSH, 71"})
    void survivesTheNetwork(int dummyId, boolean awake, SparringMove move, int ticks) {
        var sent = new SparringChanged(dummyId, awake, move, ticks);
        var buffer = Unpooled.buffer();
        SparringChanged.CODEC.encode(buffer, sent);
        assertEquals(sent, SparringChanged.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes(), "bytes left over");
    }

    @Test
    void anUnknownMoveIsNone() {
        var buffer = Unpooled.wrappedBuffer(new byte[] {1, (byte) 200, 0});
        assertNull(SparringChanged.CODEC.decode(buffer).move());
    }
}

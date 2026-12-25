package dev.traque.dummy;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageShownTest {
    @ParameterizedTest
    @CsvSource({"0, 0.5", "123456, 36", "2147483647, 3.4028235E38"})
    void survivesTheNetwork(int dummyId, float damage) {
        var sent = new DamageShown(dummyId, damage);
        var buffer = Unpooled.buffer();
        DamageShown.CODEC.encode(buffer, sent);
        assertTrue(buffer.readableBytes() <= 9, "must stay small");
        assertEquals(sent, DamageShown.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes(), "bytes left over");
    }
}

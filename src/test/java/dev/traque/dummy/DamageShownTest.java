package dev.traque.dummy;

import dev.traque.beast.rules.BodyPart;
import dev.traque.damage.rules.PhysicalType;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageShownTest {
    @ParameterizedTest
    @CsvSource({"0, BODY, SEVERING, 50, 0.5", "123456, HEAD, CRUSHING, 75, 36",
            "2147483647, ARM, PIERCING, 0, 3.4028235E38"})
    void survivesTheNetwork(int dummyId, BodyPart part, PhysicalType type, float zone, float damage) {
        var sent = new DamageShown(dummyId, part, type, zone, damage);
        var buffer = Unpooled.buffer();
        DamageShown.CODEC.encode(buffer, sent);
        assertTrue(buffer.readableBytes() <= 15, "must stay small");
        assertEquals(sent, DamageShown.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes(), "bytes left over");
    }
}

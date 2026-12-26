package dev.traque.dummy;

import dev.traque.beast.rules.BodyPart;
import dev.traque.damage.rules.Element;
import dev.traque.damage.rules.PhysicalType;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageShownTest {
    @ParameterizedTest
    @CsvSource({"0, BODY, SEVERING, 50, 0.5, , 0", "123456, HEAD, CRUSHING, 75, 36, FIRE, 17.1",
            "2147483647, ARM, PIERCING, 0, 3.4028235E38, VOID, 0.1"})
    void survivesTheNetwork(int dummyId, BodyPart part, PhysicalType type, float zone, float physical, Element element, float elemental) {
        var sent = new DamageShown(dummyId, part, type, zone, physical, element, elemental);
        var buffer = Unpooled.buffer();
        DamageShown.CODEC.encode(buffer, sent);
        assertTrue(buffer.readableBytes() <= 21, "must stay small");
        assertEquals(sent, DamageShown.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes(), "bytes left over");
    }
}

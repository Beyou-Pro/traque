package dev.wyverncraft.dummy;

import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageShownTest {
    @ParameterizedTest
    @CsvSource({"0, body, SEVERING, 50, 0.5, , 0, NONE", "123456, head, CRUSHING, 75, 36, FIRE, 17.1, CRITICAL",
            "2147483647, arm, PIERCING, 0, 3.4028235E38, VOID, 0.1, FEEBLE"})
    void survivesTheNetwork(int dummyId, BodyPart part, PhysicalType type, float zone, float physical, Element element, float elemental, Critical critical) {
        var sent = new DamageShown(dummyId, part, type, zone, physical, element, elemental, critical);
        var buffer = Unpooled.buffer();
        DamageShown.CODEC.encode(buffer, sent);
        assertTrue(buffer.readableBytes() <= 22, "must stay small");
        assertEquals(sent, DamageShown.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes(), "bytes left over");
    }
}

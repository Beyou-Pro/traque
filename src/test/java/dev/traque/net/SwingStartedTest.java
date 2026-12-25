package dev.traque.net;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SwingStartedTest {
    @Test
    void survivesTheNetwork() {
        var buffer = Unpooled.buffer();
        var sent = new SwingStarted(123_456);
        SwingStarted.CODEC.encode(buffer, sent);
        assertEquals(sent, SwingStarted.CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes());
    }
}

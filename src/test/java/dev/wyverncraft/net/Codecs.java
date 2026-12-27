package dev.wyverncraft.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.codec.StreamCodec;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class Codecs {
    private Codecs() {}

    static <T> void assertSurvives(StreamCodec<ByteBuf, T> codec, T sent) {
        var buffer = Unpooled.buffer();
        codec.encode(buffer, sent);
        assertEquals(sent, codec.decode(buffer));
        assertEquals(0, buffer.readableBytes(), "bytes left over");
    }
}

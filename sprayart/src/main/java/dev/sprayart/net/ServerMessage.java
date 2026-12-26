package dev.sprayart.net;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.function.Function;

/** What the server tells a client. The first byte says of which kind it is. */
public sealed interface ServerMessage permits PaintMessage, DoneMessage, StainMessage, HandsMessage {
    /** The kinds there are, by their first byte. */
    enum Kind {
        PAINT(PaintMessage::decode),
        DONE(DoneMessage::decode),
        STAIN(StainMessage::decode),
        HANDS(HandsMessage::decode);

        private final Function<byte[], ServerMessage> decoder;

        Kind(Function<byte[], ServerMessage> decoder) {
            this.decoder = decoder;
        }
    }

    Kind kind();

    /** All after the first byte. */
    byte[] body();

    default byte[] encode() {
        byte[] body = body();
        return ByteBuffer.allocate(1 + body.length).put((byte) kind().ordinal()).put(body).array();
    }

    /** @throws IllegalArgumentException where it is no such message, whoever sent it */
    static ServerMessage decode(byte[] bytes) {
        if (bytes.length == 0 || bytes[0] < 0 || bytes[0] >= Kind.values().length) {
            throw new IllegalArgumentException("Not a message of the server");
        }
        return Kind.values()[bytes[0]].decoder.apply(Arrays.copyOfRange(bytes, 1, bytes.length));
    }
}

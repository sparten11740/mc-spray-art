package dev.sprayart.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The short messages of the server read back, and nothing else does. */
final class ServerMessageTest {
    private static final byte DONE = 1;
    private static final byte STAIN = 2;

    @Test
    void everyMessageReadsBack() {
        Stain stain = new Stain(Paint.of(3), Stain.LONGEST, 300);
        for (ServerMessage message : List.of(new DoneMessage(0, false), new DoneMessage(DoneMessage.TICKS - 1, true),
            new StainMessage(new UUID(-5, 7), stain), new StainMessage(new UUID(1, 2), stain.washed()))) {
            assertEquals(message, ServerMessage.decode(message.encode()));
        }
    }

    @Test
    void whatIsNoMessageIsRefused() {
        byte[] stain = new StainMessage(new UUID(1, 2), Stain.none(Paint.of(0))).encode();
        byte[] noPaint = stain.clone();
        noPaint[17] = -1;
        byte[] tooLong = stain.clone();
        tooLong[18] = 0x7F;
        byte[] noEdge = stain.clone();
        noEdge[20] = 2;
        for (byte[] bytes : new byte[][] {{}, {-1}, {3}, {DONE}, {DONE, 1, 1}, {STAIN}, noPaint, tooLong,
            noEdge}) {
            assertThrows(IllegalArgumentException.class, () -> ServerMessage.decode(bytes));
        }
    }

    @Test
    void anAnswerKnowsItsTickAlsoOnceTheNumbersStartOver() {
        DoneMessage done = new DoneMessage(3, false);
        assertTrue(done.isFor(3) && done.isFor(3 + 5 * DoneMessage.TICKS));
        assertFalse(done.isFor(4));
    }
}

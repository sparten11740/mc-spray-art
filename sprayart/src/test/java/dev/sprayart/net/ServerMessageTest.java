package dev.sprayart.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Hands;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Stain;
import dev.sprayart.paint.StainArt;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The short messages of the server read back, and nothing else does. */
final class ServerMessageTest {
    private static final byte DONE = 1;
    private static final byte STAIN = 2;
    private static final byte HANDS = 3;
    private static final Paint MIXED = Paint.mixed(Finish.NEON, 0xFFFFFE);
    private static final Hands.Look HAND = new Hands.Look(Paint.of(3), 7);

    @Test
    void everyMessageReadsBack() {
        Stain stain = new Stain(Paint.of(3), Stain.LONGEST, 300);
        for (ServerMessage message : List.of(new DoneMessage(0, false), new DoneMessage(DoneMessage.TICKS - 1, true),
            new StainMessage(new UUID(-5, 7), stain), new StainMessage(new UUID(1, 2), stain.washed()),
            new HandsMessage(new UUID(3, 4), List.of()),
            new HandsMessage(new UUID(3, 4), List.of(HAND, new Hands.Look(MIXED, 0))),
            new StainMessage(new UUID(1, 2), Stain.none(MIXED)))) {
            assertEquals(message, ServerMessage.decode(message.encode()));
        }
    }

    @Test
    void whatIsNoMessageIsRefused() {
        byte[] stain = new StainMessage(new UUID(1, 2), Stain.none(Paint.of(0))).encode();
        byte[] noPaint = stain.clone();
        noPaint[17] = 1;
        byte[] tooLong = stain.clone();
        tooLong[21] = 0x7F;
        byte[] noEdge = stain.clone();
        noEdge[23] = 2;
        byte[] hands = new HandsMessage(new UUID(1, 2), List.of(new Hands.Look(Paint.of(0), 0))).encode();
        byte[] noStep = hands.clone();
        noStep[21] = StainArt.STEPS;
        byte[] noColor = hands.clone();
        noColor[17] = 1;
        for (byte[] bytes : new byte[][] {{}, {-1}, {HANDS + 1}, {DONE, 1}, {DONE, 1, 1, 1}, {STAIN}, noPaint, tooLong,
            noEdge, {HANDS}, Arrays.copyOf(hands, 21), Arrays.copyOf(hands, 22 + 5 * Hands.MOST), noStep,
            noColor}) {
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

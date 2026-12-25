package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Paint must come back as it was saved, and what can't be read must stay as it is. */
final class ChunkPaintTest {
    private static final UUID ANNA = new UUID(1, 2);
    private static final UUID BEN = new UUID(3, 4);
    private static final Spot BIG = new Spot(128, 128, 100, 2, true, 7, 5);
    private static final int KEY = ChunkPaint.key(5, -60, 7, 3);
    /** Where the first canvas's packed bytes begin: 4 of header, a painter, 2 of count, then 10 before them. */
    private static final int FIRST_PACKED = 4 + 16 + 2 + 10;

    @Test
    void paintReadsBackAtBothSizes() {
        for (int size : new int[] {16, 32}) {
            ChunkPaint paint = painted(size, 40);
            ChunkPaint read = ChunkPaint.load(paint.save());
            assertTrue(read.isReadable());
            assertEquals(size, read.size());
            assertEquals(paint.keys(), read.keys());
            paint.keys().forEach(key -> assertTrue(paint.get(key).sameAs(read.get(key))));
        }
    }

    /** These bytes are in players' worlds. A change here needs a new format version. */
    @Test
    void theFormatStaysAsItIs() {
        Random random = new Random(1);
        byte[] texels = new byte[256];
        for (int at = 0; at < texels.length; at++) {
            texels[at] = (byte) random.nextInt(225);
        }
        String saved = "01" + "10" + "0001" + "00000000000000010000000000000002" + "0001"
            + "%08x".formatted((-60 + 2048) * 2048 + 7 * 128 + 5 * 8 + 3) + "0000" + "0000" + "0101" + "00"
            + HexFormat.of().formatHex(texels);
        ChunkPaint paint = ChunkPaint.load(HexFormat.of().parseHex(saved));
        for (int at = 0; at < texels.length; at++) {
            assertEquals(texels[at], paint.get(KEY).get(at % 16, at / 16));
        }
        assertEquals(ANNA, paint.firstPainter(KEY));
        paint.rest();
        assertEquals(saved, HexFormat.of().formatHex(paint.save()));
    }

    /** The game may save between a stroke and the end of its tick, when the change is sent. */
    @Test
    void aSaveInTheMiddleOfATickLosesNothing() {
        ChunkPaint paint = painted(32, 3);
        paint.rest();
        byte[] before = paint.save();
        assertTrue(spray(paint, KEY, BEN, BIG));
        byte[] during = paint.save();
        assertFalse(Arrays.equals(before, during));
        assertTrue(paint.get(KEY).isDirty());
        assertArrayEquals(Packing.pack(paint.get(KEY)), paint.packed(KEY));
        assertTrue(spray(paint, KEY, BEN, new Spot(200, 200, 60, 4, false, 7, 6)));
        Canvas painted = paint.get(KEY);
        assertTrue(ChunkPaint.load(paint.save()).get(KEY).sameAs(painted));
        paint.rest();
        assertTrue(paint.get(KEY).sameAs(painted));
        assertFalse(paint.get(KEY).isDirty());
    }

    @Test
    void aSpotThatChangesNothingLeavesNoTrace() {
        ChunkPaint paint = new ChunkPaint(16);
        assertFalse(spray(paint, KEY, ANNA, new Spot(-200, -200, 9, 1, false, 7, 1)));
        assertTrue(paint.isEmpty());
        while (spray(paint, KEY, ANNA, BIG)) {
            assertEquals(ANNA, paint.lastPainter(KEY));
        }
        assertFalse(spray(paint, KEY, BEN, BIG));
        assertEquals(ANNA, paint.lastPainter(KEY));
    }

    @Test
    void paintersGoWithTheirPaint() {
        ChunkPaint paint = new ChunkPaint(16);
        for (int at = 0; at < 500; at++) {
            spray(paint, KEY + 8, new UUID(9, at), new Spot(128, 128, 90, at % 16, false, 7, at));
        }
        spray(paint, KEY, BEN, BIG);
        paint.remove(KEY + 8);
        byte[] saved = paint.save();
        assertEquals(1, saved[3]);
        assertEquals(BEN, ChunkPaint.load(saved).lastPainter(KEY));
    }

    @Test
    void aBrokenPainterNeverBecomesSomeoneElse() {
        ChunkPaint paint = new ChunkPaint(16);
        spray(paint, KEY, ANNA, BIG);
        byte[] bytes = paint.save();
        bytes[FIRST_PACKED - 3] = 1;
        ChunkPaint read = ChunkPaint.load(bytes);
        assertNull(read.lastPainter(KEY));
        spray(read, KEY + 8, BEN, BIG);
        assertNull(read.lastPainter(KEY));
        assertNull(ChunkPaint.load(read.save()).lastPainter(KEY));
    }

    @Test
    void itKnowsWhoPaintedFirstAndLast() {
        ChunkPaint paint = new ChunkPaint(16);
        spray(paint, KEY, ANNA, BIG);
        spray(paint, KEY, BEN, new Spot(128, 128, 99, 4, false, 7, 2));
        ChunkPaint read = ChunkPaint.load(paint.save());
        assertEquals(ANNA, read.firstPainter(KEY));
        assertEquals(BEN, read.lastPainter(KEY));
        assertNull(read.lastPainter(KEY + 1));
    }

    @Test
    void aFullChunkTakesNoMore() {
        ChunkPaint paint = new ChunkPaint(16);
        for (int at = 0; at < ChunkPaint.MOST_CANVASES; at++) {
            assertTrue(spray(paint, ChunkPaint.key(at % 16, at / 256, at / 16 % 16, 1), ANNA, BIG));
        }
        assertFalse(spray(paint, KEY, ANNA, BIG));
        assertTrue(spray(paint, ChunkPaint.key(0, 0, 0, 1), BEN, new Spot(128, 128, 99, 4, false, 7, 2)));
        assertEquals(ChunkPaint.MOST_CANVASES, ChunkPaint.load(paint.save()).count());
    }

    @Test
    void aNewerFormatIsKeptAndTakesNoPaint() {
        byte[] bytes = painted(16, 3).save();
        bytes[0] = 2;
        ChunkPaint paint = ChunkPaint.load(bytes);
        assertFalse(paint.isReadable() || paint.isEmpty());
        assertFalse(spray(paint, KEY, ANNA, BIG));
        assertArrayEquals(bytes, paint.save());
    }

    /** One broken canvas costs neither its neighbors nor itself. */
    @Test
    void aCanvasPackedInANewWayIsKeptBesideOthers() {
        byte[] bytes = painted(16, 3).save();
        bytes[FIRST_PACKED] = 9;
        ChunkPaint paint = ChunkPaint.load(bytes);
        int broken = paint.keys().iterator().next();
        assertTrue(paint.isReadable());
        assertNull(paint.get(broken));
        assertFalse(spray(paint, broken, BEN, BIG));
        assertEquals(2, paint.keys().stream().filter(key -> paint.get(key) != null).count());
        assertArrayEquals(bytes, paint.save());
        assertTrue(paint.remove(broken));
    }

    @Test
    void brokenBytesNeverThrowAndAreKept() {
        byte[] whole = painted(16, 5).save();
        for (int length = 0; length < whole.length; length += 3) {
            byte[] cut = Arrays.copyOf(whole, length);
            assertArrayEquals(cut, ChunkPaint.load(cut).save());
        }
        byte[] longer = Arrays.copyOf(whole, whole.length + 5);
        assertArrayEquals(longer, ChunkPaint.load(longer).save());
        Random random = new Random(4);
        for (int round = 0; round < 2000; round++) {
            byte[] broken = whole.clone();
            broken[random.nextInt(broken.length)] ^= (byte) (1 + random.nextInt(255));
            ChunkPaint paint = ChunkPaint.load(broken);
            paint.keys().forEach(paint::get);
            byte[] saved = paint.save();
            assertArrayEquals(saved, ChunkPaint.load(saved).save());
        }
    }

    @Test
    void aKeySaysWhereItIs() {
        for (int y : new int[] {-2048, -1, 0, 2047}) {
            int key = ChunkPaint.key(3, y, 15, 5);
            assertEquals(3, ChunkPaint.x(key));
            assertEquals(y, ChunkPaint.y(key));
            assertEquals(15, ChunkPaint.z(key));
            assertEquals(5, ChunkPaint.face(key));
        }
    }

    private static boolean spray(ChunkPaint paint, int key, UUID painter, Spot spot) {
        return paint.paint(key, painter, spot, new Patch(painter, new Track()));
    }

    private static ChunkPaint painted(int size, int count) {
        ChunkPaint paint = new ChunkPaint(size);
        for (int at = 0; at < count; at++) {
            spray(paint, ChunkPaint.key(at % 16, at / 16 - 60, 3, at % 6), ANNA,
                new Spot(at * 5, 128, 90, at % 16, at % 2 == 0, 6, at));
        }
        return paint;
    }
}

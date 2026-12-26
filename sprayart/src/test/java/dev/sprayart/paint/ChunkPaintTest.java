package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Paint must come back as it was saved, and what can't be read must stay as it is. */
final class ChunkPaintTest {
    private static final UUID ANNA = new UUID(1, 2);
    private static final UUID BEN = new UUID(3, 4);
    private static final Spot BIG = new Spot(128, 128, 100, 34, 5, 5);
    private static final int KEY = ChunkPaint.key(5, -60, 7, 3);
    /** Where the first canvas's look begins: 3 of header, a painter, 2 of count, then its key and length. */
    private static final int FIRST_LOOK = 3 + 16 + 2 + 4 + 2;

    @Test
    void paintReadsBackWithItsPainters() {
        ChunkPaint paint = painted(40);
        paint.keys().forEach(key -> spray(paint, key, BEN, new Spot(200, 90, 60, 4, 5, key)));
        ChunkPaint read = ChunkPaint.load(paint.save());
        assertTrue(read.isReadable());
        assertEquals(40, read.count());
        paint.keys().forEach(key -> assertArrayEquals(paint.get(key).cells(), read.get(key).cells()));
        assertArrayEquals(paint.save(), read.save());
    }

    /** These bytes are in players' worlds. A change here needs a new format version. */
    @Test
    void theFormatStaysAsItIs() {
        Random random = new Random(1);
        byte[] texels = new byte[1024];
        for (int at = 0; at < texels.length; at++) {
            texels[at] = (byte) (at % 32 < 2 ? 0 : 1 + random.nextInt(195));
        }
        String all = HexFormat.of().formatHex(texels);
        String look = "0401" + "00" + HexFormat.of().formatHex(texels);
        // Two painters, then two canvases: the first all by the first painter, the other all by the second.
        String saved = "01" + "0002" + "00000000000000010000000000000002" + "00000000000000030000000000000004" + "0002"
            + "%08x".formatted((-60 + 2048) * 2048 + 7 * 128 + 5 * 8 + 3) + look + "01" + "0000" + "0000"
            + "%08x".formatted((-60 + 2048) * 2048 + 7 * 128 + 5 * 8 + 4) + look + "01" + "0001" + "0000";
        ChunkPaint paint = ChunkPaint.load(HexFormat.of().parseHex(saved));
        for (int at = 0; at < texels.length; at++) {
            boolean bare = texels[at] == 0;
            int number = texels[at] & 0xFF;
            assertEquals(bare ? Texel.BARE : Texel.of((number - 1) / 5, (number - 1) % 5 + 1),
                paint.get(KEY).get(at % 32, at / 32));
            assertEquals(bare ? null : ANNA, paint.get(KEY).painter(at % 32, at / 32));
            assertEquals(bare ? null : BEN, paint.get(KEY + 1).painter(at % 32, at / 32));
        }
        paint.rest();
        assertEquals(saved, HexFormat.of().formatHex(paint.save()));
    }

    @Test
    void onePaintersPaintIsTakenOff() {
        ChunkPaint paint = painted(1);
        int key = paint.keys().iterator().next();
        spray(paint, key, BEN, new Spot(200, 90, 60, 4, 5, 1));
        int bens = paint.painters(key).get(BEN);
        assertEquals(List.of(ANNA, BEN), List.copyOf(paint.painters(key).keySet()), "most first");
        Patch patch = new Patch(ANNA, new Track());
        assertTrue(paint.clear(key, ANNA, patch));
        assertEquals(Map.of(BEN, bens), paint.painters(key));
        assertFalse(paint.clear(key, ANNA, new Patch(ANNA, new Track())));
        assertTrue(paint.undo(key, patch));
        assertEquals(Set.of(ANNA, BEN), paint.painters(key).keySet());
        assertTrue(paint.clear(key, null, new Patch(ANNA, new Track())));
        assertEquals(0, paint.count());
        assertEquals(Map.of(), paint.painters(key));
    }

    /** The game may save between a stroke and the end of its tick, when the change is sent. */
    @Test
    void aSaveInTheMiddleOfATickLosesNothing() {
        ChunkPaint paint = painted(3);
        paint.rest();
        byte[] before = paint.save();
        assertTrue(spray(paint, KEY, BEN, BIG));
        byte[] during = paint.save();
        assertFalse(Arrays.equals(before, during));
        assertTrue(spray(paint, KEY, BEN, new Spot(200, 200, 60, 4, 5, 6)));
        long[] painted = paint.get(KEY).cells();
        assertArrayEquals(painted, ChunkPaint.load(paint.save()).get(KEY).cells());
        paint.rest();
        assertArrayEquals(painted, paint.get(KEY).cells());
    }

    /** Every canvas rests packed between two strokes. */
    @Test
    void aStrokeOnACanvasAtRestIsSavedToo() {
        ChunkPaint paint = new ChunkPaint();
        assertTrue(spray(paint, KEY, ANNA, new Spot(60, 60, 50, 3, 5, 1)));
        paint.rest();
        assertTrue(spray(paint, KEY, BEN, new Spot(200, 200, 50, 4, 5, 2)));
        assertFalse(spray(paint, KEY, BEN, new Spot(-200, -200, 9, 1, 5, 1)));
        paint.rest();
        Canvas read = ChunkPaint.load(paint.save()).get(KEY);
        assertEquals(ANNA, read.painter(7, 7));
        assertEquals(BEN, read.painter(25, 25));
        assertArrayEquals(read.cells(), paint.get(KEY).cells());
    }

    @Test
    void clientsAreSentTheLookAndNoPainters() {
        ChunkPaint paint = painted(1);
        int key = paint.keys().iterator().next();
        Canvas sent = Canvas.unpack(paint.look(key));
        for (int at = 0; at < 1024; at++) {
            assertEquals(paint.get(key).get(at % 32, at / 32), sent.get(at % 32, at / 32));
            assertNull(sent.painter(at % 32, at / 32));
        }
        assertTrue(paint.look(key).length <= ChunkPaint.LONGEST_LOOK);
        assertNull(paint.look(KEY));
    }

    @Test
    void aSpotThatChangesNothingLeavesNoTrace() {
        ChunkPaint paint = new ChunkPaint();
        assertFalse(spray(paint, KEY, ANNA, new Spot(-200, -200, 9, 1, 5, 1)));
        assertTrue(paint.isEmpty());
        while (spray(paint, KEY, ANNA, BIG)) {
            assertEquals(ANNA, paint.get(KEY).painter(16, 16));
        }
        assertFalse(spray(paint, KEY, BEN, BIG));
        assertEquals(ANNA, paint.get(KEY).painter(16, 16));
    }

    @Test
    void paintersGoWithTheirPaint() {
        ChunkPaint paint = new ChunkPaint();
        for (int at = 0; at < 500; at++) {
            spray(paint, KEY + 8, new UUID(9, at), new Spot(128, 128, 90, at % 16, 5, at));
        }
        spray(paint, KEY, BEN, BIG);
        paint.remove(KEY + 8);
        byte[] saved = paint.save();
        assertEquals(1, saved[2]);
        assertEquals(BEN, ChunkPaint.load(saved).get(KEY).painter(16, 16));
    }

    /** A canvas tells 255 apart. The paint of any more is nobody's, and never someone else's. */
    @Test
    void aCrowdOnOneCanvasIsNotMistaken() {
        Canvas crowded = new Canvas();
        for (int at = 0; at < 1024; at++) {
            crowded.set(at, Canvas.cell(Texel.of(3, 5), Painters.number(new UUID(8, at % 300))));
        }
        Canvas read = PackedCanvas.of(crowded).unpack();
        for (int at = 0; at < 1024; at++) {
            assertEquals(at % 300 < 255 ? new UUID(8, at % 300) : null, read.painter(at % 32, at / 32));
        }
    }

    @Test
    void aBrokenPainterNeverBecomesSomeoneElse() {
        ChunkPaint paint = new ChunkPaint();
        spray(paint, KEY, ANNA, BIG);
        byte[] bytes = paint.save();
        bytes[bytes.length - 3] = 1;
        ChunkPaint read = ChunkPaint.load(bytes);
        assertNull(read.get(KEY).painter(16, 16));
        spray(read, KEY + 8, BEN, BIG);
        assertNull(read.get(KEY).painter(16, 16));
        assertNull(ChunkPaint.load(read.save()).get(KEY).painter(16, 16));
    }

    @Test
    void aFullChunkTakesNoNewCanvasButLoadsEvenMore() {
        ChunkPaint paint = new ChunkPaint();
        Patch erased = new Patch(ANNA, new Track());
        for (int at = 0; at < ChunkPaint.MOST_CANVASES; at++) {
            assertTrue(spray(paint, ChunkPaint.key(at % 16, at / 256, at / 16 % 16, 1), ANNA, BIG));
        }
        assertFalse(paint.hasRoom(KEY) || spray(paint, KEY, ANNA, BIG));
        int first = ChunkPaint.key(0, 0, 0, 1);
        assertTrue(paint.hasRoom(first));
        assertTrue(spray(paint, first, BEN, new Spot(128, 128, 99, 4, 5, 2)));
        assertTrue(paint.paint(first, Spot.cleaning(Spot.Tool.ERASER, 128, 128, 128, 1, 0), erased));
        assertTrue(spray(paint, KEY, ANNA, BIG));
        assertTrue(paint.undo(first, erased));
        assertEquals(ChunkPaint.MOST_CANVASES + 1, ChunkPaint.load(paint.save()).count());
    }

    @Test
    void aNewerFormatIsKeptAndTakesNoPaint() {
        byte[] bytes = painted(3).save();
        bytes[0] = 2;
        ChunkPaint paint = ChunkPaint.load(bytes);
        assertFalse(paint.isReadable() || paint.isEmpty());
        assertFalse(spray(paint, KEY, ANNA, BIG));
        assertArrayEquals(bytes, paint.save());
    }

    /** One broken canvas costs neither its neighbors nor itself. */
    @Test
    void aCanvasPackedInANewWayIsKeptBesideOthers() {
        byte[] bytes = painted(3).save();
        bytes[FIRST_LOOK] = 9;
        ChunkPaint paint = ChunkPaint.load(bytes);
        int broken = paint.keys().iterator().next();
        assertTrue(paint.isReadable());
        assertNull(paint.get(broken));
        assertFalse(spray(paint, broken, BEN, BIG));
        paint.rest();
        assertEquals(2, paint.keys().stream().filter(key -> paint.get(key) != null).count());
        assertArrayEquals(bytes, paint.save());
        assertTrue(paint.remove(broken));
    }

    @Test
    void aCanvasOnNoBlockCostsOnlyItself() {
        byte[] bytes = painted(3).save();
        bytes[FIRST_LOOK - 6] = (byte) 0x80;
        assertEquals(2, ChunkPaint.load(bytes).count());
    }

    @Test
    void brokenBytesNeverThrowAndAreKept() {
        ChunkPaint shared = painted(5);
        shared.keys().forEach(key -> spray(shared, key, BEN, new Spot(200, 90, 60, 4, 5, key)));
        byte[] whole = shared.save();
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
            paint.keys().forEach(key -> spray(paint, key, ANNA, BIG));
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
        return paint.paint(key, spot, new Patch(painter, new Track()));
    }

    private static ChunkPaint painted(int count) {
        ChunkPaint paint = new ChunkPaint();
        for (int at = 0; at < count; at++) {
            spray(paint, ChunkPaint.key(at % 16, at / 16 - 60, 3, at % 6), ANNA,
                new Spot(at * 5, 128, 90, at % 32, 4, at));
        }
        return paint;
    }
}

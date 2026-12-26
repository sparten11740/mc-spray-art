package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The bytes of a canvas keep every color, and broken ones do no harm. */
final class LookTest {
    private static final int RED = new Paint(Finish.MATTE, PaintColor.RED).index();
    private static final int TEAL = Paint.mixed(Finish.NEON, 0x123456).index();

    /** Texels with so many mixed paints, and bare ones between them. */
    private static int[] texels(int paints) {
        return IntStream.range(0, Canvas.TEXELS).map(at -> at % 7 == 0 ? Texel.BARE : texel(at % paints, at % 5 + 1))
            .toArray();
    }

    private static int texel(int paint, int coverage) {
        return Texel.of(Paint.mixed(Finish.values()[paint % 3], 0x10000 + paint).index(), coverage);
    }

    @Test
    void everyColorReadsBack() {
        for (int paints : new int[] {1, 2, 50, 51, 52, 53, 300, Canvas.TEXELS}) {
            byte[] look = Look.pack(texels(paints));
            assertArrayEquals(texels(paints), Look.unpack(look));
            assertTrue(look.length <= Look.LONGEST);
        }
    }

    /** These bytes are in players' worlds, and a server and its clients may be of different versions. */
    @Test
    void aTableStaysAsItIs() {
        int[] texels = new int[Canvas.TEXELS];
        Arrays.fill(texels, Texel.of(TEAL, 5));
        texels[0] = Texel.of(RED, 1);
        String table = "02" + "0002" + "0000000e" + "06123456";
        String raw = "0401" + "00" + "01" + "0a".repeat(Canvas.TEXELS - 1);
        assertArrayEquals(texels, Look.unpack(HexFormat.of().parseHex(table + raw)));
        assertEquals(table, HexFormat.of().formatHex(Look.pack(texels)).substring(0, table.length()));
    }

    /** Worlds have canvases from before there were mixed colors. */
    @Test
    void aByteWithoutATableIsAPaintOfTheGamesColorsOrNone() {
        for (int value = 0; value < 256; value++) {
            byte[] texels = new byte[Canvas.TEXELS];
            texels[5] = (byte) value;
            int[] read = Look.unpack(Packing.pack(texels));
            boolean paint = value > 0 && Paint.exists((value - 1) / 5);
            assertEquals(paint || value == 0, read != null, "byte " + value);
            assertTrue(!paint || read[5] == Texel.of((value - 1) / 5, (value - 1) % 5 + 1));
        }
    }

    @Test
    void onlyMixedColorsNeedATable() {
        int[] texels = new int[Canvas.TEXELS];
        Arrays.fill(texels, Texel.of(RED, 3));
        assertTrue(Look.pack(texels)[0] < 2);
        texels[9] = Texel.of(TEAL, 3);
        assertEquals(2, Look.pack(texels)[0]);
    }

    @Test
    void brokenBytesAreNoLookOrAnother() {
        Random random = new Random(3);
        for (int paints : new int[] {2, 60}) {
            byte[] whole = Look.pack(texels(paints));
            for (int length = 0; length < whole.length; length++) {
                assertNull(Look.unpack(Arrays.copyOf(whole, length)));
            }
            assertNull(Look.unpack(Arrays.copyOf(whole, whole.length + 1)));
            for (int round = 0; round < 2000; round++) {
                byte[] broken = whole.clone();
                broken[random.nextInt(broken.length)] ^= (byte) (1 + random.nextInt(255));
                int[] read = Look.unpack(broken);
                assertTrue(read == null || IntStream.of(read)
                    .allMatch(texel -> texel == Texel.BARE || Paint.exists(Texel.paint(texel))));
            }
        }
    }
}

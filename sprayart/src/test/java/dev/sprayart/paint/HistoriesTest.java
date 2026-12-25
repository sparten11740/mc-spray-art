package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Undoing takes back a player's own strokes and nobody else's. */
final class HistoriesTest {
    private static final UUID ANNA = new UUID(1, 2);
    private static final UUID BEN = new UUID(3, 4);
    private static final int KEY = ChunkPaint.key(5, -60, 7, 3);
    private static final Spot RED = new Spot(100, 128, 90, 14, false, 7, 5);
    private static final Spot BLUE = new Spot(160, 128, 90, 11, false, 7, 6);
    private static final Spot ERASE = Spot.cleaning(Spot.Tool.ERASER, 128, 128, 128, 1, 0);
    private static final Spot LEFT = new Spot(30, 40, 25, 14, false, 7, 1);
    private static final Spot RIGHT = new Spot(220, 40, 25, 11, false, 7, 2);
    private static final Spot BELOW = new Spot(30, 220, 25, 14, false, 7, 3);
    private final Histories<Integer> histories = new Histories<>();
    private ChunkPaint paint = new ChunkPaint(32);

    @Test
    void strokesAreUndoneNewestFirst() {
        stroke(ANNA, RED);
        byte[] afterRed = paint.save();
        stroke(ANNA, BLUE);
        undo(ANNA);
        assertArrayEquals(afterRed, paint.save());
        undo(ANNA);
        assertTrue(paint.isEmpty());
        assertEquals(0, histories.size());
        undo(ANNA);
    }

    @Test
    void undoLeavesWhatAnotherPaintedOverIt() {
        stroke(ANNA, RED);
        stroke(BEN, BLUE);
        Canvas both = copy();
        undo(ANNA);
        assertEquals(List.of(BEN, BEN), painters());
        for (int at = 0; at < 1024; at++) {
            byte was = both.get(at % 32, at / 32);
            boolean blue = was != Texel.BARE && Texel.color(was) == 11;
            assertEquals(blue ? was : Texel.BARE, paint.get(KEY).get(at % 32, at / 32));
        }
    }

    /** Ben's paint looks just as Anna's did, and is still his. */
    @Test
    void undoLeavesTheSamePaintByAnother() {
        stroke(ANNA, RED);
        byte[] texels = copyBytes();
        stroke(BEN, ERASE);
        stroke(BEN, RED);
        assertArrayEquals(texels, copyBytes());
        undo(ANNA);
        assertArrayEquals(texels, copyBytes());
        assertEquals(List.of(BEN, BEN), painters());
    }

    @Test
    void undoBringsBackWhatAnotherPaintedMeanwhile() {
        stroke(ANNA, RED);
        stroke(BEN, ERASE);
        stroke(BEN, BLUE);
        byte[] bens = copyBytes();
        stroke(ANNA, RED);
        undo(ANNA);
        assertArrayEquals(bens, copyBytes());
    }

    /** Only Ben's paint is left, so nobody may take it for Anna's. */
    @Test
    void paintLeftAfterAnUndoIsByWhoPaintedIt() {
        histories.begin(ANNA);
        spray(ANNA, LEFT);
        stroke(BEN, RIGHT);
        spray(ANNA, BELOW);
        assertEquals(List.of(ANNA, ANNA), painters());
        undo(ANNA);
        assertEquals(List.of(BEN, BEN), painters());
        assertEquals(11, Texel.color(paint.get(KEY).get(27, 5)));
    }

    @Test
    void anUndoneCleaningGivesThePaintBackToItsPainter() {
        stroke(ANNA, RED);
        byte[] before = paint.save();
        stroke(BEN, ERASE);
        assertTrue(paint.isEmpty());
        undo(BEN);
        assertArrayEquals(before, paint.save());
    }

    /** The empty record is dropped by its loader, and a new one has the usual size. */
    @Test
    void anUndoneCleaningKeepsTheSizeOfItsCanvas() {
        paint = new ChunkPaint(16);
        stroke(ANNA, RED);
        byte[] before = paint.save();
        stroke(BEN, ERASE);
        paint = new ChunkPaint(32);
        undo(BEN);
        assertArrayEquals(before, paint.save());
    }

    @Test
    void aStrokeGoesOnAfterItsCanvasChangedSize() {
        paint = new ChunkPaint(16);
        histories.begin(ANNA);
        spray(ANNA, RED);
        paint = new ChunkPaint(32);
        spray(ANNA, RED);
        undo(ANNA);
        assertTrue(paint.isEmpty());
    }

    @Test
    void aStrokeSurvivesItsCanvasChangingSizeAndBack() {
        histories.begin(ANNA);
        ChunkPaint small = new ChunkPaint(16);
        paint = small;
        spray(ANNA, RED);
        stroke(BEN, BLUE);
        paint = new ChunkPaint(32);
        stroke(BEN, BLUE);
        paint = small;
        spray(ANNA, BLUE);
        spray(ANNA, RED);
        undo(BEN);
        undo(ANNA);
        undo(BEN);
        histories.forget(ANNA);
        assertEquals(0, histories.size());
    }

    @Test
    void aLongStrokeKeepsItsNewestPart() {
        histories.begin(ANNA);
        for (int at = 0; at < 300; at++) {
            sprayAt(ANNA, place(at), RED);
            sprayAt(ANNA, place(at), Spot.cleaning(Spot.Tool.WATER, 128, 128, 9, 1, at));
        }
        assertEquals(Histories.MOST_CANVASES, histories.size());
        undo(ANNA);
        assertEquals(300 - Histories.MOST_CANVASES, paint.count());
        assertEquals(0, histories.size());
    }

    @Test
    void strokesAreLimitedAndGoWithTheirPlayer() {
        for (int at = 0; at < 50; at++) {
            histories.begin(ANNA);
            sprayAt(ANNA, place(at), RED);
        }
        assertEquals(Histories.MOST_STROKES, histories.size());
        histories.forget(ANNA);
        assertEquals(0, histories.size());
    }

    /** Cara's eraser keeps the face bare, so undoing Ben's stroke needs no room. */
    @Test
    void aFullChunkOnlyRefusesPaintThatWouldShow() {
        UUID cara = new UUID(5, 6);
        histories.begin(BEN);
        sprayAt(ANNA, place(0), RED);
        sprayAt(BEN, place(0), BLUE);
        sprayAt(cara, place(0), ERASE);
        for (int at = 1; at <= ChunkPaint.MOST_CANVASES; at++) {
            paint.paint(place(at), ANNA, RED, new Patch(ANNA, new Track()));
        }
        undo(BEN);
        assertEquals(1, histories.undo(cara, (key, patch) -> paint.undo(key, patch)));
    }

    @Test
    void whatCannotBeUndoneNowCanBeLater() {
        histories.begin(BEN);
        sprayAt(ANNA, place(0), RED);
        sprayAt(ANNA, place(1), RED);
        histories.begin(BEN);
        sprayAt(BEN, place(0), ERASE);
        sprayAt(BEN, place(1), ERASE);
        for (int at = 2; paint.count() < ChunkPaint.MOST_CANVASES - 1; at++) {
            paint.paint(place(at), ANNA, RED, new Patch(ANNA, new Track()));
        }
        assertEquals(1, histories.undo(BEN, (key, patch) -> paint.undo(key, patch)));
        paint.remove(place(2));
        assertEquals(0, histories.undo(BEN, (key, patch) -> paint.undo(key, patch)));
        assertTrue(paint.get(place(0)) != null && paint.get(place(1)) != null);
    }

    /** Anna's first paint is all that is left, whoever undid what before. */
    @Test
    void ownershipHoldsOverSeveralUndos() {
        stroke(ANNA, LEFT);
        stroke(BEN, RIGHT);
        stroke(ANNA, BELOW);
        undo(BEN);
        assertEquals(List.of(ANNA, ANNA), painters());
        undo(ANNA);
        assertEquals(List.of(ANNA, ANNA), painters());
    }

    @Test
    void theLastPainterIsWhoPaintedLastOfWhatIsLeft() {
        stroke(ANNA, LEFT);
        stroke(BEN, RIGHT);
        stroke(ANNA, BELOW);
        undo(ANNA);
        assertEquals(List.of(ANNA, BEN), painters());
    }

    @Test
    void paintIsItsPaintersAgainOnceWhatCoveredItIsUndone() {
        stroke(ANNA, RED);
        stroke(BEN, BLUE);
        undo(BEN);
        undo(ANNA);
        assertTrue(paint.isEmpty());
    }

    /** Anna holds the button while Ben paints over her, and goes on over his. */
    @Test
    void anUndoneStrokeNeverComesBack() {
        histories.begin(ANNA);
        spray(ANNA, RED);
        stroke(BEN, new Spot(100, 128, 90, 11, false, 7, 5));
        spray(ANNA, RED);
        undo(ANNA);
        undo(BEN);
        assertTrue(paint.isEmpty());
    }

    /** Anna's newest paint is erased, so of what is left Ben's is the last. */
    @Test
    void erasedPaintDoesNotCountForWhoWasLast() {
        stroke(ANNA, LEFT);
        stroke(BEN, RIGHT);
        stroke(ANNA, new Spot(128, 128, 20, 14, false, 7, 1));
        UUID cara = new UUID(5, 6);
        stroke(cara, Spot.cleaning(Spot.Tool.ERASER, 128, 128, 40, 1, 0));
        stroke(cara, BELOW);
        undo(cara);
        assertEquals(List.of(ANNA, BEN), painters());
    }

    @Test
    void aStrokeOfAnotherSizeIsGivenUpInAFullChunk() {
        paint = new ChunkPaint(16);
        stroke(ANNA, RED);
        paint = new ChunkPaint(32);
        for (int at = 0; at < ChunkPaint.MOST_CANVASES; at++) {
            paint.paint(place(at), BEN, RED, new Patch(BEN, new Track()));
        }
        undo(ANNA);
        assertEquals(0, histories.size());
    }

    /** Cara's paint looks just as Anna's did, so nothing changes to see as it goes. */
    @Test
    void ownershipFollowsAnUndoThatShowsNothing() {
        UUID cara = new UUID(5, 6);
        stroke(ANNA, RED);
        stroke(BEN, Spot.cleaning(Spot.Tool.ERASER, 100, 128, 30, 1, 0));
        stroke(cara, RED);
        undo(BEN);
        undo(cara);
        assertEquals(List.of(ANNA, ANNA), painters());
    }

    @Test
    void whoErasesIsNotCreditedWithWhatIsLeft() {
        stroke(ANNA, LEFT);
        stroke(BEN, RIGHT);
        stroke(new UUID(5, 6), Spot.cleaning(Spot.Tool.ERASER, 30, 40, 40, 1, 0));
        assertEquals(List.of(BEN, BEN), painters());
    }

    @Test
    void noPaintIsLeftOfAnUndoneStrokeThatWasWashed() {
        stroke(ANNA, RED);
        stroke(BEN, Spot.cleaning(Spot.Tool.WATER, 100, 128, 90, 2, 5));
        assertEquals(List.of(ANNA, ANNA), painters());
        undo(ANNA);
        assertTrue(paint.isEmpty());
    }

    @Test
    void aLongStrokeKeepsWhatItCameBackTo() {
        histories.begin(ANNA);
        for (int at = 0; at < Histories.MOST_CANVASES; at++) {
            sprayAt(ANNA, place(at), LEFT);
        }
        sprayAt(ANNA, place(0), RIGHT);
        sprayAt(ANNA, place(Histories.MOST_CANVASES), LEFT);
        undo(ANNA);
        assertEquals(null, paint.get(place(0)));
        assertTrue(paint.get(place(1)) != null);
    }

    @Test
    void aStrokeAfterAnUndoIsItsOwn() {
        stroke(ANNA, LEFT);
        byte[] before = paint.save();
        stroke(ANNA, RIGHT);
        undo(ANNA);
        assertTrue(spray(ANNA, BELOW));
        undo(ANNA);
        assertArrayEquals(before, paint.save());
        undo(ANNA);
        assertTrue(spray(ANNA, BELOW));
        undo(ANNA);
        assertTrue(paint.isEmpty());
    }

    @Test
    void aStrokeThatDoesNothingCostsNoHistory() {
        for (int at = 0; at < Histories.MOST_STROKES; at++) {
            histories.begin(ANNA);
            sprayAt(ANNA, place(at), RED);
        }
        for (int at = 0; at < 5; at++) {
            histories.begin(ANNA);
            assertFalse(sprayAt(ANNA, place(100), ERASE));
        }
        assertEquals(Histories.MOST_STROKES, histories.size());
    }

    @Test
    void whatWasRemovedForGoodStaysGone() {
        stroke(ANNA, RED);
        stroke(BEN, Spot.cleaning(Spot.Tool.ERASER, 100, 128, 30, 1, 0));
        paint.remove(KEY);
        histories.forgetPlace(KEY);
        undo(BEN);
        undo(ANNA);
        assertTrue(paint.isEmpty());
        assertEquals(0, histories.size());
    }

    /** The chunk was cleaned, then painted at another size. */
    @Test
    void aStrokeOfAnotherSizeDoesNotBlockOlderOnes() {
        histories.begin(ANNA);
        sprayAt(ANNA, place(3), RED);
        ChunkPaint other = paint;
        paint = new ChunkPaint(16);
        stroke(ANNA, RED);
        paint = other;
        undo(ANNA);
        assertEquals(1, paint.count());
        undo(ANNA);
        assertTrue(paint.isEmpty());
    }

    private static int place(int at) {
        return ChunkPaint.key(at % 16, at / 256, at / 16 % 16, 1);
    }

    private void stroke(UUID painter, Spot spot) {
        histories.begin(painter);
        assertTrue(spray(painter, spot));
    }

    private boolean spray(UUID painter, Spot spot) {
        return sprayAt(painter, KEY, spot);
    }

    private boolean sprayAt(UUID painter, int key, Spot spot) {
        return histories.record(painter, key, patch -> paint.paint(key, painter, spot, patch));
    }

    private void undo(UUID painter) {
        assertEquals(0, histories.undo(painter, (key, patch) -> paint.undo(key, patch)));
        assertFalse(paint.isEmpty() && paint.count() > 0);
    }

    private List<UUID> painters() {
        return List.of(paint.firstPainter(KEY), paint.lastPainter(KEY));
    }

    private Canvas copy() {
        return ChunkPaint.load(paint.save()).get(KEY);
    }

    private byte[] copyBytes() {
        byte[] texels = new byte[1024];
        copy().copyTo(texels);
        return texels;
    }
}

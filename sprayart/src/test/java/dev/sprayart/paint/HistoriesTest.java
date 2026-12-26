package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Undoing takes back a player's own strokes and nobody else's. */
final class HistoriesTest {
    private static final UUID ANNA = new UUID(1, 2);
    private static final UUID BEN = new UUID(3, 4);
    private static final UUID CARA = new UUID(5, 6);
    private static final UUID DAN = new UUID(7, 8);
    private static final int KEY = ChunkPaint.key(5, -60, 7, 3);
    private static final Spot RED = new Spot(100, 128, 90, 14, 5, 5);
    private static final Spot BLUE = new Spot(160, 128, 90, 11, 5, 6);
    private static final Spot ERASE = Spot.cleaning(Spot.Tool.ERASER, 128, 128, 128, 1, 0);
    private static final Spot LEFT = new Spot(30, 40, 25, 14, 5, 1);
    private static final Spot RIGHT = new Spot(220, 40, 25, 11, 5, 2);
    private static final Spot BELOW = new Spot(30, 220, 25, 14, 5, 3);
    private final Histories<Integer> histories = new Histories<>();
    private final ChunkPaint paint = new ChunkPaint();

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
    void undoLeavesWhatIsFarAway() {
        for (int at = 1; at <= 3; at++) {
            histories.begin(ANNA);
            sprayAt(ANNA, place(at), RED);
        }
        assertFalse(histories.undo(ANNA, key -> key == place(9), paint::undo));
        assertEquals(3, paint.keys().size());
        assertTrue(histories.undo(ANNA, key -> key == place(2), paint::undo));
        assertEquals(Set.of(place(1), place(3)), paint.keys());
        // The newest one is still to be undone, but goes on no more.
        sprayAt(ANNA, place(4), RED);
        undo(ANNA);
        assertEquals(Set.of(place(1), place(3)), paint.keys());
        undo(ANNA);
        undo(ANNA);
        assertTrue(paint.isEmpty());
        assertEquals(0, histories.size());
    }

    /** A stroke that is partly near goes as a whole. */
    @Test
    void undoTakesAllOfAStroke() {
        histories.begin(ANNA);
        sprayAt(ANNA, place(1), RED);
        sprayAt(ANNA, place(2), RED);
        assertTrue(histories.undo(ANNA, key -> key == place(1), paint::undo));
        assertTrue(paint.isEmpty());
    }

    @Test
    void undoLeavesWhatAnotherPaintedOverIt() {
        stroke(ANNA, RED);
        stroke(BEN, BLUE);
        Canvas both = copy();
        undo(ANNA);
        assertEquals(Set.of(BEN), painters());
        for (int at = 0; at < 1024; at++) {
            int was = both.get(at % 32, at / 32);
            boolean blue = was != Texel.BARE && Texel.paint(was) == 11;
            assertEquals(blue ? was : Texel.BARE, paint.get(KEY).get(at % 32, at / 32));
        }
    }

    /** Ben's paint looks just as Anna's did, and is still his. */
    @Test
    void undoLeavesTheSamePaintByAnother() {
        stroke(ANNA, RED);
        int[] texels = copyTexels();
        stroke(BEN, ERASE);
        stroke(BEN, RED);
        assertArrayEquals(texels, copyTexels());
        undo(ANNA);
        assertArrayEquals(texels, copyTexels());
        assertEquals(Set.of(BEN), painters());
    }

    @Test
    void undoBringsBackWhatAnotherPaintedMeanwhile() {
        stroke(ANNA, RED);
        stroke(BEN, ERASE);
        stroke(BEN, BLUE);
        int[] bens = copyTexels();
        stroke(ANNA, RED);
        undo(ANNA);
        assertArrayEquals(bens, copyTexels());
    }

    /** Only Ben's paint is left, so nobody may take it for Anna's. */
    @Test
    void paintLeftAfterAnUndoIsByWhoPaintedIt() {
        histories.begin(ANNA);
        spray(ANNA, LEFT);
        stroke(BEN, RIGHT);
        spray(ANNA, BELOW);
        assertEquals(Set.of(ANNA, BEN), painters());
        undo(ANNA);
        assertEquals(Set.of(BEN), painters());
        assertEquals(11, Texel.paint(paint.get(KEY).get(27, 5)));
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

    /** Anna's first paint is all that is left, whoever undid what before. */
    @Test
    void ownershipHoldsOverSeveralUndos() {
        stroke(ANNA, LEFT);
        stroke(BEN, RIGHT);
        stroke(ANNA, BELOW);
        undo(BEN);
        assertEquals(Set.of(ANNA), painters());
        undo(ANNA);
        assertEquals(Set.of(ANNA), painters());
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
        stroke(BEN, new Spot(100, 128, 90, 11, 5, 5));
        spray(ANNA, RED);
        undo(ANNA);
        undo(BEN);
        assertTrue(paint.isEmpty());
    }

    /** Cara's paint looks just as Anna's did, so nothing changes to see as it goes. */
    @Test
    void ownershipFollowsAnUndoThatShowsNothing() {
        stroke(ANNA, RED);
        stroke(BEN, Spot.cleaning(Spot.Tool.ERASER, 100, 128, 30, 1, 0));
        stroke(CARA, RED);
        undo(BEN);
        undo(CARA);
        assertEquals(Set.of(ANNA), painters());
    }

    @Test
    void whoErasesIsNotCreditedWithWhatIsLeft() {
        stroke(ANNA, LEFT);
        stroke(BEN, RIGHT);
        stroke(CARA, Spot.cleaning(Spot.Tool.ERASER, 30, 40, 40, 1, 0));
        assertEquals(Set.of(BEN), painters());
    }

    @Test
    void noPaintIsLeftOfAnUndoneStrokeThatWasWashed() {
        stroke(ANNA, RED);
        stroke(BEN, Spot.cleaning(Spot.Tool.WATER, 100, 128, 90, 2, 5));
        assertEquals(Set.of(ANNA), painters());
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

    /** What Cara washed bare stays bare, as with an eraser. Where Ben alone did, there was nothing left for her. */
    @Test
    void undoingLightWaterLeavesBareWhatAnotherWashedBare() {
        stroke(ANNA, RED);
        stroke(BEN, Spot.cleaning(Spot.Tool.WATER, 128, 128, 128, 3, 1));
        int[] leftToCara = copyTexels();
        histories.begin(CARA);
        for (int puff = 0; puff < 300; puff++) {
            spray(CARA, Spot.cleaning(Spot.Tool.WATER, 128, 128, 128, 3, 2 + puff));
        }
        assertTrue(paint.isEmpty());
        undo(BEN);
        int[] back = copyTexels();
        for (int at = 0; at < 1024; at++) {
            assertTrue(leftToCara[at] == Texel.BARE || back[at] == Texel.BARE);
        }
    }

    /** Dan is gone, so what he washed off is taken for good, also where a stroke below is undone. */
    @Test
    void waterOfWhoLeftStaysTaken() {
        Spot water = Spot.cleaning(Spot.Tool.WATER, 128, 128, 100, 2, 1);
        stroke(ANNA, RED);
        stroke(BEN, ERASE);
        stroke(BEN, new Spot(100, 128, 90, 11, 5, 5));
        stroke(CARA, water);
        stroke(DAN, water);
        int shown = Texel.coverage(paint.get(KEY).get(16, 16));
        histories.forget(DAN);
        undo(BEN);
        undo(BEN);
        assertEquals(14, Texel.paint(paint.get(KEY).get(16, 16)));
        assertEquals(shown, Texel.coverage(paint.get(KEY).get(16, 16)));
    }

    @Test
    void whatTheCallerLeavesBeStaysForGoodAndHoldsNothingUp() {
        histories.begin(ANNA);
        sprayAt(ANNA, place(0), RED);
        histories.begin(ANNA);
        sprayAt(ANNA, place(1), RED);
        assertTrue(histories.undo(ANNA, place -> true, (key, patch) -> { }));
        undo(ANNA);
        assertEquals(Set.of(place(1)), paint.keys());
        assertFalse(histories.undo(ANNA, place -> true, paint::undo));
        assertEquals(0, histories.size());
    }

    /** The block turns out to be another one just as a stroke is undone on it. */
    @Test
    void aPlaceMayBeForgottenWhileItIsUndone() {
        histories.begin(ANNA);
        for (int at = 0; at < 3; at++) {
            sprayAt(ANNA, place(at), RED);
            sprayAt(BEN, place(at), BLUE);
        }
        histories.undo(ANNA, place -> true, (key, patch) -> {
            if (key == place(1)) {
                paint.remove(key);
                histories.forgetPlace(key);
            } else {
                paint.undo(key, patch);
            }
        });
        assertEquals(Set.of(place(0), place(2)), paint.keys());
        undo(BEN);
        assertTrue(paint.isEmpty());
        assertEquals(0, histories.size());
    }

    @Test
    void aStrokeAfterItsOnlyBlockBrokeIsItsOwn() {
        stroke(ANNA, RED);
        histories.begin(ANNA);
        sprayAt(ANNA, place(0), RED);
        paint.remove(place(0));
        histories.forgetPlace(place(0));
        sprayAt(ANNA, place(1), RED);
        undo(ANNA);
        assertEquals(Set.of(KEY), paint.keys());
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
        return histories.record(painter, key, patch -> paint.paint(key, spot, patch));
    }

    private void undo(UUID painter) {
        histories.undo(painter, place -> true, paint::undo);
        assertFalse(paint.isEmpty() && paint.count() > 0);
    }

    /** Whose paint is on the canvas. */
    private Set<UUID> painters() {
        Canvas canvas = paint.get(KEY);
        Set<UUID> painters = new HashSet<>();
        for (int at = 0; at < 1024; at++) {
            if (canvas.get(at % 32, at / 32) != Texel.BARE) {
                painters.add(canvas.painter(at % 32, at / 32));
            }
        }
        return painters;
    }

    private Canvas copy() {
        return ChunkPaint.load(paint.save()).get(KEY);
    }

    private int[] copyTexels() {
        Canvas canvas = copy();
        int[] texels = new int[1024];
        for (int at = 0; at < 1024; at++) {
            texels[at] = canvas.get(at % 32, at / 32);
        }
        return texels;
    }
}

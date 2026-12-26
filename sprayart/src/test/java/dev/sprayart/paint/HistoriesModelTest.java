package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Random painting, cleaning and undoing by several players, against a slow model that keeps every write. It checks
 * every texel and whose it is, also after saving and loading.
 */
final class HistoriesModelTest {
    private static final int PLACES = 2;
    private static final int STEPS = 400;

    /** One change of one texel by a stroke: water that takes some coverage, or else a cell that hides the rest. */
    private record Write(Object stroke, long cell, int taken) {
    }

    private final Histories<Integer> histories = new Histories<>();
    private ChunkPaint paint = new ChunkPaint();
    private final List<List<Write>> writes = new ArrayList<>();
    private final Map<UUID, Deque<Object>> strokes = new HashMap<>();
    private final Map<UUID, Object> current = new HashMap<>();
    /** A stroke is made by one tool, as taking another in hand ends it. */
    private final Map<UUID, Spot.Tool> tools = new HashMap<>();
    private final Set<String> seen = new HashSet<>();

    @Test
    void undoingTakesOutTheStrokeAndNothingElse() {
        Set<String> seen = new HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            HistoriesModelTest game = new HistoriesModelTest();
            game.play(seed);
            seen.addAll(game.seen);
        }
        assertTrue(seen.containsAll(Set.of("oldest stroke dropped", "undone below paint", "undone below water",
            "water of a player who left")), "only " + seen);
    }

    private void play(int seed) {
        Random random = new Random(seed);
        for (int at = 0; at < PLACES * Canvas.TEXELS; at++) {
            writes.add(new ArrayList<>());
        }
        int players = 2 + random.nextInt(3);
        // In some games strokes are short and seldom undone, so that the oldest are dropped.
        int undoing = seed % 3 == 0 ? 1 : 3;
        for (int step = 0; step < STEPS; step++) {
            UUID player = new UUID(0, 1 + random.nextInt(players));
            int action = random.nextInt(20);
            if (action < 13) {
                spray(player, random);
            } else if (action < 19 - undoing) {
                histories.begin(player);
                current.remove(player);
            } else if (action < 19) {
                undo(player);
            } else {
                restOrLeave(player, random.nextInt(5));
            }
            check("seed " + seed + ", step " + step);
        }
    }

    private void restOrLeave(UUID player, int what) {
        if (what == 0) {
            histories.forget(player);
            strokes.getOrDefault(player, new ArrayDeque<>()).forEach(this::settle);
            strokes.remove(player);
            current.remove(player);
        } else if (what == 1) {
            paint = ChunkPaint.load(paint.save());
        } else {
            paint.rest();
        }
    }

    private void spray(UUID player, Random random) {
        int place = random.nextInt(PLACES);
        int u = random.nextInt(256);
        int v = random.nextInt(256);
        int radius = 20 + random.nextInt(100);
        Spot spot = switch (random.nextInt(4)) {
            case 0 -> Spot.cleaning(Spot.Tool.ERASER, u, v, radius, 1, 0);
            case 1 -> Spot.cleaning(Spot.Tool.WATER, u, v, radius, 3, random.nextInt());
            default -> new Spot(u, v, radius, random.nextInt(3) + 16 * random.nextInt(3), 1 + random.nextInt(5),
                random.nextInt());
        };
        if (tools.put(player, spot.tool()) != spot.tool()) {
            histories.begin(player);
            current.remove(player);
        }
        long[] before = cells(place);
        histories.record(player, place, patch -> paint.paint(place, spot, patch));
        long[] after = cells(place);
        for (int at = 0; at < after.length; at++) {
            if (before[at] != after[at]) {
                Object stroke = current.computeIfAbsent(player, id -> begin(player));
                write(writes.get(place * Canvas.TEXELS + at), stroke, after[at], spot.tool() == Spot.Tool.WATER);
            }
        }
    }

    /** Water that leaves the wall bare hides what was there, just as the eraser does. */
    private static void write(List<Write> texel, Object stroke, long cell, boolean water) {
        boolean hides = !water || cell == 0;
        texel.removeIf(write -> write.stroke == stroke);
        texel.add(new Write(stroke, cell, hides ? 0 : coverage(look(texel)) - coverage(cell)));
    }

    private static int coverage(long cell) {
        return Texel.coverage(Canvas.texel(cell));
    }

    private static long look(List<Write> texel) {
        long look = 0;
        for (Write write : texel) {
            look = write.taken > 0 ? thinned(look, write.taken) : write.cell;
        }
        return look;
    }

    /** In a cell the coverage is lowest, so taking some off leaves the paint and the painter. */
    private static long thinned(long cell, int taken) {
        return coverage(cell) <= taken ? 0 : cell - taken;
    }

    /** Water of a stroke that can't be undone any more goes with the stroke below it. */
    private void settle(Object stroke) {
        writes.forEach(texel -> soak(texel, stroke));
    }

    private void soak(List<Write> texel, Object stroke) {
        for (int at = texel.size() - 1; at > 0; at--) {
            Write water = texel.get(at);
            if (water.stroke == stroke && water.taken > 0) {
                Write under = texel.get(at - 1);
                texel.set(at - 1, new Write(under.stroke, under.taken > 0 ? 0 : thinned(under.cell, water.taken),
                    under.taken > 0 ? under.taken + water.taken : 0));
                texel.remove(at);
                seen.add("water of a player who left");
            }
        }
    }

    private Object begin(UUID player) {
        Deque<Object> own = strokes.computeIfAbsent(player, id -> new ArrayDeque<>());
        Object stroke = new Object();
        own.addLast(stroke);
        if (own.size() > Histories.MOST_STROKES) {
            settle(own.removeFirst());
            seen.add("oldest stroke dropped");
        }
        return stroke;
    }

    private void undo(UUID player) {
        histories.undo(player, place -> true, paint::undo);
        current.remove(player);
        Deque<Object> own = strokes.get(player);
        if (own == null || own.isEmpty()) {
            return;
        }
        Object stroke = own.removeLast();
        writes.forEach(texel -> takeOut(texel, stroke));
    }

    private void takeOut(List<Write> texel, Object stroke) {
        for (int at = 0; at < texel.size() - 1; at++) {
            if (texel.get(at).stroke == stroke) {
                seen.add(texel.get(at + 1).taken > 0 ? "undone below water" : "undone below paint");
            }
        }
        texel.removeIf(write -> write.stroke == stroke);
    }

    private void check(String when) {
        for (int place = 0; place < PLACES; place++) {
            long[] expected = new long[Canvas.TEXELS];
            for (int at = 0; at < expected.length; at++) {
                expected[at] = look(writes.get(place * Canvas.TEXELS + at));
            }
            assertArrayEquals(expected, cells(place), when + ", place " + place);
        }
    }

    private long[] cells(int place) {
        Canvas canvas = paint.get(place);
        return canvas == null ? new long[Canvas.TEXELS] : canvas.cells().clone();
    }
}

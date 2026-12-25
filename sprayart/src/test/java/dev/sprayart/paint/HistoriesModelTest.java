package dev.sprayart.paint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Random painting, cleaning and undoing by several players, against a slow model that keeps every write. */
final class HistoriesModelTest {
    private static final int SIZE = 16;
    private static final int PLACES = 2;

    /** One change of one texel by a stroke: water that takes some coverage, or else a value that hides the rest. */
    private record Write(Object stroke, UUID painter, byte value, byte taken, int time) {
    }

    private final Histories<Integer> histories = new Histories<>();
    private final ChunkPaint paint = new ChunkPaint(SIZE);
    private final List<List<Write>> writes = new ArrayList<>();
    private final Map<UUID, Deque<Object>> strokes = new HashMap<>();
    private final Map<UUID, Object> current = new HashMap<>();
    /** Whether every painter on a canvas is known: not once nobody can undo anything there, but until it is bare. */
    private final boolean[] known = {true, true};
    private int time;
    private int paintersChecked;

    @Test
    void undoingIsAsIfTheStrokeHadNeverBeen() {
        int checked = 0;
        for (int seed = 0; seed < 150; seed++) {
            HistoriesModelTest game = new HistoriesModelTest();
            game.play(seed);
            checked += game.paintersChecked;
        }
        assertTrue(checked > 10_000, "painters were compared only " + checked + " times");
    }

    private void play(int seed) {
        Random random = new Random(seed);
        for (int at = 0; at < PLACES * SIZE * SIZE; at++) {
            writes.add(new ArrayList<>());
        }
        int players = 2 + random.nextInt(3);
        for (int step = 0; step < 300; step++) {
            String when = "seed " + seed + ", step " + step;
            UUID player = new UUID(0, random.nextInt(players));
            int action = random.nextInt(20);
            if (action < 13) {
                spray(player, random);
            } else if (action < 16) {
                histories.begin(player);
                current.remove(player);
            } else if (action < 19) {
                undo(player);
            } else if (random.nextInt(5) == 0) {
                histories.forget(player);
                strokes.getOrDefault(player, new ArrayDeque<>()).forEach(this::settle);
                strokes.remove(player);
                current.remove(player);
            }
            time++;
            check(when);
            checkAllPainters(when);
        }
    }

    private void checkAllPainters(String when) {
        for (int place = 0; place < PLACES; place++) {
            known[place] = paint.get(place) == null || known[place] && isLive(place);
            if (known[place] && paint.get(place) != null) {
                checkPainters(place, when);
            }
        }
    }

    private boolean isLive(int place) {
        List<Object> live = strokes.values().stream().flatMap(Deque::stream).toList();
        return writesOn(place).stream().flatMap(List::stream).anyMatch(write -> live.contains(write.stroke));
    }

    private List<List<Write>> writesOn(int place) {
        return writes.subList(place * SIZE * SIZE, (place + 1) * SIZE * SIZE);
    }

    private void spray(UUID player, Random random) {
        int place = random.nextInt(PLACES);
        int u = random.nextInt(256);
        int v = random.nextInt(256);
        int radius = 20 + random.nextInt(100);
        Spot spot = switch (random.nextInt(4)) {
            case 0 -> Spot.cleaning(Spot.Tool.ERASER, u, v, radius, 1, 0);
            case 1 -> Spot.cleaning(Spot.Tool.WATER, u, v, radius, 3, random.nextInt());
            default -> new Spot(u, v, radius, random.nextInt(3), false, 1 + random.nextInt(7), random.nextInt());
        };
        byte[] before = texels(place);
        histories.record(player, place, patch -> paint.paint(place, player, spot, patch));
        byte[] after = texels(place);
        for (int at = 0; at < after.length; at++) {
            if (before[at] != after[at]) {
                Object stroke = current.computeIfAbsent(player, id -> begin(player));
                write(writes.get(place * SIZE * SIZE + at), stroke, player, after[at], spot.tool() == Spot.Tool.WATER);
            }
        }
    }

    private void write(List<Write> texel, Object stroke, UUID player, byte value, boolean water) {
        Write top = texel.isEmpty() ? null : texel.get(texel.size() - 1);
        boolean hides = !water || top != null && top.stroke == stroke && top.taken == 0;
        texel.removeIf(write -> write.stroke == stroke);
        texel.add(new Write(stroke, player, value, hides ? 0 : Texel.taken(look(texel), value), time));
    }

    private static byte look(List<Write> texel) {
        byte look = Texel.BARE;
        for (Write write : texel) {
            look = write.taken > 0 ? Texel.washed(look, write.taken) : write.value;
        }
        return look;
    }

    /** Water of a stroke that can't be undone any more goes with the stroke below it. */
    private void settle(Object stroke) {
        writes.forEach(texel -> soak(texel, stroke));
    }

    private static void soak(List<Write> texel, Object stroke) {
        for (int at = texel.size() - 1; at > 0; at--) {
            Write water = texel.get(at);
            if (water.stroke == stroke && water.taken > 0) {
                Write under = texel.get(at - 1);
                byte taken = under.taken > 0 ? (byte) (under.taken + water.taken) : 0;
                byte value = Texel.washed(under.value, water.taken);
                texel.set(at - 1, new Write(under.stroke, under.painter, value, taken, under.time));
                texel.remove(at);
            }
        }
    }

    private Object begin(UUID player) {
        Deque<Object> own = strokes.computeIfAbsent(player, id -> new ArrayDeque<>());
        Object stroke = new Object();
        own.addLast(stroke);
        if (own.size() > Histories.MOST_STROKES) {
            settle(own.removeFirst());
        }
        return stroke;
    }

    private void undo(UUID player) {
        assertEquals(0, histories.undo(player, (key, patch) -> paint.undo(key, patch)));
        current.remove(player);
        Deque<Object> own = strokes.get(player);
        if (own == null || own.isEmpty()) {
            return;
        }
        Object stroke = own.removeLast();
        writes.forEach(texel -> texel.removeIf(write -> write.stroke == stroke));
    }

    private static Write paintOn(List<Write> texel) {
        return texel.stream().filter(write -> write.taken == 0).reduce((below, above) -> above).orElseThrow();
    }

    private void checkPainters(int place, String when) {
        List<Write> left = writesOn(place).stream().filter(texel -> look(texel) != Texel.BARE)
            .map(HistoriesModelTest::paintOn).sorted(Comparator.comparingInt(Write::time)).toList();
        assertEquals(left.get(0).painter, paint.firstPainter(place), "first painter, " + when);
        assertEquals(left.get(left.size() - 1).painter, paint.lastPainter(place), "last painter, " + when);
        paintersChecked++;
    }

    private void check(String when) {
        for (int place = 0; place < PLACES; place++) {
            byte[] expected = new byte[SIZE * SIZE];
            List<List<Write>> texels = writesOn(place);
            for (int at = 0; at < expected.length; at++) {
                expected[at] = look(texels.get(at));
            }
            assertArrayEquals(expected, texels(place), when + ", place " + place);
        }
    }

    private byte[] texels(int place) {
        byte[] texels = new byte[SIZE * SIZE];
        Canvas canvas = paint.get(place);
        if (canvas != null) {
            canvas.copyTo(texels);
        }
        return texels;
    }
}

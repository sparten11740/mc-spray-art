package dev.sprayart.paint;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Every player's last strokes, to be undone one at a time, newest first. They are kept in memory alone, at most about
 * 2 MB a player.
 *
 * @param <P> what names a canvas in the world
 */
public final class Histories<P> {
    public static final int MOST_STROKES = 20;
    /** Over all strokes of a player together. Of a longer stroke, the newest part can be undone. */
    public static final int MOST_CANVASES = 128;
    private final Map<UUID, Strokes<P>> players = new HashMap<>();
    private final Map<P, Track> tracks = new HashMap<>();

    /** Starts a stroke, as the player presses the button. It counts from its first change on. */
    public void begin(UUID player) {
        Strokes<P> own = players.get(player);
        if (own != null) {
            own.open = false;
        }
    }

    /**
     * Makes a change to a canvas as part of the player's stroke.
     *
     * @param change notes in the patch what it does, and says whether it did anything
     */
    public boolean record(UUID player, P place, Predicate<Patch> change) {
        Strokes<P> own = players.get(player);
        Patch known = own != null && own.open ? own.all.getLast().get(place) : null;
        if (known != null) {
            boolean changed = change.test(known);
            if (changed) {
                // The newest change is the last to be forgotten.
                own.all.getLast().remove(place);
                own.all.getLast().put(place, known);
            }
            return changed;
        }
        Track track = tracks.getOrDefault(place, new Track());
        Patch patch = new Patch(player, track);
        boolean changed = change.test(patch);
        if (!patch.isEmpty()) {
            tracks.put(place, track);
            track.patches().add(patch);
            keep(players.computeIfAbsent(player, id -> new Strokes<>()), place, patch);
        }
        return changed;
    }

    /**
     * Undoes the player's newest stroke. How many canvases it could not be undone on, which stay to be tried again.
     *
     * @param undo undoes one canvas, and says whether it is done with, even where nothing was left to undo
     */
    public int undo(UUID player, BiPredicate<P, Patch> undo) {
        Strokes<P> own = players.get(player);
        if (own == null) {
            return 0;
        }
        own.open = false;
        Map<P, Patch> stroke = own.all.getLast();
        for (Map.Entry<P, Patch> each : List.copyOf(stroke.entrySet())) {
            if (undo.test(each.getKey(), each.getValue())) {
                stroke.remove(each.getKey());
                letGo(each.getKey(), each.getValue());
            }
        }
        int refused = stroke.size();
        removeEmpty(player);
        return refused;
    }

    /** Forgets a player who left. */
    public void forget(UUID player) {
        Strokes<P> own = players.remove(player);
        if (own != null) {
            own.all.forEach(stroke -> stroke.forEach(this::letGo));
        }
    }

    /** Forgets a canvas whose paint was taken off or whose block changed, so that no undo can bring it back. */
    public void forgetPlace(P place) {
        Track track = tracks.remove(place);
        if (track != null) {
            track.patches().forEach(patch -> forget(place, patch.owner()));
        }
    }

    private void forget(P place, UUID player) {
        Strokes<P> own = players.get(player);
        if (own != null) {
            own.all.forEach(stroke -> stroke.remove(place));
            removeEmpty(player);
        }
    }

    /** How many canvases can be undone, over all players. */
    int size() {
        return tracks.values().stream().mapToInt(track -> track.patches().size()).sum();
    }

    private void keep(Strokes<P> own, P place, Patch patch) {
        if (!own.open) {
            own.open = true;
            own.all.addLast(new LinkedHashMap<>());
            if (own.all.size() > MOST_STROKES) {
                own.all.removeFirst().forEach(this::letGo);
            }
        }
        own.all.getLast().put(place, patch);
        if (own.all.stream().mapToInt(Map::size).sum() > MOST_CANVASES) {
            Map<P, Patch> oldest = own.all.getFirst();
            P first = oldest.keySet().iterator().next();
            letGo(first, oldest.remove(first));
            if (oldest.isEmpty()) {
                own.all.removeFirst();
            }
        }
    }

    private void letGo(P place, Patch patch) {
        Track track = tracks.get(place);
        patch.settle();
        track.release(patch);
        if (track.patches().isEmpty()) {
            tracks.remove(place);
        }
    }

    private void removeEmpty(UUID player) {
        Strokes<P> own = players.get(player);
        Map<P, Patch> newest = own.all.getLast();
        own.all.removeIf(Map::isEmpty);
        if (own.all.isEmpty()) {
            players.remove(player);
        } else if (own.all.getLast() != newest) {
            own.open = false;
        }
    }

    /** One player's strokes. */
    private static final class Strokes<P> {
        /** Oldest first, none of them empty. */
        private final Deque<Map<P, Patch>> all = new ArrayDeque<>();
        /** Whether the newest one goes on. */
        private boolean open;
    }
}

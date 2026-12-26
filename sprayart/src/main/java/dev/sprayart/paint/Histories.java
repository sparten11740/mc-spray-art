package dev.sprayart.paint;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Every player's last strokes, to be undone one at a time, newest first. They are kept in memory alone, about 1.5 MB
 * for a player at the limits below, and up to twice that where strokes lie on others.
 *
 * @param <P> what names a canvas in the world
 */
public final class Histories<P> {
    public static final int MOST_STROKES = 20;
    /** Over all strokes of a player together. Of a longer stroke, the newest part can be undone. */
    public static final int MOST_CANVASES = 128;
    private final Map<UUID, Strokes<P>> players = new HashMap<>();
    private final Map<P, Track> tracks = new HashMap<>();

    /**
     * Starts a stroke, as the player presses the button. It is made with one tool, and counts from its first change on.
     */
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
            track.patches.add(patch);
            keep(players.computeIfAbsent(player, id -> new Strokes<>()), place, patch);
        }
        return changed;
    }

    /**
     * Undoes the newest of the player's strokes that has a canvas nearby, all of it. Whether there was one.
     *
     * @param nearby tells which canvases are
     * @param undo undoes one canvas, or leaves it be, and then that part of the stroke stays for good
     */
    public boolean undo(UUID player, Predicate<P> nearby, BiConsumer<P, Patch> undo) {
        Strokes<P> own = players.get(player);
        Map<P, Patch> stroke = own == null ? null : own.takeNewest(nearby);
        if (stroke == null) {
            return false;
        }
        own.open = false;
        removeEmpty(player);
        stroke.forEach(undo);
        stroke.forEach(this::letGo);
        return true;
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
            track.patches.forEach(patch -> forget(place, patch.owner()));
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
        return tracks.values().stream().mapToInt(track -> track.patches.size()).sum();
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
        patch.settle();
        patch.track().patches.remove(patch);
        if (patch.track().patches.isEmpty()) {
            tracks.remove(place, patch.track());
        }
    }

    private void removeEmpty(UUID player) {
        Strokes<P> own = players.get(player);
        Map<P, Patch> newest = own.all.peekLast();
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

        /** Takes out the newest that has a canvas nearby, or gives null where none has. */
        private Map<P, Patch> takeNewest(Predicate<P> nearby) {
            for (Iterator<Map<P, Patch>> newest = all.descendingIterator(); newest.hasNext();) {
                Map<P, Patch> stroke = newest.next();
                if (stroke.keySet().stream().anyMatch(nearby)) {
                    newest.remove();
                    return stroke;
                }
            }
            return null;
        }
    }
}

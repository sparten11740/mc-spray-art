package dev.sprayart.paint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Every canvas in a chunk, as the server keeps and saves it. Canvases rest packed, and one is unpacked only to be
 * changed or looked at. Loading and saving never fail, as a loader may drop the paint, or the chunk, where they do.
 * What can't be read is kept and written back as it was. Only the server's thread may use it.
 */
public final class ChunkPaint {
    /** As many as painting fills a chunk with. Undoing may bring back more, and so many still load. */
    public static final int MOST_CANVASES = 1024;
    public static final int FACES = 6;
    /** No canvas has more bytes to send. */
    public static final int LONGEST_LOOK = Look.LONGEST;
    private static final int VERSION = 1;
    private static final int LOWEST = -2048;
    /** The number that a save has for a painter nobody knows. */
    private static final int UNKNOWN = 0xFFFF;
    private final SortedMap<Integer, Entry> entries = new TreeMap<>();
    /** The whole chunk's bytes, where they can't be read at all. Null otherwise. */
    private byte[] unreadable;

    /** One canvas. */
    private static final class Entry {
        /** Null once the open one has changed. */
        private PackedCanvas packed;
        /** Null at rest, and where it can't be read. */
        private Canvas open;

        private PackedCanvas packed() {
            return packed == null ? PackedCanvas.of(open) : packed;
        }

        private Canvas open() {
            if (open == null) {
                open = packed == null ? new Canvas() : packed.unpack();
            }
            return open;
        }
    }

    /**
     * Where a canvas is in its chunk.
     *
     * @param x the block's place in the chunk, from 0 to 15, as z
     * @param y the block's height in the world
     * @param face the face's index in the game's own order of directions
     */
    public static int key(int x, int y, int z, int face) {
        if (((x | z) & ~15) != 0 || y < LOWEST || y >= -LOWEST || face < 0 || face >= FACES) {
            throw new IllegalArgumentException("No face " + face + " at " + x + " " + y + " " + z);
        }
        return y - LOWEST << 11 | z << 7 | x << 3 | face;
    }

    public static int x(int key) {
        return key >> 3 & 15;
    }

    public static int y(int key) {
        return (key >> 11) + LOWEST;
    }

    public static int z(int key) {
        return key >> 7 & 15;
    }

    public static int face(int key) {
        return key & 7;
    }

    /** Whether a number from outside names a canvas. */
    public static boolean validKey(int key) {
        return key >= 0 && key < -LOWEST * 2 << 11 && face(key) < FACES;
    }

    public int count() {
        return entries.size();
    }

    /** Whether there is nothing to save. */
    public boolean isEmpty() {
        return entries.isEmpty() && unreadable == null;
    }

    /** Whether this version can work with the chunk's paint. Where it can't, nothing here changes. */
    public boolean isReadable() {
        return unreadable == null;
    }

    /** The canvases that there are, and no copy of them. */
    public Set<Integer> keys() {
        return Collections.unmodifiableSet(entries.keySet());
    }

    /**
     * The canvas there to look at now and not to keep, or null where there is none that can be read. One that nobody
     * paints is unpacked for the caller alone, so looking at a wall leaves nothing unpacked.
     */
    public Canvas get(int key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return null;
        }
        return entry.open == null ? entry.packed.unpack() : entry.open;
    }

    /** The canvas as clients are sent it, or null where there is none. The bytes must not be changed. */
    public byte[] look(int key) {
        Entry entry = entries.get(key);
        return entry == null ? null : entry.packed().look();
    }

    /**
     * Puts a spot on a canvas, made where there was none. Whether any texel changed. None does where the chunk is full
     * or what is there can't be read. A canvas left bare goes.
     *
     * @param patch notes what changed, to be undone, and whose it is
     */
    public boolean paint(int key, Spot spot, Patch patch) {
        return hasRoom(key) && change(key, canvas -> spot.paint(canvas, patch));
    }

    /** Whether there is a canvas, or may be one. */
    public boolean hasRoom(int key) {
        return entries.containsKey(key) || entries.size() < MOST_CANVASES;
    }

    /**
     * Undoes a stroke's part on a canvas, but for what others painted since. Whether that changed anything. The caller
     * must know that the block is still the one painted on.
     */
    public boolean undo(int key, Patch patch) {
        return change(key, patch::undo);
    }

    /**
     * Takes off what one painter painted on a canvas, or everyone where that is null. Whether there was any.
     *
     * @param patch notes what went, to be undone
     */
    public boolean clear(int key, UUID painter, Patch patch) {
        return entries.containsKey(key) && change(key, canvas -> canvas.clear(painter, patch));
    }

    /** How many texels each painter has on a canvas, most first, and those of nobody known under null. */
    public Map<UUID, Integer> painters(int key) {
        Canvas canvas = get(key);
        Map<UUID, Integer> texels = new HashMap<>();
        if (canvas != null) {
            Arrays.stream(canvas.cells()).filter(cell -> cell != 0)
                .forEach(cell -> texels.merge(Painters.painter(Canvas.painter(cell)), 1, Integer::sum));
        }
        Map<UUID, Integer> sorted = new LinkedHashMap<>();
        texels.entrySet().stream().sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
            .forEach(painter -> sorted.put(painter.getKey(), painter.getValue()));
        return sorted;
    }

    private boolean change(int key, Predicate<Canvas> change) {
        if (!validKey(key)) {
            throw new IllegalArgumentException("Not a key: " + key);
        }
        if (unreadable != null) {
            return false;
        }
        Entry known = entries.get(key);
        Entry entry = known == null ? new Entry() : known;
        Canvas canvas = entry.open();
        if (canvas == null || !change.test(canvas)) {
            return false;
        }
        entry.packed = null;
        if (canvas.isBare()) {
            entries.remove(key);
        } else {
            entries.put(key, entry);
        }
        return true;
    }

    /**
     * Takes the paint off for good, once the histories forgot the place, even paint that can't be read, as its block
     * is gone. Whether there was any.
     */
    public boolean remove(int key) {
        return entries.remove(key) != null;
    }

    /**
     * Has the paint on a side of a block go along to where the block is moved, perhaps in another chunk. Whether there
     * was any. What is there can't be undone any more, as the histories know it by its old place.
     *
     * @param to the paint of that chunk
     * @param toKey the key there of the side that this one is then
     */
    public boolean move(int key, ChunkPaint to, int toKey, Turn turn) {
        if (to.unreadable != null || !entries.containsKey(key)) {
            return false;
        }
        Entry entry = entries.remove(key);
        Face face = Face.of(face(key));
        Canvas before = turn.turns(face) ? entry.open() : null;
        if (before != null) {
            entry.open = turn.canvas(face, before);
            entry.packed = null;
        }
        to.entries.put(toKey, entry);
        return true;
    }

    /** Packs every canvas that was opened. Call it at the end of a tick in which any was painted or undone on. */
    public void rest() {
        for (Entry entry : entries.values()) {
            entry.packed = entry.packed();
            entry.open = null;
        }
    }

    /** The bytes to save. Open canvases stay open, as the game may save in the middle of a tick. */
    public byte[] save() {
        if (unreadable != null) {
            return unreadable;
        }
        Map<Integer, PackedCanvas> packed = new LinkedHashMap<>();
        entries.forEach((key, entry) -> packed.put(key, entry.packed()));
        Map<Integer, Integer> numbers = number(packed);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeShort(numbers.size());
            for (int painter : numbers.keySet()) {
                UUID id = Painters.painter(painter);
                out.writeLong(id.getMostSignificantBits());
                out.writeLong(id.getLeastSignificantBits());
            }
            out.writeShort(packed.size());
            for (Map.Entry<Integer, PackedCanvas> each : packed.entrySet()) {
                out.writeInt(each.getKey());
                each.getValue().write(out, painter -> numbers.getOrDefault(painter, UNKNOWN));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Numbers for the painters of this chunk alone, as many as a save can tell apart. */
    private static Map<Integer, Integer> number(Map<Integer, PackedCanvas> canvases) {
        Map<Integer, Integer> numbers = new LinkedHashMap<>();
        canvases.values().stream().flatMapToInt(canvas -> Arrays.stream(canvas.painters())).distinct()
            .filter(painter -> painter != Painters.UNKNOWN).limit(UNKNOWN)
            .forEach(painter -> numbers.put(painter, numbers.size()));
        return numbers;
    }

    /** Paint from what was saved. Bytes that are broken, or of a newer format, are kept to be saved again. */
    public static ChunkPaint load(byte[] bytes) {
        ChunkPaint paint = new ChunkPaint();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            paint.read(in);
        } catch (IOException e) {
            paint.entries.clear();
            paint.unreadable = bytes;
        }
        return paint;
    }

    private void read(DataInputStream in) throws IOException {
        int version = in.readUnsignedByte();
        if (version != VERSION) {
            throw new IOException("format " + version);
        }
        int[] painters = new int[in.readUnsignedShort()];
        for (int number = 0; number < painters.length; number++) {
            painters[number] = Painters.number(new UUID(in.readLong(), in.readLong()));
        }
        int count = in.readUnsignedShort();
        for (int read = 0; read < count; read++) {
            Entry entry = new Entry();
            int key = in.readInt();
            entry.packed = PackedCanvas.read(in, number -> number < painters.length ? painters[number]
                : Painters.UNKNOWN);
            entries.put(key, entry);
        }
        // One on no block costs only itself.
        entries.keySet().removeIf(key -> !validKey(key));
        if (in.read() >= 0) {
            throw new IOException("more than was said");
        }
    }
}

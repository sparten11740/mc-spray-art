package dev.sprayart.paint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Every canvas in a chunk, as the server keeps and saves it. Canvases rest packed, and one is unpacked only to be
 * changed or looked at. Loading and saving never fail, as a loader may drop the paint, or the chunk, where they do.
 * What can't be read is kept and written back as it was. Only the server's thread may use it.
 */
public final class ChunkPaint {
    /** As many as a chunk may hold. */
    public static final int MOST_CANVASES = 1024;
    public static final int FACES = 6;
    private static final int VERSION = 1;
    private static final int LOWEST = -2048;
    /** The index of a painter nobody knows, also where the table is full. */
    private static final int UNKNOWN = 0xFFFF;

    /** One canvas: packed, or open while it is worked on, or packed for good where it can't be read. */
    private static final class Entry {
        private byte[] packed;
        private Canvas open;
        private int first = UNKNOWN;
        private int last = UNKNOWN;
    }

    /** Fixed as long as there is a canvas. */
    private int size;
    private final List<UUID> painters = new ArrayList<>();
    private final SortedMap<Integer, Entry> entries = new TreeMap<>();
    /** The whole chunk's bytes, where they can't be read at all. Null otherwise. */
    private byte[] unreadable;

    /** @param size the texels across each of its canvases */
    public ChunkPaint(int size) {
        if (!Canvas.supports(size)) {
            throw new IllegalArgumentException("No canvas of " + size + " texels");
        }
        this.size = size;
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

    private static boolean validKey(int key) {
        return key >= 0 && key < -LOWEST * 2 << 11 && face(key) < FACES;
    }

    public int size() {
        return size;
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
        return entry.open == null ? Packing.unpack(entry.packed, size) : entry.open;
    }

    /** The canvas there as it is packed, to be sent whole, or null where there is none. It must not be changed. */
    public byte[] packed(int key) {
        Entry entry = entries.get(key);
        return entry == null ? null : packed(entry);
    }

    /**
     * Puts a spot on a canvas, made where there was none. Whether any texel changed. None does where the chunk is full
     * or what is there can't be read. A canvas left bare goes.
     *
     * @param patch notes what changed, to be undone
     */
    public boolean paint(int key, UUID painter, Spot spot, Patch patch) {
        patch.begin(firstPainter(key), lastPainter(key));
        Objects.requireNonNull(painter, "painter");
        if (!entries.containsKey(key) && entries.size() >= MOST_CANVASES
            || !change(key, canvas -> spot.paint(canvas, patch))) {
            return false;
        }
        credit(key, patch);
        return true;
    }

    /**
     * Undoes a stroke's part on a canvas, but for what others painted since. What is left is by who painted it. The
     * caller must know that the block is still the one painted on.
     *
     * @return whether the patch is done with; not where a canvas it brings back finds the chunk full. One of another
     *     size than the chunk has by now can never be undone, so it is done with
     */
    public boolean undo(int key, Patch patch) {
        if (patch.isEmpty()) {
            return true;
        }
        if (unreadable == null && entries.isEmpty()) {
            size = patch.size();
        }
        if (size != patch.size()) {
            return true;
        }
        boolean full = !entries.containsKey(key) && entries.size() >= MOST_CANVASES;
        if (unreadable != null || full && patch.bringsBack()) {
            return false;
        }
        change(key, patch::undo);
        credit(key, patch);
        return true;
    }

    /** Notes by whom the paint is that is left on a canvas. */
    private void credit(int key, Patch patch) {
        Entry entry = entries.get(key);
        if (entry != null && entry.open != null) {
            Track.Painters painters = patch.painters(entry.open);
            entry.first = indexOf(painters.first());
            entry.last = indexOf(painters.last());
        }
    }

    private boolean change(int key, Predicate<Canvas> change) {
        if (!validKey(key)) {
            throw new IllegalArgumentException("Not a key: " + key);
        }
        Entry old = entries.get(key);
        if (unreadable != null) {
            return false;
        }
        Entry entry = old == null ? new Entry() : old;
        if (old == null) {
            entry.open = new Canvas(size);
        }
        Canvas canvas = open(entry);
        if (canvas == null || !change.test(canvas)) {
            return false;
        }
        entry.packed = null;
        if (old == null) {
            entries.put(key, entry);
        }
        if (canvas.isBare()) {
            entries.remove(key);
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

    /** Who painted there first, or null where nobody knows. */
    public UUID firstPainter(int key) {
        Entry entry = entries.get(key);
        return entry == null ? null : painter(entry.first);
    }

    /** Who painted there last, or null where nobody knows. */
    public UUID lastPainter(int key) {
        Entry entry = entries.get(key);
        return entry == null ? null : painter(entry.last);
    }

    /**
     * Packs every canvas that was opened, and forgets what changed in it. Call it at the end of a tick, once the
     * changes were sent.
     */
    public void rest() {
        for (Entry entry : entries.values()) {
            entry.packed = packed(entry);
            entry.open = null;
        }
    }

    private static byte[] packed(Entry entry) {
        return entry.packed == null ? Packing.pack(entry.open) : entry.packed;
    }

    private Canvas open(Entry entry) {
        if (entry.open == null) {
            entry.open = Packing.unpack(entry.packed, size);
        }
        return entry.open;
    }

    private UUID painter(int index) {
        return index < painters.size() ? painters.get(index) : null;
    }

    private int indexOf(UUID painter) {
        if (painter == null) {
            return UNKNOWN;
        }
        int index = painters.indexOf(painter);
        if (index < 0 && painters.size() < UNKNOWN) {
            index = painters.size();
            painters.add(painter);
        }
        return index < 0 ? UNKNOWN : index;
    }

    /** The bytes to save. Open canvases stay open, as the game may save in the middle of a tick. */
    public byte[] save() {
        if (unreadable != null) {
            return unreadable;
        }
        compact();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeByte(size);
            out.writeShort(painters.size());
            for (UUID painter : painters) {
                out.writeLong(painter.getMostSignificantBits());
                out.writeLong(painter.getLeastSignificantBits());
            }
            out.writeShort(entries.size());
            for (Map.Entry<Integer, Entry> each : entries.entrySet()) {
                write(out, each.getKey(), each.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Forgets painters whose paint is all gone, and numbers the others anew. */
    private void compact() {
        List<Integer> used = entries.values().stream().flatMap(entry -> Stream.of(entry.first, entry.last))
            .filter(index -> index != UNKNOWN).distinct().sorted().toList();
        if (used.size() == painters.size()) {
            return;
        }
        for (Entry entry : entries.values()) {
            entry.first = entry.first == UNKNOWN ? UNKNOWN : Collections.binarySearch(used, entry.first);
            entry.last = entry.last == UNKNOWN ? UNKNOWN : Collections.binarySearch(used, entry.last);
        }
        List<UUID> left = used.stream().map(painters::get).toList();
        painters.clear();
        painters.addAll(left);
    }

    private static void write(DataOutputStream out, int key, Entry entry) throws IOException {
        byte[] packed = packed(entry);
        out.writeInt(key);
        out.writeShort(entry.first);
        out.writeShort(entry.last);
        out.writeShort(packed.length);
        out.write(packed);
    }

    /** Paint from what was saved. Bytes that are broken, or of a newer format, are kept to be saved again. */
    public static ChunkPaint load(byte[] bytes) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            return read(in);
        } catch (IOException | IllegalArgumentException e) {
            ChunkPaint kept = new ChunkPaint(Canvas.DETAIL);
            kept.unreadable = bytes;
            return kept;
        }
    }

    private static ChunkPaint read(DataInputStream in) throws IOException {
        int version = in.readUnsignedByte();
        if (version != VERSION) {
            throw new IOException("format " + version);
        }
        ChunkPaint paint = new ChunkPaint(in.readUnsignedByte());
        int painters = in.readUnsignedShort();
        for (int read = 0; read < painters; read++) {
            paint.painters.add(new UUID(in.readLong(), in.readLong()));
        }
        int count = in.readUnsignedShort();
        if (count > MOST_CANVASES) {
            throw new IOException(count + " canvases");
        }
        for (int read = 0; read < count; read++) {
            paint.readEntry(in);
        }
        if (paint.entries.size() != count || in.read() >= 0) {
            throw new IOException("a canvas twice, or more than was said");
        }
        return paint;
    }

    /** An index beyond the table stays unknown, or a painter added later would be taken for its own. */
    private int known(int index) {
        return index < painters.size() ? index : UNKNOWN;
    }

    private void readEntry(DataInputStream in) throws IOException {
        int key = in.readInt();
        Entry entry = new Entry();
        entry.first = known(in.readUnsignedShort());
        entry.last = known(in.readUnsignedShort());
        entry.packed = new byte[in.readUnsignedShort()];
        in.readFully(entry.packed);
        if (!validKey(key)) {
            throw new IOException("not a key: " + key);
        }
        entries.put(key, entry);
    }
}

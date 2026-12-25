package dev.sprayart.paint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A number for each painter this process has met, so that a texel can name its painter in a few bits. A save has its
 * own numbers. Any thread may ask, as chunks are loaded on several.
 */
final class Painters {
    /** The number of a painter nobody knows. */
    static final int UNKNOWN = 0;
    private static final Map<UUID, Integer> NUMBERS = new HashMap<>();
    private static final List<UUID> PAINTERS = new ArrayList<>(Arrays.asList((UUID) null));

    private Painters() {
    }

    static synchronized int number(UUID painter) {
        Integer known = NUMBERS.get(painter);
        if (known != null) {
            return known;
        }
        PAINTERS.add(painter);
        NUMBERS.put(painter, PAINTERS.size() - 1);
        return PAINTERS.size() - 1;
    }

    /** Null for the unknown one. */
    static synchronized UUID painter(int number) {
        return PAINTERS.get(number);
    }
}

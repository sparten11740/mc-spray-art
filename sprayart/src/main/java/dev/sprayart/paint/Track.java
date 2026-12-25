package dev.sprayart.paint;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The strokes on one canvas that can be undone. With what each patch knows to be below its own change, a texel has its
 * strokes in a stack, and any of them can be taken out.
 */
final class Track {
    final Set<Patch> patches = new LinkedHashSet<>();
    /** By texel, the stroke that changed it last, or null where none of these did. */
    final Patch[] top = new Patch[Canvas.TEXELS];
}

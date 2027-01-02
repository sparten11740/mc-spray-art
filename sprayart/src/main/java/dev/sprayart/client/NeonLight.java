package dev.sprayart.client;

import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.PaintedChunk;
import dev.sprayart.paint.Glow;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The light of neon paint on what is around it, where another mod is there to cast it. Nothing is done for it without
 * one, and next to nothing while neither the neon nor the camera moves on.
 */
public final class NeonLight {
    /** Casts light in a level until it is given other light, or the level is left. */
    public interface Lamps {
        /** Whether it does so at the moment. */
        boolean areOn();

        void cast(ClientLevel level, Map<Glow.Cell, Glow> glows);
    }

    /** The light is worked out again once in so many ticks at most. */
    private static final int EVERY = 5;
    /** Farther than this, in blocks, neon is only bright itself. Light would go through walls there. */
    private static final double FAR = 48;
    /** How far the camera goes, in blocks, before other neon may be near. */
    private static final double MOVED = 4;
    /** However much neon there is, it has no more lights than this. */
    private static final int MOST = 48;
    /** So many canvases are searched for neon in a tick, as a mural that comes into view has thousands. */
    private static final int LOOKS = 60;
    private static final long NEVER = -1;
    private static volatile Lamps lamps;
    private final ClientPaint paint;
    /** What the light was worked out for. */
    private long version = NEVER;

    NeonLight(ClientPaint paint) {
        this.paint = paint;
    }

    /** Called as the mod starts, on any thread. */
    public static void castThrough(Lamps cast) {
        lamps = cast;
    }

    /** Whether there is anything to cast it. */
    static boolean mayShine() {
        return lamps != null;
    }

    void tick(ClientLevel level, long tick) {
        if (!mayShine() || !lamps.areOn()) {
            version = NEVER;
            return;
        }
        paint.searchForNeon(LOOKS);
        if (tick % EVERY != 0 || paint.neonVersion() == version && !hasMoved()) {
            return;
        }
        version = paint.neonVersion();
        Map<Glow.Cell, Glow> glows = new HashMap<>();
        Map<Glow.Cell, Vec3> eyes = new HashMap<>();
        for (PaintedChunk chunk : paint.chunks()) {
            chunk.litFrom = chunk.eye;
            chunk.canvases.values().forEach(canvas -> gather(glows, eyes, canvas));
        }
        lamps.cast(level, Glow.nearest(glows, MOST, FAR, (cell, glow) -> away(glow, eyes.get(cell))));
    }

    private static double away(Glow glow, Vec3 eye) {
        return glow.distance(eye.x, eye.y, eye.z);
    }

    /** Whether the camera is elsewhere than it was, also as seen from a ship that moves. */
    private boolean hasMoved() {
        return paint.chunks().stream().anyMatch(chunk -> chunk.litFrom == null
            || chunk.eye.distanceToSqr(chunk.litFrom) >= MOVED * MOVED);
    }

    /** @param eyes where the camera is as seen from there, which is another place for each ship */
    private static void gather(Map<Glow.Cell, Glow> glows, Map<Glow.Cell, Vec3> eyes, ClientCanvas canvas) {
        if (canvas.glow != null && canvas.shown && canvas.away() < FAR) {
            glows.computeIfAbsent(canvas.cell, cell -> new Glow()).add(canvas.glow);
            eyes.put(canvas.cell, canvas.chunk.eye);
        }
    }
}

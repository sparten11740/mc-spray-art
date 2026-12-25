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
    private Vec3 camera;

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
        Vec3 at = PaintClient.camera();
        if (tick % EVERY != 0 || paint.neonVersion() == version && at.distanceToSqr(camera) < MOVED * MOVED) {
            return;
        }
        version = paint.neonVersion();
        camera = at;
        lamps.cast(level, Glow.nearest(gather(at), MOST, FAR, at.x, at.y, at.z));
    }

    private Map<Glow.Cell, Glow> gather(Vec3 at) {
        Map<Glow.Cell, Glow> glows = new HashMap<>();
        for (PaintedChunk chunk : paint.chunks()) {
            chunk.canvases.values().forEach(canvas -> gather(glows, canvas, at));
        }
        return glows;
    }

    private static void gather(Map<Glow.Cell, Glow> glows, ClientCanvas canvas, Vec3 at) {
        if (canvas.glow != null && canvas.shown && canvas.pos.distToCenterSqr(at) < FAR * FAR) {
            glows.computeIfAbsent(canvas.cell, cell -> new Glow()).add(canvas.glow);
        }
    }
}

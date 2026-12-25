package dev.sprayart.client;

import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Glow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The light of neon paint on what is around it, where another mod is there to cast it. Nothing is done for it without
 * one, and little while neither the paint nor the camera moves on.
 */
public final class NeonLight {
    /** Casts light in a level until it is given other light, or the level is left. */
    public interface Lamps {
        void cast(ClientLevel level, Map<Glow.Cell, Glow> glows);
    }

    /** It is looked after once in so many ticks. */
    private static final int EVERY = 5;
    /** Farther than this, in blocks, neon is only bright itself. */
    private static final double FAR = 64;
    /** How far the camera goes, in blocks, before other neon may be near. */
    private static final double MOVED = 4;
    /** However much neon there is, it has no more lights than this. */
    private static final int MOST = 64;
    /** So many canvases are searched for neon at a time, as a mural that comes into view has thousands. */
    private static final int LOOKS = 60;
    private static volatile Lamps lamps;
    private final ClientPaint paint;
    /** What the light was worked out for. Another level has another version too. */
    private long version = -1;
    private Vec3 camera;

    NeonLight(ClientPaint paint) {
        this.paint = paint;
    }

    /** Called as the mod starts, on any thread. */
    public static void castThrough(Lamps cast) {
        lamps = cast;
    }

    void tick(ClientLevel level, long tick) {
        if (lamps == null || tick % EVERY != 0) {
            return;
        }
        Vec3 at = PaintClient.camera();
        if (paint.version() == version && at.distanceToSqr(camera) < MOVED * MOVED) {
            return;
        }
        List<ClientCanvas> near = paint.chunks().stream().flatMap(chunk -> chunk.canvases.values().stream())
            .filter(canvas -> canvas.shown && canvas.pos.distToCenterSqr(at) < FAR * FAR).toList();
        near.stream().filter(canvas -> canvas.glowStale).limit(LOOKS).forEach(NeonLight::look);
        Map<Glow.Place, Glow> glows = new HashMap<>();
        near.stream().filter(canvas -> canvas.glow != null).forEach(canvas -> glows.put(canvas.place, canvas.glow));
        lamps.cast(level, Glow.joined(glows, MOST));
        camera = at;
        // What was not searched yet is next time, as if the paint had changed.
        version = near.stream().anyMatch(canvas -> canvas.glowStale) ? -1 : paint.version();
    }

    private static void look(ClientCanvas canvas) {
        Canvas look = Canvas.unpack(canvas.look);
        canvas.glow = look == null ? null : Glow.of(look, canvas.place);
        canvas.glowStale = false;
    }
}

package dev.sprayart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.PaintedChunk;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Glint;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else
import net.minecraft.client.renderer.RenderType;
//? if >=26.2 {
/*import net.minecraft.util.LightCoordsUtil;
*///?} else
import net.minecraft.client.renderer.LevelRenderer;

/**
 * Draws the canvases near the camera, each a square just before its block's face, all in one go. Neon is on a square of
 * its own there, as bright in the dark as by day.
 */
final class PaintRenderer {
    /** Farther than this, in blocks, a texel is less than a pixel. */
    private static final double FAR = 128;
    /** A chunk's canvases are looked at again once in so many ticks. */
    private static final int LOOK_EVERY = 5;
    /** The most light there is, both from blocks and from the sky, and no shade. */
    private static final int BRIGHT = 0xF000F0;
    private static final int WHITE = 255;
    /** Glitter flashes no farther away than this, in blocks. A star there is a few pixels. */
    private static final double GLINTS_FAR = 16;
    /** How much of a canvas a star takes, and of the atlas. */
    private static final double STAR = (double) Glint.SIDE / Canvas.SIZE;
    private static final float STAR_IN_ATLAS = (float) STAR / PaintAtlas.ACROSS;
    /** How far before the paint it is, in blocks, so that neither flickers. */
    private static final double LIFT = 0.002;
    /** In seconds. The clock starts over, as large numbers are coarse. */
    private static final double HOUR = 3600;
    private final ClientPaint paint;
    private final PaintAtlas atlas;
    /** What is drawn this frame. */
    private final List<ClientCanvas> seen = new ArrayList<>();

    PaintRenderer(ClientPaint paint, PaintAtlas atlas) {
        this.paint = paint;
        this.atlas = atlas;
    }

    /** Text with an offset, as signs have it: lit and in fog like anything else, and it never flickers. */
    static RenderType type() {
        //? if >=1.21.11 {
        /*return RenderTypes.textPolygonOffset(PaintAtlas.ID);
        *///?} else
        return RenderType.textPolygonOffset(PaintAtlas.ID);
    }

    /** Looks up the light and the blocks behind the paint again, for the chunks whose turn it is. */
    void tick(ClientLevel level, long tick) {
        // Paint in view must not hang in the air until its turn comes.
        for (ClientCanvas canvas : seen) {
            if (level.getBlockState(canvas.pos) != canvas.state) {
                look(level, canvas);
            }
        }
        for (PaintedChunk chunk : paint.chunks()) {
            if ((tick + chunk.x + chunk.z) % LOOK_EVERY == 0) {
                chunk.canvases.values().forEach(canvas -> look(level, canvas));
            }
        }
    }

    private void look(ClientLevel level, ClientCanvas canvas) {
        BlockPos before = canvas.pos.relative(canvas.side);
        BlockState state = level.getBlockState(canvas.pos);
        BlockState cover = level.getBlockState(before);
        canvas.state = state;
        boolean shown = state.canOcclude() && state.isFaceSturdy(level, canvas.pos, canvas.side)
            && !(cover.canOcclude() && cover.isFaceSturdy(level, before, canvas.side.getOpposite()));
        if (shown != canvas.shown) {
            canvas.shown = shown;
            paint.changed(canvas);
        }
        //? if >=26.2 {
        /*canvas.light = LightCoordsUtil.getLightCoords(level, before);
        *///?} else if >=26.1 {
        /*canvas.light = LevelRenderer.getLightCoords(level, before);
        *///?} else
        canvas.light = LevelRenderer.getLightColor(level, before);
    }

    /** Finds what the camera may see and has it in the atlas. Whether there is any. */
    boolean prepare(Vec3 camera) {
        seen.clear();
        atlas.beginFrame();
        for (PaintedChunk chunk : paint.chunks()) {
            double dx = (chunk.x << 4) + 8 - camera.x;
            double dz = (chunk.z << 4) + 8 - camera.z;
            if (dx * dx + dz * dz < FAR * FAR) {
                chunk.canvases.values().stream()
                    .filter(canvas -> canvas.shown && isFaced(canvas, camera) && atlas.show(canvas)).forEach(seen::add);
            }
        }
        return !seen.isEmpty();
    }

    /** Whether the camera is before the face and not behind it. */
    private static boolean isFaced(ClientCanvas canvas, Vec3 camera) {
        BlockPos pos = canvas.pos;
        return (camera.x - pos.getX() - 0.5) * canvas.side.getStepX()
            + (camera.y - pos.getY() - 0.5) * canvas.side.getStepY()
            + (camera.z - pos.getZ() - 0.5) * canvas.side.getStepZ() > 0.5;
    }

    void draw(ClientLevel level, Vec3 camera, PoseStack.Pose pose, VertexConsumer out) {
        Frame frame = new Frame(camera, pose, out);
        double turns = Glint.turns(System.nanoTime() / 1e9 % HOUR, camera.x + camera.y + camera.z);
        for (ClientCanvas canvas : seen) {
            if (canvas.tile >= 0) {
                whole(frame, canvas, canvas.tile, (int) (WHITE * shade(level, canvas.side)), canvas.light);
            }
            if (canvas.neonTile >= 0) {
                whole(frame, canvas, canvas.neonTile, WHITE, BRIGHT);
            }
            if (canvas.glints.length > 0 && canvas.pos.distToCenterSqr(camera) < GLINTS_FAR * GLINTS_FAR) {
                glints(frame, canvas, turns);
            }
        }
    }

    /** What all squares of a frame have in common. A square is given in numbers, or each would leave garbage. */
    private record Frame(Vec3 camera, PoseStack.Pose pose, VertexConsumer out) {
    }

    /** A tile on all of its canvas. */
    private static void whole(Frame frame, ClientCanvas canvas, int tile, int shade, int light) {
        float left = (float) (tile % PaintAtlas.ACROSS) / PaintAtlas.ACROSS;
        float top = (float) (tile / PaintAtlas.ACROSS) / PaintAtlas.ACROSS;
        float side = 1f / PaintAtlas.ACROSS;
        corner(frame, canvas, 0, 0, 0, left, top, shade, light);
        corner(frame, canvas, 0, 1, 0, left, top + side, shade, light);
        corner(frame, canvas, 1, 1, 0, left + side, top + side, shade, light);
        corner(frame, canvas, 1, 0, 0, left + side, top, shade, light);
    }

    /** The stars that are lit now. They have no half-transparent texels, so they may be drawn before their paint. */
    private static void glints(Frame frame, ClientCanvas canvas, double turns) {
        int own = canvas.pos.hashCode();
        for (int texel : canvas.glints) {
            int star = Glint.star(own + texel, turns);
            if (star < 0) {
                continue;
            }
            double left = (double) (texel % Canvas.SIZE - Glint.SIDE / 2) / Canvas.SIZE;
            double top = (double) (texel / Canvas.SIZE - Glint.SIDE / 2) / Canvas.SIZE;
            float from = star * STAR_IN_ATLAS;
            float to = from + STAR_IN_ATLAS;
            corner(frame, canvas, left, top, LIFT, from, 0, WHITE, canvas.light);
            corner(frame, canvas, left, top + STAR, LIFT, from, STAR_IN_ATLAS, WHITE, canvas.light);
            corner(frame, canvas, left + STAR, top + STAR, LIFT, to, STAR_IN_ATLAS, WHITE, canvas.light);
            corner(frame, canvas, left + STAR, top, LIFT, to, 0, WHITE, canvas.light);
        }
    }

    private static float shade(ClientLevel level, Direction side) {
        //? if >=26.1 {
        /*return level.cardinalLighting().byFace(side);
        *///?} else
        return level.getShade(side, true);
    }

    /**
     * @param across where on the canvas it is, from 0 to 1, as is down
     * @param lift how far before the wall, in blocks
     */
    private static void corner(Frame frame, ClientCanvas canvas, double across, double down, double lift, float u,
        float v, int shade, int light) {
        BlockPos pos = canvas.pos;
        Direction side = canvas.side;
        Vec3 camera = frame.camera;
        float x = (float) (pos.getX() + canvas.face.point(0, across, down) + lift * side.getStepX() - camera.x);
        float y = (float) (pos.getY() + canvas.face.point(1, across, down) + lift * side.getStepY() - camera.y);
        float z = (float) (pos.getZ() + canvas.face.point(2, across, down) + lift * side.getStepZ() - camera.z);
        //? if >=1.21 {
        frame.out.addVertex(frame.pose, x, y, z).setColor(shade, shade, shade, WHITE).setUv(u, v).setLight(light);
        //?} else {
        /*frame.out.vertex(frame.pose.pose(), x, y, z).color(shade, shade, shade, WHITE).uv(u, v).uv2(light)
            .endVertex();
        *///?}
    }
}

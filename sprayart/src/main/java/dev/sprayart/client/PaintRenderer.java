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
    /** Below this the game draws nothing. */
    private static final int FAINT = 26;
    /** How much of a tile a star is, and how far before the paint, in blocks, so that neither flickers. */
    private static final double STAR = (double) Glint.SIDE / Canvas.SIZE;
    private static final double LIFT = 0.002;
    private static final Part WHOLE = new Part(0, 0, 1, 0);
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
            paint.changed();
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
        double seconds = System.nanoTime() / 1e9 % 3600;
        for (ClientCanvas canvas : seen) {
            if (canvas.tile >= 0) {
                int shade = (int) (WHITE * shade(level, canvas.side));
                square(new Square(canvas, canvas.tile, shade, WHITE, canvas.light), WHOLE, camera, pose, out);
            }
            if (canvas.neonTile >= 0) {
                square(new Square(canvas, canvas.neonTile, WHITE, WHITE, BRIGHT), WHOLE, camera, pose, out);
            }
            if (canvas.glints.length > 0 && canvas.pos.distToCenterSqr(camera) < GLINTS_FAR * GLINTS_FAR) {
                glints(canvas, seconds, camera, pose, out);
            }
        }
    }

    private static void glints(ClientCanvas canvas, double seconds, Vec3 camera, PoseStack.Pose pose,
        VertexConsumer out) {
        double moved = camera.x + camera.y + camera.z;
        int own = canvas.pos.hashCode();
        for (int texel : canvas.glints) {
            int alpha = (int) (WHITE * Glint.shine(own + texel, seconds, moved));
            if (alpha >= FAINT) {
                Part star = new Part((double) (texel % Canvas.SIZE - Glint.SIDE / 2) / Canvas.SIZE,
                    (double) (texel / Canvas.SIZE - Glint.SIDE / 2) / Canvas.SIZE, STAR, LIFT);
                square(new Square(canvas, PaintAtlas.STAR, WHITE, alpha, canvas.light), star, camera, pose, out);
            }
        }
    }

    /** One tile on a canvas, and how bright and how dense it is there. */
    private record Square(ClientCanvas canvas, int tile, int shade, int alpha, int light) {
    }

    /** Where on the canvas a tile's left upper part is, as wide there as in the tile, and how far before the wall. */
    private record Part(double left, double top, double side, double lift) {
    }

    private static void square(Square square, Part part, Vec3 camera, PoseStack.Pose pose, VertexConsumer out) {
        corner(square, part, 0, 0, camera, pose, out);
        corner(square, part, 0, part.side, camera, pose, out);
        corner(square, part, part.side, part.side, camera, pose, out);
        corner(square, part, part.side, 0, camera, pose, out);
    }

    private static float shade(ClientLevel level, Direction side) {
        //? if >=26.1 {
        /*return level.cardinalLighting().byFace(side);
        *///?} else
        return level.getShade(side, true);
    }

    /** @param right how far the corner is from the left upper one, in blocks, as is down */
    private static void corner(Square square, Part part, double right, double down, Vec3 camera, PoseStack.Pose pose,
        VertexConsumer out) {
        ClientCanvas canvas = square.canvas;
        BlockPos pos = canvas.pos;
        int shade = square.shade;
        double across = part.left + right;
        double below = part.top + down;
        float x = (float) (pos.getX() + canvas.face.point(0, across, below) + part.lift * canvas.side.getStepX()
            - camera.x);
        float y = (float) (pos.getY() + canvas.face.point(1, across, below) + part.lift * canvas.side.getStepY()
            - camera.y);
        float z = (float) (pos.getZ() + canvas.face.point(2, across, below) + part.lift * canvas.side.getStepZ()
            - camera.z);
        float u = (float) (square.tile % PaintAtlas.ACROSS + right) / PaintAtlas.ACROSS;
        float v = (float) (square.tile / PaintAtlas.ACROSS + down) / PaintAtlas.ACROSS;
        //? if >=1.21 {
        out.addVertex(pose, x, y, z).setColor(shade, shade, shade, square.alpha).setUv(u, v).setLight(square.light);
        //?} else {
        /*out.vertex(pose.pose(), x, y, z).color(shade, shade, shade, square.alpha).uv(u, v).uv2(square.light)
            .endVertex();
        *///?}
    }
}

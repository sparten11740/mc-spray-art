package dev.sprayart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.PaintedChunk;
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
    private static final int UNSHADED = 255;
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
        for (ClientCanvas canvas : seen) {
            if (canvas.tile >= 0) {
                int shade = (int) (UNSHADED * shade(level, canvas.side));
                square(new Square(canvas, canvas.tile, shade, canvas.light), camera, pose, out);
            }
            if (canvas.neonTile >= 0) {
                square(new Square(canvas, canvas.neonTile, UNSHADED, BRIGHT), camera, pose, out);
            }
        }
    }

    /** One tile on its canvas, and how bright it is there. */
    private record Square(ClientCanvas canvas, int tile, int shade, int light) {
    }

    private static void square(Square square, Vec3 camera, PoseStack.Pose pose, VertexConsumer out) {
        corner(square, false, false, camera, pose, out);
        corner(square, false, true, camera, pose, out);
        corner(square, true, true, camera, pose, out);
        corner(square, true, false, camera, pose, out);
    }

    private static float shade(ClientLevel level, Direction side) {
        //? if >=26.1 {
        /*return level.cardinalLighting().byFace(side);
        *///?} else
        return level.getShade(side, true);
    }

    private static void corner(Square square, boolean right, boolean bottom, Vec3 camera, PoseStack.Pose pose,
        VertexConsumer out) {
        ClientCanvas canvas = square.canvas;
        int shade = square.shade;
        float x = (float) (canvas.pos.getX() + canvas.face.corner(0, right, bottom) - camera.x);
        float y = (float) (canvas.pos.getY() + canvas.face.corner(1, right, bottom) - camera.y);
        float z = (float) (canvas.pos.getZ() + canvas.face.corner(2, right, bottom) - camera.z);
        float u = (float) (square.tile % PaintAtlas.ACROSS + (right ? 1 : 0)) / PaintAtlas.ACROSS;
        float v = (float) (square.tile / PaintAtlas.ACROSS + (bottom ? 1 : 0)) / PaintAtlas.ACROSS;
        //? if >=1.21 {
        out.addVertex(pose, x, y, z).setColor(shade, shade, shade, 255).setUv(u, v).setLight(square.light);
        //?} else
        /*out.vertex(pose.pose(), x, y, z).color(shade, shade, shade, 255).uv(u, v).uv2(square.light).endVertex();*/
    }
}

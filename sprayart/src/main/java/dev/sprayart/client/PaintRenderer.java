package dev.sprayart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.PaintedChunk;
import dev.sprayart.mc.Walls;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Glint;
import dev.sprayart.paint.Piece;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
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
 * its own there, as bright in the dark as by day. Paint on glass is seen from behind too.
 */
final class PaintRenderer {
    /** Farther than this, in blocks, a texel is less than a pixel. */
    private static final double FAR = 128;
    /** A chunk's canvases are looked at again once in so many ticks. */
    private static final int LOOK_EVERY = 5;
    /** So many new canvases are looked at in a frame, about 1 ms of work. More of a mural wait for their turn. */
    private static final int MOST_NEW = 256;
    /** The most light there is, both from blocks and from the sky, and no shade. */
    private static final int BRIGHT = 0xF000F0;
    private static final int WHITE = 255;
    private static final int CORNERS = 4;
    /** Glitter flashes no farther away than this, in blocks. A star there is a few pixels. */
    private static final double GLINTS_FAR = 16;
    /** How much of a canvas a star takes where a pixel is a texel, and of the atlas. */
    private static final double STAR = (double) Glint.SIDE / Canvas.SIZE;
    private static final float STAR_IN_ATLAS = (float) STAR / PaintAtlas.ACROSS;
    /** How far before the paint it is, in blocks, so that neither flickers. */
    private static final double LIFT = 0.002;
    /** In seconds. The clock starts over, as large numbers are coarse. */
    private static final double HOUR = 3600;
    /** Paint no farther within its block than this, in blocks, has the light from before it. */
    private static final double FLUSH = 1e-3;
    /**
     * So many parts of blocks are drawn in a frame at most, about 4 ms of work. Past a few thousand canvases on fences
     * or a mod's decorations, some of those far away are left out.
     */
    private static final int MOST_PIECES = 16_384;
    /** Chunks whose middle is closer than this, in blocks, come before the others. */
    private static final double NEAR = 40;
    private final Models models = new Models();
    private final ClientPaint paint;
    private final PaintAtlas atlas;
    /** What is drawn this frame. */
    private final List<ClientCanvas> seen = new ArrayList<>();
    private int pieces;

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
        if (models.haveChanged()) {
            paint.chunks().forEach(chunk -> chunk.canvases.values().forEach(canvas -> canvas.state = null));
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
        // One with more to it than its state, as a mod's that takes the look of another, may look new without a word.
        if (state != canvas.state || Models.BY_PLACE && state.hasBlockEntity()) {
            Surface surface = models.surface(level, state, canvas.pos, canvas.face);
            boolean moved = state != canvas.state || !Objects.equals(surface, canvas.surface);
            canvas.state = state;
            canvas.surface = surface;
            canvas.kind = Walls.kind(state);
            if (moved) {
                paint.moved(canvas);
            }
        }
        boolean covered = Walls.hides(cover, level, before, canvas.side.getOpposite());
        boolean inside = within(canvas) > FLUSH;
        boolean there = canvas.surface == null || !canvas.surface.relief().isEmpty();
        boolean shown = there && Walls.keeps(state) && (canvas.kind.isClear() || inside || !covered);
        if (shown != canvas.shown) {
            canvas.shown = shown;
            paint.changed(canvas);
        }
        // There is none in a solid block, and paint between that and glass is seen through the glass.
        BlockPos lit = covered || inside ? canvas.pos : before;
        //? if >=26.2 {
        /*canvas.light = LightCoordsUtil.getLightCoords(level, lit);
        *///?} else if >=26.1 {
        /*canvas.light = LevelRenderer.getLightCoords(level, lit);
        *///?} else
        canvas.light = LevelRenderer.getLightColor(level, lit);
    }

    /** Finds what the camera may see and has it in the atlas. Whether there is any. */
    boolean prepare(ClientLevel level, Vec3 camera) {
        // What was just sprayed is there at once.
        paint.takeNew(MOST_NEW).stream().filter(canvas -> canvas.state == null)
            .forEach(canvas -> look(level, canvas));
        seen.clear();
        pieces = 0;
        atlas.beginFrame();
        prepare(camera, 0, NEAR);
        int near = seen.size();
        prepare(camera, NEAR, FAR);
        // What is behind is drawn first, as paint may let some of it through.
        Collections.rotate(seen, -near);
        if (paint.isGuessing()) {
            // The player's own paint is on top, for as long as it is new.
            seen.sort(Comparator.comparing(canvas -> canvas.sketch.isOpen()));
        }
        return !seen.isEmpty();
    }

    /** Goes through the chunks from one distance to another. */
    private void prepare(Vec3 camera, double from, double to) {
        for (PaintedChunk chunk : paint.chunks()) {
            double away = Math.hypot((chunk.x << 4) + 8 - camera.x, (chunk.z << 4) + 8 - camera.z);
            if (away >= from && away < to) {
                prepare(chunk, camera);
            }
        }
    }

    private void prepare(PaintedChunk chunk, Vec3 camera) {
        for (ClientCanvas canvas : chunk.canvases.values()) {
            if (pieces < MOST_PIECES && canvas.shown && isSeen(canvas, camera) && atlas.show(canvas)) {
                seen.add(canvas);
                int tiles = canvas.tile >= 0 && canvas.neonTile >= 0 ? 2 : 1;
                pieces += tiles * (canvas.surface == null ? 1 : canvas.surface.relief().pieces().size());
            }
        }
    }

    /** How far within its block the farthest part of it is. */
    private static double within(ClientCanvas canvas) {
        return canvas.surface == null ? 0 : canvas.surface.relief().within();
    }

    /**
     * Whether the camera is before the face, or behind one that is seen from there, and notes which. Leaves are seen
     * from farther round than their canvas, and the game leaves out those that are turned away.
     */
    private static boolean isSeen(ClientCanvas canvas, Vec3 camera) {
        BlockPos pos = canvas.pos;
        double before = (camera.x - pos.getX() - 0.5) * canvas.side.getStepX()
            + (camera.y - pos.getY() - 0.5) * canvas.side.getStepY()
            + (camera.z - pos.getZ() - 0.5) * canvas.side.getStepZ() - 0.5 + within(canvas);
        boolean clear = canvas.kind.isClear();
        canvas.behind = clear && before < 0;
        return before > 0 || clear || canvas.surface != null && canvas.surface.relief().isSlanted();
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
        if (canvas.surface != null) {
            for (Piece piece : canvas.surface.relief().pieces()) {
                piece(frame, canvas, piece, left, top, piece.isShaded() ? shade : WHITE, light);
            }
            return;
        }
        for (int corner = 0; corner < CORNERS; corner++) {
            int across = across(canvas, corner);
            int down = down(corner);
            corner(frame, canvas, across, down, 0, left + across * side, top + down * side, shade, light);
        }
    }

    /** What a tile has of a part of a block, whose left upper corner in the atlas is given. */
    private static void piece(Frame frame, ClientCanvas canvas, Piece piece, float left, float top, int shade,
        int light) {
        BlockPos pos = canvas.pos;
        Vec3 offset = canvas.surface.offset();
        for (int number = 0; number < CORNERS; number++) {
            int corner = canvas.behind ? CORNERS - 1 - number : number;
            vertex(frame, pos.getX() + offset.x + piece.at(corner, 0), pos.getY() + offset.y + piece.at(corner, 1),
                pos.getZ() + offset.z + piece.at(corner, 2), left + (float) piece.across(corner) / PaintAtlas.ACROSS,
                top + (float) piece.down(corner) / PaintAtlas.ACROSS, shade, light);
        }
    }

    /** Whether a corner of a square is on its right, 0 or 1. From behind they go the other way round, to be seen. */
    private static int across(ClientCanvas canvas, int corner) {
        return (canvas.behind ? CORNERS - 1 - corner : corner) / 2;
    }

    /** Whether a corner of a square is at its bottom, 0 or 1. */
    private static int down(int corner) {
        return (corner + 1) / 2 % 2;
    }

    /** The stars that are lit now. They have no half-transparent texels, so they may be drawn before their paint. */
    private static void glints(Frame frame, ClientCanvas canvas, double turns) {
        int own = canvas.pos.hashCode();
        double side = STAR * canvas.pixel;
        for (int glint = 0; glint < canvas.glints.length; glint++) {
            int texel = canvas.glints[glint];
            int star = Glint.star(own + texel, turns);
            if (star < 0) {
                continue;
            }
            double left = (double) (texel % Canvas.SIZE - Glint.SIDE / 2 * canvas.pixel) / Canvas.SIZE;
            double top = (double) (texel / Canvas.SIZE - Glint.SIDE / 2 * canvas.pixel) / Canvas.SIZE;
            double out = (canvas.behind ? -LIFT : LIFT) - canvas.glintDepths[glint];
            float from = star * STAR_IN_ATLAS;
            for (int corner = 0; corner < CORNERS; corner++) {
                int across = across(canvas, corner);
                int down = down(corner);
                corner(frame, canvas, left + across * side, top + down * side, out, from + across * STAR_IN_ATLAS,
                    down * STAR_IN_ATLAS, WHITE, canvas.light);
            }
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
     * @param out how far out of the block, in blocks
     */
    private static void corner(Frame frame, ClientCanvas canvas, double across, double down, double out, float u,
        float v, int shade, int light) {
        BlockPos pos = canvas.pos;
        Direction side = canvas.side;
        Vec3 offset = canvas.surface == null ? Vec3.ZERO : canvas.surface.offset();
        vertex(frame, pos.getX() + offset.x + canvas.face.point(0, across, down) + out * side.getStepX(),
            pos.getY() + offset.y + canvas.face.point(1, across, down) + out * side.getStepY(),
            pos.getZ() + offset.z + canvas.face.point(2, across, down) + out * side.getStepZ(), u, v, shade, light);
    }

    /** A corner of a square at a place in the world. */
    private static void vertex(Frame frame, double atX, double atY, double atZ, float u, float v, int shade,
        int light) {
        float x = (float) (atX - frame.camera.x);
        float y = (float) (atY - frame.camera.y);
        float z = (float) (atZ - frame.camera.z);
        //? if >=1.21 {
        frame.out.addVertex(frame.pose, x, y, z).setColor(shade, shade, shade, WHITE).setUv(u, v).setLight(light);
        //?} else {
        /*frame.out.vertex(frame.pose.pose(), x, y, z).color(shade, shade, shade, WHITE).uv(u, v).uv2(light)
            .endVertex();
        *///?}
    }
}

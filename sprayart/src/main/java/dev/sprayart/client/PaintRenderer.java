package dev.sprayart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.PaintedChunk;
import dev.sprayart.mc.Walls;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Dent.Eye;
import dev.sprayart.paint.Dent.Window;
import dev.sprayart.paint.Dent;
import dev.sprayart.paint.Glint;
import dev.sprayart.paint.Piece;
import dev.sprayart.paint.Reach;
import java.util.ArrayList;
import java.util.Arrays;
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
    /** The same for the openings of a dent. As they hide the flat look, a rim of that would show if it were more. */
    private static final double DENT_LIFT = 0.0005;
    /** The same where the paint of the next canvas hides this one's, as the order alone does not decide everywhere. */
    private static final double NEXT_LIFT = 0.00075;
    /** A canvas and those around it. */
    private static final int AROUND = 9;
    /**
     * What is drawn is on the straight way from its place to the camera, so it looks the same and is before the block.
     * With improved transparency the game draws text without the offset that does so elsewhere.
     */
    //? if >=26.3 {
    /*private static final double NEARER = 1 - 1.0 / 2048;
    *///?} else
    private static final double NEARER = 1;
    /** In seconds. The clock starts over, as large numbers are coarse. */
    private static final double HOUR = 3600;
    /** Paint no farther within its block than this, in blocks, has the light from before it. */
    private static final double FLUSH = 1e-3;
    /**
     * So many parts of blocks are drawn in a frame at most, about 4 ms of work. Past a few thousand canvases on fences
     * or a mod's decorations, some of those far away are left out.
     */
    private static final int MOST_PIECES = 16_384;
    /** So many openings of dents are drawn in a frame at most, about 2 ms of work. The dents after that look flat. */
    private static final int MOST_OPENINGS = 8192;
    /** For so many canvases it is found in a frame how deep their paint lies, less than 1 ms of work. */
    private static final int MOST_DENTS = 8;
    /** Farther away than this, in blocks, no dent is kept. A little more than where one is seen first. */
    private static final double FORGET = Dent.FAR + 4;
    /** Chunks whose middle is closer than this, in blocks, come before the others. */
    private static final double NEAR = 40;
    /** No paint is farther away than this, in blocks, also from high above it. */
    private static final int HIGH = 512;
    /** No block of a chunk is farther from its middle than this, seen from above. */
    private static final double CHUNK = 11.4;
    /** A star on paint that is not moved. */
    private static final double[] STILL = {0, 0};
    private final Models models = new Models();
    private final ClientPaint paint;
    private final PaintAtlas atlas;
    /** How far there are tiles for all paint. */
    private final Reach reach = new Reach(PaintAtlas.SHARED, HIGH);
    /** Where the camera was in the last frame. */
    private Vec3 eyes = Vec3.ZERO;
    /** What is drawn this frame. */
    private final List<ClientCanvas> seen = new ArrayList<>();
    private int pieces;
    /** How many openings there are, by whole blocks from the camera. */
    private final int[] openings = new int[(int) Dent.FAR + 1];
    private final Window window = new Window();
    /** The canvases that are only shown flat so far. */
    private final List<ClientCanvas> flat = new ArrayList<>();
    /** The canvases around the one that is drawn now, and whether each was looked up. */
    private final ClientCanvas[] around = new ClientCanvas[AROUND];
    private final boolean[] looked = new boolean[AROUND];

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
        if (tick % LOOK_EVERY == 0) {
            shareTiles();
        }
        for (PaintedChunk chunk : paint.chunks()) {
            if ((tick + chunk.x + chunk.z) % LOOK_EVERY == 0) {
                chunk.canvases.values().forEach(canvas -> look(level, canvas));
            }
        }
    }

    /**
     * Where there are too few tiles, has the nearest paint that can be seen from here take them from all other,
     * whichever way the player looks. Otherwise paint keeps its tiles, as writing them anew takes some frames.
     */
    private void shareTiles() {
        // Most places have too little paint to look any further.
        List<ClientCanvas> all = paint.count() * 2 <= PaintAtlas.SHARED ? List.of()
            : paint.chunks().stream().flatMap(chunk -> chunk.canvases.values().stream()).toList();
        int wanted = all.stream().filter(canvas -> canvas.tiles.count() > 0 || isOpen(canvas, eyes))
            .mapToInt(canvas -> canvas.wanted).sum();
        boolean crowded = wanted > PaintAtlas.SHARED;
        if (crowded) {
            all.stream().filter(canvas -> isOpen(canvas, eyes))
                .forEach(canvas -> reach.want(away(canvas, eyes), canvas.wanted));
        }
        reach.settle();
        if (crowded) {
            all.stream().filter(canvas -> canvas.tiles.count() > 0)
                .filter(canvas -> !isOpen(canvas, eyes) || !reach.keeps(away(canvas, eyes))).forEach(atlas::free);
        }
    }

    private static double away(ClientCanvas canvas, Vec3 camera) {
        return Math.sqrt(canvas.pos.distToCenterSqr(camera));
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
                // It would hang in the air until it is worked out anew.
                canvas.dent = null;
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
        eyes = camera;
        pieces = 0;
        atlas.beginFrame();
        prepare(camera, 0, NEAR);
        int near = seen.size();
        prepare(camera, NEAR, FAR);
        // What is behind is drawn first, as paint may let some of it through.
        Collections.rotate(seen, -near);
        addDents(camera);
        prepareDents(camera);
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
            if (away >= from && away < to && reach.keeps(away - CHUNK)) {
                prepare(chunk, camera);
            }
        }
    }

    private void prepare(PaintedChunk chunk, Vec3 camera) {
        for (ClientCanvas canvas : chunk.canvases.values()) {
            double away = canvas.pos.distToCenterSqr(camera);
            if (canvas.dentTiles.count() > 0 && away > FORGET * FORGET) {
                atlas.flatten(canvas);
            }
            boolean near = canvas.tiles.count() > 0 || reach.takes(Math.sqrt(away));
            if (near && pieces < MOST_PIECES && isOpen(canvas, camera) && atlas.show(canvas)) {
                seen.add(canvas);
                pieces += canvas.tiles.count() * (canvas.surface == null ? 1 : canvas.surface.relief().pieces().size());
            }
        }
    }

    /** Has the nearest canvases first lie as deep as they do. All were there flat at once. */
    private void addDents(Vec3 camera) {
        flat.clear();
        for (ClientCanvas canvas : seen) {
            if (atlas.lacksDent(canvas) && canvas.pos.distToCenterSqr(camera) < Dent.FAR * Dent.FAR) {
                flat.add(canvas);
            }
        }
        if (flat.size() > MOST_DENTS) {
            flat.sort(Comparator.comparingDouble(canvas -> canvas.pos.distToCenterSqr(camera)));
        }
        flat.stream().limit(MOST_DENTS).filter(atlas::lacksDent).forEach(atlas::deepen);
    }

    /** Finds which dents are drawn as such: the nearest, as far as so many openings go. */
    private void prepareDents(Vec3 camera) {
        Arrays.fill(openings, 0);
        for (ClientCanvas canvas : seen) {
            canvas.eye = canvas.dent == null ? null : eye(canvas, camera);
            if (canvas.eye != null) {
                openings[(int) canvas.eye.away()] += canvas.dentTiles.count() * canvas.dent.size();
            }
        }
        int far = 0;
        for (int all = openings[0]; far < Dent.FAR && all <= MOST_OPENINGS; all += openings[far]) {
            far++;
        }
        for (ClientCanvas canvas : seen) {
            canvas.eye = canvas.eye == null ? null : canvas.eye.until(far);
        }
    }

    /** How far within its block the farthest part of it is. */
    private static double within(ClientCanvas canvas) {
        return canvas.surface == null ? 0 : canvas.surface.relief().within();
    }

    /** Whether there is anything to see of a canvas from where the camera is, whichever way it looks. */
    private static boolean isOpen(ClientCanvas canvas, Vec3 camera) {
        return canvas.shown && isSeen(canvas, camera);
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
            int shade = (int) (WHITE * shade(level, canvas.side));
            if (canvas.tiles.lit >= 0) {
                whole(frame, canvas, canvas.tiles.lit, shade, canvas.light);
            }
            if (canvas.tiles.neon >= 0) {
                whole(frame, canvas, canvas.tiles.neon, WHITE, BRIGHT);
            }
            if (canvas.eye != null) {
                dent(frame, canvas, shade);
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

    /** Where the camera is before paint that lies deeper than the wall, or null where that looks flat from. */
    private static Eye eye(ClientCanvas canvas, Vec3 camera) {
        Vec3 offset = canvas.surface == null ? Vec3.ZERO : canvas.surface.offset();
        BlockPos pos = canvas.pos;
        return canvas.dent.eye(canvas.face, camera.x - pos.getX() - offset.x, camera.y - pos.getY() - offset.y,
            camera.z - pos.getZ() - offset.z);
    }

    /**
     * What is seen through the openings in the wall. Past the edge of the block that is the paint of the next one, and
     * where that has none, this one's goes on.
     */
    private void dent(Frame frame, ClientCanvas canvas, int shade) {
        Arrays.fill(looked, false);
        canvas.dent.draw(canvas.eye, window, part -> dent(frame, canvas, part, shade));
    }

    private void dent(Frame frame, ClientCanvas canvas, Window part, int shade) {
        dent(frame, canvas, canvas, part, shade);
        ClientCanvas next = next(canvas, part);
        if (next != canvas && next != null && next.shown && next.dent != null
            && Math.abs(next.dent.plane() - canvas.dent.plane()) < FLUSH && next.dent.isOpenIn(part)) {
            dent(frame, canvas, next, part, shade);
        }
    }

    /** The canvas whose floor is seen in a part of an opening, or null where there is none. */
    private ClientCanvas next(ClientCanvas canvas, Window part) {
        int at = 3 * (part.nextDown() + 1) + part.nextAcross() + 1;
        if (!looked[at]) {
            looked[at] = true;
            around[at] = at == AROUND / 2 ? canvas : paint.beside(canvas, part.nextAcross(), part.nextDown());
        }
        return around[at];
    }

    /** @param of the canvas whose paint is seen there */
    private static void dent(Frame frame, ClientCanvas canvas, ClientCanvas of, Window part, int shade) {
        if (of.dentTiles.lit >= 0) {
            dent(frame, canvas, part, of == canvas, of.dentTiles.lit, shade, canvas.light);
        }
        if (of.dentTiles.neon >= 0) {
            dent(frame, canvas, part, of == canvas, of.dentTiles.neon, WHITE, BRIGHT);
        }
    }

    private static void dent(Frame frame, ClientCanvas canvas, Window part, boolean own, int tile, int shade,
        int light) {
        float left = (float) (tile % PaintAtlas.ACROSS) / PaintAtlas.ACROSS;
        float top = (float) (tile / PaintAtlas.ACROSS) / PaintAtlas.ACROSS;
        double out = (own ? DENT_LIFT : NEXT_LIFT) - canvas.dent.plane();
        for (int corner = 0; corner < CORNERS; corner++) {
            int across = across(canvas, corner);
            int down = down(corner);
            corner(frame, canvas, part.across(across), part.down(down), out,
                left + (float) part.floorAcross(across, own) / PaintAtlas.ACROSS,
                top + (float) part.floorDown(down, own) / PaintAtlas.ACROSS, shade, light);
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
            double[] moved = star < 0 || canvas.eye == null ? STILL : canvas.dent.moved(canvas.eye, texel);
            if (star < 0 || moved == null) {
                continue;
            }
            double left = (double) (texel % Canvas.SIZE - Glint.SIDE / 2 * canvas.pixel) / Canvas.SIZE + moved[0];
            double top = (double) (texel / Canvas.SIZE - Glint.SIDE / 2 * canvas.pixel) / Canvas.SIZE + moved[1];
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
        float x = (float) ((atX - frame.camera.x) * NEARER);
        float y = (float) ((atY - frame.camera.y) * NEARER);
        float z = (float) ((atZ - frame.camera.z) * NEARER);
        //? if >=1.21 {
        frame.out.addVertex(frame.pose, x, y, z).setColor(shade, shade, shade, WHITE).setUv(u, v).setLight(light);
        //?} else {
        /*frame.out.vertex(frame.pose.pose(), x, y, z).color(shade, shade, shade, WHITE).uv(u, v).uv2(light)
            .endVertex();
        *///?}
    }
}

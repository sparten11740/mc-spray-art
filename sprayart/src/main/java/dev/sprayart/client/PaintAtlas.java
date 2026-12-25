package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sprayart.SprayArt;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Texel;
import java.util.BitSet;
import java.util.SplittableRandom;
import net.minecraft.resources.ResourceLocation;

/**
 * One texture with a tile for each canvas that is drawn, so that all of them are drawn at once. Neon has a tile apart,
 * as it is drawn brighter than the other paint on its canvas.
 */
final class PaintAtlas {
    /** The tiles across. */
    static final int ACROSS = 64;
    static final ResourceLocation ID = id("paint_atlas");
    private static final int TILE = Canvas.SIZE;
    private static final int TILES = ACROSS * ACROSS;
    private final BitSet used = new BitSet(TILES);
    /** Made with the first paint, as many worlds have none. */
    private AtlasTexture texture;
    private NativeImage tile;
    private NativeImage neonTile;

    /** A name within the mod. */
    static ResourceLocation id(String path) {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, path);
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, path);
    }

    /** Has the canvas on its tiles as it looks now. Whether it has any, as the atlas may be full. */
    boolean show(ClientCanvas canvas) {
        if (canvas.stale && (hasTile(canvas) || used.nextClearBit(0) < TILES)) {
            write(canvas);
        }
        return hasTile(canvas);
    }

    private static boolean hasTile(ClientCanvas canvas) {
        return canvas.tile >= 0 || canvas.neonTile >= 0;
    }

    void free(ClientCanvas canvas) {
        canvas.tile = free(canvas.tile);
        canvas.neonTile = free(canvas.neonTile);
        canvas.stale = true;
    }

    private int free(int old) {
        if (old >= 0) {
            used.clear(old);
        }
        return -1;
    }

    /** Forgets every tile. */
    void clear() {
        used.clear();
    }

    private void write(ClientCanvas canvas) {
        if (texture == null) {
            texture = new AtlasTexture(ID, TILE * ACROSS);
            tile = new NativeImage(TILE, TILE, true);
            neonTile = new NativeImage(TILE, TILE, true);
        }
        canvas.stale = false;
        Canvas paint = Canvas.unpack(canvas.look);
        // Each canvas has specks of glitter in other places, and in the same ones each time it is written.
        SplittableRandom random = new SplittableRandom(31 * canvas.pos.asLong() + canvas.face.ordinal());
        boolean lit = false;
        boolean neon = false;
        for (int at = 0; at < TILE * TILE; at++) {
            int x = at % TILE;
            int y = at / TILE;
            int dice = random.nextInt(Paint.DICE);
            byte texel = paint == null ? Texel.BARE : paint.get(x, y);
            boolean painted = texel != Texel.BARE;
            boolean glows = painted && Paint.of(Texel.paint(texel)).finish() == Finish.NEON;
            AtlasTexture.set(tile, x, y, painted && !glows ? argb(texel, dice) : 0);
            AtlasTexture.set(neonTile, x, y, glows ? argb(texel, dice) : 0);
            lit |= painted && !glows;
            neon |= glows;
        }
        canvas.tile = write(canvas, tile, lit, canvas.tile);
        canvas.neonTile = write(canvas, neonTile, neon, canvas.neonTile);
    }

    /**
     * Has an image on a tile of the atlas where anything is on it.
     *
     * @param old the tile it was on, or -1
     * @return the tile it is on now, or -1
     */
    private int write(ClientCanvas canvas, NativeImage image, boolean painted, int old) {
        if (!painted) {
            return free(old);
        }
        int at = old < 0 ? used.nextClearBit(0) : old;
        if (at >= TILES) {
            // It is tried again, as another canvas may go.
            canvas.stale = true;
            return -1;
        }
        used.set(at);
        texture.write(image, at % ACROSS * TILE, at / ACROSS * TILE);
        return at;
    }

    /** @param texel that is painted */
    private static int argb(byte texel, int dice) {
        return 255 * Texel.coverage(texel) / Texel.FULL << 24 | Paint.of(Texel.paint(texel)).rgb(dice);
    }
}

package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sprayart.SprayArt;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Glint;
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
    /** The tile with the star of a glint in its left upper corner. Those after it are for canvases. */
    static final int STAR = 0;
    static final ResourceLocation ID = id("paint_atlas");
    private static final int TILE = Canvas.SIZE;
    /** Those for canvases. */
    private static final int TILES = ACROSS * ACROSS - 1;
    /** As a mural that comes into view has thousands, and a canvas takes about 15 microseconds. */
    private static final int MOST_A_FRAME = 64;
    private final BitSet used = new BitSet(TILES + 1);
    private int free = TILES;
    /** The canvases written since the frame began. */
    private int written;
    /** Made with the first paint, as many worlds have none. */
    private AtlasTexture texture;
    private NativeImage tile;
    private NativeImage neonTile;
    /** The white specks of the canvas that is being written. */
    private final int[] specks = new int[TILE * TILE];

    /** A name within the mod. */
    static ResourceLocation id(String path) {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, path);
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, path);
    }

    void beginFrame() {
        written = 0;
    }

    /**
     * Has the canvas on its tiles as it looks now, or in one of the next frames where many have changed. Whether it has
     * any, as the atlas may be full.
     */
    boolean show(ClientCanvas canvas) {
        if (canvas.stale && written < MOST_A_FRAME && free + tiles(canvas) > 0) {
            written++;
            write(canvas);
        }
        return tiles(canvas) > 0;
    }

    private static int tiles(ClientCanvas canvas) {
        return (canvas.tile < 0 ? 0 : 1) + (canvas.neonTile < 0 ? 0 : 1);
    }

    void free(ClientCanvas canvas) {
        canvas.tile = free(canvas.tile);
        canvas.neonTile = free(canvas.neonTile);
        canvas.stale = true;
    }

    private int free(int old) {
        if (old >= 0) {
            used.clear(old);
            free++;
        }
        return -1;
    }

    /** Forgets every tile. */
    void clear() {
        used.clear();
        free = TILES;
    }

    private void writeStar() {
        int[] star = Glint.star();
        for (int at = 0; at < TILE * TILE; at++) {
            int x = at % TILE;
            int y = at / TILE;
            AtlasTexture.set(tile, x, y, Math.max(x, y) < Glint.SIDE ? star[y * Glint.SIDE + x] : 0);
        }
        write(tile, STAR);
    }

    private void write(NativeImage image, int at) {
        texture.write(image, at % ACROSS * TILE, at / ACROSS * TILE);
    }

    private void write(ClientCanvas canvas) {
        if (texture == null) {
            texture = new AtlasTexture(ID, TILE * ACROSS);
            tile = new NativeImage(TILE, TILE, true);
            neonTile = new NativeImage(TILE, TILE, true);
            writeStar();
        }
        canvas.stale = false;
        Canvas paint = Canvas.unpack(canvas.look);
        boolean neon = paint != null && paint.has(Texel::isNeon);
        boolean other = paint != null && paint.has(texel -> texel != Texel.BARE && !Texel.isNeon(texel));
        // Where there is no room for two tiles, neon is on the one with the other paint, no brighter than that.
        boolean apart = neon && (!other || free + tiles(canvas) > 1);
        canvas.glints = paint == null ? new int[0] : fill(canvas, paint, apart);
        boolean lit = other || neon && !apart;
        // First what goes, as its tile may be the only one for what comes.
        canvas.tile = lit ? canvas.tile : free(canvas.tile);
        canvas.neonTile = apart ? canvas.neonTile : free(canvas.neonTile);
        canvas.tile = lit ? put(tile, canvas.tile) : -1;
        canvas.neonTile = apart ? put(neonTile, canvas.neonTile) : -1;
    }

    /**
     * Draws a canvas on the images.
     *
     * @param apart whether neon goes on an image of its own
     * @return the texels where glitter flashes
     */
    private int[] fill(ClientCanvas canvas, Canvas paint, boolean apart) {
        // Each canvas has specks of glitter in other places, and in the same ones each time it is written.
        SplittableRandom random = new SplittableRandom(31 * canvas.pos.asLong() + canvas.face.ordinal());
        int flashing = 0;
        for (int at = 0; at < TILE * TILE; at++) {
            int x = at % TILE;
            int y = at / TILE;
            int dice = random.nextInt(Paint.DICE);
            byte texel = paint.get(x, y);
            int argb = texel == Texel.BARE ? 0 : argb(texel, dice);
            boolean glows = apart && Texel.isNeon(texel);
            AtlasTexture.set(tile, x, y, glows ? 0 : argb);
            AtlasTexture.set(neonTile, x, y, glows ? argb : 0);
            if (texel != Texel.BARE && Glint.fits(x, y) && Paint.of(Texel.paint(texel)).isSpeck(dice)) {
                specks[flashing++] = at;
            }
        }
        return Glint.chosen(specks, flashing);
    }

    /**
     * Has an image on a tile of the atlas.
     *
     * @param old the tile it was on, or -1 where it needs a free one
     * @return the tile it is on now
     */
    private int put(NativeImage image, int old) {
        int at = old;
        if (at < 0) {
            at = used.nextClearBit(STAR + 1);
            used.set(at);
            free--;
        }
        write(image, at);
        return at;
    }

    /** @param texel that is painted */
    private static int argb(byte texel, int dice) {
        return 255 * Texel.coverage(texel) / Texel.FULL << 24 | Paint.of(Texel.paint(texel)).rgb(dice);
    }
}

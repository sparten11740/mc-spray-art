package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sprayart.SprayArt;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.Tiles;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Effect;
import dev.sprayart.paint.Floor;
import dev.sprayart.paint.Glint;
import dev.sprayart.paint.Holes;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Relief;
import dev.sprayart.paint.Texel;
import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.resources.ResourceLocation;

/**
 * One texture with a tile for each canvas that is drawn, so that all of them are drawn at once. Neon has a tile apart,
 * as it is drawn brighter than the other paint on its canvas.
 */
final class PaintAtlas {
    /** The tiles across. */
    static final int ACROSS = 64;
    /** The tile with the stars of glitter. Those after it are for canvases. */
    static final int STARS = 0;
    static final ResourceLocation ID = id("paint_atlas");
    private static final int TILE = Canvas.SIZE;
    /** Those for canvases. */
    private static final int TILES = ACROSS * ACROSS - 1;
    /** As a mural that comes into view has thousands, and a canvas takes about 15 microseconds. */
    private static final int MOST_A_FRAME = 64;
    private final BitSet used = new BitSet(TILES + 1);
    private int free = TILES;
    /** To write how deep the paint lies too takes as long as so many other canvases. */
    private static final int DENT = 7;
    /** So many tiles are left to the canvases themselves, and none of these is taken for how deep paint lies. */
    private static final int KEPT = TILES / 8;
    /** So many are shared out to the nearest canvases, which leaves some for how deep paint near the player lies. */
    static final int SHARED = TILES - 2 * KEPT;
    /** The canvases written since the frame began. */
    private int written;
    /** Made with the first paint, as many worlds have none. */
    private AtlasTexture texture;
    private NativeImage tile;
    private NativeImage neonTile;
    /** The canvases that have tiles for how deep their paint lies, the first of them for the longest. */
    private final Set<ClientCanvas> deep = new LinkedHashSet<>();
    /** The white specks of the canvas that is being written. */
    private final int[] specks = new int[TILE * TILE];
    /** The chance that each pixel of its current row has, which decides its shade of glitter. */
    private final int[] dices = new int[TILE];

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
        if (canvas.tiles.count() == 0) {
            makeRoom();
        }
        if (isOld(canvas) && written < MOST_A_FRAME && free + canvas.tiles.count() > 0) {
            written++;
            write(canvas);
        }
        return canvas.tiles.count() > 0;
    }

    /** Paint that is not there at all comes before how deep other paint lies. */
    private void makeRoom() {
        while (free < 2 && !deep.isEmpty()) {
            flatten(deep.iterator().next());
        }
    }

    private static boolean isOld(ClientCanvas canvas) {
        return canvas.stale || canvas.pixel != ClientSettings.pixel();
    }

    /** Whether its paint may lie deeper than the wall, and is only shown flat so far. */
    boolean lacksDent(ClientCanvas canvas) {
        return !canvas.dentKnown && !isOld(canvas) && free > KEPT;
    }

    /** Finds how deep its paint lies, which takes about 90 microseconds. */
    void deepen(ClientCanvas canvas) {
        Canvas paint = seen(canvas);
        deepen(canvas, paint == null ? Effect.NONE : effect(canvas, paint));
    }

    void free(ClientCanvas canvas) {
        free(canvas.tiles);
        flatten(canvas);
        canvas.stale = true;
    }

    /** Forgets how deep the paint of a canvas lies, until one comes near again. */
    void flatten(ClientCanvas canvas) {
        free(canvas.dentTiles);
        deep.remove(canvas);
        canvas.dent = null;
        canvas.dentKnown = false;
    }

    private void free(Tiles tiles) {
        tiles.lit = free(tiles.lit);
        tiles.neon = free(tiles.neon);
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
        deep.clear();
        free = TILES;
    }

    private void writeStars() {
        for (int at = 0; at < TILE * TILE; at++) {
            int x = at % TILE;
            int y = at / TILE;
            AtlasTexture.set(tile, x, y, Glint.isLit(x, y) ? 0xFFFFFFFF : 0);
        }
        write(tile, STARS);
    }

    private void write(NativeImage image, int at) {
        texture.write(image, at % ACROSS * TILE, at / ACROSS * TILE);
    }

    private void write(ClientCanvas canvas) {
        if (texture == null) {
            texture = new AtlasTexture(ID, TILE * ACROSS);
            tile = new NativeImage(TILE, TILE, true);
            neonTile = new NativeImage(TILE, TILE, true);
            writeStars();
        }
        canvas.stale = false;
        canvas.pixel = ClientSettings.pixel();
        Canvas paint = seen(canvas);
        Effect effect = paint == null ? Effect.NONE : effect(canvas, paint);
        canvas.glints = write(canvas, canvas.tiles, paint, effect);
        canvas.wanted = Math.max(1, canvas.tiles.count());
        canvas.glintDepths = Arrays.stream(canvas.glints).mapToDouble(texel -> starDepth(canvas, texel)).toArray();
        canvas.dentKnown = !effect.isDeep();
        // One that was deep stays so, or it would flicker as someone sprays there.
        if (canvas.dentTiles.count() > 0) {
            written += DENT;
            deepen(canvas, effect);
        }
    }

    /** The paint as it is shown, or null for none. */
    private static Canvas seen(ClientCanvas canvas) {
        Canvas paint = canvas.sketch.seen();
        return paint != null && canvas.pixel > 1 ? paint.pixelated() : paint;
    }

    private void deepen(ClientCanvas canvas, Effect effect) {
        canvas.dent = effect.dent(canvas.surface == null ? null : canvas.surface.relief());
        canvas.dentKnown = true;
        Floor floor = canvas.dent == null ? null : effect.floor(canvas.dent);
        write(canvas, canvas.dentTiles, floor == null ? null : floor.paint(), floor);
        if (canvas.dentTiles.count() > 0) {
            deep.add(canvas);
        } else {
            deep.remove(canvas);
            canvas.dent = null;
        }
    }

    /**
     * Has one look of a canvas on tiles of its own.
     *
     * @param paint none of which is there where it is null
     * @return the texels where glitter flashes
     */
    private int[] write(ClientCanvas canvas, Tiles tiles, Canvas paint, Effect effect) {
        if (paint == null || free + tiles.count() == 0) {
            free(tiles);
            return new int[0];
        }
        boolean neon = paint.has(Texel::isNeon);
        boolean other = paint.has(texel -> texel != Texel.BARE && !Texel.isNeon(texel));
        // Where there is no room for two tiles, neon is on the one with the other paint, no brighter than that.
        boolean apart = neon && (!other || free + tiles.count() > 1);
        int[] glints = fill(canvas, paint, effect, apart);
        boolean lit = other || neon && !apart;
        // First what goes, as its tile may be the only one for what comes.
        tiles.lit = lit ? tiles.lit : free(tiles.lit);
        tiles.neon = apart ? tiles.neon : free(tiles.neon);
        tiles.lit = lit ? put(tile, tiles.lit) : -1;
        tiles.neon = apart ? put(neonTile, tiles.neon) : -1;
        return glints;
    }

    /** What the block does to the look of the paint. */
    private static Effect effect(ClientCanvas canvas, Canvas paint) {
        Effect own = canvas.kind.effect(paint, canvas.pixel);
        Relief relief = canvas.surface == null ? null : canvas.surface.relief();
        return relief != null && relief.hasHoles() && !canvas.kind.isClear() ? new Holes(relief, own) : own;
    }

    /** How far within the block a star around a texel is, so that all of it is before the block. */
    private static double starDepth(ClientCanvas canvas, int texel) {
        return canvas.surface == null ? 0 : canvas.surface.relief().nearest(texel, Glint.SIDE / 2 * canvas.pixel);
    }

    /**
     * Draws a canvas on the images.
     *
     * @param effect what its block does to the look of it
     * @param apart whether neon goes on an image of its own
     * @return the texels where glitter flashes
     */
    private int[] fill(ClientCanvas canvas, Canvas paint, Effect effect, boolean apart) {
        // Each canvas has specks of glitter in other places, and in the same ones each time it is written.
        SplittableRandom random = new SplittableRandom(31 * canvas.pos.asLong() + canvas.face.ordinal());
        int pixel = canvas.pixel;
        int flashing = 0;
        for (int at = 0; at < TILE * TILE; at++) {
            int x = at % TILE;
            int y = at / TILE;
            boolean first = x % pixel == 0 && y % pixel == 0;
            dices[x / pixel] = first ? random.nextInt(Paint.DICE) : dices[x / pixel];
            int dice = dices[x / pixel];
            int texel = paint.get(x, y);
            int argb = effect.seen(x, y, texel == Texel.BARE ? 0 : argb(texel, dice));
            boolean glows = apart && Texel.isNeon(texel);
            AtlasTexture.set(tile, x, y, glows ? 0 : argb);
            AtlasTexture.set(neonTile, x, y, glows ? argb : 0);
            if (first && texel != Texel.BARE && Glint.fits(x, y, pixel) && Paint.of(Texel.paint(texel)).isSpeck(dice)
                && !Double.isNaN(canvas.depth(at))) {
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
            at = used.nextClearBit(STARS + 1);
            used.set(at);
            free--;
        }
        write(image, at);
        return at;
    }

    /** @param texel that is painted */
    private static int argb(int texel, int dice) {
        return 255 * Texel.coverage(texel) / Texel.FULL << 24 | Paint.of(Texel.paint(texel)).rgb(dice);
    }
}

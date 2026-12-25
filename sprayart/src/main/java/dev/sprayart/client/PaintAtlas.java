package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sprayart.SprayArt;
import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Texel;
import java.util.BitSet;
import java.util.SplittableRandom;
import net.minecraft.resources.ResourceLocation;

/** One texture with a tile for each canvas that is drawn, so that all of them are drawn at once. */
final class PaintAtlas {
    /** The tiles across. */
    static final int ACROSS = 64;
    static final ResourceLocation ID = id();
    private static final int TILE = Canvas.SIZE;
    private static final int TILES = ACROSS * ACROSS;
    private final BitSet used = new BitSet(TILES);
    /** Made with the first paint, as many worlds have none. */
    private AtlasTexture texture;
    private NativeImage tile;

    private static ResourceLocation id() {
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, "paint_atlas");
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, "paint_atlas");
    }

    /** Has the canvas on its tile as it looks now. Whether it has one, as the atlas may be full. */
    boolean show(ClientCanvas canvas) {
        if (canvas.tile < 0) {
            int free = used.nextClearBit(0);
            if (free >= TILES) {
                return false;
            }
            used.set(free);
            canvas.tile = free;
        }
        if (canvas.stale) {
            canvas.stale = false;
            write(canvas);
        }
        return true;
    }

    void free(ClientCanvas canvas) {
        if (canvas.tile >= 0) {
            used.clear(canvas.tile);
            canvas.tile = -1;
            canvas.stale = true;
        }
    }

    /** Forgets every tile. */
    void clear() {
        used.clear();
    }

    private void write(ClientCanvas canvas) {
        if (texture == null) {
            texture = new AtlasTexture(ID, TILE * ACROSS);
            tile = new NativeImage(TILE, TILE, true);
        }
        Canvas paint = Canvas.unpack(canvas.look);
        // Each canvas has specks of glitter in other places, and in the same ones each time it is written.
        SplittableRandom random = new SplittableRandom(31 * canvas.pos.asLong() + canvas.face.ordinal());
        for (int at = 0; at < TILE * TILE; at++) {
            int x = at % TILE;
            int y = at / TILE;
            int dice = random.nextInt(Paint.DICE);
            int argb = paint == null ? 0 : argb(paint.get(x, y), dice);
            //? if >=1.21.4 {
            /*tile.setPixel(x, y, argb);
            *///?} else
            tile.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF);
        }
        texture.write(tile, canvas.tile % ACROSS * TILE, canvas.tile / ACROSS * TILE);
    }

    private static int argb(byte texel, int dice) {
        if (texel == Texel.BARE) {
            return 0;
        }
        return 255 * Texel.coverage(texel) / Texel.FULL << 24 | Paint.of(Texel.paint(texel)).rgb(dice);
    }
}

package dev.sprayart.client;

import dev.sprayart.client.ClientPaint.ClientCanvas;
import dev.sprayart.client.ClientPaint.PaintedChunk;
import dev.sprayart.paint.Reach;

/**
 * Shares the atlas's tiles out where a place has more paint than those are for. Then the nearest paint that can be seen
 * from here takes them from all other, whichever way the player looks. Otherwise paint keeps its tiles, as writing them
 * anew takes some frames.
 */
final class TileShares {
    /** No paint is farther away than this, in blocks, also from high above it. */
    private static final int FARTHEST = 512;
    /** No block of a chunk is farther from its middle than this, seen from above. */
    private static final double CHUNK = 11.4;
    private final Reach reach = new Reach(PaintAtlas.SHARED, FARTHEST);
    private final ClientPaint paint;
    private final PaintAtlas atlas;

    TileShares(ClientPaint paint, PaintAtlas atlas) {
        this.paint = paint;
        this.atlas = atlas;
    }

    /** Whether any paint of a chunk may be shown whose middle is so many blocks away, seen from above. */
    boolean reaches(double away) {
        return reach.keeps(away - CHUNK);
    }

    /** Whether a canvas that can be seen has a tile, or may take one. */
    boolean mayShow(ClientCanvas canvas) {
        return canvas.tiles.count() > 0 || reach.takes(canvas.away());
    }

    void share() {
        // Most places have too little paint to look any further.
        boolean crowded = paint.count() * 2 > PaintAtlas.SHARED && wanted() > PaintAtlas.SHARED;
        if (crowded) {
            paint.chunks().stream().filter(PaintRenderer::isNear).forEach(this::want);
        }
        reach.settle();
        if (crowded) {
            paint.chunks().forEach(this::take);
        }
    }

    /** How many tiles there would have to be for paint to keep those it has, and all that can be seen to have some. */
    private int wanted() {
        int all = 0;
        for (PaintedChunk chunk : paint.chunks()) {
            boolean near = PaintRenderer.isNear(chunk);
            all += chunk.canvases.values().stream()
                .filter(canvas -> canvas.tiles.count() > 0 || near && PaintRenderer.isOpen(canvas))
                .mapToInt(canvas -> canvas.wanted).sum();
        }
        return all;
    }

    private void want(PaintedChunk chunk) {
        for (ClientCanvas canvas : chunk.canvases.values()) {
            if (PaintRenderer.isOpen(canvas)) {
                reach.want(canvas.away(), canvas.wanted);
            }
        }
    }

    /** Takes the tiles of paint that can't be seen, or is too far away for all to have some. */
    private void take(PaintedChunk chunk) {
        boolean near = PaintRenderer.isNear(chunk);
        for (ClientCanvas canvas : chunk.canvases.values()) {
            boolean keeps = near && PaintRenderer.isOpen(canvas) && reach.keeps(canvas.away());
            if (canvas.tiles.count() > 0 && !keeps) {
                atlas.free(canvas);
            }
        }
    }
}

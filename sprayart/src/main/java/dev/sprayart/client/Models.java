package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.sprayart.SprayArt;
import dev.sprayart.mc.Aim;
import dev.sprayart.mc.Walls;
import dev.sprayart.mixin.client.SpriteContentsAccessor;
import dev.sprayart.paint.Face;
import dev.sprayart.paint.Pattern;
import dev.sprayart.paint.Piece;
import dev.sprayart.paint.Relief;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
//? if >=26.1 {
/*import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
*///?} else if >=1.21.11 {
/*import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
*///?} else {
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
//?}

/** Finds what of a block's model a canvas is on, as the game and its resource packs draw the block. */
final class Models {
    /** The sides whose parts a neighbor may hide, and null for the parts that none does. */
    private static final Direction[] ALL = Arrays.copyOf(Direction.values(), Direction.values().length + 1);
    private static final int CORNERS = Piece.CORNERS;
    private static final int AXES = 3;
    /** Where a vertex has its place on the texture, in numbers from its first. */
    private static final int TEXTURE = 4;
    /** For a texture that can't be read. */
    private static final Pattern WHOLE = new Pattern(1, new int[] {-1});
    /** So many reliefs are kept, those asked for last. A mod may make new parts each time it is asked. */
    private static final int MOST = 2048;
    private final Map<ResourceLocation, Pattern> patterns = new HashMap<>();
    private final Map<Look, Relief> reliefs = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Look, Relief> eldest) {
            return size() > MOST;
        }
    };
    private final Set<Block> broken = new HashSet<>();
    private Object known;

    /** What a relief is made of. The parts are equal where they look alike, also when a mod makes them anew. */
    private record Look(Face face, List<?> parts) {
    }

    /** Whether blocks of the same state may look different from place to place, as far as is asked here. */
    //? if fabric {
    /*static final boolean BY_PLACE = false;
    *///?} else
    static final boolean BY_PLACE = true;

    /** Whether the game has loaded its models anew since this was asked, as it does for other resource packs. */
    boolean haveChanged() {
        Object now = model(Blocks.STONE.defaultBlockState());
        boolean changed = now != known;
        if (changed) {
            known = now;
            patterns.clear();
            reliefs.clear();
            broken.clear();
        }
        return changed;
    }

    /** What a canvas is on, or null where that is a whole side of a cube. */
    Surface surface(ClientLevel level, BlockState state, BlockPos pos, Face face) {
        Relief relief = relief(level, state, pos, face);
        // A cube without parts is drawn in a way of its own.
        boolean cube = relief.isEmpty() ? Walls.isCube(state, level, pos) : relief.isCube(Walls.kind(state).isClear());
        return cube ? null : new Surface(relief, Aim.offset(state, level, pos));
    }

    /** What of a block faces a canvas, which is nothing where the mod it is from fails to tell. */
    private Relief relief(ClientLevel level, BlockState state, BlockPos pos, Face face) {
        try {
            List<BakedQuad> quads = quads(level, state, pos);
            return reliefs.computeIfAbsent(new Look(face, parts(quads)), look -> relief(face, quads));
        } catch (RuntimeException e) {
            if (broken.add(state.getBlock())) {
                SprayArt.LOG.warn("Paint is seen on {} only if it is a full cube, as its model has an error", state, e);
            }
            return Relief.EMPTY;
        }
    }

    private Relief relief(Face face, List<BakedQuad> quads) {
        List<Piece> pieces = new ArrayList<>();
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sprite = sprite(quad);
            pieces.addAll(Piece.of(face, corners(quad), onTexture(quad, sprite),
                patterns.computeIfAbsent(sprite.contents().name(), name -> pattern(sprite)), isShaded(quad)));
        }
        return pieces.isEmpty() ? Relief.EMPTY : Relief.of(pieces);
    }

    private static Pattern pattern(TextureAtlasSprite sprite) {
        try {
            // The game keeps it to draw from. One that moves has its pictures below each other.
            NativeImage image = ((SpriteContentsAccessor) sprite.contents()).sprayart$originalImage();
            int width = sprite.contents().width();
            int[] pixels = new int[width * sprite.contents().height()];
            Arrays.setAll(pixels, at -> AtlasTexture.get(image, at % width, at / width));
            return new Pattern(width, pixels);
        } catch (ClassCastException | IllegalStateException | IllegalArgumentException e) {
            SprayArt.LOG.debug("Paint takes {} to have no holes", sprite.contents().name(), e);
            return WHOLE;
        }
    }

    //? if >=1.21.11 {
    /*/^* They are equal by what is in them. ^/
    private static List<?> parts(List<BakedQuad> quads) {
        return quads;
    }

    private static BlockStateModel model(BlockState state) {
        //? if >=26.1 {
        /^return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        ^///?} else
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    private static List<BakedQuad> quads(ClientLevel level, BlockState state, BlockPos pos) {
        //? if >=26.1 {
        /^List<BlockStateModelPart> parts = new ArrayList<>();
        ^///?} else
        List<BlockModelPart> parts = new ArrayList<>();
        RandomSource random = RandomSource.create(state.getSeed(pos));
        //? if neoforge {
        /^model(state).collectParts(level, pos, state, random, parts);
        ^///?} else
        model(state).collectParts(random, parts);
        List<BakedQuad> quads = new ArrayList<>();
        parts.forEach(part -> Arrays.stream(ALL).map(part::getQuads).forEach(quads::addAll));
        return quads;
    }

    private static TextureAtlasSprite sprite(BakedQuad quad) {
        //? if >=26.1 {
        /^return quad.materialInfo().sprite();
        ^///?} else
        return quad.sprite();
    }

    private static boolean isShaded(BakedQuad quad) {
        //? if >=26.3 {
        /^return quad.materialInfo().shadeDirectionOverride() != Direction.UP;
        ^///?} else if >=26.1 {
        /^return quad.materialInfo().shade();
        ^///?} else
        return quad.shade();
    }

    private static double[] corners(BakedQuad quad) {
        double[] corners = new double[CORNERS * AXES];
        Arrays.setAll(corners, at -> quad.position(at / AXES).get(at % AXES));
        return corners;
    }

    private static double[] onTexture(BakedQuad quad, TextureAtlasSprite sprite) {
        double[] on = new double[CORNERS * 2];
        for (int corner = 0; corner < CORNERS; corner++) {
            on[corner * 2] = across(sprite, UVPair.unpackU(quad.packedUV(corner)));
            on[corner * 2 + 1] = down(sprite, UVPair.unpackV(quad.packedUV(corner)));
        }
        return on;
    }
    *///?} else {
    /** A part by what is in it, as the game's own are only equal to themselves. */
    private record Part(BakedQuad quad) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Part part && Arrays.equals(quad.getVertices(), part.quad.getVertices())
                && quad.getSprite() == part.quad.getSprite() && quad.isShade() == part.quad.isShade();
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(quad.getVertices());
        }
    }

    private static List<?> parts(List<BakedQuad> quads) {
        return quads.stream().map(Part::new).toList();
    }

    private static BakedModel model(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    private static List<BakedQuad> quads(ClientLevel level, BlockState state, BlockPos pos) {
        BakedModel model = model(state);
        List<BakedQuad> quads = new ArrayList<>();
        //? if neoforge {
        var data = model.getModelData(level, pos, state, level.getModelData(pos));
        //?} else if forge {
        /*var known = level.getModelDataManager().getAt(pos);
        var data = known == null ? null : model.getModelData(level, pos, state, known);
        *///?}
        for (Direction side : ALL) {
            RandomSource random = RandomSource.create(state.getSeed(pos));
            //? if fabric {
            /*quads.addAll(model.getQuads(state, side, random));
            *///?} else {
            quads.addAll(data == null ? model.getQuads(state, side, random)
                : model.getQuads(state, side, random, data, null));
            //?}
        }
        return quads;
    }

    private static boolean isShaded(BakedQuad quad) {
        return quad.isShade();
    }

    private static TextureAtlasSprite sprite(BakedQuad quad) {
        return quad.getSprite();
    }

    private static double[] corners(BakedQuad quad) {
        double[] corners = new double[CORNERS * AXES];
        Arrays.setAll(corners, at -> number(quad, at / AXES, at % AXES));
        return corners;
    }

    private static double[] onTexture(BakedQuad quad, TextureAtlasSprite sprite) {
        double[] on = new double[CORNERS * 2];
        for (int corner = 0; corner < CORNERS; corner++) {
            on[corner * 2] = across(sprite, number(quad, corner, TEXTURE));
            on[corner * 2 + 1] = down(sprite, number(quad, corner, TEXTURE + 1));
        }
        return on;
    }

    private static float number(BakedQuad quad, int corner, int at) {
        int[] all = quad.getVertices();
        return Float.intBitsToFloat(all[corner * all.length / CORNERS + at]);
    }
    //?}

    private static double across(TextureAtlasSprite sprite, float u) {
        return (u - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
    }

    private static double down(TextureAtlasSprite sprite, float v) {
        return (v - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
    }
}

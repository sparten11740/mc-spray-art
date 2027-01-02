package dev.sprayart.gametest;

import static dev.sprayart.gametest.SprayChecks.require;

import dev.sprayart.mc.PaintItem;
import dev.sprayart.mc.Ship;
import dev.sprayart.mc.Ships;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Texel;
import dev.sprayart.server.Graffiti;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Paint on blocks that another mod moves about, on a ship of our own. */
final class ShipChecks {
    /** How far the deck is from where the ship is seen, in blocks. */
    private static final int AWAY = 1 << 14;
    private final SprayChecks at;
    private final ServerLevel level;
    private final BlockPos wall;
    /** The block of the ship that is seen where the wall was. */
    private final BlockPos deck;

    ShipChecks(SprayChecks at) {
        this.at = at;
        level = at.level;
        wall = at.wall;
        deck = wall.offset(AWAY, 0, -AWAY);
    }

    /** A ship that is turned by a quarter, clockwise as seen from above: what is west on deck is north in the world. */
    private record Turned(Vec3 deck, Vec3 world) implements Ship {
        @Override
        public Vec3 toWorld(Vec3 onDeck) {
            Vec3 way = onDeck.subtract(deck);
            return world.add(-way.z, way.y, way.x);
        }

        @Override
        public Vec3 toDeck(Vec3 inWorld) {
            Vec3 way = inWorld.subtract(world);
            return deck.add(way.z, way.y, -way.x);
        }

        @Override
        public int shaded(int light) {
            return light;
        }
    }

    /** One ship alone, which has all chunks around its deck. */
    private record One(Ship ship, BlockPos deck) implements Ships.Fleet {
        @Override
        public Ship at(Level level, int chunkX, int chunkZ) {
            return Math.abs(chunkX - (deck.getX() >> 4)) <= 1 && Math.abs(chunkZ - (deck.getZ() >> 4)) <= 1 ? ship
                : null;
        }

        @Override
        public Ship shown(Level level, int chunkX, int chunkZ) {
            return at(level, chunkX, chunkZ);
        }

        @Override
        public List<Ship> in(Level level, AABB box) {
            return List.of(ship);
        }
    }

    void run() {
        ItemStack can = at.player.getMainHandItem();
        BlockState before = level.getBlockState(wall);
        Ship ship = new Turned(Vec3.atCenterOf(deck), Vec3.atCenterOf(wall));
        List<Ships.Fleet> fleets = Ships.swap(List.of(new One(ship, deck)));
        try {
            at.become(Blocks.AIR);
            // Some of the tests' worlds have ground there.
            for (int away = 1; away <= 3; away++) {
                level.setBlockAndUpdate(deck.west(away), Blocks.AIR.defaultBlockState());
            }
            level.setBlockAndUpdate(deck, Blocks.STONE.defaultBlockState());
            checkPaint(can);
            checkFire(can);
            checkMoved(ship);
        } finally {
            Ships.swap(fleets);
            level.setBlockAndUpdate(deck, Blocks.AIR.defaultBlockState());
        }
        at.player.setItemInHand(InteractionHand.MAIN_HAND, can);
        at.become(before);
    }

    /** The tools do on a ship what they do elsewhere, and nothing where the level has its blocks. */
    private void checkPaint(ItemStack can) {
        at.spray();
        require(isPainted(deck, Direction.WEST), "paint goes on the side of a ship that the player sees");
        require(at.canvas(wall, Direction.NORTH) == null, "no paint is left in the air where a ship is");
        at.heard(ToolMessage.Kind.UNDO, 0);
        require(!isPainted(deck, Direction.WEST), "undo takes paint off a ship that is near");
        for (PaintItem cleaner : List.of(PaintItem.ERASER, PaintItem.PRESSURE_WASHER)) {
            at.spray();
            at.player.setItemInHand(InteractionHand.MAIN_HAND, SprayChecks.ready(cleaner));
            at.spray();
            require(!isPainted(deck, Direction.WEST), cleaner + " takes paint off a ship");
            at.player.setItemInHand(InteractionHand.MAIN_HAND, can);
        }
    }

    private void checkFire(ItemStack can) {
        BlockPos before = deck.west();
        level.setBlockAndUpdate(before.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(before, Blocks.FIRE.defaultBlockState());
        require(level.getBlockState(before).is(Blocks.FIRE), "there is a fire on deck");
        at.player.setItemInHand(InteractionHand.MAIN_HAND, SprayChecks.ready(PaintItem.PRESSURE_WASHER));
        at.spray();
        at.player.setItemInHand(InteractionHand.MAIN_HAND, can);
        require(level.getBlockState(before).isAir(), "water puts out a fire on deck");
        level.setBlockAndUpdate(before.below(), Blocks.AIR.defaultBlockState());
    }

    /** Paint goes along with its block onto a ship and back, turned as that is, and nothing else is there then. */
    private void checkMoved(Ship ship) {
        UnaryOperator<BlockPos> aboard = pos -> BlockPos.containing(ship.toDeck(Vec3.atCenterOf(pos)));
        at.become(Blocks.STONE);
        at.spray();
        move(wall, deck, pos -> pos.offset(AWAY, 0, -AWAY));
        require(isPainted(deck, Direction.NORTH), "paint stays on its side of a block that isn't turned");
        at.spray();
        require(isPainted(deck, Direction.WEST), "the block on deck has paint of its own");
        at.become(Blocks.STONE);
        at.spray();
        Canvas painted = at.canvas(wall, Direction.NORTH);
        move(wall, deck, aboard);
        require(at.canvas(deck, Direction.NORTH) == null, "the paint of the block that was there is gone");
        require(at.canvas(wall, Direction.NORTH) == null, "no paint stays where a block was");
        require(looksLike(painted, at.canvas(deck, Direction.WEST)), "paint goes onto a ship with its block");
        at.heard(ToolMessage.Kind.UNDO, 0);
        at.heard(ToolMessage.Kind.UNDO, 0);
        require(looksLike(painted, at.canvas(deck, Direction.WEST)), "undo of what was there before changes nothing");
        move(deck, wall, pos -> BlockPos.containing(ship.toWorld(Vec3.atCenterOf(pos))));
        require(at.canvas(deck, Direction.WEST) == null, "no paint stays on deck where a block was");
        require(looksLike(painted, at.canvas(wall, Direction.NORTH)), "paint comes back from a ship with its block");
        level.setBlockAndUpdate(deck, Blocks.AIR.defaultBlockState());
        Graffiti.moved(level, level, List.of(wall), aboard);
        require(at.canvas(deck, Direction.WEST) == null, "no paint goes to where its block broke off");
        at.become(Blocks.AIR);
    }

    /** As Sable does it: first the block is at both places. */
    private void move(BlockPos from, BlockPos to, UnaryOperator<BlockPos> way) {
        level.setBlockAndUpdate(to, level.getBlockState(from));
        level.setBlockAndUpdate(from, Blocks.AIR.defaultBlockState());
        Graffiti.moved(level, level, List.of(from), way);
        Graffiti.of(level.getServer()).tick();
    }

    /** Whether the middle of a side has paint, where the player looks. */
    private boolean isPainted(BlockPos pos, Direction side) {
        return at.texel(pos, side) != Texel.BARE;
    }

    static boolean looksLike(Canvas one, Canvas other) {
        for (int texel = 0; one != null && other != null && texel < Canvas.SIZE * Canvas.SIZE; texel++) {
            if (one.get(texel % Canvas.SIZE, texel / Canvas.SIZE)
                != other.get(texel % Canvas.SIZE, texel / Canvas.SIZE)) {
                return false;
            }
        }
        return one != null && other != null;
    }
}

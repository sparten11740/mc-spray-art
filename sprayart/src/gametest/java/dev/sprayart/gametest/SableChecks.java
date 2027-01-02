package dev.sprayart.gametest;

import static dev.sprayart.gametest.SprayChecks.require;

import dev.sprayart.mc.PaintItem;
import dev.sprayart.mc.Ship;
import dev.sprayart.mc.Ships;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.Texel;
import dev.sprayart.server.Graffiti;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Paint on a ship of Sable, where that is installed: one made of a painted wall, by Sable's own command. */
final class SableChecks {
    /** Sable puts a ship away that is next to chunks that aren't loaded. Until those around it are, in ticks. */
    private static final int LOADED = 40;
    /** It knows where a new ship is from the next tick on. By then that has hardly begun to fall. */
    private static final int LAUNCHED = LOADED + 2;
    /** How many chunks to a side are loaded, around the middle of the world. */
    private static final int AROUND = 5;
    private final SprayChecks at;

    private SableChecks(SprayChecks at) {
        this.at = at;
    }

    /** @param end called once all is checked, at once where there is no Sable */
    static void all(GameTestHelper helper, Consumer<Connection> opened, Runnable end) {
        //? if =1.21.1 {
        MinecraftServer server = helper.getLevel().getServer();
        if (server.getCommands().getDispatcher().getRoot().getChild("sable") != null) {
            start(helper, opened, end);
            return;
        }
        //?}
        end.run();
    }

    private static void start(GameTestHelper helper, Consumer<Connection> opened, Runnable end) {
        for (int chunk = 0; chunk < AROUND * AROUND; chunk++) {
            helper.getLevel().setChunkForced(chunk % AROUND - AROUND / 2, chunk / AROUND - AROUND / 2, true);
        }
        // Not where the game puts the tests: so far out, Sable's ships are half a block from where they should be.
        BlockPos feet = new BlockPos(0, helper.absolutePos(BlockPos.ZERO).getY() + 1, 0);
        Canvas[] painted = new Canvas[1];
        helper.runAfterDelay(LOADED,
            () -> SprayChecks.with(helper, opened, feet, at -> painted[0] = new SableChecks(at).launch()));
        helper.runAfterDelay(LAUNCHED,
            () -> SprayChecks.with(helper, opened, feet, at -> new SableChecks(at).check(painted[0], end)));
    }

    /** Makes a ship of the wall. Gives back what is painted on it. */
    private Canvas launch() {
        at.become(Blocks.STONE);
        at.player.setItemInHand(InteractionHand.MAIN_HAND, SprayChecks.can());
        at.spray();
        Canvas painted = at.canvas(at.wall, Direction.NORTH);
        require(painted != null, "the wall is painted");
        MinecraftServer server = at.level.getServer();
        String where = at.wall.getX() + " " + at.wall.getY() + " " + at.wall.getZ();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(at.level),
            "sable assemble area " + where + " " + where);
        Graffiti.of(server).tick();
        require(at.level.getBlockState(at.wall).isAir(), "Sable takes the wall");
        return painted;
    }

    private void check(Canvas painted, Runnable end) {
        List<Ship> ships = Ships.in(at.level, new AABB(at.wall));
        require(ships.size() == 1, "there is one ship where the wall was, not " + ships.size());
        BlockPos aboard = BlockPos.containing(ships.get(0).toDeck(Vec3.atCenterOf(at.wall)));
        require(ShipChecks.looksLike(painted, at.canvas(aboard, Direction.NORTH)), "paint goes onto a ship of Sable");
        at.player.setItemInHand(InteractionHand.MAIN_HAND, SprayChecks.ready(PaintItem.PRESSURE_WASHER));
        // To one who knows of no ships the block is millions of blocks away, and water must not go all that way.
        List<Ships.Fleet> fleets = Ships.swap(List.of());
        try {
            at.spray();
            checkCart(aboard, false);
        } finally {
            Ships.swap(fleets);
        }
        require(isPainted(aboard), "no tool reaches a ship that nothing is known of");
        checkCart(aboard, true);
        at.spray();
        require(!isPainted(aboard), "water takes paint off a ship of Sable");
        at.player.setItemInHand(InteractionHand.MAIN_HAND, SprayChecks.can());
        at.spray();
        require(isPainted(aboard), "paint goes on a ship of Sable");
        end.run();
    }

    /** Sable keeps a minecart on the deck, where the block is, and the game hits it there. */
    private void checkCart(BlockPos aboard, boolean isKnown) {
        Entity cart = at.helper.spawn(EntityType.MINECART, BlockPos.ZERO);
        cart.setPos(Vec3.atBottomCenterOf(aboard.north()));
        at.spray();
        double speed = cart.getDeltaMovement().z;
        cart.discard();
        require(speed > 0 == isKnown, "water pushes a cart on a ship that is known, not one at " + speed);
    }

    private boolean isPainted(BlockPos aboard) {
        return at.texel(aboard, Direction.NORTH) != Texel.BARE;
    }
}

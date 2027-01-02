package dev.sprayart.gametest;

//? if <1.21.2
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.LoadCanRecipe;
import dev.sprayart.mc.PaintStorage;
import dev.sprayart.mc.Mixing;
import dev.sprayart.mc.MixingBench;
import dev.sprayart.mc.PaintItem;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.Tank;
import dev.sprayart.mc.ToolWidth;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.Canvas;
import dev.sprayart.paint.ChunkPaint;
import dev.sprayart.paint.Finish;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.PaintColor;
import dev.sprayart.paint.Stain;
import dev.sprayart.paint.Texel;
import dev.sprayart.server.Graffiti;
import dev.sprayart.server.PaintCommands;
//? if <1.21.2
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
//? if <1.21.2
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
//? if <1.21.2
import net.minecraft.network.protocol.PacketFlow;
//? if >=1.21.4 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.21 && <1.21.2
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A player on a real server sprays a wall, takes it back, and paints nothing where they may not. */
final class SprayChecks {
    private static final int MIDDLE = Canvas.SIZE / 2;
    private static final Paint LIME = new Paint(Finish.NEON, PaintColor.LIME);
    final GameTestHelper helper;
    final ServerLevel level;
    final ServerPlayer player;
    /** The block to spray on, to the south of the player at the height of the eyes. */
    final BlockPos wall;
    private final Consumer<Connection> opened;

    private SprayChecks(GameTestHelper helper, Consumer<Connection> opened, BlockPos feet) {
        this.helper = helper;
        this.opened = opened;
        level = helper.getLevel();
        player = join(helper, opened);
        wall = feet.offset(0, 1, 2);
        double y = wall.getY() + 0.5 - player.getEyeHeight();
        //? if >=1.21.5 {
        /*player.snapTo(feet.getX() + 0.5, y, feet.getZ() + 0.5, 0, 0);
        *///?} else
        player.moveTo(feet.getX() + 0.5, y, feet.getZ() + 0.5, 0, 0);
    }

    private static ServerPlayer join(GameTestHelper helper, Consumer<Connection> opened) {
        //? if <1.21.2 {
        // The game's own has no channel on 1.20.1, which Forge can't do without, and takes no message of another mod.
        ServerLevel level = helper.getLevel();
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        opened.accept(connection);
        GameProfile tester = new GameProfile(UUID.randomUUID(), "tester");
        //? if >=1.21 {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(tester, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, tester, cookie.clientInformation());
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        //?} else {
        /*ServerPlayer player = new ServerPlayer(level.getServer(), level, tester);
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        *///?}
        return player;
        //?} else
        /*return helper.makeMockServerPlayerInLevel();*/
    }

    static void all(GameTestHelper helper, Consumer<Connection> opened) {
        with(helper, opened, helper.absolutePos(new BlockPos(1, 1, 0)), SprayChecks::run);
    }

    /**
     * Has a player in the world for as long as something is checked.
     *
     * @param feet where they stand, two blocks before the wall
     */
    static void with(GameTestHelper helper, Consumer<Connection> opened, BlockPos feet, Consumer<SprayChecks> check) {
        SprayChecks checks = new SprayChecks(helper, opened, feet);
        try {
            check.accept(checks);
        } finally {
            checks.level.getServer().getPlayerList().remove(checks.player);
        }
    }

    private void run() {
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        ItemStack can = new ItemStack(PaintItem.SPRAY_CAN.item());
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
        player.setGameMode(GameType.SURVIVAL);
        can = checkSurvival(can);
        checkPaints(can);
        spray();
        require(Texel.paint(texel()) == LIME.index(), "the wall has the can's paint where they look");
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() == Texel.BARE, "undo takes the stroke back");
        spray();
        Vec3 before = player.position();
        player.setPos(before.x, before.y + 20, before.z);
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() != Texel.BARE, "undo leaves a stroke that is far away");
        player.setPos(before.x, before.y, before.z);
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() == Texel.BARE, "undo takes it back from near");
        checkReach();
        int fine = painted(0);
        int wide = painted(ToolWidth.STEPS - 1);
        require(0 < fine && fine < wide / 4, "the width counts, not " + fine + " and " + wide + " texels");
        for (PaintItem cleaner : new PaintItem[] {PaintItem.ERASER, PaintItem.PRESSURE_WASHER}) {
            spray();
            player.setItemInHand(InteractionHand.MAIN_HAND, ready(cleaner));
            spray();
            require(texel() == Texel.BARE, cleaner + " takes paint off the wall");
            heard(ToolMessage.Kind.UNDO, 0);
            require(Texel.paint(texel()) == LIME.index(), "undo brings back what " + cleaner + " took");
            player.setItemInHand(InteractionHand.MAIN_HAND, can);
            heard(ToolMessage.Kind.UNDO, 0);
        }
        checkBlocks();
        checkCommands();
        checkSponge();
        checkBench();
        checkTank();
        checkWater();
        checkOther();
        player.setGameMode(GameType.ADVENTURE);
        spray();
        require(texel() == Texel.BARE, "one who may not build may not paint");
        player.setGameMode(GameType.SURVIVAL);
        new ShipChecks(this).run();
        new ShapeChecks(this).run();
    }

    /** A can is empty when new, and a dye lasts for 30 seconds. Gives back one with plenty of the tests' paint. */
    private ItemStack checkSurvival(ItemStack empty) {
        for (String recipe : List.of("spray_can", "pressure_washer", "eraser", MixingBench.PATH, LoadCanRecipe.PATH)) {
            require(hasRecipe(PaintItem.id(recipe)), "there is a recipe " + recipe);
        }
        empty.use(level, player, InteractionHand.MAIN_HAND);
        require(!player.isUsingItem(), "an empty can sprays nothing");
        ItemStack lime = dye(DyeColor.LIME);
        ItemStack ink = new ItemStack(Items.GLOW_INK_SAC);
        require(LoadCanRecipe.loaded(List.of(empty, ink)).isEmpty(), "neon needs a dye");
        require(LoadCanRecipe.loaded(List.of(empty, ink, dye(DyeColor.GRAY))).isEmpty(), "no neon is gray");
        require(LoadCanRecipe.loaded(List.of(empty, lime, new ItemStack(Items.DIRT))).isEmpty(), "dirt is no paint");
        ItemStack can = LoadCanRecipe.loaded(List.of(ItemStack.EMPTY, lime, empty, ink));
        require(CanPaint.of(can).equals(LIME), "an empty can is set to the first paint it gets");
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
        can.use(level, player, InteractionHand.MAIN_HAND);
        int ticks = 0;
        int left = player.getUseItemRemainingTicks();
        while (player.isUsingItem() && ticks <= 600) {
            can.onUseTick(level, player, left - ticks++);
        }
        require(ticks == 601, "a dye lasts for 600 ticks, not " + (ticks - 1));
        require(texel() != Texel.BARE, "a loaded can paints");
        heard(ToolMessage.Kind.UNDO, 0);
        ItemStack full = LoadCanRecipe.loaded(List.of(can, ink, lime, lime, lime, lime, lime, lime, lime));
        require(CanLoad.of(full).left(LIME) == 7 * Load.DYE, "a can takes many dyes at once");
        player.setItemInHand(InteractionHand.MAIN_HAND, full);
        return full;
    }

    private static ItemStack dye(DyeColor color) {
        //? if >=26.2 {
        /*return new ItemStack(Items.DYE.pick(color));
        *///?} else {
        return new ItemStack(switch (color) {
            case LIME -> Items.LIME_DYE;
            case RED -> Items.RED_DYE;
            case YELLOW -> Items.YELLOW_DYE;
            case BLUE -> Items.BLUE_DYE;
            default -> Items.GRAY_DYE;
        });
        //?}
    }

    private boolean hasRecipe(ResourceLocation id) {
        //? if >=1.21.4 {
        /*return level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent();
        *///?} else
        return level.getRecipeManager().byKey(id).isPresent();
    }

    /** The can takes the paint its player picks, keeps those it had, and refuses what is none. */
    private void checkPaints(ItemStack can) {
        Paint red = CanPaint.last(can, Finish.MATTE);
        Paint glitter = new Paint(Finish.GLITTER, PaintColor.PINK);
        heard(ToolMessage.Kind.PAINT, glitter.index());
        heard(ToolMessage.Kind.PAINT, LIME.index());
        require(CanPaint.of(can).equals(LIME), "the can takes the paint its player picks");
        require(CanPaint.before(can).equals(glitter), "the can keeps the paint before");
        require(CanPaint.last(can, Finish.GLITTER).equals(glitter), "the can keeps the last glitter");
        require(CanPaint.last(can, Finish.MATTE).equals(red), "the can keeps the last plain paint");
        // Neon has no gray.
        heard(ToolMessage.Kind.PAINT, Finish.NEON.ordinal() * PaintColor.COUNT + PaintColor.GRAY.ordinal());
        require(CanPaint.of(can).equals(LIME), "the can takes no paint that there is not");
    }

    /** A bench fills the can with any color, for its dyes, and the wall takes that color. */
    private void checkBench() {
        ItemStack before = player.getMainHandItem().copy();
        ItemStack can = player.getMainHandItem();
        Paint teal = Paint.mixed(Finish.NEON, 0x12A5B7);
        ToolMessage asked = ToolMessage.mix(3, teal);
        List<ItemStack> price = List.of(dye(DyeColor.RED), dye(DyeColor.YELLOW), dye(DyeColor.BLUE),
            new ItemStack(Items.GLOW_INK_SAC));
        price.forEach(player.getInventory()::add);
        heard(asked.kind(), asked.value());
        BlockPos place = wall.east(2);
        level.setBlockAndUpdate(place, ((BlockItem) MixingBench.item()).getBlock().defaultBlockState());
        heard(asked.kind(), asked.value());
        require(ItemStack.matches(before, can), "a can is filled at a bench in use alone");
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(place), Direction.NORTH, place, false);
        player.gameMode.useItemOn(player, level, can, InteractionHand.MAIN_HAND, hit);
        require(!player.isUsingItem(), "a bench is used before the can");
        Vec3 near = player.position();
        player.setPos(near.x, near.y, near.z - 9);
        heard(asked.kind(), asked.value());
        require(ItemStack.matches(before, can), "a can is not filled from far away");
        player.setPos(near.x, near.y, near.z);
        heard(asked.kind(), asked.value());
        require(CanPaint.of(can).equals(teal), "a can is set to what it is filled with");
        require(CanLoad.of(can).paints(Finish.NEON).indexOf(teal) == 3, "a mix takes the place that was asked for");
        require(CanLoad.of(can).left(teal) == Mixing.PUFFS, "a mix is as much as its dyes");
        require(Mixing.parts(player, Finish.NEON).stream().noneMatch(part -> part.isWith(player)), "a mix takes dyes");
        heard(asked.kind(), asked.value());
        require(CanLoad.of(can).left(teal) == Mixing.PUFFS, "there is no mix without dyes");
        spray();
        require(Texel.paint(texel()) == teal.index(), "a wall takes a mixed color");
        heard(ToolMessage.Kind.UNDO, 0);
        level.destroyBlock(place, true);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(place).inflate(1));
        require(drops.stream().anyMatch(drop -> drop.getItem().is(MixingBench.item())), "a bench drops itself");
        drops.forEach(ItemEntity::discard);
        player.getInventory().add(dye(DyeColor.RED));
        player.getInventory().add(dye(DyeColor.YELLOW));
        player.getInventory().add(dye(DyeColor.BLUE));
        ToolMessage plain = ToolMessage.mix(3, Paint.mixed(Finish.MATTE, 0x12A5B7));
        heard(plain.kind(), plain.value());
        require(CanPaint.of(can).equals(teal), "a bench that is gone fills nothing");
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, before);
    }

    /** Paint gets as far as the can says, from farther away than the player could touch the wall. */
    private void checkReach() {
        Vec3 before = player.position();
        double farthest = wall.getZ() - ((SprayTool) PaintItem.SPRAY_CAN.item()).reach();
        // The game has barriers around a test, which the player is outside of here.
        for (BlockPos at : BlockPos.betweenClosed(wall.north(2), wall.north(7))) {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }
        player.setPos(before.x, before.y, farthest + 0.2);
        spray();
        require(texel() != Texel.BARE, "the can paints to the end of its reach");
        heard(ToolMessage.Kind.UNDO, 0);
        player.setPos(before.x, before.y, farthest - 0.2);
        spray();
        require(texel() == Texel.BARE, "the can paints no farther than its reach");
        player.setPos(before.x, before.y, before.z);
    }

    /** Paint stays while its block does, copper that ages too, and goes with it. */
    private void checkBlocks() {
        Map.Entry<Block, Block> copper = WeatheringCopper.NEXT_BY_BLOCK.get().entrySet().stream()
            .filter(aging -> aging.getKey().defaultBlockState().canOcclude()
                && aging.getKey().defaultBlockState().isCollisionShapeFullBlock(level, wall)).findFirst().orElseThrow();
        become(copper.getKey());
        spray();
        become(copper.getValue());
        require(texel() != Texel.BARE, "paint stays on copper that ages");
        become(Blocks.STONE);
        require(texel() == Texel.BARE, "paint goes with its block");
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() == Texel.BARE, "undo brings back no paint of a block that is gone");
        spray();
        level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
        become(Blocks.STONE);
        require(texel() != Texel.BARE, "paint stays on a block that is put back in the same tick");
        become(Blocks.AIR);
        become(Blocks.STONE);
        require(texel() == Texel.BARE, "paint goes with a broken block");
    }

    /** Operators learn whose paint it is, take it off, and keep a player from painting. */
    private void checkCommands() {
        spray();
        require(painters() == 1, "the wall has one painter");
        command("clean 4 @p");
        require(texel() == Texel.BARE, "a player's paint is taken off");
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() != Texel.BARE, "the operator can undo that");
        command("clean 4 @s");
        require(texel() == Texel.BARE, "operators take their own paint off by @s");
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() != Texel.BARE, "and can undo that too");
        command("clean 4");
        require(texel() == Texel.BARE, "everyone's paint is taken off");
        command("ban @p");
        spray();
        require(texel() == Texel.BARE, "one who is banned paints nothing");
        command("pardon @p");
        spray();
        require(texel() != Texel.BARE, "one who is pardoned paints again");
        command("clean 4");
    }

    /** One that cleans, a washer with a full tank. */
    static ItemStack ready(PaintItem cleaner) {
        ItemStack tool = new ItemStack(cleaner.item());
        if (cleaner == PaintItem.PRESSURE_WASHER) {
            Tank.set(tool, Tank.FULL);
        }
        return tool;
    }

    /** A can with a little paint. */
    static ItemStack can() {
        return LoadCanRecipe.loaded(List.of(new ItemStack(PaintItem.SPRAY_CAN.item()), dye(DyeColor.LIME)));
    }

    static ItemStack washer() {
        return ready(PaintItem.PRESSURE_WASHER);
    }

    /** A wet sponge wipes the side of a block as one stroke, and is placed where there is no paint. */
    private void checkSponge() {
        ItemStack can = player.getMainHandItem();
        spray();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WET_SPONGE, 2));
        useOnWall();
        require(texels() == 0, "a wet sponge wipes all paint off");
        require(level.getBlockState(wall.north()).isAir(), "a sponge that wipes is not placed");
        heard(ToolMessage.Kind.UNDO, 0);
        require(texel() != Texel.BARE, "undo brings back what a sponge took");
        useOnWall();
        useOnWall();
        require(level.getBlockState(wall.north()).isAir(), "a sponge is not placed while the key is held");
        player.setShiftKeyDown(true);
        useOnWall();
        player.setShiftKeyDown(false);
        require(!level.getBlockState(wall.north()).isAir(), "who sneaks places a sponge");
        level.setBlockAndUpdate(wall.north(), Blocks.AIR.defaultBlockState());
        heard(ToolMessage.Kind.LET_GO, 0);
        useOnWall();
        require(level.getBlockState(wall.north()).isAir(), "a double click places no sponge");
        heard(ToolMessage.Kind.LET_GO, 0);
        // Longer than a double click takes. The server's thread may wake up early.
        for (long later = System.nanoTime() + 600_000_000; System.nanoTime() - later < 0;) {
            LockSupport.parkNanos(later - System.nanoTime());
        }
        useOnWall();
        require(!level.getBlockState(wall.north()).isAir(), "a sponge is placed on a bare wall once the key was up");
        level.setBlockAndUpdate(wall.north(), Blocks.AIR.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
    }

    private void useOnWall() {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(wall).add(0, 0, -0.5), Direction.NORTH, wall, false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /** A new washer is empty. Still water fills it, and so does a cauldron, level by level. */
    private void checkTank() {
        ItemStack can = player.getMainHandItem();
        ItemStack washer = new ItemStack(PaintItem.PRESSURE_WASHER.item());
        player.setItemInHand(InteractionHand.MAIN_HAND, washer);
        press(washer);
        require(!player.isUsingItem(), "nothing comes out of an empty washer");
        level.setBlockAndUpdate(wall, Blocks.WATER.defaultBlockState());
        press(washer);
        require(Tank.of(washer) == Tank.FULL && !player.isUsingItem(), "still water fills a washer");
        press(washer);
        require(player.isUsingItem(), "a full washer sprays, also at water");
        washer.onUseTick(level, player, player.getUseItemRemainingTicks());
        player.releaseUsingItem();
        require(Tank.of(washer) == Tank.FULL - 1, "a washer uses its water up");
        Tank.set(washer, Tank.LEVEL - 1);
        level.setBlockAndUpdate(wall, Blocks.WATER_CAULDRON.defaultBlockState()
            .setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
        press(washer);
        require(Tank.of(washer) == Tank.FULL - 1, "a washer takes what it has room for from a cauldron");
        require(level.getBlockState(wall).getValue(LayeredCauldronBlock.LEVEL) == 1, "the rest stays in there");
        Tank.set(washer, 0);
        press(washer);
        require(Tank.of(washer) == Tank.LEVEL && level.getBlockState(wall).is(Blocks.CAULDRON),
            "a washer empties a cauldron");
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
    }

    private void press(ItemStack tool) {
        tool.use(level, player, InteractionHand.MAIN_HAND);
    }

    /** A washer's water pushes what is before the wall, puts it out, and gets no farther. Then it puts out a fire. */
    private void checkWater() {
        ItemStack can = player.getMainHandItem();
        spray();
        player.setItemInHand(InteractionHand.MAIN_HAND, washer());
        BlockPos before = wall.north();
        Entity pig = helper.spawn(EntityType.PIG, BlockPos.ZERO);
        pig.setPos(Vec3.atBottomCenterOf(before));
        pig.setRemainingFireTicks(100);
        spray();
        double speed = pig.getDeltaMovement().z;
        pig.discard();
        require(speed > 0.2 && speed < 1, "water pushes a pig toward the wall, not at " + speed);
        require(!pig.isOnFire(), "water puts out a pig");
        require(texel() != Texel.BARE, "a pig keeps water off the wall");
        level.setBlockAndUpdate(before.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(before, Blocks.FIRE.defaultBlockState());
        require(level.getBlockState(before).is(Blocks.FIRE), "there is a fire");
        spray();
        require(level.getBlockState(before).isAir(), "water puts out a fire");
        require(texel() == Texel.BARE, "water washes the wall behind the fire");
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
    }

    /** Another player before the wall gets the paint in its place, in Creative too, until water takes it off. */
    private void checkOther() {
        become(Blocks.AIR);
        become(Blocks.STONE);
        ServerPlayer other = join(helper, opened);
        try {
            other.setGameMode(GameType.CREATIVE);
            other.setPos(Vec3.atBottomCenterOf(wall.north().below()));
            checkOther(other);
            checkAwards(other);
        } finally {
            level.getServer().getPlayerList().remove(other);
        }
    }

    /** The other player stands right before the wall. */
    private void checkAwards(ServerPlayer other) {
        require(has("fresh_paint"), "a first spray earns an advancement");
        require(!has("going_over") && !has("clean_slate") && !has("local_artist"), "one's own paint earns no other");
        ItemStack can = player.getMainHandItem();
        other.setItemInHand(InteractionHand.MAIN_HAND, can.copy());
        other.setXRot(player.getXRot());
        other.setYRot(player.getYRot());
        spray(other);
        require(texels() > 0, "the other player paints the wall");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WET_SPONGE));
        useOnWall();
        Graffiti.of(level.getServer()).tick();
        require(has("clean_slate") && !has("going_over"), "wiping off another's paint earns an advancement");
        spray(other);
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
        other.setPos(other.position().add(0, 10, 0));
        spray();
        require(has("going_over"), "painting over another's paint earns an advancement");
        require(!has("local_artist"), "there is no village here");
        checkHands(other);
        become(Blocks.AIR);
        become(Blocks.STONE);
    }

    /** Both sprayed before. */
    private void checkHands(ServerPlayer other) {
        Graffiti graffiti = Graffiti.of(level.getServer());
        ItemStack can = player.getMainHandItem();
        require(graffiti.hasStainedHands(player) && graffiti.hasStainedHands(other), "spraying stains hands");
        other.setPos(Vec3.atBottomCenterOf(wall.north().below()));
        player.setItemInHand(InteractionHand.MAIN_HAND, washer());
        spray();
        require(!graffiti.hasStainedHands(other), "a washer cleans another's hands");
        require(graffiti.hasStainedHands(player), "and not those that hold it");
        require(has("gotcha") && has("caught_red_handed"), "stained hands earn two advancements");
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
        other.setPos(other.position().add(0, 10, 0));
    }

    private boolean has(String award) {
        var all = level.getServer().getAdvancements();
        //? if >=1.21 {
        var advancement = all.get(PaintItem.id(award));
        //?} else
        /*var advancement = all.getAdvancement(PaintItem.id(award));*/
        require(advancement != null, "there is the advancement " + award);
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private void checkOther(ServerPlayer other) {
        Graffiti graffiti = Graffiti.of(level.getServer());
        ItemStack can = player.getMainHandItem();
        spray();
        require(texel() == Texel.BARE, "a player keeps paint off the wall");
        Stain stain = graffiti.stain(other);
        require(stain != null && stain.paint().equals(CanPaint.of(can)), "a player in Creative gets the can's paint");
        require(stain.edge() == 0, "one in Creative sees as before");
        other.setGameMode(GameType.SURVIVAL);
        spray();
        require(graffiti.stain(other).left() > stain.left(), "paint on a player builds up");
        require(graffiti.stain(other).edge() > 0 == player.canHarmPlayer(other), "PvP decides on the edge of the view");
        player.setItemInHand(InteractionHand.MAIN_HAND, washer());
        spray();
        require(graffiti.stain(other) == null, "water takes paint off a player");
        player.setItemInHand(InteractionHand.MAIN_HAND, can);
    }

    /** Runs a command of the mod as the server does, in the player's place. */
    private void command(String command) {
        level.getServer().getCommands().performPrefixedCommand(source(), "sprayart " + command);
    }

    /** How many painters the command finds. Only a dispatcher of our own hands back what it returns. */
    private int painters() {
        CommandDispatcher<CommandSourceStack> commands = new CommandDispatcher<>();
        PaintCommands.register(commands);
        try {
            return commands.execute("sprayart who", source());
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private CommandSourceStack source() {
        return level.getServer().createCommandSourceStack().withLevel(level).withPosition(Vec3.atCenterOf(wall))
            .withEntity(player).withSuppressedOutput();
    }

    /** Sets the wall and lets the tick end. */
    void become(Block block) {
        become(block.defaultBlockState());
    }

    void become(BlockState state) {
        level.setBlockAndUpdate(wall, state);
        Graffiti.of(level.getServer()).tick();
    }

    /** Uses the can for three ticks, as the game does for one who holds the key. */
    void spray() {
        spray(player);
    }

    private void spray(ServerPlayer painter) {
        ItemStack can = painter.getMainHandItem();
        can.use(level, painter, InteractionHand.MAIN_HAND);
        require(painter.isUsingItem(), "the can is in use while its player holds the key");
        for (int tick = 0; tick < 3; tick++) {
            can.onUseTick(level, painter, painter.getUseItemRemainingTicks());
        }
        painter.releaseUsingItem();
        Graffiti.of(level.getServer()).tick();
    }

    /** How many texels of the wall a spray at a width paints. It is taken back. */
    private int painted(int width) {
        heard(ToolMessage.Kind.WIDTH, width);
        spray();
        int painted = texels();
        heard(ToolMessage.Kind.UNDO, 0);
        return painted;
    }

    void heard(ToolMessage.Kind kind, int value) {
        Graffiti.of(level.getServer()).heard(player, new ToolMessage(kind, value).encode());
    }

    /** How many texels of the wall have paint. */
    private int texels() {
        return texels(wall, Direction.NORTH);
    }

    int texels(BlockPos pos, Direction side) {
        Canvas canvas = canvas(pos, side);
        return canvas == null ? 0 : (int) IntStream.range(0, Canvas.SIZE * Canvas.SIZE)
            .filter(at -> canvas.get(at % Canvas.SIZE, at / Canvas.SIZE) != Texel.BARE).count();
    }

    /** The texel in the middle of the face that the player looks at. */
    private int texel() {
        return texel(wall, Direction.NORTH);
    }

    int texel(BlockPos pos, Direction side) {
        Canvas canvas = canvas(pos, side);
        return canvas == null ? Texel.BARE : canvas.get(MIDDLE, MIDDLE);
    }

    Canvas canvas(BlockPos pos, Direction side) {
        ChunkPaint paint = PaintStorage.get().existing(level.getChunkAt(pos));
        return paint == null ? null
            : paint.get(ChunkPaint.key(pos.getX() & 15, pos.getY(), pos.getZ() & 15, side.get3DDataValue()));
    }

    static void require(boolean holds, String what) {
        if (!holds) {
            throw new IllegalStateException("Expected that " + what);
        }
    }
}

package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Spot;
import dev.sprayart.server.Graffiti;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
//? if <1.21.4
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
//? if >=1.21.4
/*import net.minecraft.world.InteractionResult;*/

/**
 * What a player holds use with to paint or to clean. It is in use as a bow is, so the game itself ends a stroke when
 * the player lets go, switches the item, opens a screen or dies.
 */
public final class SprayTool extends Item {
    private static final int AS_LONG_AS_HELD = 72_000;
    private final Nozzle nozzle;

    /**
     * What comes out of a tool, right at the wall and at the end of its reach: farther away it is wider and thinner.
     *
     * @param reach in blocks
     * @param near the spot's radius in 1/256 of a block, as is far
     * @param dense how much lands in the middle of the spot, as is thin
     */
    public record Nozzle(Spot.Tool tool, double reach, int near, int far, int dense, int thin) {
    }

    public SprayTool(Properties properties, Nozzle nozzle) {
        super(properties);
        this.nozzle = nozzle;
    }

    public Spot.Tool tool() {
        return nozzle.tool;
    }

    /** Whether it is a tool that paints, and so has a color. */
    public static boolean isCan(ItemStack stack) {
        return stack.getItem() instanceof SprayTool tool && tool.tool() == Spot.Tool.CAN;
    }

    /** The one in a player's hands, the main one first. */
    public static Optional<ItemStack> held(Player player) {
        return Stream.of(player.getMainHandItem(), player.getOffhandItem())
            .filter(stack -> stack.getItem() instanceof SprayTool).findFirst();
    }

    /** How far it reaches, in blocks. */
    public double reach() {
        return nozzle.reach;
    }

    /** What it puts on a wall so many blocks away, as it is set. */
    public Brush brush(double distance, ItemStack stack) {
        double far = Math.min(1, distance / nozzle.reach);
        int radius = ToolWidth.scale((int) between(nozzle.near, nozzle.far, far), ToolWidth.of(stack));
        return new Brush(nozzle.tool, Math.min(Spot.MAX_RADIUS, radius),
            isCan(stack) ? CanColor.of(stack).ordinal() : 0, false,
            (int) Math.round(between(nozzle.dense, nozzle.thin, far)));
    }

    private static double between(int near, int far, double share) {
        return near + (far - near) * share;
    }

    //? if >=1.21.4 {
    /*@Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        start(level, player, hand);
        return InteractionResult.CONSUME;
    }
    *///?} else {
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        start(level, player, hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
    //?}

    private static void start(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        if (player instanceof ServerPlayer sprayer) {
            Graffiti.of(level.getServer()).begin(sprayer);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (user instanceof ServerPlayer sprayer) {
            Graffiti.of(level.getServer()).spray(sprayer, this);
        }
    }

    //? if >=1.21 {
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return AS_LONG_AS_HELD;
    }
    //?} else {
    /*@Override
    public int getUseDuration(ItemStack stack) {
        return AS_LONG_AS_HELD;
    }
    *///?}
}

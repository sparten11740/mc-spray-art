package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Spot;
import dev.sprayart.paint.Texel;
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
    private static final double REACH = 4.5;
    /** The spot in 1/256 of a block at the wall and at full reach: farther away it is wider and thinner. */
    private static final int NEAR = 18;
    private static final int FAR = 64;
    private final Spot.Tool tool;

    public SprayTool(Properties properties, Spot.Tool tool) {
        super(properties);
        this.tool = tool;
    }

    /** The one in a player's hands, the main one first. */
    public static Optional<ItemStack> held(Player player) {
        return Stream.of(player.getMainHandItem(), player.getOffhandItem())
            .filter(stack -> stack.getItem() instanceof SprayTool).findFirst();
    }

    /** How far it reaches, in blocks. */
    public double reach() {
        return REACH;
    }

    /** What it puts on a wall so many blocks away, as it is set. */
    public Brush brush(double distance, ItemStack stack) {
        double far = Math.min(1, distance / REACH);
        int radius = ToolWidth.scale((int) (NEAR + (FAR - NEAR) * far), ToolWidth.of(stack));
        return new Brush(tool, Math.min(Spot.MAX_RADIUS, radius),
            tool == Spot.Tool.CAN ? CanColor.of(stack).ordinal() : 0, false, (int) Math.round(Texel.FULL - 3 * far));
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

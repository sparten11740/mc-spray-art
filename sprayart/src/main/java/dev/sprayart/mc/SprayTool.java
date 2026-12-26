package dev.sprayart.mc;

import dev.sprayart.paint.Brush;
import dev.sprayart.paint.Load;
import dev.sprayart.paint.Spot;
import dev.sprayart.server.Graffiti;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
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
    /** In ticks. */
    private static final int PUFF = 5;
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

    /** What comes out as its player looks. Water ends at all that it can push, and paint at a player, who gets it. */
    public Jet jet(Player player) {
        return Jet.of(player, nozzle.reach, entity -> switch (nozzle.tool) {
            case CAN -> Jet.isPlayer(entity);
            case WATER -> Jet.isLoose(entity);
            case ERASER -> false;
        });
    }

    /** What it puts on a wall so many blocks away, as it is set. */
    public Brush brush(double distance, ItemStack stack) {
        double far = Math.min(1, distance / nozzle.reach);
        int radius = ToolWidth.scale((int) between(nozzle.near, nozzle.far, far), ToolWidth.of(stack));
        return new Brush(nozzle.tool, Math.min(Spot.MAX_RADIUS, radius),
            isCan(stack) ? CanPaint.of(stack).index() : 0,
            (int) Math.round(between(nozzle.dense, nozzle.thin, far)));
    }

    private static double between(int near, int far, double share) {
        return near + (far - near) * share;
    }

    //? if >=1.21.4 {
    /*@Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return start(level, player, hand) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
    *///?} else {
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        return start(level, player, hand) ? InteractionResultHolder.consume(tool) : InteractionResultHolder.fail(tool);
    }
    //?}

    /** Whether anything comes out. */
    private static boolean start(Level level, Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        if (isCan(tool) && !CanLoad.hasPaint(player, tool)) {
            if (level.isClientSide()) {
                Overlay.show(player, Component.translatable("message.sprayart.empty"));
            }
            return false;
        }
        player.startUsingItem(hand);
        if (player instanceof ServerPlayer sprayer) {
            Graffiti.of(level.getServer()).begin(sprayer);
        }
        return true;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!(user instanceof ServerPlayer sprayer)) {
            return;
        }
        Graffiti graffiti = Graffiti.of(level.getServer());
        // The first tick of a puff pays for all of it, so the item changes, and is sent, only so often.
        if (!graffiti.goesOn(sprayer) || isCan(stack) && left % PUFF == 0 && !CanLoad.use(sprayer, stack)) {
            sprayer.stopUsingItem();
            return;
        }
        graffiti.spray(sprayer, this);
    }

    /** Whether the hand goes down and up again for what changed on a tool: not for paint that was used up. */
    private static boolean isAnother(ItemStack old, ItemStack now) {
        return !ItemStack.isSameItem(old, now) || isCan(now) && !CanPaint.of(old).equals(CanPaint.of(now));
    }

    //? if fabric && >=1.21 {
    /*@Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack old, ItemStack now) {
        return isAnother(old, now);
    }
    *///?} else if fabric {
    /*@Override
    public boolean allowNbtUpdateAnimation(Player player, InteractionHand hand, ItemStack old, ItemStack now) {
        return isAnother(old, now);
    }
    *///?} else {
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
        return slotChanged || isAnother(old, now);
    }
    //?}

    /** Below the item's picture, how much is left of the paint a can is set to. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return isCan(stack) && left(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.max(1, Math.round((float) MAX_BAR_WIDTH * left(stack) / Load.MOST));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return CanPaint.of(stack).rgb();
    }

    private static int left(ItemStack can) {
        return CanLoad.of(can).left(CanPaint.of(can));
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

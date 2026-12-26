package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.block.Wells;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The water in a washer. It is filled at any water that does not flow, or at a cauldron, which that empties. */
public final class Tank implements Supply {
    /** What it holds, in puffs of a quarter of a second. */
    public static final int FULL = 240;
    /** What one level of a cauldron gives, as three fill the tank. */
    public static final int LEVEL = FULL / Wells.CAULDRON;
    /** How near the water must be, in blocks. */
    private static final double REACH = 4.5;
    private static final int BLUE = 0x3F76E4;
    private static final String KEY = SprayArt.MOD_ID + ":water";

    /** The puffs left. */
    public static int of(ItemStack washer) {
        //? if >=1.21.5 {
        /*int water = ToolData.read(washer).getIntOr(KEY, 0);
        *///?} else
        int water = ToolData.read(washer).getInt(KEY);
        return Math.max(0, Math.min(FULL, water));
    }

    public static void set(ItemStack washer, int water) {
        ToolData.change(washer, data -> data.putInt(KEY, water));
    }

    @Override
    public boolean has(Player player, ItemStack tool) {
        return player.getAbilities().instabuild || of(tool) > 0;
    }

    @Override
    public boolean use(Player player, ItemStack tool) {
        if (!has(player, tool)) {
            return false;
        }
        if (!player.getAbilities().instabuild) {
            set(tool, of(tool) - 1);
        }
        return true;
    }

    @Override
    public float left(ItemStack tool) {
        return (float) of(tool) / FULL;
    }

    @Override
    public int color(ItemStack tool) {
        return BLUE;
    }

    @Override
    public Component missing() {
        return Component.translatable("message.sprayart.dry");
    }

    @Override
    public boolean refill(Player player, InteractionHand hand) {
        Level level = player.level();
        ItemStack washer = player.getItemInHand(hand);
        int room = player.getAbilities().instabuild ? 0 : FULL - of(washer);
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(Aim.look(player).scale(REACH)),
            ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        int water = room == 0 || hit.getType() != HitResult.Type.BLOCK ? 0
            : there(level, hit.getBlockPos(), room);
        // The server alone fills it, so that no washer has water it did not get.
        // A mod that is asked may put something else in the hand, or send the player to another level.
        if (water > 0 && player instanceof ServerPlayer owner && mayTake(owner, hand, hit)
            && owner.getItemInHand(hand) == washer && owner.level() == level) {
            pour(owner, washer, hit.getBlockPos());
        }
        // Who may not fill it did not mean to spray either.
        return water > 0;
    }

    /** Still water does not get less, so anyone may have some. */
    private static boolean mayTake(ServerPlayer owner, InteractionHand hand, BlockHitResult hit) {
        return Wells.levels(owner.level(), hit.getBlockPos()) == Wells.ENDLESS
            || Stroke.isAllowed(owner, owner.getItemInHand(hand), hit.getBlockPos(), hit.getDirection())
            && Platform.get().mayUse(owner, hand, hit);
    }

    /** How much water a block has for that much room. What has no room would be lost, so there is none of it. */
    private static int there(Level level, BlockPos pos, int room) {
        int levels = Wells.levels(level, pos);
        return levels == Wells.ENDLESS ? room : Math.min(levels, room / LEVEL) * LEVEL;
    }

    private static void pour(ServerPlayer owner, ItemStack washer, BlockPos pos) {
        Level level = owner.level();
        // It may have changed the block or filled the washer too.
        int water = there(level, pos, FULL - of(washer));
        if (water > 0 && (Wells.levels(level, pos) == Wells.ENDLESS || Wells.take(level, pos, water / LEVEL))) {
            set(washer, of(washer) + water);
            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.BUCKET_FILL,
                SoundSource.PLAYERS, 1, 1);
        }
    }
}

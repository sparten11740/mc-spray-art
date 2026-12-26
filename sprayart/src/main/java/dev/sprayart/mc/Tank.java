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
        ItemStack washer = player.getItemInHand(hand);
        int room = player.getAbilities().instabuild ? 0 : FULL - of(washer);
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(Aim.look(player).scale(REACH)),
            ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        int water = room == 0 || hit.getType() != HitResult.Type.BLOCK ? 0 : draw(player, hand, hit, room);
        if (water > 0) {
            set(washer, of(washer) + water);
            player.level().playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL,
                SoundSource.PLAYERS, 1, 1);
        }
        return water > 0;
    }

    /** Takes water from a block, no more than there is room for. How much. */
    private static int draw(Player player, InteractionHand hand, BlockHitResult hit, int room) {
        BlockPos pos = hit.getBlockPos();
        int there = Wells.levels(player.level(), pos);
        if (there == Wells.ENDLESS) {
            return room;
        }
        // Water that has no room would be lost.
        int levels = Math.min(there, room / LEVEL);
        if (levels == 0 || !(player instanceof ServerPlayer owner)) {
            return levels * LEVEL;
        }
        if (!Stroke.isAllowed(owner, owner.getItemInHand(hand), pos, hit.getDirection())
            || !Platform.get().mayUse(owner, hand, hit)) {
            // Their client has filled the washer already.
            owner.containerMenu.sendAllDataToRemote();
            return 0;
        }
        Wells.take(player.level(), pos, levels);
        return levels * LEVEL;
    }
}

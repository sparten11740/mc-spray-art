package dev.sprayart.client;

import dev.sprayart.mc.SprayTool;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** How others see a player hold a tool in use: with a straight arm, toward what the player looks at. */
public final class Grip {
    /** Where the shoulders of a player's model are, in blocks aside and up from the feet, and up when sneaking. */
    private static final double ASIDE = 0.29;
    private static final double UP = 1.29;
    private static final double UP_SNEAKING = 0.98;

    private Grip() {
    }

    /** Points the arm with the tool, after the game has moved all parts of the model. */
    public static void point(Player player, ModelPart head, ModelPart rightArm, ModelPart leftArm) {
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof SprayTool)) {
            return;
        }
        ModelPart arm = usesRightArm(player) ? rightArm : leftArm;
        arm.zRot = 0;
        if (isLying(player)) {
            // Past the head. The game turns the whole body to where one swims or glides, but not who crawls.
            boolean crawls = !player.isInWater() && !player.isFallFlying();
            arm.xRot = (crawls ? player.getXRot() * Mth.DEG_TO_RAD : 0) - Mth.PI;
            arm.yRot = 0;
        } else {
            arm.xRot = head.xRot - Mth.HALF_PI;
            arm.yRot = head.yRot;
        }
    }

    /**
     * Whether an item is the one that its user holds use with. What a tool uses up gives the player a new stack. Until
     * the next tick the game counts only the old one as in use, and shows that in one's own view, but the new one in
     * the view of others.
     */
    public static boolean isInUse(LivingEntity user, ItemStack stack) {
        return user != null && user.isUsingItem()
            && (user.getUseItem() == stack || user.getItemInHand(user.getUsedItemHand()) == stack);
    }

    /** Swimming, crawling or gliding: the arm is then ahead of the eyes and not below them. */
    private static boolean isLying(Player player) {
        return player.isVisuallySwimming() || player.isFallFlying();
    }

    /** @param place how far from the shoulder: aside, on the side of the arm in use, up and ahead */
    static Vec3 fromShoulder(Player player, Vec3 place) {
        if (isLying(player)) {
            return fromEyes(player, place);
        }
        Vec3 shoulder = place(player, Vec3.directionFromRotation(0, player.yBodyRot), new Vec3(0, 1, 0),
            new Vec3(ASIDE, player.isCrouching() ? UP_SNEAKING : UP, 0));
        Vec3 hand = place(player, player.getViewVector(1), player.getUpVector(1), place);
        return player.position().add(shoulder.add(hand).scale(player.getScale()));
    }

    /** @param place how far from the eyes: aside, on the side of the arm in use, up and ahead */
    static Vec3 fromEyes(Player player, Vec3 place) {
        return player.getEyePosition().add(place(player, player.getViewVector(1), player.getUpVector(1), place));
    }

    private static Vec3 place(Player player, Vec3 ahead, Vec3 up, Vec3 place) {
        return ahead.cross(up).scale(usesRightArm(player) ? place.x : -place.x).add(up.scale(place.y))
            .add(ahead.scale(place.z));
    }

    private static boolean usesRightArm(Player player) {
        return (player.getUsedItemHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
    }
}

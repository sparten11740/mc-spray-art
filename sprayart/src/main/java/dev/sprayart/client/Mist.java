package dev.sprayart.client;

import dev.sprayart.mc.CanColor;
import dev.sprayart.mc.SprayTool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
//? if <1.21.4
import org.joml.Vector3f;

/** What is seen of a spray between the can and the wall. */
final class Mist {
    private static final int DROPLETS_A_TICK = 5;
    /** How long a droplet takes to the wall, in ticks. */
    private static final int FLIGHT = 4;
    private static final float DROPLET = 0.35f;
    /** How much the cone opens, for each block it is long. */
    private static final double SPREAD = 0.05;

    private Mist() {
    }

    /** A tick's droplets, from the can of one who sprays to where they aim. */
    static void spray(ClientLevel level, Player player) {
        double reach = player.getUseItem().getItem() instanceof SprayTool tool ? tool.reach() : 0;
        Vec3 from = nozzle(player);
        HitResult hit = player.pick(reach, 1, false);
        Vec3 way = hit.getLocation().subtract(from);
        int rgb = CanColor.of(player.getUseItem()).rgb();
        for (int droplet = 0; droplet < DROPLETS_A_TICK; droplet++) {
            fly(level.getRandom(), from, way, rgb);
        }
    }

    private static void fly(RandomSource random, Vec3 from, Vec3 way, int rgb) {
        double spread = SPREAD * way.length();
        Vec3 speed = way.add(random.nextGaussian() * spread, random.nextGaussian() * spread,
            random.nextGaussian() * spread).scale(1.0 / FLIGHT);
        // Somewhere on its first tick's way, or the droplets of a tick would fly as one clump.
        Vec3 at = from.add(speed.scale(random.nextDouble()));
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(dust(rgb), at.x, at.y, at.z, 0, 0, 0);
        if (particle != null) {
            particle.setParticleSpeed(speed.x, speed.y, speed.z);
            particle.setLifetime(FLIGHT);
        }
    }

    private static DustParticleOptions dust(int rgb) {
        //? if >=1.21.4 {
        /*return new DustParticleOptions(rgb, DROPLET);
        *///?} else
        return new DustParticleOptions(new Vector3f(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255).div(255), DROPLET);
    }

    /** About where the can is, in one's own view or in another's hand. */
    private static Vec3 nozzle(Player player) {
        Vec3 ahead = player.getViewVector(1);
        Vec3 up = player.getUpVector(1);
        boolean mainHand = player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        boolean rightHand = mainHand == (player.getMainArm() == HumanoidArm.RIGHT);
        Vec3 aside = ahead.cross(up).scale(rightHand ? 0.32 : -0.32);
        return player.getEyePosition().add(ahead.scale(0.7)).add(aside).add(up.scale(-0.2));
    }
}

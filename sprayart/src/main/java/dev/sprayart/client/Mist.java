package dev.sprayart.client;

import dev.sprayart.mc.Aim;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.Jet;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Spot;
import dev.sprayart.paint.Texel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
//? if <1.21.4
import org.joml.Vector3f;

/** What is seen between a tool and the wall: a can's mist, or a washer's jet and what it washes off. */
final class Mist {
    /** The colors of water in the air. */
    private static final int[] WATER = {0xF4FBFF, 0xBFE6FF, 0x8CCBF2};
    private static final int MIST_A_TICK = 5;
    private static final int JET_A_TICK = 20;
    /** How long a droplet takes to the wall, in ticks. */
    private static final int FLIGHT = 4;
    private static final float DROPLET = 0.35f;
    /** How much the cone of a can opens, for each block it is long, and that of a washer. */
    private static final double SPREAD = 0.05;
    private static final double JET_SPREAD = 0.08;
    /** How long washed off paint falls, in ticks, and how fast, in blocks a tick. */
    private static final int FALL = 12;
    private static final double FALLING = 0.12;

    /** Where nozzles are, in blocks aside, up and ahead: from one's own eyes, or from the shoulder of another. */
    private static final Vec3 CAN = new Vec3(0.37, -0.22, 0.7);
    private static final Vec3 CAN_OF_OTHERS = new Vec3(0, 0.32, 0.6);
    private static final Vec3 WASHER = new Vec3(0.43, -0.25, 1.14);
    private static final Vec3 WASHER_OF_OTHERS = new Vec3(0, 0.13, 1.2);
    /** How much nearer a washer's nozzle is for each block to the wall, or its jet would start behind a close one. */
    private static final double CLOSEST = 0.7;

    private Mist() {
    }

    /** A tick's droplets, from the tool of one who sprays to where they aim. */
    static void spray(ClientLevel level, Player player, ClientPaint paint) {
        ItemStack stack = player.getUseItem();
        if (!(stack.getItem() instanceof SprayTool tool) || tool.tool() == Spot.Tool.ERASER) {
            return;
        }
        Jet jet = tool.jet(player);
        if (SprayTool.isCan(stack)) {
            Vec3 from = isOwnView(player) ? Grip.fromEyes(player, CAN) : Grip.fromShoulder(player, CAN_OF_OTHERS);
            Vec3 to = jet.entity() == null ? Aim.sight(player, tool.reach()).getLocation() : jet.to();
            fly(level.getRandom(), from, to.subtract(from), SPREAD, MIST_A_TICK, CanPaint.of(stack).rgb());
            return;
        }
        double near = Math.min(1, jet.length() * CLOSEST);
        Vec3 from = isOwnView(player) ? Grip.fromEyes(player, WASHER.scale(near))
            : Grip.fromShoulder(player, WASHER_OF_OTHERS.scale(near));
        fly(level.getRandom(), from, jet.to().subtract(from), JET_SPREAD, JET_A_TICK, WATER);
        if (jet.entity() != null) {
            splash(level, jet.to(), jet.direction().scale(-0.1));
        }
        Aim.of(player, jet.free(tool.reach()))
            .ifPresent(aim -> washOff(level, aim, paint.texel(level, aim)));
    }

    private static void splash(ClientLevel level, Vec3 at, Vec3 speed) {
        level.addParticle(ParticleTypes.SPLASH, at.x, at.y, at.z, speed.x, 0.1, speed.z);
    }

    /** Water splashes off the wall, and with it falls the paint it takes. */
    private static void washOff(ClientLevel level, Aim aim, byte texel) {
        Direction side = aim.side();
        Vec3 off = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
        Vec3 before = aim.at().add(off.scale(0.1));
        splash(level, before, off.scale(0.1));
        if (texel != Texel.BARE) {
            RandomSource random = level.getRandom();
            Vec3 speed = off.scale(0.04).add(random.nextGaussian() * 0.03, -FALLING, random.nextGaussian() * 0.03);
            drop(before, speed, Paint.of(Texel.paint(texel)).rgb(), FALL);
        }
    }

    private static void fly(RandomSource random, Vec3 from, Vec3 way, double opens, int droplets, int... colors) {
        double spread = opens * way.length();
        for (int droplet = 0; droplet < droplets; droplet++) {
            Vec3 speed = way.add(random.nextGaussian() * spread, random.nextGaussian() * spread,
                random.nextGaussian() * spread).scale(1.0 / FLIGHT);
            // Somewhere on its first tick's way, or the droplets of a tick would fly as one clump.
            drop(from.add(speed.scale(random.nextDouble())), speed, colors[random.nextInt(colors.length)], FLIGHT);
        }
    }

    private static void drop(Vec3 at, Vec3 speed, int rgb, int ticks) {
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(dust(rgb), at.x, at.y, at.z, 0, 0, 0);
        if (particle != null) {
            particle.setParticleSpeed(speed.x, speed.y, speed.z);
            particle.setLifetime(ticks);
        }
    }

    private static DustParticleOptions dust(int rgb) {
        //? if >=1.21.4 {
        /*return new DustParticleOptions(rgb, DROPLET);
        *///?} else
        return new DustParticleOptions(new Vector3f(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255).div(255), DROPLET);
    }

    private static boolean isOwnView(Player player) {
        Minecraft game = Minecraft.getInstance();
        return player == game.getCameraEntity() && game.options.getCameraType().isFirstPerson();
    }
}

package dev.sprayart.server;

import dev.sprayart.mc.Flow;
import dev.sprayart.mc.Jet;
import dev.sprayart.mc.Ship;
import dev.sprayart.mc.Ships;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The water out of a washer. It pushes things, puts out fires and washes players, also those that it can't push. */
public final class Water implements Flow {
    /** How fast it makes things go, in blocks a tick: right at the nozzle, and at the end of its reach. */
    private static final double FAST = 0.7;
    private static final double SLOW = 0.3;
    /** The part of the missing speed that a tick adds. */
    private static final double GAIN = 0.5;
    /** Players move by themselves and only hear of a push. More of them would hold them in the air. */
    private static final int TICKS_A_PLAYERS_PUSH = 4;
    private static final double PLAYERS_LIFT = 0.1;
    /** How far apart it looks for fires, and how far into the block that stops it, in blocks. */
    private static final double STEP = 0.5;
    private static final double INTO = 0.01;
    /** The game's own sound and smoke of a fire put out. */
    private static final int FIZZ = 1009;

    @Override
    public boolean stopsAt(Entity entity) {
        return Jet.isLoose(entity) || Jet.isPlayer(entity);
    }

    @Override
    public boolean goesPastPlants() {
        return true;
    }

    @Override
    public void act(Sprayer by, ServerPlayer player, Jet jet, double reach) {
        ServerLevel level = (ServerLevel) player.level();
        Predicate<BlockPos> may = pos -> by.mayUse(player, pos);
        dowse(player, level, jet, may);
        if (jet.entity() != null) {
            hit(player, level, jet, reach, may);
        }
        if (jet.entity() instanceof ServerPlayer other) {
            wash(by.graffiti(), player, other);
        }
    }

    private static void wash(Graffiti graffiti, ServerPlayer player, ServerPlayer other) {
        graffiti.stains().wash(other);
        if (graffiti.smudges().wash(other)) {
            Awards.give(player, "gotcha");
        }
    }

    /**
     * Puts out what it hits, and pushes it where the player may.
     *
     * @param may whether the player may use a tool at a block
     */
    private static void hit(ServerPlayer player, ServerLevel level, Jet jet, double reach, Predicate<BlockPos> may) {
        Entity entity = jet.entity();
        if (entity.isOnFire()) {
            entity.extinguishFire();
        }
        if (!may.test(entity.blockPosition()) || isSpared(player, entity)) {
            return;
        }
        double speed = FAST + (SLOW - FAST) * Math.min(1, jet.length() / reach);
        if (entity instanceof LivingEntity living) {
            speed *= 1 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (living.isSensitiveToWater()) {
                splash(player, level, living);
            }
        }
        if (speed > 0) {
            Ship ship = Ships.at(level, entity.blockPosition());
            push(level, entity, ship == null ? jet.direction() : ship.turnedBack(jet.direction()), speed);
        }
    }

    /** Players who may not be harmed, or hold on to something, and what a player steers. */
    private static boolean isSpared(ServerPlayer player, Entity entity) {
        return !Jet.isLoose(entity) || entity.getControllingPassenger() instanceof Player
            || entity instanceof Player other && !Harm.isAllowed(player, other);
    }

    /** Speeds a thing up to the water's speed, and no further. Water from above does not press it into the ground. */
    private static void push(ServerLevel level, Entity entity, Vec3 way, double speed) {
        if (entity instanceof ServerPlayer player) {
            if (player.onGround() && level.getGameTime() % TICKS_A_PLAYERS_PUSH == 0) {
                player.setDeltaMovement(way.x * speed, PLAYERS_LIFT, way.z * speed);
                tell(player);
            }
            return;
        }
        double missing = (speed - entity.getDeltaMovement().dot(way)) * GAIN;
        if (missing > 0) {
            entity.push(way.x * missing, Math.max(0, way.y * missing), way.z * missing);
        }
    }

    /** Has the game send a player their new speed. */
    private static void tell(ServerPlayer player) {
        //? if >=26.3 {
        /*player.syncVelocity = true;
        *///?} else
        player.hurtMarked = true;
    }

    /** As a splash of water hurts blazes and endermen. The game itself lets them rest between two. */
    private static void splash(ServerPlayer player, ServerLevel level, LivingEntity living) {
        //? if >=1.21.4 {
        /*living.hurtServer(level, level.damageSources().indirectMagic(player, player), 1);
        *///?} else
        living.hurt(level.damageSources().indirectMagic(player, player), 1);
    }

    /** Puts out the fires, candles and campfires on its way, and the one that stops it. */
    private static void dowse(ServerPlayer player, ServerLevel level, Jet jet, Predicate<BlockPos> may) {
        Set<BlockPos> blocks = new LinkedHashSet<>();
        List<Ship> ships = Ships.between(level, jet.from(), jet.to());
        for (double at = 0; at < jet.length(); at += STEP) {
            addAll(blocks, ships, jet.from().add(jet.direction().scale(at)));
        }
        addAll(blocks, ships, jet.to().add(jet.direction().scale(INTO)));
        blocks.stream().filter(pos -> burns(level.getBlockState(pos)) && may.test(pos))
            .forEach(pos -> dowse(player, level, pos));
    }

    /** Adds the block at a place in the world, and that of every ship there. */
    private static void addAll(Set<BlockPos> blocks, List<Ship> ships, Vec3 at) {
        blocks.add(BlockPos.containing(at));
        ships.forEach(ship -> blocks.add(BlockPos.containing(ship.toDeck(at))));
    }

    private static boolean burns(BlockState state) {
        return state.is(BlockTags.FIRE) || AbstractCandleBlock.isLit(state) || CampfireBlock.isLitCampfire(state);
    }

    private static void dowse(ServerPlayer player, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (AbstractCandleBlock.isLit(state)) {
            AbstractCandleBlock.extinguish(player, state, level, pos);
            return;
        }
        level.levelEvent(FIZZ, pos, 0);
        if (state.is(BlockTags.FIRE)) {
            level.removeBlock(pos, false);
            return;
        }
        //? if >=26.3 {
        /*CampfireBlock.douse(player, level, pos, state);
        *///?} else
        CampfireBlock.dowse(player, level, pos, state);
        level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, false));
    }
}

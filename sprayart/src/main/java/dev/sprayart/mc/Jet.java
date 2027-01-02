package dev.sprayart.mc;

import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The way of what comes out of a tool, which ends at the first thing it hits. It goes through grass, and is on that
 * too.
 *
 * @param entity what it hits before any block, or null
 */
public record Jet(Vec3 from, Vec3 to, Entity entity) {
    /**
     * From a player's eyes, as they look.
     *
     * @param stops what it does not go through
     */
    static Jet of(Player player, double reach, Predicate<Entity> stops) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = Aim.end(player, Aim.firm(player, reach));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1),
            stops, eye.distanceToSqr(end));
        // Some things are kept on the deck of the ship that they are on, and are hit there.
        Vec3 met = hit == null ? null
            : Ships.met(player.level(), hit.getEntity().blockPosition(), hit.getLocation(), eye, end);
        return met == null ? new Jet(eye, end, null) : new Jet(eye, met, hit.getEntity());
    }

    /** Creatures, boats, minecarts and dropped items, but nothing that hangs or stands as a decoration. */
    public static boolean isLoose(Entity entity) {
        return (entity.isPushable() || entity instanceof ItemEntity) && !entity.isPassenger();
    }

    public static boolean isPlayer(Entity entity) {
        return entity instanceof Player && !entity.isSpectator();
    }

    /** How far it gets onto walls, in blocks, where its tool reaches so far. It ends at a creature or thing. */
    public double free(double reach) {
        return entity == null ? reach : length();
    }

    /** How long it is, in blocks. */
    public double length() {
        return from.distanceTo(to);
    }

    public Vec3 direction() {
        return to.subtract(from).normalize();
    }
}

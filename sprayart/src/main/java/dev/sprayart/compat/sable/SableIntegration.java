package dev.sprayart.compat.sable;

import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.sprayart.mc.Ship;
import dev.sprayart.mc.Ships;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Everything Spray Art asks Sable belongs in this package: where its ships are, which it calls sub-levels. What Sable
 * itself has to tell, as it builds a ship, comes from the mixins of the same name.
 */
public final class SableIntegration implements Runnable, Ships.Fleet {
    /** A ship as it is at one moment. */
    private record SableShip(SubLevelAccess ship, Pose3dc pose) implements Ship {
        @Override
        public Vec3 toWorld(Vec3 onDeck) {
            return pose.transformPosition(onDeck);
        }

        @Override
        public Vec3 toDeck(Vec3 inWorld) {
            return pose.transformPositionInverse(inWorld);
        }

        @Override
        public int shaded(int light) {
            return ship instanceof Shaded shaded ? shaded.sprayart$shaded(light) : light;
        }
    }

    @Override
    public void run() {
        Ships.add(this);
    }

    @Override
    public Ship at(Level level, int chunkX, int chunkZ) {
        SubLevelAccess ship = SableCompanion.INSTANCE.getContaining(level, chunkX, chunkZ);
        return ship == null ? null : new SableShip(ship, ship.logicalPose());
    }

    @Override
    public Ship shown(Level level, int chunkX, int chunkZ) {
        SubLevelAccess ship = SableCompanion.INSTANCE.getContaining(level, chunkX, chunkZ);
        if (ship == null) {
            return null;
        }
        return new SableShip(ship, ship instanceof ClientSubLevelAccess seen ? seen.renderPose() : ship.logicalPose());
    }

    @Override
    public List<Ship> in(Level level, AABB box) {
        List<Ship> ships = new ArrayList<>();
        for (SubLevelAccess ship : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(box))) {
            ships.add(new SableShip(ship, ship.logicalPose()));
        }
        return ships;
    }
}

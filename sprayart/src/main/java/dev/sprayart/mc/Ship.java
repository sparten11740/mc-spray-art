package dev.sprayart.mc;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Blocks that another mod moves about as one. The level keeps them at a place of their own, far from everything, which
 * is the deck here. They are seen and hit in the world, where the ship is, and may be turned there.
 */
public interface Ship {
    /** Where in the world a place on the deck is. */
    Vec3 toWorld(Vec3 onDeck);

    /** Where on the deck a place in the world is. */
    Vec3 toDeck(Vec3 inWorld);

    /** The light on the deck, packed as the game does, as it is where the ship is. */
    int shaded(int light);

    /** A way on the deck as it leads in the world. */
    default Vec3 turned(Vec3 way) {
        return toWorld(way).subtract(toWorld(Vec3.ZERO));
    }

    /** A way in the world as it leads on the deck. */
    default Vec3 turnedBack(Vec3 way) {
        return toDeck(way).subtract(toDeck(Vec3.ZERO));
    }

    /** How the ship is turned in the world, and how large it is there. */
    default Matrix4f turn() {
        Vec3 x = turned(new Vec3(1, 0, 0));
        Vec3 y = turned(new Vec3(0, 1, 0));
        Vec3 z = turned(new Vec3(0, 0, 1));
        return new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0,
            (float) z.x, (float) z.y, (float) z.z, 0, 0, 0, 0, 1);
    }
}

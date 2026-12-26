package dev.sprayart.mc;

import dev.sprayart.server.Sprayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** What comes out of a tool, and what it does before it gets to the wall. A tool of another kind has one of its own. */
public interface Flow {
    /** Goes past everything, and does nothing on its way. */
    Flow NOTHING = entity -> false;

    /** Whether it ends at an entity, which gets it in place of the wall. */
    boolean stopsAt(Entity entity);

    /** Whether it gets past a plant to the wall behind it, and is on both. */
    default boolean goesPastPlants() {
        return false;
    }

    /** What it does on its way in a tick, on the server. */
    default void act(Sprayer by, ServerPlayer player, Jet jet, double reach) {
    }
}

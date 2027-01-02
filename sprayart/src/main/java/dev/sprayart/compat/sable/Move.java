package dev.sprayart.compat.sable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Where Sable moves blocks to, as it makes a ship of them or takes one apart. */
public interface Move {
    BlockPos sprayart$to(BlockPos from);

    /** The level that they are in then. */
    ServerLevel sprayart$level();
}

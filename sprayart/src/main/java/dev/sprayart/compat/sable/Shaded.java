package dev.sprayart.compat.sable;

/** A ship as a client has it, which knows how much of the sky it sees where it is. */
public interface Shaded {
    /** The light on the deck as the ship's blocks are drawn in it. Both are packed as the game does. */
    int sprayart$shaded(int light);
}

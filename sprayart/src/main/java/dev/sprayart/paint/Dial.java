package dev.sprayart.paint;

/** Things to choose from around a middle, the first at the top and the others clockwise after it. */
public record Dial(int size) {
    /** Which one lies in the direction of a point, given how far right of the middle and below it the point is. */
    public int at(double right, double below) {
        double turns = Math.atan2(right, -below) / (2 * Math.PI);
        return Math.floorMod(Math.round(turns * size), size);
    }

    /** How far right of the middle one lies, at a distance of 1. */
    public double right(int index) {
        return Math.sin(2 * Math.PI * index / size);
    }

    /** How far below the middle one lies, at a distance of 1. */
    public double below(int index) {
        return -Math.cos(2 * Math.PI * index / size);
    }
}

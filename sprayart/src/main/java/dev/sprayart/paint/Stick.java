package dev.sprayart.paint;

/**
 * Turns the mouse's movements into a direction, as a gamepad's stick has one. It goes no farther than its reach, so a
 * short movement turns it round from anywhere.
 */
public final class Stick {
    /** Closer to the middle than this part of the reach, it points nowhere. */
    private static final double STILL = 0.4;
    private final double reach;
    private double right;
    private double below;

    public Stick(double reach) {
        this.reach = reach;
    }

    public void move(double right, double below) {
        this.right += right;
        this.below += below;
        double far = Math.hypot(this.right, this.below);
        if (far > reach) {
            this.right *= reach / far;
            this.below *= reach / far;
        }
    }

    public boolean points() {
        return Math.hypot(right, below) >= reach * STILL;
    }

    /** Which of the things around a dial it points at. */
    public int at(Dial dial) {
        return dial.at(right, below);
    }
}

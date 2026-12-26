package dev.sprayart.paint;

/**
 * A color as one mixes it, each part from 0 to 1.
 *
 * @param hue which one, around the rainbow
 * @param strength from gray to the pure color
 * @param light from black to as bright as it gets
 */
public record Shade(double hue, double strength, double light) {
    private static final int MOST = 0xFF;
    /** The rainbow goes from red to yellow, green, cyan, blue and magenta, and back to red. */
    public static final int SIXTHS = 6;

    public Shade {
        hue = within(hue);
        strength = within(strength);
        light = within(light);
    }

    private static double within(double part) {
        return Math.max(0, Math.min(1, part));
    }

    /**
     * That color. A gray has any hue, and black any strength too, so those stay what they were before. Dark and pale
     * colors have few hues to tell apart, so one that is the same as before stays all that it was.
     */
    public static Shade of(int rgb, Shade before) {
        if (rgb == before.rgb()) {
            return before;
        }
        int red = rgb >> 16 & MOST;
        int green = rgb >> 8 & MOST;
        int blue = rgb & MOST;
        int most = Math.max(red, Math.max(green, blue));
        double apart = most - Math.min(red, Math.min(green, blue));
        double light = (double) most / MOST;
        if (apart == 0) {
            return new Shade(before.hue, most == 0 ? before.strength : 0, light);
        }
        double sixths = most == red ? (green - blue) / apart + (green < blue ? SIXTHS : 0)
            : most == green ? (blue - red) / apart + 2 : (red - green) / apart + 4;
        return new Shade(sixths / SIXTHS, apart / most, light);
    }

    public int rgb() {
        return part(5) << 16 | part(3) << 8 | part(1);
    }

    /** @param from which sixth of the rainbow, counted back, the part starts to fade at */
    private int part(int from) {
        double at = (from + hue * SIXTHS) % SIXTHS;
        double fades = Math.max(0, Math.min(1, Math.min(at, 4 - at)));
        return (int) Math.round(MOST * light * (1 - strength * fades));
    }
}

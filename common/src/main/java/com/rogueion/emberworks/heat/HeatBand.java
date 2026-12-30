package com.rogueion.emberworks.heat;

/** How hot a network is, in the four steps players see: machine speed, heat use and glow. */
public enum HeatBand {
    COLD(Double.NEGATIVE_INFINITY, 0, 0, 0),
    WARM(400, 1, 1, 4),
    HOT(1300, 1.5, 2, 9),
    WHITE_HOT(1600, 2, 3, 14);

    /** A network has to cool this far below a band before it drops out, so lights don't flicker at the edge. */
    public static final double BUFFER = 25;

    private static final HeatBand[] VALUES = values();

    private final double from;
    private final double speed;
    private final double heatUse;
    private final int light;

    HeatBand(double from, double speed, double heatUse, int light) {
        this.from = from;
        this.speed = speed;
        this.heatUse = heatUse;
        this.light = light;
    }

    public static HeatBand of(double fahrenheit) {
        HeatBand band = COLD;
        for (HeatBand next : VALUES) {
            if (fahrenheit >= next.from) band = next;
        }
        return band;
    }

    /** The band to show next, given the one showing now. Climbing is instant, dropping waits for the buffer. */
    public HeatBand update(double fahrenheit) {
        HeatBand now = of(fahrenheit);
        if (now.ordinal() >= ordinal()) return now;

        HeatBand buffered = of(fahrenheit + BUFFER);
        return buffered.ordinal() < ordinal() ? buffered : this;
    }

    /** Lowest temperature of this band in °F. */
    public double from() {
        return from;
    }

    public double speed() {
        return speed;
    }

    public double heatUse() {
        return heatUse;
    }

    public int light() {
        return light;
    }
}

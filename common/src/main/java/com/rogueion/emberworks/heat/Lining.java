package com.rogueion.emberworks.heat;

import java.util.Locale;

/** The five Heat Linings: how hot each one is safe to run, and how much wear it can take. */
public enum Lining {
    COPPER(1500, 100),
    IRON(1600, 200),
    GOLD(1800, 80),
    DIAMOND(2000, 500),
    NETHERITE(2400, 1000);

    /** Condition lost by each finished operation in a white-hot machine, even when the lining can take the heat. */
    public static final double WHITE_HOT_WEAR = 1 / 20.0;

    private final int limit;
    private final int condition;

    Lining(int limit, int condition) {
        this.limit = limit;
        this.condition = condition;
    }

    /** The hottest it can safely run, in °F. */
    public int limit() {
        return limit;
    }

    /** Its condition when new. */
    public int condition() {
        return condition;
    }

    /** Condition lost in one tick at this temperature: 1 per second for every 100°F over the limit. */
    public double overheatWear(double fahrenheit) {
        return Math.max(0, fahrenheit - limit) / 100 / 20;
    }

    /** The name used in item IDs and save files. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Lining byId(String id) {
        for (Lining lining : values()) {
            if (lining.id().equals(id)) return lining;
        }
        return COPPER;
    }
}

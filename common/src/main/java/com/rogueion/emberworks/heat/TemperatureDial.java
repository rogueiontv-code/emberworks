package com.rogueion.emberworks.heat;

/** The setting on a Firebox or Heat Vent. One click is 100°F, or 50°C for players who read Celsius. */
public final class TemperatureDial {
    public static final int MIN = 400;
    public static final int MAX = 1800;

    private TemperatureDial() {}

    /** The next setting up or down in the player's own unit, in °F. Going past either end wraps around. */
    public static int turn(int current, boolean up, TemperatureUnit unit) {
        int next;
        if (unit == TemperatureUnit.CELSIUS) {
            double steps = unit.fromFahrenheit(current) / 50;
            // Settings are stored in whole °F, so a round number of °C can come back slightly off.
            double nearest = Math.rint(steps);
            if (Math.abs(steps - nearest) < 0.02) steps = nearest;
            next = (int) Math.round(unit.toFahrenheit((up ? Math.floor(steps) + 1 : Math.ceil(steps) - 1) * 50));
        } else {
            next = up ? Math.floorDiv(current, 100) * 100 + 100 : -Math.floorDiv(-current, 100) * 100 - 100;
        }
        if (next > MAX) return current < MAX ? MAX : MIN;
        if (next < MIN) return current > MIN ? MIN : MAX;
        return next;
    }
}

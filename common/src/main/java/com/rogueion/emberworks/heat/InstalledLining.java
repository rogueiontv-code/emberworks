package com.rogueion.emberworks.heat;

/** The lining inside a machine and how much condition it has left. At 0 it is cracked. */
public record InstalledLining(Lining type, double condition) {
    /** Every new machine comes with this. */
    public static final InstalledLining NEW_COPPER = fresh(Lining.COPPER);

    /** Below this the machine smokes and hisses. */
    public static final double WORN = 0.5;
    /** Below this it glows white and sends a redstone signal. */
    public static final double FAILING = 0.2;

    public InstalledLining {
        condition = Math.clamp(condition, 0, type.condition());
    }

    public static InstalledLining fresh(Lining type) {
        return new InstalledLining(type, type.condition());
    }

    public InstalledLining wear(double amount) {
        return amount <= 0 ? this : new InstalledLining(type, condition - amount);
    }

    public boolean cracked() {
        return condition <= 0;
    }

    /** From 0 to 1. */
    public double fraction() {
        return condition / type.condition();
    }

    /** For the player. Only a cracked lining ever reads 0%. */
    public int percent() {
        return cracked() ? 0 : Math.max(1, (int) Math.round(fraction() * 100));
    }
}

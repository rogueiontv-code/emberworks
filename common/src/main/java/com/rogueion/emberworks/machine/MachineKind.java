package com.rogueion.emberworks.machine;

import java.util.Locale;

import com.rogueion.emberworks.heat.HeatBand;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** What sets the heat machines apart. Everything else about them is shared. */
public enum MachineKind {
    CRUSHER("crushing", 7, 20),
    SMELTER("smelting", 10, 80),
    PRESS("pressing", 7, 40);

    private final String recipes;
    private final double heatUse;
    private final int beat;

    MachineKind(String recipes, double heatUse, int beat) {
        this.recipes = recipes;
        this.heatUse = heatUse;
        this.beat = beat;
    }

    /** The name of its block. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The name of its recipe type. */
    public String recipes() {
        return recipes;
    }

    /** HU used in one tick of work in this band. */
    public double heatUse(HeatBand band) {
        return heatUse * band.heatUse();
    }

    /** Ticks of work for one full movement: a bite, a pour or a slam. */
    public int beat() {
        return beat;
    }

    /** Played once every beat. */
    SoundEvent sound() {
        return switch (this) {
            case CRUSHER -> SoundEvents.GRINDSTONE_USE;
            case SMELTER -> SoundEvents.LAVA_POP;
            case PRESS -> SoundEvents.ANVIL_LAND;
        };
    }

    float volume() {
        return this == PRESS ? 0.18F : this == CRUSHER ? 0.25F : 0.5F;
    }

    float pitch() {
        return this == PRESS ? 1.3F : this == CRUSHER ? 0.6F : 0.8F;
    }
}

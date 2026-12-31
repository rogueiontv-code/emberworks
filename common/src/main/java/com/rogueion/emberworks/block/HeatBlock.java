package com.rogueion.emberworks.block;

import com.rogueion.emberworks.heat.HeatBand;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Conduits reach out to any block with this on it. */
public interface HeatBlock {
    /** Matches the order of {@link HeatBand}: cold, dull red, orange, yellow-white. Kept up to date for any block that has it. */
    IntegerProperty GLOW = IntegerProperty.create("glow", 0, HeatBand.values().length - 1);
}

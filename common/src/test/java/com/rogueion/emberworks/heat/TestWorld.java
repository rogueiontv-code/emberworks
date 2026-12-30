package com.rogueion.emberworks.heat;

import java.util.function.Consumer;

/** A small stand-in for the world, so tests can place blocks at x, y, z. */
final class TestWorld {
    private TestWorld() {}

    static long at(int x, int y, int z) {
        return (x & 0xFFFFFL) << 40 | (y & 0xFFFFFL) << 20 | z & 0xFFFFFL;
    }

    static long[] sides(long pos) {
        int x = (int) (pos >> 40), y = (int) (pos >> 20 & 0xFFFFF), z = (int) (pos & 0xFFFFF);
        return new long[] {at(x + 1, y, z), at(x - 1, y, z), at(x, y + 1, z), at(x, y - 1, z), at(x, y, z + 1), at(x, y, z - 1)};
    }

    static HeatGrid grid() {
        return grid(network -> {});
    }

    static HeatGrid grid(Consumer<HeatNetwork> onBandChanged) {
        return new HeatGrid(TestWorld::sides, onBandChanged);
    }

    /** A straight row of conduits along x, all on one network. */
    static HeatNetwork lay(HeatGrid grid, int from, int length, double temperature) {
        for (int x = from; x < from + length; x++) grid.addConduit(at(x, 64, 0), temperature);
        return grid.networkAt(at(from, 64, 0));
    }
}

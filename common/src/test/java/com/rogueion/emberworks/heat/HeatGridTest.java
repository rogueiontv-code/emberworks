package com.rogueion.emberworks.heat;

import static com.rogueion.emberworks.heat.TestWorld.at;
import static com.rogueion.emberworks.heat.TestWorld.grid;
import static com.rogueion.emberworks.heat.TestWorld.lay;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class HeatGridTest {
    private static final double EXACT = 1e-6;

    @Test
    void joiningAveragesHeatBySize() {
        HeatGrid grid = grid();
        lay(grid, 0, 3, 1000);
        lay(grid, 4, 1, 200);
        grid.addConduit(at(3, 64, 0), 70);

        assertEquals(1, grid.networks().size());
        assertEquals((3 * 1000 + 200 + 70) / 5.0, grid.temperatureAt(at(0, 64, 0)), EXACT);
    }

    @Test
    void splittingKeepsTheTemperatureOfEachPiece() {
        HeatGrid grid = grid();
        lay(grid, 0, 9, 1200);

        assertEquals(1200, grid.remove(at(4, 64, 0)), EXACT);
        assertEquals(2, grid.networks().size());
        assertNotSame(grid.networkAt(at(0, 64, 0)), grid.networkAt(at(8, 64, 0)));
        assertEquals(1200, grid.temperatureAt(at(0, 64, 0)), EXACT);
        assertEquals(1200, grid.temperatureAt(at(8, 64, 0)), EXACT);
    }

    @Test
    void breakingALoopDoesNotSplitIt() {
        HeatGrid grid = grid();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                if (x != 1 || z != 1) grid.addConduit(at(x, 64, z), 500);
            }
        }
        grid.remove(at(0, 64, 1));
        assertEquals(1, grid.networks().size());
    }

    @Test
    void heatNeverPassesThroughAMachine() {
        HeatGrid grid = grid();
        lay(grid, 0, 3, 1000);
        grid.addDevice(at(3, 64, 0), 70);
        lay(grid, 4, 3, 70);

        assertEquals(2, grid.networks().size());
        assertSame(grid.networkAt(at(0, 64, 0)), grid.networkAt(at(3, 64, 0)));
        assertEquals(70, grid.temperatureAt(at(5, 64, 0)), EXACT);
    }

    @Test
    void aMachineMovesToTheOtherLineWhenItsOwnIsBroken() {
        HeatGrid grid = grid();
        lay(grid, 0, 1, 1000);
        grid.addDevice(at(1, 64, 0), 1000);
        lay(grid, 2, 5, 100);

        grid.remove(at(0, 64, 0));
        assertSame(grid.networkAt(at(2, 64, 0)), grid.networkAt(at(1, 64, 0)));
        assertEquals((5 * 100 + 5 * 1000) / 10.0, grid.temperatureAt(at(1, 64, 0)), EXACT);
    }

    @Test
    void aCrackedMachineLeavesAndCoolsInTenSeconds() {
        HeatGrid grid = grid();
        lay(grid, 0, 4, 1800);
        grid.addDevice(at(4, 64, 0), 1800);

        grid.cutOff(at(4, 64, 0));
        assertNull(grid.networkAt(at(4, 64, 0)));
        assertEquals(1800, grid.temperatureAt(at(0, 64, 0)), EXACT);

        // Placing another conduit beside it doesn't bring it back. Only a repair does.
        grid.addConduit(at(4, 65, 0), 70);
        assertNull(grid.networkAt(at(4, 64, 0)));

        for (int i = 0; i < 199; i++) grid.tick();
        assertTrue(grid.temperatureAt(at(4, 64, 0)) > 70);
        grid.tick();
        assertEquals(70, grid.temperatureAt(at(4, 64, 0)), EXACT);

        grid.addDevice(at(4, 64, 0), grid.temperatureAt(at(4, 64, 0)));
        assertSame(grid.networkAt(at(0, 64, 0)), grid.networkAt(at(4, 64, 0)));
    }

    @Test
    void aChunkCanUnloadAndComeBackWithTheSameHeat() {
        HeatGrid grid = grid();
        lay(grid, 0, 48, 1500);
        grid.addDevice(at(20, 65, 0), 1500);
        double before = total(grid);

        List<Long> chunk = new ArrayList<>(List.of(at(20, 65, 0)));
        for (int x = 16; x < 32; x++) chunk.add(at(x, 64, 0));
        Map<Long, Double> saved = grid.removeAll(chunk);
        assertEquals(2, grid.networks().size());
        assertEquals(17, saved.size());

        grid.addDevice(at(20, 65, 0), saved.get(at(20, 65, 0)));
        for (int x = 16; x < 32; x++) grid.addConduit(at(x, 64, 0), saved.get(at(x, 64, 0)));

        assertEquals(1, grid.networks().size());
        assertEquals(before, total(grid), EXACT);
        assertEquals(1500, grid.temperatureAt(at(20, 65, 0)), EXACT);
    }

    @Test
    void joiningALineThatGlowsDifferentlyUpdatesTheGlow() {
        List<HeatNetwork> changed = new ArrayList<>();
        HeatGrid grid = grid(changed::add);
        lay(grid, 0, 40, 1000);
        lay(grid, 41, 2, 70);
        changed.clear();

        grid.addConduit(at(40, 64, 0), 70);
        assertEquals(List.of(grid.networkAt(at(42, 64, 0))), changed);
        assertEquals(HeatBand.WARM, grid.networkAt(at(42, 64, 0)).band());
    }

    /** Places, breaks, cuts off and reloads blocks at random, and compares the result with a slow, simple check. */
    @Test
    void twentyThousandRandomChangesNeverGainOrLoseHeat() {
        Random random = new Random(26_41);
        HeatGrid grid = grid();
        Set<Long> conduits = new HashSet<>();
        Set<Long> devices = new HashSet<>();
        double expected = 0;

        for (int step = 0; step < 20_000; step++) {
            long pos = at(random.nextInt(7), 64 + random.nextInt(3), random.nextInt(7));
            double temperature = 70 + random.nextInt(1700);
            if (conduits.contains(pos) || devices.contains(pos)) {
                if (random.nextInt(6) == 0) {
                    List<Long> chunk = new ArrayList<>();
                    for (Set<Long> placed : List.of(devices, conduits)) {
                        for (long p : placed) if ((p >> 40) < 3) chunk.add(p);
                    }
                    Map<Long, Double> saved = grid.removeAll(chunk);
                    for (long p : chunk) {
                        if (devices.contains(p)) grid.addDevice(p, saved.get(p));
                        else grid.addConduit(p, saved.get(p));
                    }
                } else if (devices.contains(pos) && random.nextInt(3) == 0) {
                    grid.cutOff(pos);
                } else {
                    double size = devices.remove(pos) ? HeatNetwork.DEVICE_CAPACITY : HeatNetwork.CONDUIT_CAPACITY;
                    conduits.remove(pos);
                    expected -= (grid.remove(pos) - 70) * size;
                }
            } else if (random.nextInt(4) == 0) {
                grid.addDevice(pos, temperature);
                devices.add(pos);
                expected += (temperature - 70) * HeatNetwork.DEVICE_CAPACITY;
            } else {
                grid.addConduit(pos, temperature);
                conduits.add(pos);
                expected += (temperature - 70) * HeatNetwork.CONDUIT_CAPACITY;
            }

            double loose = 0;
            for (long device : devices) {
                if (grid.networkAt(device) == null) loose += (grid.temperatureAt(device) - 70) * HeatNetwork.DEVICE_CAPACITY;
            }
            assertEquals(expected, total(grid) + loose, 0.01, "heat after step " + step);
            if (step % 20 == 0) checkShape(grid, conduits);
        }
    }

    private static void checkShape(HeatGrid grid, Set<Long> conduits) {
        Set<Long> left = new HashSet<>(conduits);
        Map<HeatNetwork, Set<Long>> found = new HashMap<>();
        while (!left.isEmpty()) {
            long start = left.iterator().next();
            Set<Long> piece = new HashSet<>();
            ArrayDeque<Long> open = new ArrayDeque<>(List.of(start));
            left.remove(start);
            while (!open.isEmpty()) {
                long pos = open.poll();
                piece.add(pos);
                for (long side : TestWorld.sides(pos)) if (left.remove(side)) open.add(side);
            }
            assertNull(found.put(grid.networkAt(start), piece), "two separate lines share a network");
        }
        assertEquals(grid.networks(), found.keySet());
        found.forEach((network, piece) -> assertEquals(piece, network.conduits()));
    }

    private static double total(HeatGrid grid) {
        return grid.networks().stream().mapToDouble(HeatNetwork::heat).sum();
    }
}

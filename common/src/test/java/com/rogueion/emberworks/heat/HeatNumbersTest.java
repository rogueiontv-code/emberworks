package com.rogueion.emberworks.heat;

import static com.rogueion.emberworks.heat.TestWorld.at;
import static com.rogueion.emberworks.heat.TestWorld.grid;
import static com.rogueion.emberworks.heat.TestWorld.lay;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Checks the heat math against the numbers in the design doc. */
class HeatNumbersTest {
    private static final double FIREBOX = 40;
    private static final double COAL_TICKS = 1600;

    @Test
    void bandsStartWhereTheDesignSaysAndDoNotFlicker() {
        assertEquals(HeatBand.COLD, HeatBand.of(399));
        assertEquals(HeatBand.WARM, HeatBand.of(400));
        assertEquals(HeatBand.HOT, HeatBand.of(1300));
        assertEquals(HeatBand.WHITE_HOT, HeatBand.of(1600));

        assertEquals(HeatBand.HOT, HeatBand.WARM.update(1300));
        assertEquals(HeatBand.HOT, HeatBand.HOT.update(1276));
        assertEquals(HeatBand.WARM, HeatBand.HOT.update(1274));
        assertEquals(HeatBand.COLD, HeatBand.WHITE_HOT.update(70));
        assertEquals(HeatBand.WARM, HeatBand.WHITE_HOT.update(1270));
    }

    @Test
    void temperaturesReadCorrectlyInBothUnits() {
        assertEquals("1,500°F", TemperatureUnit.FAHRENHEIT.format(1500));
        assertEquals("816°C", TemperatureUnit.CELSIUS.format(1500));
        assertEquals("21°C", TemperatureUnit.CELSIUS.format(70));
    }

    @Test
    void aFireboxHoldsItsTemperatureAndThenOnlyBurnsWhatIsLost() {
        HeatGrid grid = grid();
        HeatNetwork network = lay(grid, 0, 20, 70);
        grid.addDevice(at(0, 65, 0), 70);
        for (int i = 0; i < 2000; i++) {
            network.heatTo(1200, FIREBOX);
            grid.tick();
        }
        network.heatTo(1200, FIREBOX);
        assertEquals(1200, network.temperature(), 0.001);
        grid.tick();
        assertEquals(20 * 0.0005 * 1130, network.heatTo(1200, FIREBOX), 0.001);
    }

    @Test
    void anEmptyFireboxLetsTheLineCoolAllTheWayDown() {
        HeatGrid grid = grid();
        HeatNetwork network = lay(grid, 0, 20, 1500);
        for (int i = 0; i < 40_000; i++) grid.tick();
        assertEquals(70, network.temperature(), 0.01);
        assertEquals(HeatBand.COLD, network.band());
        assertEquals(0, network.draw(10), 0.01);
    }

    @Test
    void theStarterFactoryMatchesTheDesignDoc() {
        assertFactory(2, 1200, 1800, 29);
        assertFactory(3, 1500, 2700, 23.5);
        assertFactory(4, 1800, 3600, 21.5);
    }

    /** 20 conduits, a Small Quarry, 2 Crushers, 2 Smelters and the Heat Engine that turns the conveyors and arms. */
    private static void assertFactory(int fireboxes, double target, int ingotsPerHour, double ingotsPerCoal) {
        HeatGrid grid = grid();
        HeatNetwork network = lay(grid, 0, 20, 70);
        for (int x = 0; x < fireboxes + 6; x++) grid.addDevice(at(x, 65, 0), 70);
        double working = 5 + 2 * 7 + 2 * 10 + 5;

        int warmUp = 0;
        while (network.temperature() < target - 1) {
            for (int i = 0; i < fireboxes; i++) network.heatTo(target, FIREBOX);
            grid.tick();
            warmUp++;
        }
        if (target == 1200) assertEquals(45, warmUp / 20.0, 3, "seconds to heat up");

        double burned = 0;
        int hour = 72_000;
        for (int i = 0; i < hour; i++) {
            for (int f = 0; f < fireboxes; f++) burned += network.heatTo(target, FIREBOX);
            assertTrue(network.temperature() > target - 25, "the fireboxes keep up");
            network.draw(working * network.band().heatUse());
            grid.tick();
        }
        assertEquals(ingotsPerHour, 1800 * network.band().speed(), 0.001);
        assertEquals(ingotsPerCoal, ingotsPerHour / (burned / FIREBOX / COAL_TICKS), 0.5, "ingots per coal");
    }
}

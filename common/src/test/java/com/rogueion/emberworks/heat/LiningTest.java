package com.rogueion.emberworks.heat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Checks linings and dials against the design doc. */
class LiningTest {
    @Test
    void copperCracksInAboutHalfAMinuteAt1800() {
        InstalledLining lining = InstalledLining.NEW_COPPER;
        int ticks = 0;
        while (!lining.cracked()) {
            lining = lining.wear(Lining.COPPER.overheatWear(1800));
            ticks++;
        }
        assertEquals(33, ticks / 20.0, 1);
    }

    @Test
    void aLiningIsSafeUpToItsLimit() {
        for (Lining lining : Lining.values()) {
            assertEquals(0, lining.overheatWear(lining.limit()), 0);
            assertEquals(0, lining.overheatWear(70), 0);
            assertTrue(lining.overheatWear(lining.limit() + 1) > 0);
            assertEquals(lining, Lining.byId(lining.id()));
        }
    }

    @Test
    void whiteHotOperationsMatchTheDesignDoc() {
        assertEquals(1600, Lining.GOLD.condition() / Lining.WHITE_HOT_WEAR, 0.001);
        assertEquals(10_000, Lining.DIAMOND.condition() / Lining.WHITE_HOT_WEAR, 0.001);
        assertEquals(20_000, Lining.NETHERITE.condition() / Lining.WHITE_HOT_WEAR, 0.001);
    }

    @Test
    void onlyACrackedLiningReadsZero() {
        assertEquals(100, InstalledLining.NEW_COPPER.percent());
        assertEquals(1, new InstalledLining(Lining.NETHERITE, 0.01).percent());
        assertEquals(0, new InstalledLining(Lining.NETHERITE, -5).percent());
    }

    @Test
    void dialsStepInRoundNumbersInBothUnits() {
        assertEquals(1300, TemperatureDial.turn(1200, true, TemperatureUnit.FAHRENHEIT));
        assertEquals(1100, TemperatureDial.turn(1200, false, TemperatureUnit.FAHRENHEIT));
        assertEquals(1200, TemperatureDial.turn(1112, true, TemperatureUnit.FAHRENHEIT));
        assertEquals(400, TemperatureDial.turn(1800, true, TemperatureUnit.FAHRENHEIT));
        assertEquals(1800, TemperatureDial.turn(400, false, TemperatureUnit.FAHRENHEIT));

        // 650°C up from 1,200°F (649°C), then on in steps of 50.
        int dial = 1200;
        int clicks = 0;
        for (double expected = 650; expected <= 950; expected += 50) {
            dial = TemperatureDial.turn(dial, true, TemperatureUnit.CELSIUS);
            assertEquals(expected, TemperatureUnit.CELSIUS.fromFahrenheit(dial), 0.5);
        }
        while (dial != TemperatureDial.MIN) {
            dial = TemperatureDial.turn(dial, false, TemperatureUnit.CELSIUS);
            assertTrue(++clicks < 30);
        }
    }
}

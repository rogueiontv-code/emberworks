package com.rogueion.emberworks.test;

import com.rogueion.emberworks.Emberworks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

/** Plays the mod on a test server. New blocks and tools get their tests here. */
public class EmberworksTests {
    @GameTest
    public void modLoads(GameTestHelper helper) {
        if (!FabricLoader.getInstance().isModLoaded(Emberworks.MOD_ID)) {
            throw new IllegalStateException("Emberworks did not load");
        }
        helper.succeed();
    }
}

package com.rogueion.emberworks.fabric;

import com.rogueion.emberworks.Emberworks;
import net.fabricmc.api.ModInitializer;

public class EmberworksFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Emberworks.init();
    }
}

package com.rogueion.emberworks.neoforge;

import java.nio.file.Path;

import com.rogueion.emberworks.platform.Platform;
import net.neoforged.fml.loading.FMLPaths;

public class NeoForgePlatform implements Platform {
    @Override
    public String name() {
        return "NeoForge";
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }
}

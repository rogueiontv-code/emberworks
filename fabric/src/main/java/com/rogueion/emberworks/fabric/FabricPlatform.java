package com.rogueion.emberworks.fabric;

import java.nio.file.Path;

import com.rogueion.emberworks.platform.Platform;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.CreativeModeTab;

public class FabricPlatform implements Platform {
    @Override
    public String name() {
        return "Fabric";
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return FabricCreativeModeTab.builder();
    }
}

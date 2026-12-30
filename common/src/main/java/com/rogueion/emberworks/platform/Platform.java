package com.rogueion.emberworks.platform;

import java.nio.file.Path;
import java.util.ServiceLoader;

import net.minecraft.world.item.CreativeModeTab;

/** The things Fabric and NeoForge each do their own way. Each loader has its own version of this. */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst()
            .orElseThrow(() -> new IllegalStateException("Emberworks is missing its loader code"));

    String name();

    Path configDir();

    /** Each loader finds its own spot for a mod's creative tab. */
    CreativeModeTab.Builder creativeTab();
}

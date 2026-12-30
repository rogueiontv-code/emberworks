package com.rogueion.emberworks.neoforge;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

import com.rogueion.emberworks.platform.Platform;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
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

    @Override
    public CreativeModeTab creativeTab(Component title, Supplier<ItemStack> icon, Supplier<List<ItemStack>> items) {
        return CreativeModeTab.builder()
                .title(title)
                .icon(icon)
                .displayItems((parameters, output) -> items.get().forEach(output::accept))
                .build();
    }
}

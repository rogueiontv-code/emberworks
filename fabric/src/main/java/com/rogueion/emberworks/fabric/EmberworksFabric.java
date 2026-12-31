package com.rogueion.emberworks.fabric;

import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.registry.ModComponents;
import com.rogueion.emberworks.registry.ModFeatures;
import com.rogueion.emberworks.registry.ModItems;
import com.rogueion.emberworks.registry.ModRecipes;
import com.rogueion.emberworks.registry.Registrar;
import com.rogueion.emberworks.world.HeatManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.GenerationStep;

public class EmberworksFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Emberworks.init();

        ModComponents.register(into(BuiltInRegistries.DATA_COMPONENT_TYPE));
        ModBlocks.register(into(BuiltInRegistries.BLOCK));
        ModBlocks.registerEntities(into(BuiltInRegistries.BLOCK_ENTITY_TYPE));
        ModItems.register(into(BuiltInRegistries.ITEM));
        ModRecipes.registerTypes(into(BuiltInRegistries.RECIPE_TYPE));
        ModRecipes.registerSerializers(into(BuiltInRegistries.RECIPE_SERIALIZER));
        ModItems.registerTab(into(BuiltInRegistries.CREATIVE_MODE_TAB));

        ModFeatures.register(into(BuiltInRegistries.FEATURE_TYPE));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION, ModFeatures.RICH_DEPOSIT);

        ServerTickEvents.END_SERVER_TICK.register(HeatManager::tickAll);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HeatManager.clear());
    }

    static <T> Registrar<T> into(Registry<T> registry) {
        return new Registrar<>(registry.key(), (key, value) -> Registry.register(registry, key, value));
    }
}

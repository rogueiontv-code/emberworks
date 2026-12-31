package com.rogueion.emberworks.fabric;

import com.rogueion.emberworks.client.ModRenderers;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;

public class EmberworksFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModRenderers.register(EmberworksFabric.into(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER));
    }
}

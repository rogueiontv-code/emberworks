package com.rogueion.emberworks.neoforge;

import java.util.function.Consumer;

import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.registry.ModComponents;
import com.rogueion.emberworks.registry.ModFeatures;
import com.rogueion.emberworks.registry.ModItems;
import com.rogueion.emberworks.registry.ModRecipes;
import com.rogueion.emberworks.registry.Registrar;
import com.rogueion.emberworks.world.HeatManager;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(Emberworks.MOD_ID)
public class EmberworksNeoForge {
    public EmberworksNeoForge(IEventBus modBus) {
        Emberworks.init();

        // This fires once for each registry, and only the matching line below does anything.
        modBus.addListener((RegisterEvent event) -> {
            into(event, Registries.DATA_COMPONENT_TYPE, ModComponents::register);
            into(event, Registries.BLOCK, ModBlocks::register);
            into(event, Registries.BLOCK_ENTITY_TYPE, ModBlocks::registerEntities);
            into(event, Registries.ITEM, ModItems::register);
            into(event, Registries.RECIPE_TYPE, ModRecipes::registerTypes);
            into(event, Registries.RECIPE_SERIALIZER, ModRecipes::registerSerializers);
            into(event, Registries.FEATURE_TYPE, ModFeatures::register);
            into(event, Registries.CREATIVE_MODE_TAB, ModItems::registerTab);
        });

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> com.rogueion.emberworks.deposit.SiteCheck.run(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> HeatManager.tickAll(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> HeatManager.clear());
    }

    static <T> void into(RegisterEvent event, ResourceKey<? extends Registry<T>> registry, Consumer<Registrar<T>> content) {
        event.register(registry, helper -> content.accept(new Registrar<>(registry, (key, value) -> helper.register(key, value))));
    }
}

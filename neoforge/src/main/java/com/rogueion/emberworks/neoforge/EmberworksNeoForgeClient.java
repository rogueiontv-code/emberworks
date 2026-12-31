package com.rogueion.emberworks.neoforge;

import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.client.ModRenderers;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Only loaded on the client, so a server never touches rendering code. */
@Mod(value = Emberworks.MOD_ID, dist = Dist.CLIENT)
public class EmberworksNeoForgeClient {
    public EmberworksNeoForgeClient(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) ->
                EmberworksNeoForge.into(event, ClientRegistries.BLOCK_ENTITY_RENDERER, ModRenderers::register));
    }
}

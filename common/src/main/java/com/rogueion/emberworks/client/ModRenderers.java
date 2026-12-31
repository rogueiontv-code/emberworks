package com.rogueion.emberworks.client;

import com.rogueion.emberworks.machine.MachineBlockEntity;
import com.rogueion.emberworks.quarry.QuarryBlockEntity;
import com.rogueion.emberworks.registry.Registrar;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class ModRenderers {
    private ModRenderers() {}

    /** The game matches a renderer to its block entity by name, so these names have to be the same. */
    public static void register(Registrar<BlockEntityRendererProvider<?, ?>> registrar) {
        registrar.add("machine", key -> machines());
        registrar.add("small_quarry", key -> quarries());
    }

    private static BlockEntityRendererProvider<MachineBlockEntity, MachineRenderer.State> machines() {
        return MachineRenderer::new;
    }

    private static BlockEntityRendererProvider<QuarryBlockEntity, QuarryRenderer.State> quarries() {
        return QuarryRenderer::new;
    }
}

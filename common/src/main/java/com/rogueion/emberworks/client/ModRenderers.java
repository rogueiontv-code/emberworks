package com.rogueion.emberworks.client;

import com.rogueion.emberworks.machine.MachineBlockEntity;
import com.rogueion.emberworks.registry.Registrar;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class ModRenderers {
    private ModRenderers() {}

    /** The game matches a renderer to its block entity by name, so these names have to be the same. */
    public static void register(Registrar<BlockEntityRendererProvider<?, ?>> registrar) {
        registrar.add("machine", key -> provider());
    }

    private static BlockEntityRendererProvider<MachineBlockEntity, MachineRenderer.State> provider() {
        return MachineRenderer::new;
    }
}

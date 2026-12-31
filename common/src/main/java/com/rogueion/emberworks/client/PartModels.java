package com.rogueion.emberworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.rogueion.emberworks.Emberworks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Moving parts are ordinary models that are shown through an item. */
final class PartModels {
    static final float PIXEL = 1 / 16F;

    private PartModels() {}

    static ItemStack part(String name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, Emberworks.id("part/" + name));
        return stack;
    }

    static void draw(ItemStackRenderState model, int light, PoseStack pose, SubmitNodeCollector nodes) {
        if (!model.isEmpty()) model.submit(pose, nodes, light, OverlayTexture.NO_OVERLAY, 0);
    }
}

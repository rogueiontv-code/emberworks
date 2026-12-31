package com.rogueion.emberworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.machine.MachineBlock;
import com.rogueion.emberworks.machine.MachineBlockEntity;
import com.rogueion.emberworks.machine.MachineKind;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Draws the part of each machine that moves, and the item it is working on. */
public class MachineRenderer implements BlockEntityRenderer<MachineBlockEntity, MachineRenderer.State> {
    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState part = new ItemStackRenderState();
        final ItemStackRenderState item = new ItemStackRenderState();
        MachineKind kind = MachineKind.CRUSHER;
        float turn;
        float movement;
    }

    private static final float PIXEL = 1 / 16F;

    private final ItemModelResolver models;

    public MachineRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MachineBlockEntity machine, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(machine, state, partialTick, camera, breaking);
        state.kind = machine.kind();
        state.turn = 180 - machine.getBlockState().getValue(MachineBlock.FACING).toYRot();
        state.movement = machine.movement(partialTick);

        String part = switch (state.kind) {
            case CRUSHER -> "crusher_jaw";
            case PRESS -> "press_hammer";
            case SMELTER -> "smelter_crucible_" + machine.getBlockState().getValue(HeatBlock.GLOW);
        };
        Level level = machine.getLevel();
        models.updateForTopItem(state.part, part(part), ItemDisplayContext.NONE, level, null, 0);
        models.updateForTopItem(state.item, machine.getItem(MachineBlockEntity.FIRST_INPUT), ItemDisplayContext.FIXED, level, null, 0);
    }

    /** Moving parts are ordinary models that are shown through an item. */
    private static ItemStack part(String name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, Emberworks.id("part/" + name));
        return stack;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotateDegrees(Axis.YP, state.turn);
        switch (state.kind) {
            case CRUSHER -> crusher(state, pose, nodes);
            case PRESS -> press(state, pose, nodes);
            case SMELTER -> smelter(state, pose, nodes);
        }
        pose.popPose();
    }

    private static void crusher(State state, PoseStack pose, SubmitNodeCollector nodes) {
        float bite = Mth.sin(state.movement * Mth.PI);
        for (int side = 0; side < 2; side++) {
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, side * 180);
            pose.translate(bite * 1.1F * PIXEL, 0, 0);
            draw(state.part, state, pose, nodes);
            pose.popPose();
        }
        pose.translate(0, 6.2F * PIXEL - bite * 0.6F * PIXEL, 0);
        pose.rotateDegrees(Axis.YP, 90);
        pose.scale(0.42F, 0.42F, 0.42F);
        draw(state.item, state, pose, nodes);
    }

    private static void press(State state, PoseStack pose, SubmitNodeCollector nodes) {
        // Slams down in the first fifth, holds for a moment, then rises.
        float t = state.movement;
        float down = t < 0.2F ? 25 * t * t : t < 0.35F ? 1 : 1 - (t - 0.35F) / 0.65F;
        pose.pushPose();
        pose.translate(0, (2.3F - 3.1F * down) * PIXEL, 0);
        draw(state.part, state, pose, nodes);
        pose.popPose();

        pose.translate(0, -1.75F * PIXEL, -0.5F * PIXEL);
        pose.rotateDegrees(Axis.XP, 90);
        pose.scale(0.42F, 0.42F, 0.42F);
        draw(state.item, state, pose, nodes);
    }

    private static void smelter(State state, PoseStack pose, SubmitNodeCollector nodes) {
        // Tips forward to pour at the end of each batch.
        float t = state.movement;
        float tip = t < 0.6F ? 0 : Mth.sin((t - 0.6F) / 0.4F * Mth.PI);
        float pivot = 5.4F * PIXEL;
        pose.translate(0, pivot, 0);
        pose.rotateDegrees(Axis.XP, -32 * tip);
        pose.translate(0, -pivot, 0);
        draw(state.part, state, pose, nodes);

        pose.translate(0, 6.9F * PIXEL, 0);
        pose.rotateDegrees(Axis.XP, 90);
        pose.scale(0.38F, 0.38F, 0.38F);
        draw(state.item, state, pose, nodes);
    }

    private static void draw(ItemStackRenderState model, State state, PoseStack pose, SubmitNodeCollector nodes) {
        if (!model.isEmpty()) model.submit(pose, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
    }
}

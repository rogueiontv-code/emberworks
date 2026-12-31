package com.rogueion.emberworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.rogueion.emberworks.quarry.QuarryBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the drill rig: a rod down the middle of the hole, an arm along the bottom, and a spinning head on its end. */
public class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity, QuarryRenderer.State> {
    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState rod = new ItemStackRenderState();
        final ItemStackRenderState head = new ItemStackRenderState();
        float x;
        float y;
        float z;
        float spin;
        int headLight;
    }

    private final ItemModelResolver models;

    public QuarryRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(QuarryBlockEntity quarry, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(quarry, state, partialTick, camera, breaking);
        state.x = quarry.headX(partialTick);
        state.y = quarry.headY(partialTick);
        state.z = quarry.headZ(partialTick);
        state.spin = quarry.spin(partialTick);
        models.updateForTopItem(state.rod, PartModels.part("quarry_rod"), ItemDisplayContext.NONE, quarry.getLevel(), null, 0);
        models.updateForTopItem(state.head, PartModels.part("quarry_head"), ItemDisplayContext.NONE, quarry.getLevel(), null, 0);

        if (quarry.getLevel() == null) {
            state.headLight = state.lightCoords;
            return;
        }
        // The light inside the hole, not up at the quarry. The head can be inside a solid block, so use the
        // brightest of the space around it and the middle of the hole.
        BlockPos head = quarry.getBlockPos().offset(Math.round(state.x), Math.round(state.y - 0.5F), Math.round(state.z));
        BlockPos middle = new BlockPos(quarry.getBlockPos().getX(), head.getY(), quarry.getBlockPos().getZ());
        state.headLight = 0;
        for (BlockPos pos : new BlockPos[] {head, head.above(), middle, middle.above()}) {
            if (pos.getY() < quarry.getBlockPos().getY()) state.headLight = brightest(state.headLight, LightCoordsUtil.getLightCoords(quarry.getLevel(), pos));
        }
        // On the first layer everything below can still be solid.
        if (state.headLight == 0) state.headLight = state.lightCoords;
    }

    /** Block light and sky light are packed into one number, so compare them separately. */
    private static int brightest(int a, int b) {
        return Math.max(a & 0xFFFF, b & 0xFFFF) | Math.max(a >>> 16, b >>> 16) << 16;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);

        // Stretched from the bottom of the quarry to just above the head.
        float top = -0.5F;
        float bottom = Math.min(top - 0.05F, state.y + 0.65F);
        pose.pushPose();
        pose.translate(0, (top + bottom) / 2, 0);
        pose.scale(1, top - bottom, 1);
        PartModels.draw(state.rod, state.headLight, pose, nodes);
        pose.popPose();

        float reach = (float) Math.sqrt(state.x * state.x + state.z * state.z);
        if (reach > 0.05F) {
            pose.pushPose();
            pose.translate(state.x / 2, bottom, state.z / 2);
            pose.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(state.x, state.z)));
            pose.rotateDegrees(Axis.XP, 90);
            pose.scale(0.8F, reach, 0.8F);
            PartModels.draw(state.rod, state.headLight, pose, nodes);
            pose.popPose();
        }

        pose.translate(state.x, bottom, state.z);
        pose.rotateDegrees(Axis.YP, state.spin % 360);
        PartModels.draw(state.head, state.headLight, pose, nodes);
        pose.popPose();
    }

    /** The rig is far bigger than the block, so keep drawing it when the quarry itself is out of view. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** NeoForge asks for this too. Fabric doesn't use it. */
    public AABB getRenderBoundingBox(QuarryBlockEntity quarry) {
        return new AABB(quarry.getBlockPos()).inflate(5, 0, 5).expandTowards(0, -400, 0);
    }
}

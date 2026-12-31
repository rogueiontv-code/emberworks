package com.rogueion.emberworks.test;

import com.rogueion.emberworks.deposit.SiteCheck;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.world.HeatManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

public class Preview implements FabricClientGameTest {
    static int top;
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
            var server = world.getServer();
            server.runOnServer(SiteCheck::run);
            server.runOnServer(s -> top = s.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, SiteCheck.best.getX(), SiteCheck.best.getZ()));
            BlockPos core = SiteCheck.best;
            int x = core.getX(), z = core.getZ();
            server.runCommand("gamemode spectator @a");
            server.runCommand("time set 3000");
            server.runOnServer(s -> {
                var level = s.overworld();
                for (BlockPos p : BlockPos.betweenClosed(-8, 200, -8, 8, 215, 8)) level.setBlock(p, (p.getY() > 210 ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 2);
                for (BlockPos p : BlockPos.betweenClosed(-4, 208, -4, 4, 210, 4)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                level.setBlockAndUpdate(new BlockPos(0, 211, 0), ModBlocks.SMALL_QUARRY.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(-1, 211, 0), ModBlocks.COPPER_CONDUIT.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(-2, 211, 0), ModBlocks.FIREBOX.defaultBlockState());
            });
            server.runCommand("data merge block -2 211 0 {target:1200,Items:[{Slot:0b,id:\"minecraft:coal_block\",count:9}]}");
            server.runCommand("tp @a -5 215 -7 -38 38");
            context.waitTicks(5);
            server.runOnServer(s -> HeatManager.of(s.overworld()).networkAt(new BlockPos(-1, 211, 0)).heatTo(1300, 1e9));
            context.waitTicks(420);
            context.takeScreenshot("dig");
            server.runCommand("time set 3000");
            server.runCommand("weather clear");
            server.runCommand("tp @a " + (x + 9) + " " + (top + 9) + " " + (z + 9) + " 135 38");
            context.waitTicks(400);
            context.takeScreenshot("natural");
            // Cut the hill open to see the seam and the core.
            server.runOnServer(s -> {
                var level = s.overworld();
                for (BlockPos p : BlockPos.betweenClosed(x - 8, core.getY() - 6, z + 1, x + 8, top + 6, z + 16)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            });
            server.runCommand("tp @a " + x + " " + (core.getY() + 5) + " " + (z + 15) + " 180 8");
            context.waitTicks(120);
            context.takeScreenshot("cut");
            // The shaft, already dug, with the quarry on top.
            server.runOnServer(s -> {
                var level = s.overworld();
                for (BlockPos p : BlockPos.betweenClosed(x - 4, core.getY() + 1, z - 4, x + 4, top + 5, z + 4)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                BlockPos q = new BlockPos(x, top, z);
                for (int i = -4; i <= 4; i++) level.setBlockAndUpdate(q.offset(i, 0, 1), Blocks.DEEPSLATE_TILES.defaultBlockState());
                level.setBlockAndUpdate(q, ModBlocks.SMALL_QUARRY.defaultBlockState());
                level.setBlockAndUpdate(q.west(), ModBlocks.COPPER_CONDUIT.defaultBlockState());
                level.setBlockAndUpdate(q.west(2), ModBlocks.FIREBOX.defaultBlockState());
                level.setBlockAndUpdate(q.east(), Blocks.CHEST.defaultBlockState());
            });
            server.runCommand("data merge block " + (x - 2) + " " + top + " " + z + " {target:1200,Items:[{Slot:0b,id:\"minecraft:coal_block\",count:9}]}");
            context.waitTicks(5);
            server.runOnServer(s -> HeatManager.of(s.overworld()).networkAt(new BlockPos(x - 1, top, z)).heatTo(1300, 1e9));
            server.runCommand("tp @a " + (x + 1) + " " + (core.getY() + 7) + " " + (z + 14) + " 175 8");
            context.waitTicks(400);
            context.takeScreenshot("quarry");
            server.runCommand("tp @a " + (x + 5) + " " + (core.getY() + 4) + " " + (z + 7) + " 142 28");
            context.waitTicks(60);
            context.takeScreenshot("head");
            server.runCommand("tp @a " + (x + 4) + " " + (top + 1) + " " + (z - 4) + " 30 28");
            context.waitTicks(60);
            context.takeScreenshot("top");
            server.runCommand("data get block " + x + " " + top + " " + z);
        }
    }
}

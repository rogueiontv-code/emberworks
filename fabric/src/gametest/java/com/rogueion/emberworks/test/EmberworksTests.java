package com.rogueion.emberworks.test;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.rogueion.emberworks.block.ConduitBlock;
import com.rogueion.emberworks.block.FireboxBlock;
import com.rogueion.emberworks.block.FireboxBlockEntity;
import com.rogueion.emberworks.item.HandDrillItem;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.registry.ModItems;
import com.rogueion.emberworks.world.HeatManager;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Plays the mod on a test server. */
public class EmberworksTests {
    private static final BlockPos FIREBOX = new BlockPos(1, 1, 1);
    private static final BlockPos NEAR = new BlockPos(2, 1, 1);
    private static final BlockPos FAR = new BlockPos(5, 1, 1);
    /** The middle of a 3x3 wall. */
    private static final BlockPos WALL = new BlockPos(3, 3, 5);

    // Heat

    @GameTest(maxTicks = 400)
    public void coalHeatsTheLineAndMakesItGlow(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        helper.assertBlockProperty(NEAR, PipeBlock.WEST, true);
        helper.assertBlockProperty(NEAR, PipeBlock.EAST, true);
        helper.assertBlockProperty(FAR, PipeBlock.EAST, false);
        firebox.setItem(0, new ItemStack(Items.COAL, 2));
        firebox.setTarget(1400);

        // 4 conduits and a Firebox take 9 HU per degree, so 1,330 degrees take about 300 ticks.
        helper.runAfterDelay(150, () -> {
            helper.assertBlockProperty(FAR, ConduitBlock.GLOW, 1);
            helper.assertBlockProperty(FIREBOX, FireboxBlock.LIT, true);
        });
        helper.runAfterDelay(330, () -> {
            assertNear(helper, 1400, temperature(helper, FAR), 1);
            helper.assertBlockProperty(FAR, ConduitBlock.GLOW, 2);
            helper.assertTrue(helper.getBlockState(FAR).getLightEmission() == 9, "hot conduits should give off light 9");
            helper.assertValueEqual(firebox.getItem(0).getCount(), 1, "coal left");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 400)
    public void logsStopAtTheirOwnLimit(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        firebox.setItem(0, new ItemStack(Items.OAK_LOG, 16));
        firebox.setTarget(1800);
        helper.runAfterDelay(320, () -> {
            assertNear(helper, 900, temperature(helper, FAR), 1);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void redstoneTurnsTheFireboxOff(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        firebox.setItem(0, new ItemStack(Items.COAL, 2));
        helper.setBlock(FIREBOX.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(40, () -> {
            helper.assertBlockProperty(FIREBOX, FireboxBlock.LIT, false);
            assertNear(helper, 70, temperature(helper, NEAR), 0.01);
            helper.assertValueEqual(firebox.getItem(0).getCount(), 2, "coal left");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void breakingTheLineKeepsBothHalvesHot(GameTestHelper helper) {
        placeLine(helper).setItem(0, new ItemStack(Items.COAL, 2));
        double[] before = {0};
        helper.runAfterDelay(100, () -> {
            before[0] = temperature(helper, FAR);
            helper.assertTrue(before[0] > 400, "should be warm by now, is " + before[0]);
            helper.setBlock(NEAR.east(), Blocks.AIR);
            helper.assertBlockProperty(NEAR, PipeBlock.EAST, false);
        });
        helper.runAfterDelay(102, () -> {
            assertNear(helper, before[0], temperature(helper, FAR), 3);
            helper.assertTrue(network(helper, NEAR) != network(helper, FAR), "should be two lines now");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void temperatureSurvivesSavingAndLoading(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        firebox.setItem(0, new ItemStack(Items.COAL, 2));
        firebox.setTarget(700);
        double[] before = {0};
        helper.runAfterDelay(160, () -> {
            before[0] = temperature(helper, FAR);
            assertNear(helper, 700, before[0], 1);
            var registries = helper.getLevel().registryAccess();
            BlockPos pos = helper.absolutePos(FAR);
            CompoundTag saved = helper.getLevel().getBlockEntity(pos).saveWithFullMetadata(registries);
            CompoundTag savedFirebox = firebox.saveWithFullMetadata(registries);

            // The same thing the game does when it loads a chunk: a new block entity, filled from the save.
            helper.getLevel().setBlockEntity(BlockEntity.loadStatic(pos, helper.getBlockState(FAR), saved, registries));
            helper.getLevel().setBlockEntity(BlockEntity.loadStatic(helper.absolutePos(FIREBOX), helper.getBlockState(FIREBOX), savedFirebox, registries));
            FireboxBlockEntity loaded = helper.getBlockEntity(FIREBOX, FireboxBlockEntity.class);
            helper.assertTrue(loaded != firebox, "should be a new Firebox");
            helper.assertValueEqual(loaded.target(), 700, "target");
            helper.assertValueEqual(loaded.getItem(0).getCount(), 1, "coal left");
        });
        helper.runAfterDelay(163, () -> {
            assertNear(helper, before[0], temperature(helper, FAR), 1);
            helper.assertTrue(network(helper, FIREBOX) == network(helper, FAR), "should be one line again");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void hoppersOnlyDeliverFuel(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        helper.assertTrue(firebox.canPlaceItem(0, new ItemStack(Items.CHARCOAL)), "takes charcoal");
        helper.assertTrue(firebox.canPlaceItem(0, new ItemStack(Items.COAL_BLOCK)), "takes coal blocks");
        helper.assertFalse(firebox.canPlaceItem(0, new ItemStack(Items.CRIMSON_STEM)), "refuses wood that doesn't burn");
        helper.assertFalse(firebox.canPlaceItem(0, new ItemStack(Items.DIRT)), "refuses dirt");
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void rightClickingFuelsAndSetsTheFirebox(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        helper.setBlock(FIREBOX.above(), Blocks.REDSTONE_BLOCK); // Keeps it from burning the coal.
        ServerPlayer player = player(helper, new ItemStack(Items.COAL, 5), FIREBOX);
        click(helper, player, FIREBOX);
        helper.assertValueEqual(firebox.getItem(0).getCount(), 5, "coal in the Firebox");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "coal should leave the player's hand");

        int before = firebox.target();
        click(helper, player, FIREBOX);
        helper.assertValueEqual(firebox.target(), before + 100, "target after a click");
        player.setShiftKeyDown(true);
        click(helper, player, FIREBOX);
        click(helper, player, FIREBOX);
        helper.assertValueEqual(firebox.target(), before - 100, "target after two sneak clicks");
        helper.succeed();
    }

    // Hand Drill

    @GameTest
    public void drillMinesThreeByThree(GameTestHelper helper) {
        placeWall(helper, Blocks.STONE);
        helper.setBlock(WALL.south(), Blocks.STONE);
        ServerPlayer player = player(helper, drill(HandDrillItem.FULL_CHARGE), WALL);
        player.gameMode.destroyBlock(helper.absolutePos(WALL));
        helper.assertValueEqual(left(helper, Blocks.STONE), 0, "stone left");
        helper.assertBlockPresent(Blocks.STONE, WALL.south());
        helper.assertValueEqual(HandDrillItem.charge(player.getMainHandItem()), HandDrillItem.FULL_CHARGE - 9 * HandDrillItem.HEAT_PER_BLOCK, "charge");
        helper.succeed();
    }

    @GameTest
    public void sneakingOrAnEmptyDrillMinesOneBlock(GameTestHelper helper) {
        placeWall(helper, Blocks.STONE);
        ServerPlayer player = player(helper, drill(HandDrillItem.FULL_CHARGE), WALL);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(WALL));
        helper.assertValueEqual(left(helper, Blocks.STONE), 8, "stone left after sneaking");

        placeWall(helper, Blocks.STONE);
        player = player(helper, drill(0), WALL);
        player.gameMode.destroyBlock(helper.absolutePos(WALL));
        helper.assertValueEqual(left(helper, Blocks.STONE), 8, "stone left with an empty drill");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 0, "damage");
        helper.succeed();
    }

    @GameTest
    public void drillStopsWhenItRunsOut(GameTestHelper helper) {
        placeWall(helper, Blocks.STONE);
        ServerPlayer player = player(helper, drill(4 * HandDrillItem.HEAT_PER_BLOCK), WALL);
        player.gameMode.destroyBlock(helper.absolutePos(WALL));
        helper.assertValueEqual(left(helper, Blocks.STONE), 5, "stone left");
        helper.assertValueEqual(HandDrillItem.charge(player.getMainHandItem()), 0, "charge");
        helper.succeed();
    }

    @GameTest
    public void drillLeavesObsidianAndMachinesAlone(GameTestHelper helper) {
        placeWall(helper, Blocks.OBSIDIAN);
        helper.setBlock(WALL, Blocks.STONE);
        helper.setBlock(WALL.above(), ModBlocks.FIREBOX);
        ServerPlayer player = player(helper, drill(HandDrillItem.FULL_CHARGE), WALL);
        player.gameMode.destroyBlock(helper.absolutePos(WALL));
        helper.assertBlockPresent(Blocks.AIR, WALL);
        helper.assertBlockPresent(ModBlocks.FIREBOX, WALL.above());
        helper.assertValueEqual(left(helper, Blocks.OBSIDIAN), 7, "obsidian left");
        helper.succeed();
    }

    @GameTest
    public void drillWorksInCreative(GameTestHelper helper) {
        placeWall(helper, Blocks.STONE);
        ServerPlayer player = player(helper, drill(HandDrillItem.FULL_CHARGE), WALL);
        player.setGameMode(GameType.CREATIVE);
        player.gameMode.destroyBlock(helper.absolutePos(WALL));
        int stone = left(helper, Blocks.STONE);
        player.setGameMode(GameType.SURVIVAL);
        helper.assertValueEqual(stone, 0, "stone left");
        helper.succeed();
    }

    @GameTest(maxTicks = 300)
    public void drillChargesFromAHotLineInFiveSeconds(GameTestHelper helper) {
        FireboxBlockEntity firebox = placeLine(helper);
        firebox.setItem(0, new ItemStack(Items.COAL, 8));
        ServerPlayer player = player(helper, drill(0), NEAR);
        click(helper, player, NEAR);
        helper.assertFalse(player.isUsingItem(), "a cold line shouldn't charge");

        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (!player.isUsingItem()) return;
            ticks[0]++;
            ModItems.HAND_DRILL.onUseTick(helper.getLevel(), player, player.getMainHandItem(), 1000 - ticks[0]);
        });
        helper.runAfterDelay(150, () -> {
            InteractionResult result = click(helper, player, NEAR);
            helper.assertTrue(result.consumesAction() && player.isUsingItem(), "should start charging");
        });
        helper.runAfterDelay(260, () -> {
            helper.assertValueEqual(HandDrillItem.charge(player.getMainHandItem()), HandDrillItem.FULL_CHARGE, "charge");
            helper.assertValueEqual(ticks[0], 100, "ticks to charge");
            helper.assertFalse(player.isUsingItem(), "should stop when full");
            helper.succeed();
        });
    }

    // Helpers

    private static FireboxBlockEntity placeLine(GameTestHelper helper) {
        helper.setBlock(FIREBOX, ModBlocks.FIREBOX);
        for (int x = NEAR.getX(); x <= FAR.getX(); x++) {
            BlockPos pos = new BlockPos(x, 1, 1);
            helper.setBlock(pos, Block.updateFromNeighbourShapes(ModBlocks.COPPER_CONDUIT.defaultBlockState(), helper.getLevel(), helper.absolutePos(pos)));
        }
        return helper.getBlockEntity(FIREBOX, FireboxBlockEntity.class);
    }

    private static void placeWall(GameTestHelper helper, Block block) {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) helper.setBlock(WALL.offset(x, y, 0), block);
        }
    }

    private static int left(GameTestHelper helper, Block block) {
        int count = 0;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) if (helper.getBlockState(WALL.offset(x, y, 0)).is(block)) count++;
        }
        return count;
    }

    private static ItemStack drill(int charge) {
        return HandDrillItem.setCharge(new ItemStack(ModItems.HAND_DRILL), charge);
    }

    /** A player two blocks north of the target, holding the item and looking right at it. */
    private static ServerPlayer player(GameTestHelper helper, ItemStack held, BlockPos target) {
        ServerPlayer player = FakePlayer.get(helper.getLevel(),
                new GameProfile(UUID.nameUUIDFromBytes(target.toShortString().concat(helper.absolutePos(target).toShortString()).getBytes()), "Tester"));
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(target));
        player.setGameMode(GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        player.stopUsingItem();
        player.setPos(center.x, center.y - player.getEyeHeight(), center.z - 2);
        player.setYRot(0);
        player.setYHeadRot(0);
        player.setXRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    private static InteractionResult click(GameTestHelper helper, ServerPlayer player, BlockPos target) {
        BlockPos pos = helper.absolutePos(target);
        return player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }

    private static Object network(GameTestHelper helper, BlockPos pos) {
        return HeatManager.of(helper.getLevel()).networkAt(helper.absolutePos(pos));
    }

    private static double temperature(GameTestHelper helper, BlockPos pos) {
        return HeatManager.of(helper.getLevel()).temperatureAt(helper.absolutePos(pos));
    }

    private static void assertNear(GameTestHelper helper, double expected, double actual, double off) {
        helper.assertTrue(Math.abs(expected - actual) <= off, "expected about " + expected + ", got " + actual);
    }
}

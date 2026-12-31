package com.rogueion.emberworks.test;

import java.util.Optional;

import com.rogueion.emberworks.block.FireboxBlockEntity;
import com.rogueion.emberworks.deposit.DepositCoreBlock;
import com.rogueion.emberworks.deposit.DepositCoreBlockEntity;
import com.rogueion.emberworks.deposit.DepositSites;
import com.rogueion.emberworks.deposit.Ore;
import com.rogueion.emberworks.deposit.RichDepositFeature;
import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.quarry.QuarryBlockEntity;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.world.HeatManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Digs with the Small Quarry on a test server. A quarry digs wider than a test area, so each test works high up
 * in the air, at its own height.
 */
public class QuarryTests {
    // Deposits

    @GameTest(maxTicks = 200)
    public void depositsHaveACoreUnderTheirPatch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int y = 120;
        for (Ore ore : Ore.values()) {
            BlockPos ground = helper.absolutePos(new BlockPos(4, y, 4));
            for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-5, -19, -5), ground.offset(5, 0, 5))) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
            new RichDepositFeature(false, Optional.of(ore)).place(level, level.getChunkSource().getGenerator(), level.getRandom(), ground.above());

            helper.assertTrue(level.getBlockState(ground).is(ModBlocks.STAINED_ROCK.get(ore)), "stained rock on the surface, got " + level.getBlockState(ground));
            helper.assertTrue(level.getBlockState(ground.above(3)).is(ModBlocks.STAINED_ROCK.get(ore)), "a peak right above the core");
            int depth = 0;
            int ores = 0;
            for (int down = 1; down <= 19; down++) {
                if (level.getBlockState(ground.below(down)).getBlock() instanceof DepositCoreBlock core && core.ore() == ore) depth = down;
            }
            helper.assertTrue(depth >= 9 && depth <= 14, "core at a sensible depth, got " + depth);
            for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-5, -19, -5), ground.offset(5, 0, 5))) {
                if (level.getBlockState(pos).is(ore.block(100))) ores++;
            }
            helper.assertTrue(ores > 10, "real ore around the core, got " + ores);
            for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-5, -19, -5), ground.offset(5, 6, 5))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    @GameTest
    public void everyRegionHasAtMostOneDeposit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int found = 0;
        for (int x = -3; x < 3; x++) {
            for (int z = -3; z < 3; z++) {
                BlockPos site = DepositSites.find(level, x, z);
                if (site == null) continue;
                found++;
                helper.assertTrue(DepositSites.regionOf(site.getX()) == x && DepositSites.regionOf(site.getZ()) == z, "should stay in its own region");
                helper.assertTrue(site.equals(DepositSites.inChunk(level, site.offset(-8, 0, 7))), "should be found from anywhere in its chunk");
                helper.assertTrue(DepositSites.inChunk(level, site.offset(16, 0, 0)) == null, "not from the next chunk");
            }
        }
        helper.assertValueEqual(found, 36, "deposits in 36 dry regions");
        helper.succeed();
    }

    // Digging

    @GameTest(maxTicks = 200)
    public void quarryKeepsOreAndGrindsStone(GameTestHelper helper) {
        QuarryBlockEntity quarry = place(helper, 40, 1200);
        helper.setBlock(new BlockPos(1, 39, 0), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 39, 3), Blocks.IRON_ORE);
        helper.setBlock(new BlockPos(2, 38, 7), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(5, 38, 5), Blocks.CHEST);
        helper.setBlock(new BlockPos(0, 38, 8), Blocks.DIAMOND_ORE);
        helper.runAfterDelay(80, () -> {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, 39, 0));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 39, 3));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(0, 38, 8));
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(2, 38, 7));
            helper.assertBlockPresent(Blocks.CHEST, new BlockPos(5, 38, 5));
            helper.assertValueEqual(count(quarry, Items.RAW_IRON), 1, "raw iron");
            helper.assertValueEqual(count(quarry, Items.DIAMOND), 1, "diamonds");
            helper.assertValueEqual(count(quarry, Items.COBBLESTONE), 0, "cobblestone");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void quarryCanKeepEverythingAndStopsWhenFull(GameTestHelper helper) {
        QuarryBlockEntity quarry = place(helper, 52, 1200);
        BlockPos at = new BlockPos(4, 52, 4);
        ServerPlayer player = EmberworksTests.player(helper, ItemStack.EMPTY, at);
        player.setShiftKeyDown(true);
        EmberworksTests.click(helper, player, at);
        helper.assertTrue(quarry.keepsEverything(), "sneaking with an empty hand flips the switch");
        for (int x = 0; x < 3; x++) helper.setBlock(new BlockPos(x, 51, 0), Blocks.STONE);
        for (int slot = 0; slot < 3; slot++) quarry.setItem(slot, new ItemStack(Items.DIRT, 64));
        quarry.setItem(3, new ItemStack(Items.COBBLESTONE, 62));
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(count(quarry, Items.COBBLESTONE), 64, "cobblestone");
            int left = 0;
            for (int x = 0; x < 3; x++) if (helper.getBlockState(new BlockPos(x, 51, 0)).is(Blocks.STONE)) left++;
            helper.assertValueEqual(left, 1, "stone left in the ground");
            helper.assertFalse(quarry.running(), "should be waiting");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 400)
    public void quarryPullsTenOreAMinuteFromACore(GameTestHelper helper) {
        QuarryBlockEntity quarry = place(helper, 64, 1200);
        BlockPos core = new BlockPos(6, 61, 2);
        helper.setBlock(core, ModBlocks.DEPOSIT_CORES.get(Ore.GOLD));
        helper.setBlock(new BlockPos(3, 61, 4), Blocks.STONE);
        helper.runAfterDelay(20, () -> helper.assertTrue(quarry.onDeposit(), "should have found the core"));
        helper.runAfterDelay(370, () -> {
            helper.assertValueEqual(count(quarry, Items.RAW_GOLD), 3, "raw gold after 18 seconds");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 61, 4));
            helper.assertTrue(helper.getBlockEntity(core, DepositCoreBlockEntity.class).taken() == 3, "the core should count it");
            helper.assertTrue(quarry.describe(TemperatureUnit.FAHRENHEIT).getString().contains("3 taken"), quarry.describe(TemperatureUnit.FAHRENHEIT).getString());
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 400)
    public void aWornDepositRunsAtHalfSpeed(GameTestHelper helper) {
        QuarryBlockEntity quarry = place(helper, 76, 1750);
        quarry.setLining(InstalledLining.fresh(Lining.NETHERITE));
        BlockPos core = new BlockPos(4, 75, 4);
        helper.setBlock(core, ModBlocks.DEPOSIT_CORES.get(Ore.IRON));
        helper.getBlockEntity(core, DepositCoreBlockEntity.class).setTaken(DepositCoreBlockEntity.RICH_AMOUNT - 1);
        // White hot is twice as fast: one ore after 60 ticks while rich, then one every 120.
        helper.runAfterDelay(70, () -> helper.assertValueEqual(count(quarry, Items.RAW_IRON), 1, "raw iron while rich"));
        helper.runAfterDelay(170, () -> helper.assertValueEqual(count(quarry, Items.RAW_IRON), 1, "raw iron, still working on the next"));
        helper.runAfterDelay(195, () -> {
            helper.assertValueEqual(count(quarry, Items.RAW_IRON), 2, "raw iron once worn");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void quarryFeedsItsFireboxAndAChest(GameTestHelper helper) {
        QuarryBlockEntity quarry = place(helper, 88, 1200);
        helper.setBlock(new BlockPos(4, 88, 5), Blocks.CHEST);
        helper.setBlock(new BlockPos(5, 88, 4), ModBlocks.FIREBOX);
        quarry.setItem(0, new ItemStack(Items.COAL, 3));
        quarry.setItem(1, new ItemStack(Items.RAW_COPPER, 9));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(quarry.isEmpty(), "should have emptied itself");
            ItemStack fuel = helper.getBlockEntity(new BlockPos(5, 88, 4), FireboxBlockEntity.class).getItem(0);
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(4, 88, 5), ChestBlockEntity.class);
            helper.assertTrue(fuel.is(Items.COAL) || chest.countItem(Items.COAL) > 0, "coal should be somewhere");
            helper.assertValueEqual(chest.countItem(Items.RAW_COPPER), 9, "raw copper in the chest");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void quarryRemembersItsPlace(GameTestHelper helper) {
        QuarryBlockEntity quarry = place(helper, 100, 1200);
        helper.setBlock(new BlockPos(4, 97, 4), Blocks.STONE);
        helper.runAfterDelay(15, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = quarry.getBlockPos();
            var saved = quarry.saveWithFullMetadata(level.registryAccess());
            helper.assertTrue(saved.getIntOr("depth", 0) == 3, "should be three layers down, is " + saved.getIntOr("depth", 0));
            level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 97, 4));
            helper.succeed();
        });
    }

    // Helpers

    /** A quarry in the middle of the test at this height, on a hot line with a full Firebox. */
    private static QuarryBlockEntity place(GameTestHelper helper, int y, int temperature) {
        BlockPos quarry = new BlockPos(4, y, 4);
        helper.setBlock(quarry, ModBlocks.SMALL_QUARRY);
        helper.setBlock(quarry.west(), ModBlocks.COPPER_CONDUIT);
        helper.setBlock(quarry.west(2), ModBlocks.FIREBOX);
        FireboxBlockEntity firebox = helper.getBlockEntity(quarry.west(2), FireboxBlockEntity.class);
        firebox.setItem(0, new ItemStack(Items.COAL_BLOCK, 8));
        firebox.setTarget(temperature);
        HeatManager.of(helper.getLevel()).networkAt(helper.absolutePos(quarry.west())).heatTo(temperature, 1e9);
        return helper.getBlockEntity(quarry, QuarryBlockEntity.class);
    }

    private static int count(QuarryBlockEntity quarry, Item item) {
        return quarry.countItem(item);
    }
}

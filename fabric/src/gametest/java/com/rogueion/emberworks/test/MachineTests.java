package com.rogueion.emberworks.test;

import com.rogueion.emberworks.block.FireboxBlockEntity;
import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.block.HeatVentBlock;
import com.rogueion.emberworks.block.HeatVentBlockEntity;
import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.machine.LiningItem;
import com.rogueion.emberworks.machine.MachineBlock;
import com.rogueion.emberworks.machine.MachineBlockEntity;
import com.rogueion.emberworks.machine.MachineKind;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.registry.ModComponents;
import com.rogueion.emberworks.registry.ModItems;
import com.rogueion.emberworks.world.HeatManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.InteractionHand;
import com.rogueion.emberworks.world.PlayerUnits;
import net.minecraft.world.level.block.state.BlockState;

/** Plays the machines on a test server. */
public class MachineTests {
    private static final BlockPos FIREBOX = new BlockPos(1, 1, 4);
    private static final BlockPos CONDUIT = new BlockPos(2, 1, 4);
    /** Beside the conduit, with its front to the north. */
    private static final BlockPos MACHINE = new BlockPos(3, 1, 4);

    @GameTest(maxTicks = 420)
    public void crusherTriplesOre(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.CRUSHER, 1200);
        machine.setItem(MachineBlockEntity.FIRST_INPUT, new ItemStack(Items.RAW_IRON, 2));
        heat(helper, 1200);
        helper.runAfterDelay(236, () -> assertOutput(helper, machine, Items.AIR, 0));
        helper.runAfterDelay(250, () -> {
            assertOutput(helper, machine, ModItems.CRUSHED_ORES.get("iron"), 3);
            helper.assertValueEqual(machine.getItem(MachineBlockEntity.FIRST_INPUT).getCount(), 1, "raw iron left");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void whiteHotSmelterIsTwiceAsFast(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.SMELTER, 1750);
        machine.setLining(InstalledLining.fresh(Lining.GOLD));
        machine.setItem(MachineBlockEntity.FIRST_INPUT, new ItemStack(ModItems.CRUSHED_ORES.get("gold"), 5));
        heat(helper, 1750);
        helper.runAfterDelay(82, () -> {
            assertOutput(helper, machine, Items.GOLD_INGOT, 2);
            helper.assertBlockProperty(MACHINE, HeatBlock.GLOW, 3);
            helper.assertTrue(Math.abs(machine.lining().condition() - 79.9) < 0.001, "two white-hot jobs should cost 0.1 condition, left " + machine.lining().condition());
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 150)
    public void pressPausesWhenColdAndKeepsItsProgress(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.PRESS, 400);
        machine.setItem(MachineBlockEntity.FIRST_INPUT, new ItemStack(Items.COPPER_INGOT));
        heat(helper, 500);
        helper.runAfterDelay(90, () -> {
            assertOutput(helper, machine, Items.AIR, 0);
            heat(helper, 900);
        });
        helper.runAfterDelay(130, () -> heat(helper, 500));
        helper.runAfterDelay(140, () -> {
            assertOutput(helper, machine, Items.AIR, 0);
            // 40 of its 80 ticks are done, so it finishes 40 ticks after it warms up again.
            String status = machine.describe(TemperatureUnit.FAHRENHEIT).getString();
            helper.assertTrue(status.contains("600"), "should say what it needs: " + status);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 520)
    public void rawOreBecomesIngotsInAChest(GameTestHelper helper) {
        // Crusher, then Smelter, then a chest, each in front of the last. Only the first is fed by hand.
        MachineBlockEntity crusher = place(helper, MachineKind.CRUSHER, 1400);
        BlockPos smelter = MACHINE.north();
        helper.setBlock(CONDUIT.north(), ModBlocks.COPPER_CONDUIT);
        helper.setBlock(smelter, state(MachineKind.SMELTER));
        helper.setBlock(smelter.north(), Blocks.CHEST);
        crusher.setItem(MachineBlockEntity.FIRST_INPUT, new ItemStack(Items.RAW_COPPER));
        heat(helper, 1400);
        helper.runAfterDelay(400, () -> {
            Container chest = helper.getBlockEntity(smelter.north(), ChestBlockEntity.class);
            int ingots = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).is(Items.COPPER_INGOT)) ingots += chest.getItem(i).getCount();
            helper.assertValueEqual(ingots, 3, "ingots in the chest");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void anOverheatedMachineShutsDownAndCanBeRepaired(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.CRUSHER, 1800);
        machine.setLining(new InstalledLining(Lining.COPPER, 6));
        machine.setItem(MachineBlockEntity.FIRST_INPUT, new ItemStack(Items.RAW_GOLD, 5));
        heat(helper, 1800);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockProperty(MACHINE, MachineBlock.ALERT, true);
            helper.assertTrue(helper.getLevel().hasNeighborSignal(helper.absolutePos(MACHINE.above())), "should warn with redstone");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(machine.lining().cracked(), "should have cracked");
            helper.assertTrue(machine.heat().network() == null, "should be off the network");
            helper.assertBlockProperty(MACHINE, HeatBlock.GLOW, 0);
            helper.assertValueEqual(machine.getItem(MachineBlockEntity.FIRST_INPUT).getCount(), 5, "gold kept inside");
        });
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(machine.heat().temperature() < 71, "should have cooled, is " + machine.heat().temperature());
            ServerPlayer player = EmberworksTests.player(helper, new ItemStack(ModItems.LININGS.get(Lining.DIAMOND)), MACHINE);
            EmberworksTests.click(helper, player, MACHINE);
            helper.assertTrue(player.getMainHandItem().is(ModItems.CRACKED_LININGS.get(Lining.COPPER)), "the cracked lining should pop out, got " + player.getMainHandItem());
            helper.assertTrue(machine.lining().equals(InstalledLining.fresh(Lining.DIAMOND)), "should hold the new lining");
        });
        helper.runAfterDelay(265, () -> {
            helper.assertTrue(machine.heat().network() != null, "should be back on the network");
            helper.assertBlockProperty(MACHINE, MachineBlock.ALERT, false);
            helper.succeed();
        });
    }

    @GameTest
    public void aUsedLiningKeepsItsWearWhenSwapped(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.PRESS, 400);
        machine.setLining(new InstalledLining(Lining.GOLD, 40.5));
        ServerPlayer player = EmberworksTests.player(helper, new ItemStack(ModItems.LININGS.get(Lining.IRON)), MACHINE);
        EmberworksTests.click(helper, player, MACHINE);
        ItemStack old = player.getMainHandItem();
        helper.assertTrue(old.is(ModItems.LININGS.get(Lining.GOLD)), "should get the Gold Lining back, got " + old);
        helper.assertTrue(LiningItem.installed(old).condition() == 40, "condition " + LiningItem.installed(old).condition());
        helper.succeed();
    }

    @GameTest
    public void aBrokenMachineKeepsItsLiningAndDropsItsItems(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.SMELTER, 400);
        machine.setItem(MachineBlockEntity.FIRST_INPUT, new ItemStack(ModItems.CRUSHED_ORES.get("iron"), 7));
        machine.setLining(new InstalledLining(Lining.NETHERITE, 500));
        BlockPos pos = helper.absolutePos(MACHINE);
        var drops = Block.getDrops(helper.getBlockState(MACHINE), helper.getLevel(), pos, machine, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertValueEqual(drops.size(), 1, "drops");
        helper.assertTrue(new InstalledLining(Lining.NETHERITE, 500).equals(drops.getFirst().get(ModComponents.LINING)), "the item should keep the lining");
        helper.getLevel().destroyBlock(pos, false);
        helper.assertItemEntityCountIs(ModItems.CRUSHED_ORES.get("iron"), MACHINE, 2, 7);

        // A machine with a new Copper Lining has nothing extra on it, so it stacks.
        helper.setBlock(MACHINE, state(MachineKind.SMELTER));
        drops = Block.getDrops(helper.getBlockState(MACHINE), helper.getLevel(), pos, helper.getLevel().getBlockEntity(pos), null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(ItemStack.isSameItemSameComponents(drops.getFirst(), new ItemStack(ModItems.MACHINES.get(MachineKind.SMELTER))), "should stack with a new one");
        helper.succeed();
    }

    @GameTest
    public void machinesOnlyTakeWhatTheyCanUse(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineKind.CRUSHER, 400);
        ItemStack raw = new ItemStack(Items.RAW_IRON);
        helper.assertTrue(crusher.canPlaceItemThroughFace(0, raw, Direction.UP), "raw iron from above");
        helper.assertTrue(crusher.canPlaceItemThroughFace(0, raw, Direction.SOUTH), "raw iron from behind");
        helper.assertFalse(crusher.canPlaceItemThroughFace(0, raw, Direction.NORTH), "nothing goes in the front");
        helper.assertFalse(crusher.canPlaceItem(0, new ItemStack(Items.DIRT)), "no dirt");
        helper.assertFalse(crusher.canPlaceItem(1, raw), "the second slot is for recipes with two ingredients");
        helper.assertFalse(crusher.canPlaceItem(2, raw), "nothing goes in the output");
        helper.assertTrue(crusher.canPlaceItem(0, new ItemStack(ModItems.CRACKED_LININGS.get(Lining.GOLD))), "recycles linings");
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void theVentHoldsTheLineDown(GameTestHelper helper) {
        FireboxBlockEntity firebox = line(helper, 1800);
        firebox.setItem(0, new ItemStack(Items.COAL_BLOCK, 2));
        helper.setBlock(MACHINE, ModBlocks.HEAT_VENT);
        HeatVentBlockEntity vent = helper.getBlockEntity(MACHINE, HeatVentBlockEntity.class);
        vent.setLimit(800);
        heat(helper, 1400);
        helper.runAfterDelay(150, () -> {
            double now = HeatManager.of(helper.getLevel()).temperatureAt(helper.absolutePos(CONDUIT));
            helper.assertTrue(now > 795 && now < 805, "should hold 800, is " + now);
            helper.assertBlockProperty(MACHINE, HeatVentBlock.LIT, true);
            helper.succeed();
        });
    }

    @GameTest
    public void thermometerSwitchesUnits(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, MachineKind.PRESS, 400);
        helper.assertTrue(machine.describe(TemperatureUnit.FAHRENHEIT).getString().contains("70°F"), "reads °F");
        helper.assertTrue(machine.describe(TemperatureUnit.CELSIUS).getString().contains("21°C"), "reads °C");
        ServerPlayer player = EmberworksTests.player(helper, new ItemStack(ModItems.THERMOMETER), MACHINE);
        player.setShiftKeyDown(true);
        for (TemperatureUnit unit : new TemperatureUnit[] {TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT}) {
            ModItems.THERMOMETER.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(PlayerUnits.of(player) == unit, "should be " + unit);
        }
        helper.succeed();
    }

    // Helpers

    private static BlockState state(MachineKind kind) {
        return ModBlocks.MACHINES.get(kind).defaultBlockState();
    }

    private static FireboxBlockEntity line(GameTestHelper helper, int target) {
        helper.setBlock(FIREBOX, ModBlocks.FIREBOX);
        helper.setBlock(CONDUIT, ModBlocks.COPPER_CONDUIT);
        FireboxBlockEntity firebox = helper.getBlockEntity(FIREBOX, FireboxBlockEntity.class);
        firebox.setTarget(target);
        return firebox;
    }

    /** A machine on a line with a full Firebox. */
    private static MachineBlockEntity place(GameTestHelper helper, MachineKind kind, int target) {
        FireboxBlockEntity firebox = line(helper, target);
        if (target > 400) firebox.setItem(0, new ItemStack(Items.COAL_BLOCK, 8));
        helper.setBlock(MACHINE, state(kind));
        return helper.getBlockEntity(MACHINE, MachineBlockEntity.class);
    }

    /** Skips the warm-up. */
    private static void heat(GameTestHelper helper, double temperature) {
        var network = HeatManager.of(helper.getLevel()).networkAt(helper.absolutePos(CONDUIT));
        network.coolTo(temperature, 1e9);
        network.heatTo(temperature, 1e9);
    }

    private static void assertOutput(GameTestHelper helper, MachineBlockEntity machine, Item item, int count) {
        ItemStack output = machine.getItem(MachineBlockEntity.OUTPUT);
        helper.assertTrue(count == 0 ? output.isEmpty() : output.is(item) && output.getCount() == count, "expected " + count + " " + item + ", got " + output);
    }
}

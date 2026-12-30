package com.rogueion.emberworks.block;

import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.world.HeatHolder;
import com.rogueion.emberworks.world.HeatNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

/** Holds one stack of fuel and burns just enough of it to keep its conduits at the set temperature. */
public class FireboxBlockEntity extends BaseContainerBlockEntity implements HeatHolder {
    public static final double HEAT_PER_TICK = 40;
    public static final int MIN_TARGET = 400;
    public static final int MAX_TARGET = 1800;
    private static final int STEP = 100;

    private final HeatNode heat = HeatNode.device(this);
    private NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private int target = 1200;
    /** Heat left in the piece of fuel that is burning now, in HU. */
    private double burning;
    /** How hot that piece can get. */
    private int burningTop;

    public FireboxBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FIREBOX_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FireboxBlockEntity firebox) {
        HeatNetwork network = firebox.heat.network();
        boolean running = network != null && !level.hasNeighborSignal(pos);
        if (running) firebox.burn((ServerLevel) level, network);

        boolean lit = running && firebox.burning > 0;
        if (state.getValue(FireboxBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(FireboxBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private void burn(ServerLevel level, HeatNetwork network) {
        double left = HEAT_PER_TICK;
        while (left > 0) {
            // The hotter of the two counts, so the end of a log never holds back the coal behind it.
            double goal = Math.min(target, Math.max(burning > 0 ? burningTop : 0, Fuel.topTemperature(items.getFirst())));
            if (network.temperature() >= goal - 0.001) return;
            if (burning <= 0 && !lightNext(level)) return;

            double added = network.heatTo(goal, Math.min(left, burning));
            burning = burning - added < 0.001 ? 0 : burning - added;
            left -= added;
            setChanged();
            if (burning > 0) return;
        }
    }

    private boolean lightNext(ServerLevel level) {
        ItemStack fuel = items.getFirst();
        int top = Fuel.topTemperature(fuel);
        if (top == 0) return false;
        int ticks = ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, getLootContext(level), 0);
        if (ticks <= 0) return false;

        burning = ticks * HEAT_PER_TICK;
        burningTop = top;
        fuel.shrink(1);
        return true;
    }

    /** Moves as much of the stack as fits into the Firebox. */
    boolean addFuel(ItemStack stack, Player player) {
        ItemStack held = items.getFirst();
        int amount;
        if (held.isEmpty()) {
            amount = stack.getCount();
            items.set(0, stack.copyWithCount(amount));
        } else {
            if (!ItemStack.isSameItemSameComponents(held, stack)) return false;
            amount = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
            held.grow(amount);
        }
        stack.consume(amount, player);
        setChanged();
        return amount > 0;
    }

    /** Goes up or down one step, and around at either end. */
    void changeTarget(int steps) {
        int next = target + steps * STEP;
        target = next > MAX_TARGET ? MIN_TARGET : next < MIN_TARGET ? MAX_TARGET : next;
        setChanged();
    }

    public int target() {
        return target;
    }

    public void setTarget(int target) {
        this.target = Math.clamp(target, MIN_TARGET, MAX_TARGET);
        setChanged();
    }

    /** One line for the player: what it is set to, how hot it is, and anything that is holding it back. */
    Component describe() {
        TemperatureUnit unit = TemperatureUnit.FAHRENHEIT;
        ItemStack fuel = items.getFirst();
        int top = Math.max(burning > 0 ? burningTop : 0, Fuel.topTemperature(fuel));
        Component problem = null;
        if (level != null && level.hasNeighborSignal(worldPosition)) {
            problem = Component.translatable("message.emberworks.firebox.redstone");
        } else if (heat.network() == null) {
            problem = Component.translatable("message.emberworks.firebox.no_conduit");
        } else if (top == 0) {
            problem = Component.translatable("message.emberworks.firebox.no_fuel");
        } else if (top < target) {
            problem = Component.translatable("message.emberworks.firebox.weak_fuel", unit.format(top));
        }

        Component status = Component.translatable("message.emberworks.firebox",
                unit.format(target), unit.format(heat.temperature()), fuel.getCount());
        return problem == null ? status : Component.empty().append(status).append("  ").append(problem);
    }

    @Override
    public HeatNode heat() {
        return heat;
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        heat.join();
    }

    @Override
    public void setRemoved() {
        heat.leave();
        super.setRemoved();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        heat.load(input);
        items = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        target = input.getIntOr("target", target);
        burning = input.getDoubleOr("burning", 0);
        burningTop = input.getIntOr("burning_top", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        heat.save(output);
        ContainerHelper.saveAllItems(output, items);
        output.putInt("target", target);
        output.putDouble("burning", burning);
        output.putInt("burning_top", burningTop);
    }

    // Hoppers can fill it. It has no menu of its own.

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return Fuel.isFuel(stack);
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.emberworks.firebox");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return null;
    }
}

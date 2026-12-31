package com.rogueion.emberworks.machine;

import com.rogueion.emberworks.heat.HeatBand;
import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModComponents;
import com.rogueion.emberworks.world.HeatHolder;
import com.rogueion.emberworks.world.HeatNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What everything that runs on heat shares: a place on the network, a lining that can crack, and item slots. */
public abstract class HeatMachineBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, HeatHolder {
    private static final int EJECT_INTERVAL = 8;

    private final HeatNode heat = HeatNode.device(this);
    protected NonNullList<ItemStack> items;
    private InstalledLining lining = InstalledLining.NEW_COPPER;
    private boolean running;
    private boolean syncNeeded;
    private int shownWear;

    protected HeatMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        items = NonNullList.withSize(slots, ItemStack.EMPTY);
    }

    // Working

    /** One tick of work. Returns false if the machine is waiting for something. Never called with a cracked lining. */
    protected abstract boolean work(ServerLevel level);

    /** Pushes finished items into whatever is attached. */
    protected abstract void eject(ServerLevel level, BlockPos pos, BlockState state);

    /** What it is busy with or waiting for, apart from a cracked lining or a missing conduit. */
    protected abstract Component status(TemperatureUnit unit);

    /** Heat used in one tick of work when Warm, in HU. */
    protected abstract double heatUse();

    public static void serverTick(Level level, BlockPos pos, BlockState state, HeatMachineBlockEntity machine) {
        machine.tick((ServerLevel) level, pos, state);
    }

    private void tick(ServerLevel level, BlockPos pos, BlockState state) {
        if (!lining.cracked()) wearLining(lining.type().overheatWear(heat.temperature()));

        boolean worked = !lining.cracked() && work(level);
        if (worked != running) {
            running = worked;
            syncNeeded = true;
        }
        if (level.getGameTime() % EJECT_INTERVAL == 0) eject(level, pos, state);

        boolean alert = lining.fraction() < InstalledLining.FAILING;
        if (state.getValue(HeatMachineBlock.ALERT) != alert) {
            level.setBlock(pos, state.setValue(HeatMachineBlock.ALERT, alert), Block.UPDATE_ALL);
        }
        // Clients only need to know about the lining when its smoke changes.
        int wear = lining.cracked() ? 3 : alert ? 2 : lining.fraction() < InstalledLining.WORN ? 1 : 0;
        if (wear != shownWear) {
            shownWear = wear;
            syncNeeded = true;
        }
        if (syncNeeded) {
            syncNeeded = false;
            level.sendBlockUpdated(pos, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Uses one tick of heat and returns how much work that does, from 0 when cold up to 2 when White hot. */
    protected double useHeat(HeatNetwork network) {
        HeatBand band = network.band();
        double needed = heatUse() * band.heatUse();
        return needed <= 0 ? 0 : band.speed() * network.draw(needed) / needed;
    }

    /** Moves as much of a slot as fits into the container on that side. */
    protected void ejectInto(ServerLevel level, BlockPos pos, int slot, Direction side) {
        ItemStack stack = items.get(slot);
        if (stack.isEmpty()) return;
        Container target = HopperBlockEntity.getContainerAt(level, pos.relative(side));
        if (target == null) return;

        int before = stack.getCount();
        ItemStack left = HopperBlockEntity.addItem(this, target, stack.copy(), side.getOpposite());
        if (left.getCount() == before) return;
        items.set(slot, left);
        itemsChanged();
    }

    protected void itemsChanged() {
        sync();
        setChanged();
    }

    /** Tells clients about this machine at the end of the tick. */
    protected void sync() {
        syncNeeded = true;
    }

    public boolean running() {
        return running;
    }

    // Lining

    public InstalledLining lining() {
        return lining;
    }

    public void setLining(InstalledLining lining) {
        this.lining = lining;
        heat.setCutOff(lining.cracked());
        itemsChanged();
    }

    protected void wearLining(double amount) {
        if (amount <= 0) return;
        lining = lining.wear(amount);
        setChanged();
        if (!lining.cracked()) return;

        // Off the network with everything still inside, until someone puts in a new lining.
        setLining(lining);
        if (level instanceof ServerLevel server) {
            BlockPos pos = worldPosition;
            server.playSound(null, pos, SoundEvents.ANVIL_DESTROY, SoundSource.BLOCKS, 0.7F, 0.7F);
            server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.6F);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 25, 0.35, 0.2, 0.35, 0.03);
        }
    }

    /** Puts in the held lining and gives back the old one, cracked or not. */
    void swapLining(ItemStack stack, Player player, InteractionHand hand) {
        InstalledLining next = LiningItem.installed(stack);
        ItemStack old = LiningItem.toStack(lining);
        stack.consume(1, player);
        if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, old);
        else if (!player.addItem(old)) Block.popResource(level, worldPosition.above(), old);
        setLining(next);
        level.playSound(null, worldPosition, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6F, 1.1F);
    }

    // Items

    /** Takes out the first finished stack. Sneaking can mean something else for each machine. */
    protected abstract ItemStack take(boolean sneaking);

    /** Puts as much of the held stack as fits into a slot that wants it. */
    protected boolean insert(ItemStack stack, Player player) {
        return false;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        super.setItem(slot, stack);
        itemsChanged();
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack removed = super.removeItem(slot, count);
        itemsChanged();
        return removed;
    }

    @Override
    public int getContainerSize() {
        return items.size();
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
        return getBlockState().getBlock().getName();
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return null;
    }

    // Reading it

    /** For example "Gold Lining 87%". */
    static MutableComponent describe(InstalledLining lining) {
        return Component.translatable("message.emberworks.lining",
                Component.translatable("item.emberworks." + lining.type().id() + "_lining"), lining.percent());
    }

    /** One line for the player: how hot it is, how its lining is doing, and what it is busy with or waiting for. */
    public Component describe(TemperatureUnit unit) {
        Component status = lining.cracked() ? Component.translatable("message.emberworks.machine.cracked")
                : heat.network() == null ? Component.translatable("message.emberworks.machine.no_conduit") : status(unit);
        return Component.translatable("message.emberworks.machine", unit.format(heat.temperature()), describe(lining), status);
    }

    // Heat, saving and syncing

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
        items = NonNullList.withSize(items.size(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        lining = input.read("lining", ModComponents.LINING_CODEC).orElse(InstalledLining.NEW_COPPER);
        heat.setCutOff(lining.cracked());
        running = input.getBooleanOr("running", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        heat.save(output);
        ContainerHelper.saveAllItems(output, items);
        output.store("lining", ModComponents.LINING_CODEC, lining);
        output.putBoolean("running", running);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // The lining stays inside when a machine is broken and placed again. A new Copper Lining is left off, so new machines stack.

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        setLining(components.getOrDefault(ModComponents.LINING, InstalledLining.NEW_COPPER));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!lining.equals(InstalledLining.NEW_COPPER)) components.set(ModComponents.LINING, lining);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("lining");
    }
}

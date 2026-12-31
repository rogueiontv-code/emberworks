package com.rogueion.emberworks.machine;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.heat.HeatBand;
import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.registry.ModComponents;
import com.rogueion.emberworks.registry.ModRecipes;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What every heat machine shares: its place on the network, its lining, its item slots and its progress.
 * The recipes decide the rest.
 */
public class MachineBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, HeatHolder {
    public static final int FIRST_INPUT = 0;
    public static final int SECOND_INPUT = 1;
    public static final int OUTPUT = 2;
    private static final int[] SLOTS = {FIRST_INPUT, SECOND_INPUT, OUTPUT};
    private static final int EJECT_INTERVAL = 8;
    private static final int RECIPE_INTERVAL = 40;

    /** Every recipe of each kind. Reloading data packs makes a new recipe manager, and that empties this. */
    private static final Map<MachineKind, List<ProcessingRecipe>> RECIPES = new EnumMap<>(MachineKind.class);
    private static RecipeManager recipesFrom;

    private final HeatNode heat = HeatNode.device(this);
    private NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    private InstalledLining lining = InstalledLining.NEW_COPPER;
    /** Ticks of work done on the current recipe, counted at Warm speed. */
    private double progress;
    private boolean running;

    private RecipeHolder<ProcessingRecipe> recipe;
    private boolean recipeStale = true;
    private boolean syncNeeded;
    private int shownWear;

    // Only used on the client, for the moving parts.
    private float work;
    private float lastWork;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MACHINE_ENTITY, pos, state);
    }

    public MachineKind kind() {
        return ((MachineBlock) getBlockState().getBlock()).kind();
    }

    // Working

    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
        machine.tick((ServerLevel) level, pos, state);
    }

    private void tick(ServerLevel level, BlockPos pos, BlockState state) {
        if (!lining.cracked()) wearLining(lining.type().overheatWear(heat.temperature()));

        boolean worked = !lining.cracked() && work(level);
        if (worked != running) {
            running = worked;
            syncNeeded = true;
        }
        if (level.getGameTime() % EJECT_INTERVAL == 0) eject(level, pos, state.getValue(MachineBlock.FACING));

        boolean alert = lining.fraction() < InstalledLining.FAILING;
        if (state.getValue(MachineBlock.ALERT) != alert) {
            level.setBlock(pos, state.setValue(MachineBlock.ALERT, alert), Block.UPDATE_ALL);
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

    /** One tick of work. Returns false if the machine is waiting for something, which keeps its progress. */
    private boolean work(ServerLevel level) {
        findRecipe(level);
        HeatNetwork network = heat.network();
        if (recipe == null || network == null) return false;

        ProcessingRecipe job = recipe.value();
        double temperature = network.temperature();
        if (temperature < job.minTemperature() || temperature > job.maxTemperature() || !outputFits(job.result().create())) return false;

        HeatBand band = network.band();
        double needed = kind().heatUse(band);
        if (needed <= 0) return false;
        progress += band.speed() * network.draw(needed) / needed;
        setChanged();
        if (progress >= job.time()) finish(job, band);
        return true;
    }

    private void finish(ProcessingRecipe job, HeatBand band) {
        ProcessingRecipe.Slots slots = slots();
        int first = job.firstIngredient(slots);
        ItemStack result = job.assemble(slots);
        items.get(FIRST_INPUT).shrink(job.ingredients().get(first).count());
        if (job.ingredients().size() > 1) items.get(SECOND_INPUT).shrink(job.ingredients().get(1 - first).count());

        ItemStack output = items.get(OUTPUT);
        if (output.isEmpty()) items.set(OUTPUT, result);
        else output.grow(result.getCount());

        progress -= job.time();
        if (band == HeatBand.WHITE_HOT) wearLining(Lining.WHITE_HOT_WEAR);
        itemsChanged();
    }

    private void findRecipe(ServerLevel level) {
        if (!recipeStale && level.getGameTime() % RECIPE_INTERVAL != 0) return;
        recipeStale = false;

        RecipeHolder<ProcessingRecipe> found = items.get(FIRST_INPUT).isEmpty() && items.get(SECOND_INPUT).isEmpty() ? null
                : level.recipeAccess().getRecipeFor(ModRecipes.type(kind()), slots(), level, recipe).orElse(null);
        if (found == null || recipe != null && !found.id().equals(recipe.id())) progress = 0;
        recipe = found;
    }

    private ProcessingRecipe.Slots slots() {
        return new ProcessingRecipe.Slots(items.get(FIRST_INPUT), items.get(SECOND_INPUT));
    }

    private boolean outputFits(ItemStack result) {
        ItemStack output = items.get(OUTPUT);
        return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
                && output.getCount() + result.getCount() <= output.getMaxStackSize();
    }

    /** Pushes finished items into a chest or machine in front. */
    private void eject(ServerLevel level, BlockPos pos, Direction front) {
        ItemStack output = items.get(OUTPUT);
        if (output.isEmpty()) return;
        Container target = HopperBlockEntity.getContainerAt(level, pos.relative(front));
        if (target == null) return;

        int before = output.getCount();
        ItemStack left = HopperBlockEntity.addItem(this, target, output.copy(), front.getOpposite());
        if (left.getCount() == before) return;
        items.set(OUTPUT, left);
        itemsChanged();
    }

    private void itemsChanged() {
        recipeStale = true;
        syncNeeded = true;
        setChanged();
    }

    // Lining

    public InstalledLining lining() {
        return lining;
    }

    public void setLining(InstalledLining lining) {
        this.lining = lining;
        heat.setCutOff(lining.cracked());
        syncNeeded = true;
        setChanged();
    }

    private void wearLining(double amount) {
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

    /** Puts as much of the held stack as fits into an input slot. */
    boolean insert(ItemStack stack, Player player) {
        for (int slot = FIRST_INPUT; slot <= SECOND_INPUT; slot++) {
            if (!canPlaceItem(slot, stack)) continue;
            ItemStack held = items.get(slot);
            int amount = Math.min(stack.getCount(), stack.getMaxStackSize() - held.getCount());
            if (amount <= 0) continue;
            if (held.isEmpty()) items.set(slot, stack.copyWithCount(amount));
            else held.grow(amount);
            stack.consume(amount, player);
            itemsChanged();
            return true;
        }
        return false;
    }

    /** Takes out what is finished. With nothing finished, sneaking takes back what went in. */
    ItemStack take(boolean inputsToo) {
        for (int slot : new int[] {OUTPUT, FIRST_INPUT, SECOND_INPUT}) {
            if (slot != OUTPUT && !inputsToo || items.get(slot).isEmpty()) continue;
            ItemStack taken = items.get(slot);
            items.set(slot, ItemStack.EMPTY);
            itemsChanged();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == OUTPUT || !(level instanceof ServerLevel server)) return false;
        ItemStack held = items.get(slot);
        if (!held.isEmpty()) return ItemStack.isSameItemSameComponents(held, stack);

        ItemStack other = items.get(slot == FIRST_INPUT ? SECOND_INPUT : FIRST_INPUT);
        List<ProcessingRecipe> recipes = recipes(server, kind());
        if (other.isEmpty()) {
            return slot == FIRST_INPUT && recipes.stream().anyMatch(r -> r.ingredients().stream().anyMatch(i -> i.ingredient().test(stack)));
        }
        // The second slot only takes something that goes together with the first.
        return recipes.stream().anyMatch(r -> r.ingredients().size() == 2
                && (r.ingredients().get(0).ingredient().test(other) && r.ingredients().get(1).ingredient().test(stack)
                || r.ingredients().get(1).ingredient().test(other) && r.ingredients().get(0).ingredient().test(stack)));
    }

    private static List<ProcessingRecipe> recipes(ServerLevel level, MachineKind kind) {
        RecipeManager manager = level.recipeAccess();
        if (manager != recipesFrom) {
            RECIPES.clear();
            recipesFrom = manager;
        }
        return RECIPES.computeIfAbsent(kind, k -> manager.getRecipes().stream()
                .map(RecipeHolder::value)
                .filter(r -> r.getType() == ModRecipes.type(k))
                .map(ProcessingRecipe.class::cast)
                .toList());
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side != getBlockState().getValue(MachineBlock.FACING) && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT;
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
        return Component.translatable("message.emberworks.machine", unit.format(heat.temperature()), describe(lining), status(unit));
    }

    private Component status(TemperatureUnit unit) {
        if (lining.cracked()) return Component.translatable("message.emberworks.machine.cracked");
        if (heat.network() == null) return Component.translatable("message.emberworks.machine.no_conduit");
        if (level instanceof ServerLevel server) findRecipe(server);
        if (recipe == null) {
            return Component.translatable(items.get(FIRST_INPUT).isEmpty() ? "message.emberworks.machine.empty" : "message.emberworks.machine.needs_more");
        }
        ProcessingRecipe job = recipe.value();
        double temperature = heat.temperature();
        if (temperature < job.minTemperature()) return Component.translatable("message.emberworks.machine.cold", unit.format(job.minTemperature()));
        if (temperature > job.maxTemperature()) return Component.translatable("message.emberworks.machine.hot", unit.format(job.maxTemperature()));
        if (!outputFits(job.result().create())) return Component.translatable("message.emberworks.machine.full");
        return Component.translatable("message.emberworks.machine.working", (int) Math.min(99, 100 * progress / job.time()));
    }

    // Moving parts

    public static void clientTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
        machine.animate(level, pos, state);
    }

    private void animate(Level level, BlockPos pos, BlockState state) {
        lastWork = work;
        int beat = kind().beat();
        if (running) {
            work += (float) Math.max(1, HeatBand.values()[state.getValue(HeatBlock.GLOW)].speed());
        } else if (work % beat != 0) {
            // Finish the movement, then rest.
            work = Math.min(work + 1, (float) Math.ceil(work / beat) * beat);
        }
        if ((int) (work / beat) == (int) (lastWork / beat)) return;

        level.playLocalSound(pos, kind().sound(), SoundSource.BLOCKS, kind().volume(), kind().pitch() + level.getRandom().nextFloat() * 0.1F, false);
        Direction front = state.getValue(MachineBlock.FACING);
        double y = pos.getY() + (kind() == MachineKind.PRESS ? 0.45 : 0.98);
        for (int i = 0; i < 5; i++) {
            double x = pos.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.4 + front.getStepX() * 0.1;
            double z = pos.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.4 + front.getStepZ() * 0.1;
            level.addParticle(kind() == MachineKind.SMELTER ? ParticleTypes.SMALL_FLAME : kind() == MachineKind.PRESS ? ParticleTypes.CRIT : ParticleTypes.SMOKE,
                    x, y, z, 0, 0.02, 0);
        }
    }

    /** How far through the current movement it is, from 0 to 1. */
    public float movement(float partialTick) {
        int beat = kind().beat();
        return (lastWork + (work - lastWork) * partialTick) % beat / beat;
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
        items = NonNullList.withSize(3, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        lining = input.read("lining", ModComponents.LINING_CODEC).orElse(InstalledLining.NEW_COPPER);
        heat.setCutOff(lining.cracked());
        progress = input.getDoubleOr("progress", 0);
        running = input.getBooleanOr("running", false);
        recipeStale = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        heat.save(output);
        ContainerHelper.saveAllItems(output, items);
        output.store("lining", ModComponents.LINING_CODEC, lining);
        output.putDouble("progress", progress);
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

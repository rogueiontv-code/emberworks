package com.rogueion.emberworks.machine;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.heat.HeatBand;
import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A Crusher, Smelter or Press. Which one it is only changes its recipes, its sounds and how it moves. */
public class MachineBlockEntity extends HeatMachineBlockEntity {
    public static final int FIRST_INPUT = 0;
    public static final int SECOND_INPUT = 1;
    public static final int OUTPUT = 2;
    private static final int[] SLOTS = {FIRST_INPUT, SECOND_INPUT, OUTPUT};
    private static final int RECIPE_INTERVAL = 40;

    /** Every recipe of each kind. Reloading data packs makes a new recipe manager, and that empties this. */
    private static final Map<MachineKind, List<ProcessingRecipe>> RECIPES = new EnumMap<>(MachineKind.class);
    private static RecipeManager recipesFrom;

    /** Ticks of work done on the current recipe, counted at Warm speed. */
    private double progress;

    private RecipeHolder<ProcessingRecipe> recipe;
    private boolean recipeStale = true;

    // Only used on the client, for the moving parts.
    private float work;
    private float lastWork;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MACHINE_ENTITY, pos, state, 3);
    }

    public MachineKind kind() {
        return ((MachineBlock) getBlockState().getBlock()).kind();
    }

    // Working

    /** Waiting for something keeps the progress. */
    @Override
    protected boolean work(ServerLevel level) {
        findRecipe(level);
        HeatNetwork network = heat().network();
        if (recipe == null || network == null) return false;

        ProcessingRecipe job = recipe.value();
        double temperature = network.temperature();
        if (temperature < job.minTemperature() || temperature > job.maxTemperature() || !outputFits(job.result().create())) return false;

        double done = useHeat(network);
        if (done <= 0) return false;
        progress += done;
        setChanged();
        if (progress >= job.time()) finish(job, network.band());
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

    /** Into a chest or machine in front. */
    @Override
    protected void eject(ServerLevel level, BlockPos pos, BlockState state) {
        ejectInto(level, pos, OUTPUT, state.getValue(HeatMachineBlock.FACING));
    }

    @Override
    protected double heatUse() {
        return kind().heatUse();
    }

    @Override
    protected void itemsChanged() {
        recipeStale = true;
        super.itemsChanged();
    }

    // Items

    @Override
    protected boolean insert(ItemStack stack, Player player) {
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
    @Override
    protected ItemStack take(boolean inputsToo) {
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
        return side != getBlockState().getValue(HeatMachineBlock.FACING) && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT;
    }

    // Reading it

    @Override
    protected Component status(TemperatureUnit unit) {
        if (level instanceof ServerLevel server) findRecipe(server);
        if (recipe == null) {
            return Component.translatable(items.get(FIRST_INPUT).isEmpty() ? "message.emberworks.machine.empty" : "message.emberworks.machine.needs_more");
        }
        ProcessingRecipe job = recipe.value();
        double temperature = heat().temperature();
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
        if (running()) {
            work += (float) Math.max(1, HeatBand.values()[state.getValue(HeatBlock.GLOW)].speed());
        } else if (work % beat != 0) {
            // Finish the movement, then rest.
            work = Math.min(work + 1, (float) Math.ceil(work / beat) * beat);
        }
        if ((int) (work / beat) == (int) (lastWork / beat)) return;

        level.playLocalSound(pos, kind().sound(), SoundSource.BLOCKS, kind().volume(), kind().pitch() + level.getRandom().nextFloat() * 0.1F, false);
        Direction front = state.getValue(HeatMachineBlock.FACING);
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

    // Saving

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        progress = input.getDoubleOr("progress", 0);
        recipeStale = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("progress", progress);
    }
}

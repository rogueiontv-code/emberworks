package com.rogueion.emberworks.quarry;

import java.util.ArrayList;
import java.util.List;

import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.deposit.DepositCoreBlockEntity;
import com.rogueion.emberworks.heat.HeatBand;
import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.machine.HeatMachineBlockEntity;
import com.rogueion.emberworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Digs one block at a time, layer by layer, and remembers its place. */
public class QuarryBlockEntity extends HeatMachineBlockEntity {
    public static final int SLOTS = 4;
    /** Ticks for one block when Warm. */
    public static final int DIG_TIME = 20;
    /** Ticks for one raw ore from a fresh deposit when Warm: 10 a minute. */
    public static final int PULL_TIME = 120;
    private static final int RADIUS = 4;
    private static final int SIZE = 2 * RADIUS + 1;
    private static final double HEAT_USE = 5;
    private static final double MIN_TEMPERATURE = HeatBand.WARM.from();

    /** What "ores only" keeps. Everything else it digs up is ground to dust. */
    public static final TagKey<Block> KEEPS = TagKey.create(Registries.BLOCK, Emberworks.id("quarry_keeps"));
    private static final int[] ALL_SLOTS = {0, 1, 2, 3};

    private enum Stage { DIGGING, PULLING, DONE }

    private Stage stage = Stage.DIGGING;
    /** How many layers down it is working, starting with 1 right below the quarry. */
    private int depth = 1;
    /** Which of the 81 blocks in the layer is next. */
    private int cell;
    private double progress;
    private boolean keepEverything;
    private boolean full;
    private boolean layerChecked;

    // Only used on the client, for the rig.
    private float headX;
    private float headY = -1;
    private float headZ;
    private float lastHeadX;
    private float lastHeadY = -1;
    private float lastHeadZ;
    private float spin;
    private float lastSpin;

    public QuarryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.QUARRY_ENTITY, pos, state, SLOTS);
    }

    // Working

    @Override
    protected boolean work(ServerLevel level) {
        HeatNetwork network = heat().network();
        if (network == null || network.temperature() < MIN_TEMPERATURE || stage == Stage.DONE) return false;
        return stage == Stage.PULLING ? pull(level, network) : dig(level, network);
    }

    private boolean dig(ServerLevel level, HeatNetwork network) {
        BlockPos target = nextBlock(level);
        if (target == null) return false;

        BlockState state = level.getBlockState(target);
        List<ItemStack> drops = keepEverything || state.is(KEEPS)
                ? Block.getDrops(state, level, target, null, null, new ItemStack(Items.IRON_PICKAXE)) : List.of();
        if (setFull(!fits(drops))) return false;

        double done = useHeat(network);
        if (done <= 0) return false;
        progress += done;
        setChanged();
        if (progress < DIG_TIME) return true;

        progress -= DIG_TIME;
        drops.forEach(this::store);
        level.destroyBlock(target, false);
        cell++;
        operationDone(network);
        return true;
    }

    private boolean pull(ServerLevel level, HeatNetwork network) {
        if (!(level.getBlockEntity(cellPos()) instanceof DepositCoreBlockEntity core)) {
            // Somebody removed the core with commands, so go back to digging.
            stage = Stage.DIGGING;
            layerChecked = false;
            cell = 0;
            return false;
        }
        if (setFull(!fits(List.of(new ItemStack(core.ore().raw()))))) return false;

        double done = useHeat(network) * core.speed();
        if (done <= 0) return false;
        progress += done;
        setChanged();
        if (progress < PULL_TIME) return true;

        progress -= PULL_TIME;
        store(core.take());
        operationDone(network);
        return true;
    }

    private void operationDone(HeatNetwork network) {
        if (network.band() == HeatBand.WHITE_HOT) wearLining(Lining.WHITE_HOT_WEAR);
        itemsChanged();
    }

    /** Moves on to the next block it can dig. Returns null if there isn't one yet. */
    private BlockPos nextBlock(ServerLevel level) {
        // At most one layer per tick, so an empty shaft doesn't cost much to run through again.
        for (int i = 0; i <= SIZE * SIZE; i++) {
            if (cell >= SIZE * SIZE) {
                cell = 0;
                depth++;
                layerChecked = false;
                sync();
                return null;
            }
            if (!layerChecked && !checkLayer(level)) return null;

            BlockPos pos = cellPos();
            if (canDig(level, pos)) return pos;
            cell++;
            sync();
        }
        return null;
    }

    /** Looks over a new layer before digging it. Returns false if the digging is over, or the layer isn't loaded. */
    private boolean checkLayer(ServerLevel level) {
        int start = cell;
        boolean bedrock = worldPosition.getY() - depth < level.getMinY();
        int core = -1;
        for (cell = 0; cell < SIZE * SIZE && !bedrock; cell++) {
            BlockPos pos = cellPos();
            if (!level.isLoaded(pos)) {
                cell = start;
                return false;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.BEDROCK)) bedrock = true;
            if (level.getBlockEntity(pos) instanceof DepositCoreBlockEntity) core = cell;
        }
        cell = start;
        if (core < 0 && !bedrock) {
            layerChecked = true;
            return true;
        }

        stage = core >= 0 ? Stage.PULLING : Stage.DONE;
        cell = Math.max(core, 0);
        progress = 0;
        if (core >= 0) level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.3F);
        itemsChanged();
        return false;
    }

    private static boolean canDig(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        // Leaves liquids, chests and other machines alone.
        if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) return false;
        if (state.getCollisionShape(level, pos).isEmpty() && !state.getFluidState().isEmpty()) return false;
        return !state.requiresCorrectToolForDrops() || new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(state)
                || new ItemStack(Items.IRON_SHOVEL).isCorrectToolForDrops(state);
    }

    /** Goes back and forth, so the head never has to jump across the hole. */
    private BlockPos cellPos() {
        int row = cell / SIZE;
        int column = cell % SIZE;
        if ((row + depth) % 2 == 1) column = SIZE - 1 - column;
        return worldPosition.offset(column - RADIUS, -depth, row - RADIUS);
    }

    // Items

    private boolean fits(List<ItemStack> stacks) {
        List<ItemStack> room = new ArrayList<>();
        for (ItemStack held : items) room.add(held.copy());
        for (ItemStack stack : stacks) {
            if (!add(room, stack.copy())) return false;
        }
        return true;
    }

    private void store(ItemStack stack) {
        add(items, stack.copy());
    }

    private static boolean add(List<ItemStack> slots, ItemStack stack) {
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < slots.size() && !stack.isEmpty(); i++) {
                ItemStack held = slots.get(i);
                if (pass == 0 && !held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack)) {
                    int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                    held.grow(moved);
                    stack.shrink(moved);
                } else if (pass == 1 && held.isEmpty()) {
                    slots.set(i, stack.copy());
                    return true;
                }
            }
        }
        return stack.isEmpty();
    }

    private boolean setFull(boolean full) {
        this.full = full;
        return full;
    }

    /** Into anything beside it or on top of it. Coal goes into a Firebox, so a quarry can feed its own fire. */
    @Override
    protected void eject(ServerLevel level, BlockPos pos, BlockState state) {
        for (int slot = 0; slot < SLOTS; slot++) {
            for (Direction side : Direction.values()) {
                if (side != Direction.DOWN) ejectInto(level, pos, slot, side);
            }
        }
    }

    /** Takes out the first full slot. Sneaking switches between ores only and keep everything. */
    @Override
    protected ItemStack take(boolean sneaking) {
        if (sneaking) {
            keepEverything = !keepEverything;
            setChanged();
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack taken = items.get(slot);
            if (taken.isEmpty()) continue;
            items.set(slot, ItemStack.EMPTY);
            itemsChanged();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return true;
    }

    // Reading it

    @Override
    protected double heatUse() {
        return HEAT_USE;
    }

    public boolean keepsEverything() {
        return keepEverything;
    }

    public boolean onDeposit() {
        return stage == Stage.PULLING;
    }

    @Override
    protected Component status(TemperatureUnit unit) {
        Component doing;
        if (stage == Stage.DONE) doing = Component.translatable("message.emberworks.quarry.bedrock");
        else if (heat().temperature() < MIN_TEMPERATURE) doing = Component.translatable("message.emberworks.machine.cold", unit.format(MIN_TEMPERATURE));
        else if (full) doing = Component.translatable("message.emberworks.quarry.full");
        else if (stage == Stage.PULLING && level != null && level.getBlockEntity(cellPos()) instanceof DepositCoreBlockEntity core) {
            doing = Component.translatable(core.speed() < 1 ? "message.emberworks.quarry.deposit_slow" : "message.emberworks.quarry.deposit",
                    new ItemStack(core.ore().raw()).getHoverName(), String.format("%,d", core.taken()));
        } else doing = Component.translatable("message.emberworks.quarry.digging", worldPosition.getY() - depth);
        return Component.empty().append(doing).append(" · ")
                .append(Component.translatable(keepEverything ? "message.emberworks.quarry.everything" : "message.emberworks.quarry.ores"));
    }

    // The rig

    public static void clientTick(Level level, BlockPos pos, BlockState state, QuarryBlockEntity quarry) {
        quarry.animate(level, pos, state);
    }

    private void animate(Level level, BlockPos pos, BlockState state) {
        lastHeadX = headX;
        lastHeadY = headY;
        lastHeadZ = headZ;
        lastSpin = spin;
        BlockPos target = cellPos().subtract(pos);
        headX += Math.clamp(target.getX() - headX, -0.25F, 0.25F);
        headZ += Math.clamp(target.getZ() - headZ, -0.25F, 0.25F);
        headY += Math.clamp(target.getY() + 0.5F - headY, -0.5F, 0.5F);
        if (!running()) return;

        float speed = (float) Math.max(1, HeatBand.values()[state.getValue(HeatBlock.GLOW)].speed());
        spin += 24 * speed;
        double x = pos.getX() + 0.5 + headX;
        double y = pos.getY() + headY + 0.5;
        double z = pos.getZ() + 0.5 + headZ;
        if (level.getRandom().nextInt(3) == 0) {
            level.addParticle(onDeposit() ? ParticleTypes.CRIT : ParticleTypes.SMOKE, x + level.getRandom().nextDouble() - 0.5, y, z + level.getRandom().nextDouble() - 0.5, 0, 0.05, 0);
        }
        if (level.getGameTime() % 16 == 0) {
            level.playLocalSound(x, y, z, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25F, 0.5F * speed, false);
        }
    }

    /** Where the drill head is, measured from the middle of the quarry. */
    public float headX(float partialTick) {
        return lastHeadX + (headX - lastHeadX) * partialTick;
    }

    public float headY(float partialTick) {
        return lastHeadY + (headY - lastHeadY) * partialTick;
    }

    public float headZ(float partialTick) {
        return lastHeadZ + (headZ - lastHeadZ) * partialTick;
    }

    public float spin(float partialTick) {
        return lastSpin + (spin - lastSpin) * partialTick;
    }

    // Saving

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        stage = Stage.values()[Math.clamp(input.getIntOr("stage", 0), 0, Stage.values().length - 1)];
        depth = Math.max(1, input.getIntOr("depth", 1));
        cell = Math.max(0, input.getIntOr("cell", 0));
        progress = input.getDoubleOr("progress", 0);
        keepEverything = input.getBooleanOr("keep_everything", false);
        layerChecked = false;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("stage", stage.ordinal());
        output.putInt("depth", depth);
        output.putInt("cell", cell);
        output.putDouble("progress", progress);
        output.putBoolean("keep_everything", keepEverything);
    }
}

package com.rogueion.emberworks.deposit;

import com.rogueion.emberworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers how much has been taken. That is all the slow-down needs. */
public class DepositCoreBlockEntity extends BlockEntity {
    /** After this much ore the deposit gives half as fast, for good. About 17 hours of work when Warm. */
    public static final long RICH_AMOUNT = 10_000;

    private long taken;

    public DepositCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.DEPOSIT_CORE_ENTITY, pos, state);
    }

    public Ore ore() {
        return ((DepositCoreBlock) getBlockState().getBlock()).ore();
    }

    /** 1 while it is rich, and a half after that. */
    public double speed() {
        return taken < RICH_AMOUNT ? 1 : 0.5;
    }

    public ItemStack take() {
        taken++;
        setChanged();
        return new ItemStack(ore().raw());
    }

    public long taken() {
        return taken;
    }

    public void setTaken(long taken) {
        this.taken = taken;
        setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        taken = input.getLongOr("taken", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("taken", taken);
    }
}

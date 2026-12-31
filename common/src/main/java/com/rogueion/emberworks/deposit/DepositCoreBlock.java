package com.rogueion.emberworks.deposit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** The heart of a rich deposit. It can't be broken, and a quarry that reaches it can pull ore from it forever. */
public class DepositCoreBlock extends Block implements EntityBlock {
    private final Ore ore;

    public DepositCoreBlock(Ore ore, BlockBehaviour.Properties properties) {
        super(properties);
        this.ore = ore;
    }

    public Ore ore() {
        return ore;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DepositCoreBlockEntity(pos, state);
    }
}

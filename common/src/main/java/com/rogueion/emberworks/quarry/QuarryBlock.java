package com.rogueion.emberworks.quarry;

import com.rogueion.emberworks.machine.HeatMachineBlock;
import com.rogueion.emberworks.machine.HeatMachineBlockEntity;
import com.rogueion.emberworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Digs a 9x9 hole straight down, then pulls ore from the rich deposit it finds there. */
public class QuarryBlock extends HeatMachineBlock {
    public QuarryBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuarryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.QUARRY_ENTITY, level.isClientSide() ? QuarryBlockEntity::clientTick : HeatMachineBlockEntity::serverTick);
    }
}

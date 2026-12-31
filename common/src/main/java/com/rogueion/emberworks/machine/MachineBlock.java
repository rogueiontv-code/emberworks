package com.rogueion.emberworks.machine;

import com.rogueion.emberworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A Crusher, Smelter or Press. Items go in at the back, top or sides, and come out of the front. */
public class MachineBlock extends HeatMachineBlock {
    private final MachineKind kind;

    public MachineBlock(MachineKind kind, BlockBehaviour.Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public MachineKind kind() {
        return kind;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.MACHINE_ENTITY, level.isClientSide() ? MachineBlockEntity::clientTick : HeatMachineBlockEntity::serverTick);
    }
}

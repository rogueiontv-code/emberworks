package com.rogueion.emberworks.block;

import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.world.HeatHolder;
import com.rogueion.emberworks.world.HeatNode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Only here to save the conduit's temperature. It never ticks. */
public class ConduitBlockEntity extends BlockEntity implements HeatHolder {
    private final HeatNode heat = HeatNode.conduit(this);

    public ConduitBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CONDUIT_ENTITY, pos, state);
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
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        heat.save(output);
    }
}

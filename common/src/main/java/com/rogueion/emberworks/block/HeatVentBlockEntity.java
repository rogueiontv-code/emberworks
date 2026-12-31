package com.rogueion.emberworks.block;

import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.TemperatureDial;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.world.HeatHolder;
import com.rogueion.emberworks.world.HeatNode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class HeatVentBlockEntity extends BlockEntity implements HeatHolder {
    /** Twice what one Firebox makes. */
    private static final double HEAT_PER_TICK = 80;
    /** Stays open this long after it last had work, so it doesn't flap open and shut. */
    private static final int LINGER = 10;

    private final HeatNode heat = HeatNode.device(this);
    /** The most a Copper Lining can take. */
    private int limit = 1500;
    private int open;

    public HeatVentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HEAT_VENT_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HeatVentBlockEntity vent) {
        HeatNetwork network = vent.heat.network();
        boolean venting = network != null && network.coolTo(vent.limit, HEAT_PER_TICK) > 0;
        vent.open = venting ? LINGER : Math.max(0, vent.open - 1);
        boolean lit = vent.open > 0;
        if (state.getValue(HeatVentBlock.LIT) != lit) level.setBlock(pos, state.setValue(HeatVentBlock.LIT, lit), Block.UPDATE_ALL);
    }

    void turnDial(boolean up, TemperatureUnit unit) {
        setLimit(TemperatureDial.turn(limit, up, unit));
    }

    public int limit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = Math.clamp(limit, TemperatureDial.MIN, TemperatureDial.MAX);
        setChanged();
    }

    Component describe(TemperatureUnit unit) {
        return Component.translatable("message.emberworks.heat_vent", unit.format(limit), unit.format(heat.temperature()));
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
        limit = input.getIntOr("limit", limit);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        heat.save(output);
        output.putInt("limit", limit);
    }
}

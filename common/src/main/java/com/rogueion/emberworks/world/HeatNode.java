package com.rogueion.emberworks.world;

import com.rogueion.emberworks.heat.HeatNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A block's place on the heat network. It joins when the block loads, and remembers its temperature when it leaves. */
public final class HeatNode {
    private final BlockEntity owner;
    private final boolean conduit;
    private double temperature = HeatNetwork.AMBIENT;
    private HeatManager manager;
    private boolean cutOff;

    private HeatNode(BlockEntity owner, boolean conduit) {
        this.owner = owner;
        this.conduit = conduit;
    }

    public static HeatNode conduit(BlockEntity owner) {
        return new HeatNode(owner, true);
    }

    /** A Firebox or machine: it uses the network, but heat never passes through it. */
    public static HeatNode device(BlockEntity owner) {
        return new HeatNode(owner, false);
    }

    public void join() {
        if (manager != null || !(owner.getLevel() instanceof ServerLevel level)) return;
        manager = HeatManager.of(level);
        manager.add(owner.getBlockPos(), this, conduit, temperature);
        if (cutOff) manager.cutOff(owner.getBlockPos());
    }

    /** Leaves the network and cools down, but stays in the world. For machines with a cracked lining. */
    public void setCutOff(boolean cutOff) {
        if (this.cutOff == cutOff) return;
        this.cutOff = cutOff;
        if (manager == null) return;
        if (cutOff) manager.cutOff(owner.getBlockPos());
        else manager.reconnect(owner.getBlockPos());
    }

    public void leave() {
        if (manager == null) return;
        temperature = temperature();
        manager.remove(owner.getBlockPos(), this);
        manager = null;
    }

    public double temperature() {
        return manager == null ? temperature : manager.temperatureAt(owner.getBlockPos());
    }

    /** Null while nothing is connected. */
    public HeatNetwork network() {
        return manager == null ? null : manager.networkAt(owner.getBlockPos());
    }

    public void load(ValueInput input) {
        temperature = input.getDoubleOr("temperature", HeatNetwork.AMBIENT);
    }

    public void save(ValueOutput output) {
        output.putDouble("temperature", temperature());
    }
}

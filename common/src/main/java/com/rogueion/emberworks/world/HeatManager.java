package com.rogueion.emberworks.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.heat.HeatBand;
import com.rogueion.emberworks.heat.HeatGrid;
import com.rogueion.emberworks.heat.HeatNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Runs the heat of one dimension: ticks its networks, updates their glow and gets their temperatures saved. */
public final class HeatManager {
    /** A long line lights up in a quick ripple instead of all at once, which spreads out the light updates. */
    private static final int GLOW_UPDATES_PER_TICK = 32;
    private static final int SAVE_INTERVAL = 100;

    private static final Map<ServerLevel, HeatManager> LEVELS = new IdentityHashMap<>();
    private static final Direction[] SIDES = Direction.values();

    private final ServerLevel level;
    private final HeatGrid grid;
    private final Map<Long, HeatNode> nodes = new HashMap<>();
    private final Set<Long> leaving = new HashSet<>();
    private final Set<Long> glowQueue = new LinkedHashSet<>();
    private final Map<HeatNetwork, Double> savedAt = new WeakHashMap<>();
    private int ticks;

    private HeatManager(ServerLevel level) {
        this.level = level;
        this.grid = new HeatGrid(HeatManager::neighbors, network -> {
            glowQueue.addAll(network.conduits());
            glowQueue.addAll(network.devices());
        });
    }

    public static HeatManager of(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, HeatManager::new);
    }

    /** Call once at the end of every server tick. */
    public static void tickAll(MinecraftServer server) {
        if (!server.tickRateManager().runsNormally()) return;
        for (HeatManager manager : LEVELS.values()) manager.tick();
    }

    /** Don't carry heat over into another world. */
    public static void clear() {
        LEVELS.clear();
    }

    public HeatNetwork networkAt(BlockPos pos) {
        return grid.networkAt(pos.asLong());
    }

    public double temperatureAt(BlockPos pos) {
        return grid.temperatureAt(pos.asLong());
    }

    void add(BlockPos pos, HeatNode node, boolean conduit, double temperature) {
        long key = pos.asLong();
        // The game adds a replacement block entity before it removes the old one, so the old one goes first here.
        if (nodes.put(key, node) != null) leaving.add(key);
        removeLeaving();

        if (conduit) grid.addConduit(key, temperature);
        else grid.addDevice(key, temperature);
        glowAround(key);
    }

    /** Broken blocks and unloading chunks wait a moment, so a whole chunk leaves its networks in one go. */
    void remove(BlockPos pos, HeatNode node) {
        if (!nodes.remove(pos.asLong(), node)) return;
        leaving.add(pos.asLong());
        glowAround(pos.asLong());
    }

    /** Takes a cracked machine off its network until {@link #reconnect}. */
    void cutOff(BlockPos pos) {
        removeLeaving();
        grid.cutOff(pos.asLong());
        glowQueue.add(pos.asLong());
    }

    void reconnect(BlockPos pos) {
        removeLeaving();
        grid.addDevice(pos.asLong(), grid.temperatureAt(pos.asLong()));
        glowQueue.add(pos.asLong());
    }

    /** A machine beside a conduit that came or went may have changed networks too. */
    private void glowAround(long key) {
        glowQueue.add(key);
        for (long side : neighbors(key)) glowQueue.add(side);
    }

    private void removeLeaving() {
        if (leaving.isEmpty()) return;
        grid.removeAll(leaving);
        leaving.clear();
    }

    private void tick() {
        removeLeaving();
        grid.tick();
        updateGlow();
        if (++ticks % SAVE_INTERVAL == 0) markForSaving();
    }

    private void updateGlow() {
        Iterator<Long> queue = glowQueue.iterator();
        for (int i = 0; i < GLOW_UPDATES_PER_TICK && queue.hasNext(); ) {
            long key = queue.next();
            queue.remove();
            BlockPos pos = BlockPos.of(key);
            if (!nodes.containsKey(key) || !level.isLoaded(pos)) continue;

            BlockState state = level.getBlockState(pos);
            HeatNetwork network = grid.networkAt(key);
            int glow = (network == null ? HeatBand.COLD : network.band()).ordinal();
            if (!state.hasProperty(HeatBlock.GLOW) || state.getValue(HeatBlock.GLOW) == glow) continue;
            level.setBlock(pos, state.setValue(HeatBlock.GLOW, glow), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            i++;
        }
    }

    /** The game only saves chunks that changed, and a temperature isn't a block change, so point them out. */
    private void markForSaving() {
        for (HeatNetwork network : grid.networks()) {
            double temperature = network.temperature();
            if (Math.abs(savedAt.getOrDefault(network, HeatNetwork.AMBIENT) - temperature) < 1) continue;
            savedAt.put(network, temperature);

            Set<Long> chunks = new HashSet<>();
            for (Set<Long> members : List.of(network.conduits(), network.devices())) {
                for (long key : members) {
                    BlockPos pos = BlockPos.of(key);
                    if (chunks.add((long) (pos.getX() >> 4) << 32 | (pos.getZ() >> 4) & 0xFFFFFFFFL)) level.blockEntityChanged(pos);
                }
            }
        }
    }

    private static long[] neighbors(long pos) {
        long[] sides = new long[SIDES.length];
        for (int i = 0; i < sides.length; i++) sides[i] = BlockPos.offset(pos, SIDES[i]);
        return sides;
    }
}

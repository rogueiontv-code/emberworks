package com.rogueion.emberworks.deposit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
public final class SiteCheck {
    public static BlockPos best;
    public static final java.util.List<BlockPos> all = new java.util.ArrayList<>();
    public static void run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int sites = 0, cores = 0;
        for (int x = -2; x < 2; x++) for (int z = -2; z < 2; z++) {
            long t = System.nanoTime();
            BlockPos site = DepositSites.find(level, x, z);
            t = (System.nanoTime() - t) / 1000;
            if (site == null) { System.out.println("@@SITE " + x + "," + z + " none " + t + "us"); continue; }
            sites++;
            level.getChunk(site.getX() >> 4, site.getZ() >> 4);
            BlockPos core = null;
            for (int y = level.getMinY(); y < level.getMaxY(); y++) if (level.getBlockState(site.atY(y)).getBlock() instanceof DepositCoreBlock) core = site.atY(y);
            boolean be = core != null && level.getBlockEntity(core) instanceof DepositCoreBlockEntity;
            if (core != null) { cores++; all.add(core); if (best == null) best = core; }
            System.out.println("@@SITE " + x + "," + z + " " + site + " core " + core + " entity " + be + " " + t + "us " + level.getBiome(site.atY(80)).getRegisteredName());
        }
        System.out.println("@@SITES " + sites + " cores " + cores);
    }
}

package com.rogueion.emberworks.deposit;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/** Decides where rich deposits are, from the world seed alone. There is one in every 512 x 512 blocks. */
public final class DepositSites {
    private static final int REGION_CHUNKS = 32;
    private static final int MARGIN = 3;
    /** If the first spot is under water, try a few more before giving up on the region. */
    private static final int TRIES = 6;

    private DepositSites() {}

    public static int regionOf(int blockCoordinate) {
        return Math.floorDiv(blockCoordinate >> 4, REGION_CHUNKS);
    }

    /** One of the spots a region could use, in the middle of its chunk, at y = 0. */
    static BlockPos spot(long seed, int regionX, int regionZ, int attempt) {
        RandomSource random = RandomSource.create(seed + regionX * 341873128712L + regionZ * 132897987541L + 5_120_417L + attempt * 9_176_263L);
        int chunkX = regionX * REGION_CHUNKS + MARGIN + random.nextInt(REGION_CHUNKS - 2 * MARGIN);
        int chunkZ = regionZ * REGION_CHUNKS + MARGIN + random.nextInt(REGION_CHUNKS - 2 * MARGIN);
        return new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
    }

    /** The deposit's spot if it is in the same chunk as this position, or null. */
    public static BlockPos inChunk(ServerLevel level, BlockPos pos) {
        int regionX = regionOf(pos.getX());
        int regionZ = regionOf(pos.getZ());
        for (int attempt = 0; attempt < TRIES; attempt++) {
            BlockPos spot = spot(level.getSeed(), regionX, regionZ, attempt);
            if (spot.getX() >> 4 != pos.getX() >> 4 || spot.getZ() >> 4 != pos.getZ() >> 4) continue;
            // Checking the ground is slow, so only do it for the few chunks that could have a deposit.
            return spot.equals(find(level, regionX, regionZ)) ? spot : null;
        }
        return null;
    }

    /** The first dry spot in a region, or null if every one is under water. */
    public static BlockPos find(ServerLevel level, int regionX, int regionZ) {
        for (int attempt = 0; attempt < TRIES; attempt++) {
            BlockPos spot = spot(level.getSeed(), regionX, regionZ, attempt);
            if (isDryLand(level, spot)) return spot;
        }
        return null;
    }

    private static boolean isDryLand(ServerLevel level, BlockPos spot) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        return generator.getFirstFreeHeight(spot.getX(), spot.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, random)
                == generator.getFirstFreeHeight(spot.getX(), spot.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
    }
}

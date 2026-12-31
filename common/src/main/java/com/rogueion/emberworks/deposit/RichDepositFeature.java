package com.rogueion.emberworks.deposit;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * An outcrop of ore-stained rock with its peak right above the core, a seam leading straight down from it, and the
 * core at the bottom in a ball of real ore.
 *
 * @param natural only at the seed's own deposit sites. Without it, /place puts one anywhere.
 * @param ore     which ore, or empty for a random one
 */
public record RichDepositFeature(boolean natural, Optional<Ore> ore) implements Feature {
    public static final MapCodec<RichDepositFeature> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("natural", false).forGetter(RichDepositFeature::natural),
            Ore.CODEC.optionalFieldOf("ore").forGetter(RichDepositFeature::ore)
    ).apply(instance, RichDepositFeature::new));

    /** The natural ground a deposit can grow through. */
    public static final TagKey<Block> REPLACES = TagKey.create(Registries.BLOCK, Emberworks.id("deposit_replaces"));

    private static final int PATCH_RADIUS = 7;
    private static final int PEAK = 4;
    private static final int BALL_RADIUS = 4;
    private static final int MIN_DEPTH = 10;
    private static final int MAX_DEPTH = 14;

    @Override
    public MapCodec<RichDepositFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (natural) {
            origin = DepositSites.inChunk(level.getLevel(), origin);
            if (origin == null) return false;
            origin = surface(level, origin);
        }

        Ore kind = ore.orElseGet(() -> Ore.pick(random));
        BlockPos core = origin.below(MIN_DEPTH + random.nextInt(MAX_DEPTH - MIN_DEPTH + 1));
        if (core.getY() - BALL_RADIUS <= level.getMinY() + 5) return false;

        BlockState rock = ModBlocks.STAINED_ROCK.get(kind).defaultBlockState();
        patch(level, random, origin, rock);
        seam(level, random, origin, core, rock);
        ball(level, random, core, kind, rock);
        level.setBlock(core, ModBlocks.DEPOSIT_CORES.get(kind).defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    /** Follows the ground, so it sits right on hills too. The peak marks the middle, where a quarry should go. */
    private static void patch(WorldGenLevel level, RandomSource random, BlockPos origin, BlockState rock) {
        for (int dx = -PATCH_RADIUS; dx <= PATCH_RADIUS; dx++) {
            for (int dz = -PATCH_RADIUS; dz <= PATCH_RADIUS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                double edge = distance / PATCH_RADIUS;
                if (edge > 1.05 || random.nextDouble() < edge * edge * 0.75) continue;
                BlockPos ground = surface(level, origin.offset(dx, 0, dz)).below();
                if (Math.abs(ground.getY() - origin.getY()) > 6) continue;
                if (!replace(level, ground, rock)) continue;
                if (random.nextBoolean()) replace(level, ground.below(), rock);

                int height = distance < 0.5 ? PEAK : (int) (PEAK - distance * 0.9 + random.nextDouble() * 1.2);
                if (height <= 0 && random.nextInt(14) == 0) height = 1;
                for (int up = 1; up <= Math.max(height, 1); up++) {
                    BlockPos above = ground.above(up);
                    BlockState old = level.getBlockState(above);
                    // Grass and flowers make way. Tree trunks don't.
                    if (!old.isAir() && !old.canBeReplaced() && !old.is(BlockTags.LEAVES) && !old.getCollisionShape(level, above).isEmpty()) break;
                    if (!old.getFluidState().isEmpty()) break;
                    if (up <= height) level.setBlock(above, rock, Block.UPDATE_CLIENTS);
                    else if (!old.isAir()) level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void seam(WorldGenLevel level, RandomSource random, BlockPos origin, BlockPos core, BlockState rock) {
        for (BlockPos pos = origin.below(); pos.getY() > core.getY(); pos = pos.below()) {
            replace(level, pos, rock);
            for (int side = 0; side < 4; side++) {
                if (random.nextInt(3) == 0) replace(level, pos.offset(side == 0 ? 1 : side == 1 ? -1 : 0, 0, side == 2 ? 1 : side == 3 ? -1 : 0), rock);
            }
        }
    }

    private static void ball(WorldGenLevel level, RandomSource random, BlockPos core, Ore kind, BlockState rock) {
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-BALL_RADIUS, -BALL_RADIUS, -BALL_RADIUS), core.offset(BALL_RADIUS, BALL_RADIUS, BALL_RADIUS))) {
            double distance = Math.sqrt(pos.distSqr(core)) / BALL_RADIUS;
            if (distance > 1 || random.nextDouble() < distance * distance * 0.5) continue;
            boolean ore = random.nextDouble() < 0.45 - distance * 0.25;
            replace(level, pos.immutable(), ore ? kind.block(pos.getY()).defaultBlockState() : rock);
        }
    }

    /** The first open block above the ground. */
    private static BlockPos surface(WorldGenLevel level, BlockPos pos) {
        return new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ()), pos.getZ());
    }

    /** Only swaps natural ground, never air, water, or anything somebody built. */
    private static boolean replace(WorldGenLevel level, BlockPos pos, BlockState state) {
        return level.getBlockState(pos).is(REPLACES) && level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}

package com.rogueion.emberworks.registry;

import java.util.Set;

import com.rogueion.emberworks.block.ConduitBlock;
import com.rogueion.emberworks.block.ConduitBlockEntity;
import com.rogueion.emberworks.block.FireboxBlock;
import com.rogueion.emberworks.block.FireboxBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Filled in while the game starts, when its registries are open. */
public final class ModBlocks {
    public static Block COPPER_CONDUIT;
    public static Block FIREBOX;

    public static BlockEntityType<ConduitBlockEntity> CONDUIT_ENTITY;
    public static BlockEntityType<FireboxBlockEntity> FIREBOX_ENTITY;

    private ModBlocks() {}

    public static void register(Registrar<Block> registrar) {
        COPPER_CONDUIT = registrar.add("copper_conduit", key -> new ConduitBlock(BlockBehaviour.Properties.of()
                .setId(key)
                .mapColor(MapColor.COLOR_ORANGE)
                .strength(2, 6)
                .requiresCorrectToolForDrops()
                .sound(BlockSoundSets.COPPER)
                .noOcclusion()
                .lightLevel(ConduitBlock::light)));

        FIREBOX = registrar.add("firebox", key -> new FireboxBlock(BlockBehaviour.Properties.of()
                .setId(key)
                .mapColor(MapColor.COLOR_GRAY)
                .strength(3.5F, 6)
                .requiresCorrectToolForDrops()
                .sound(BlockSoundSets.NETHERITE_BLOCK)
                .noOcclusion()
                .lightLevel(state -> state.getValue(FireboxBlock.LIT) ? 13 : 0)));
    }

    public static void registerEntities(Registrar<BlockEntityType<?>> registrar) {
        CONDUIT_ENTITY = registrar.add("copper_conduit", key -> new BlockEntityType<>(ConduitBlockEntity::new, Set.of(COPPER_CONDUIT)));
        FIREBOX_ENTITY = registrar.add("firebox", key -> new BlockEntityType<>(FireboxBlockEntity::new, Set.of(FIREBOX)));
    }
}

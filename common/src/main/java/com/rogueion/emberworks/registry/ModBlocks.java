package com.rogueion.emberworks.registry;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import com.rogueion.emberworks.block.ConduitBlock;
import com.rogueion.emberworks.block.ConduitBlockEntity;
import com.rogueion.emberworks.block.FireboxBlock;
import com.rogueion.emberworks.block.FireboxBlockEntity;
import com.rogueion.emberworks.block.HeatVentBlock;
import com.rogueion.emberworks.block.HeatVentBlockEntity;
import com.rogueion.emberworks.machine.MachineBlock;
import com.rogueion.emberworks.machine.MachineBlockEntity;
import com.rogueion.emberworks.machine.MachineKind;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Filled in while the game starts, when its registries are open. */
public final class ModBlocks {
    public static Block COPPER_CONDUIT;
    public static Block FIREBOX;
    public static Block HEAT_VENT;
    /** The Crusher, Smelter and Press. */
    public static final Map<MachineKind, Block> MACHINES = new EnumMap<>(MachineKind.class);

    public static BlockEntityType<ConduitBlockEntity> CONDUIT_ENTITY;
    public static BlockEntityType<FireboxBlockEntity> FIREBOX_ENTITY;
    public static BlockEntityType<HeatVentBlockEntity> HEAT_VENT_ENTITY;
    public static BlockEntityType<MachineBlockEntity> MACHINE_ENTITY;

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

        FIREBOX = registrar.add("firebox", key -> new FireboxBlock(casing(key)
                .lightLevel(state -> state.getValue(FireboxBlock.LIT) ? 13 : 0)));
        HEAT_VENT = registrar.add("heat_vent", key -> new HeatVentBlock(casing(key)
                .lightLevel(state -> state.getValue(HeatVentBlock.LIT) ? 8 : 0)));
        for (MachineKind kind : MachineKind.values()) {
            MACHINES.put(kind, registrar.add(kind.id(), key -> new MachineBlock(kind, casing(key))));
        }
    }

    /** The heavy iron casing every machine is built in. */
    private static BlockBehaviour.Properties casing(ResourceKey<Block> key) {
        return BlockBehaviour.Properties.of()
                .setId(key)
                .mapColor(MapColor.COLOR_GRAY)
                .strength(3.5F, 6)
                .requiresCorrectToolForDrops()
                .sound(BlockSoundSets.NETHERITE_BLOCK)
                .noOcclusion();
    }

    public static void registerEntities(Registrar<BlockEntityType<?>> registrar) {
        CONDUIT_ENTITY = registrar.add("copper_conduit", key -> new BlockEntityType<>(ConduitBlockEntity::new, Set.of(COPPER_CONDUIT)));
        FIREBOX_ENTITY = registrar.add("firebox", key -> new BlockEntityType<>(FireboxBlockEntity::new, Set.of(FIREBOX)));
        HEAT_VENT_ENTITY = registrar.add("heat_vent", key -> new BlockEntityType<>(HeatVentBlockEntity::new, Set.of(HEAT_VENT)));
        MACHINE_ENTITY = registrar.add("machine", key -> new BlockEntityType<>(MachineBlockEntity::new, Set.copyOf(MACHINES.values())));
    }
}

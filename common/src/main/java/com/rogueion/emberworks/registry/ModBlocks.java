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
import com.rogueion.emberworks.deposit.DepositCoreBlock;
import com.rogueion.emberworks.deposit.DepositCoreBlockEntity;
import com.rogueion.emberworks.deposit.Ore;
import com.rogueion.emberworks.machine.MachineBlock;
import com.rogueion.emberworks.machine.MachineBlockEntity;
import com.rogueion.emberworks.machine.MachineKind;
import com.rogueion.emberworks.quarry.QuarryBlock;
import com.rogueion.emberworks.quarry.QuarryBlockEntity;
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

    public static Block SMALL_QUARRY;

    public static final Map<Ore, Block> STAINED_ROCK = new EnumMap<>(Ore.class);
    public static final Map<Ore, Block> DEPOSIT_CORES = new EnumMap<>(Ore.class);

    public static BlockEntityType<ConduitBlockEntity> CONDUIT_ENTITY;
    public static BlockEntityType<FireboxBlockEntity> FIREBOX_ENTITY;
    public static BlockEntityType<HeatVentBlockEntity> HEAT_VENT_ENTITY;
    public static BlockEntityType<MachineBlockEntity> MACHINE_ENTITY;
    public static BlockEntityType<QuarryBlockEntity> QUARRY_ENTITY;
    public static BlockEntityType<DepositCoreBlockEntity> DEPOSIT_CORE_ENTITY;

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
        SMALL_QUARRY = registrar.add("small_quarry", key -> new QuarryBlock(casing(key)));

        for (Ore ore : Ore.values()) {
            STAINED_ROCK.put(ore, registrar.add(ore.getSerializedName() + "_stained_rock", key -> new Block(BlockBehaviour.Properties.of()
                    .setId(key)
                    .mapColor(MapColor.STONE)
                    .strength(1.5F, 6)
                    .requiresCorrectToolForDrops())));
            // As hard as bedrock, so nobody can lose one by accident.
            DEPOSIT_CORES.put(ore, registrar.add(ore.getSerializedName() + "_deposit_core", key -> new DepositCoreBlock(ore, BlockBehaviour.Properties.of()
                    .setId(key)
                    .mapColor(MapColor.STONE)
                    .strength(-1, 3_600_000)
                    .noLootTable()
                    .lightLevel(state -> 9))));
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
        QUARRY_ENTITY = registrar.add("small_quarry", key -> new BlockEntityType<>(QuarryBlockEntity::new, Set.of(SMALL_QUARRY)));
        DEPOSIT_CORE_ENTITY = registrar.add("deposit_core", key -> new BlockEntityType<>(DepositCoreBlockEntity::new, Set.copyOf(DEPOSIT_CORES.values())));
    }
}

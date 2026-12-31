package com.rogueion.emberworks.registry;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.rogueion.emberworks.deposit.Ore;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.item.HandDrillItem;
import com.rogueion.emberworks.item.ThermometerItem;
import com.rogueion.emberworks.machine.LiningItem;
import com.rogueion.emberworks.machine.MachineBlockItem;
import com.rogueion.emberworks.machine.MachineKind;
import com.rogueion.emberworks.platform.Platform;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;

public final class ModItems {
    public static Item COPPER_CONDUIT;
    public static Item FIREBOX;
    public static Item THERMOMETER;
    public static Item HAND_DRILL;
    public static Item HEAT_VENT;
    public static final Map<MachineKind, Item> MACHINES = new EnumMap<>(MachineKind.class);

    public static Item SMALL_QUARRY;
    public static final Map<Ore, Item> STAINED_ROCK = new EnumMap<>(Ore.class);
    public static final Map<Ore, Item> DEPOSIT_CORES = new EnumMap<>(Ore.class);

    public static final Map<Lining, Item> LININGS = new EnumMap<>(Lining.class);
    public static final Map<Lining, Item> CRACKED_LININGS = new EnumMap<>(Lining.class);
    /** By metal: "copper", "iron" and "gold". */
    public static final Map<String, Item> CRUSHED_ORES = new LinkedHashMap<>();
    public static final Map<String, Item> PLATES = new LinkedHashMap<>();

    private ModItems() {}

    public static void register(Registrar<Item> registrar) {
        COPPER_CONDUIT = block(registrar, "copper_conduit", ModBlocks.COPPER_CONDUIT);
        FIREBOX = block(registrar, "firebox", ModBlocks.FIREBOX);
        THERMOMETER = registrar.add("thermometer", key -> new ThermometerItem(new Item.Properties().setId(key).stacksTo(1)));
        HAND_DRILL = registrar.add("hand_drill", key -> new HandDrillItem(new Item.Properties()
                .setId(key)
                .pickaxe(ToolMaterial.IRON, 1, -2.8F)
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)));

        HEAT_VENT = block(registrar, "heat_vent", ModBlocks.HEAT_VENT);
        for (MachineKind kind : MachineKind.values()) {
            MACHINES.put(kind, registrar.add(kind.id(), key -> new MachineBlockItem(ModBlocks.MACHINES.get(kind),
                    new Item.Properties().setId(key).useBlockDescriptionPrefix())));
        }
        SMALL_QUARRY = registrar.add("small_quarry", key -> new MachineBlockItem(ModBlocks.SMALL_QUARRY,
                new Item.Properties().setId(key).useBlockDescriptionPrefix()));
        for (Ore ore : Ore.values()) {
            STAINED_ROCK.put(ore, block(registrar, ore.getSerializedName() + "_stained_rock", ModBlocks.STAINED_ROCK.get(ore)));
            DEPOSIT_CORES.put(ore, block(registrar, ore.getSerializedName() + "_deposit_core", ModBlocks.DEPOSIT_CORES.get(ore)));
        }
        for (Lining lining : Lining.values()) {
            LININGS.put(lining, registrar.add(lining.id() + "_lining", key -> new LiningItem(lining, new Item.Properties().setId(key))));
            CRACKED_LININGS.put(lining, simple(registrar, "cracked_" + lining.id() + "_lining"));
        }
        for (String metal : List.of("copper", "iron", "gold")) {
            CRUSHED_ORES.put(metal, simple(registrar, "crushed_" + metal));
            PLATES.put(metal, simple(registrar, metal + "_plate"));
        }
    }

    public static void registerTab(Registrar<CreativeModeTab> registrar) {
        registrar.add("main", key -> Platform.INSTANCE.creativeTab(
                Component.translatable("itemGroup.emberworks.main"),
                () -> new ItemStack(FIREBOX),
                ModItems::tabItems));
    }

    /** In the order players will want them. */
    private static List<ItemStack> tabItems() {
        List<ItemStack> items = new ArrayList<>();
        for (Item item : List.of(FIREBOX, COPPER_CONDUIT, HEAT_VENT)) items.add(new ItemStack(item));
        for (Item item : MACHINES.values()) items.add(new ItemStack(item));
        items.add(new ItemStack(SMALL_QUARRY));
        items.add(new ItemStack(THERMOMETER));
        items.add(HandDrillItem.setCharge(new ItemStack(HAND_DRILL), HandDrillItem.FULL_CHARGE));
        items.add(new ItemStack(HAND_DRILL));
        for (Map<?, Item> group : List.of(LININGS, CRACKED_LININGS, CRUSHED_ORES, PLATES, STAINED_ROCK, DEPOSIT_CORES)) {
            for (Item item : group.values()) items.add(new ItemStack(item));
        }
        return items;
    }

    private static Item block(Registrar<Item> registrar, String name, Block block) {
        return registrar.add(name, key -> new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }

    private static Item simple(Registrar<Item> registrar, String name) {
        return registrar.add(name, key -> new Item(new Item.Properties().setId(key)));
    }
}

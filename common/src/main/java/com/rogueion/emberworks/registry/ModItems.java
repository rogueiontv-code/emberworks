package com.rogueion.emberworks.registry;

import com.rogueion.emberworks.item.HandDrillItem;
import com.rogueion.emberworks.item.ThermometerItem;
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

    private ModItems() {}

    public static void register(Registrar<Item> registrar) {
        COPPER_CONDUIT = block(registrar, "copper_conduit", ModBlocks.COPPER_CONDUIT);
        FIREBOX = block(registrar, "firebox", ModBlocks.FIREBOX);
        THERMOMETER = registrar.add("thermometer", key -> new ThermometerItem(new Item.Properties().setId(key).stacksTo(1)));
        HAND_DRILL = registrar.add("hand_drill", key -> new HandDrillItem(new Item.Properties()
                .setId(key)
                .pickaxe(ToolMaterial.IRON, 1, -2.8F)
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)));
    }

    public static void registerTab(Registrar<CreativeModeTab> registrar) {
        registrar.add("main", key -> Platform.INSTANCE.creativeTab()
                .title(Component.translatable("itemGroup.emberworks.main"))
                .icon(() -> new ItemStack(FIREBOX))
                .displayItems((parameters, output) -> {
                    output.accept(FIREBOX);
                    output.accept(COPPER_CONDUIT);
                    output.accept(THERMOMETER);
                    output.accept(HandDrillItem.setCharge(new ItemStack(HAND_DRILL), HandDrillItem.FULL_CHARGE));
                    output.accept(HAND_DRILL);
                })
                .build());
    }

    private static Item block(Registrar<Item> registrar, String name, Block block) {
        return registrar.add(name, key -> new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }
}

package com.rogueion.emberworks.machine;

import java.util.function.Consumer;

import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** A machine keeps its lining when it is picked up, and shows it here. */
public class MachineBlockItem extends BlockItem {
    public MachineBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        InstalledLining lining = stack.getOrDefault(ModComponents.LINING, InstalledLining.NEW_COPPER);
        lines.accept(HeatMachineBlockEntity.describe(lining).withStyle(ChatFormatting.GRAY));
    }
}

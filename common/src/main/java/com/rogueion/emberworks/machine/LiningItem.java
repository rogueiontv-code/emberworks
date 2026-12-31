package com.rogueion.emberworks.machine;

import java.util.function.Consumer;

import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.heat.Lining;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Protects a machine from its own heat. Its durability is its condition, so a used one keeps its wear when swapped. */
public class LiningItem extends Item {
    private final Lining type;

    public LiningItem(Lining type, Properties properties) {
        super(properties.durability(type.condition()));
        this.type = type;
    }

    public static InstalledLining installed(ItemStack stack) {
        return stack.getItem() instanceof LiningItem item
                ? new InstalledLining(item.type, stack.getMaxDamage() - stack.getDamageValue()) : null;
    }

    /** The item for a lining taken out of a machine. */
    public static ItemStack toStack(InstalledLining lining) {
        if (lining.cracked()) return new ItemStack(ModItems.CRACKED_LININGS.get(lining.type()));
        ItemStack stack = new ItemStack(ModItems.LININGS.get(lining.type()));
        stack.setDamageValue(Math.min(stack.getMaxDamage() - 1, (int) Math.ceil(lining.type().condition() - lining.condition())));
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.emberworks.lining.limit",
                TemperatureUnit.FAHRENHEIT.format(type.limit()), TemperatureUnit.CELSIUS.format(type.limit())).withStyle(ChatFormatting.GOLD));
        lines.accept(Component.translatable("tooltip.emberworks.lining.how").withStyle(ChatFormatting.GRAY));
    }
}

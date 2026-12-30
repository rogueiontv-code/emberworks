package com.rogueion.emberworks.block;

import java.util.Locale;

import com.rogueion.emberworks.Emberworks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What a Firebox burns, and how hot each kind can get. Modpacks can add to the item tags. */
public enum Fuel {
    WOOD(900),
    COAL(1500),
    COAL_BLOCK(1800);

    private final int topTemperature;
    private final TagKey<Item> tag;

    Fuel(int topTemperature) {
        this.topTemperature = topTemperature;
        this.tag = TagKey.create(Registries.ITEM, Emberworks.id("fuel/" + name().toLowerCase(Locale.ROOT)));
    }

    /** The highest °F this item can reach, or 0 if a Firebox can't burn it. */
    public static int topTemperature(ItemStack stack) {
        if (!stack.has(DataComponents.COOKING_FUEL)) return 0;
        int top = 0;
        for (Fuel fuel : values()) {
            if (stack.is(fuel.tag)) top = fuel.topTemperature;
        }
        return top;
    }

    public static boolean isFuel(ItemStack stack) {
        return topTemperature(stack) > 0;
    }
}

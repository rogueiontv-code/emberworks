package com.rogueion.emberworks.deposit;

import java.util.Locale;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** What a rich deposit can hold, and how common each kind is. */
public enum Ore implements StringRepresentable {
    IRON(45, () -> Items.RAW_IRON, () -> Blocks.IRON_ORE, () -> Blocks.DEEPSLATE_IRON_ORE),
    COPPER(35, () -> Items.RAW_COPPER, () -> Blocks.COPPER_ORE, () -> Blocks.DEEPSLATE_COPPER_ORE),
    GOLD(20, () -> Items.RAW_GOLD, () -> Blocks.GOLD_ORE, () -> Blocks.DEEPSLATE_GOLD_ORE);

    public static final Codec<Ore> CODEC = StringRepresentable.fromEnum(Ore::values);

    private final int weight;
    private final Supplier<Item> raw;
    private final Supplier<Block> ore;
    private final Supplier<Block> deepOre;

    Ore(int weight, Supplier<Item> raw, Supplier<Block> ore, Supplier<Block> deepOre) {
        this.weight = weight;
        this.raw = raw;
        this.ore = ore;
        this.deepOre = deepOre;
    }

    public static Ore pick(RandomSource random) {
        int roll = random.nextInt(100);
        for (Ore ore : values()) {
            roll -= ore.weight;
            if (roll < 0) return ore;
        }
        return IRON;
    }

    public Item raw() {
        return raw.get();
    }

    /** The ordinary ore block for this height. */
    public Block block(int y) {
        return y < 0 ? deepOre.get() : ore.get();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}

package com.rogueion.emberworks.machine;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.rogueion.emberworks.registry.ModRecipes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * One job for a machine: up to two ingredients in, one item out, within a range of temperatures.
 * Times are in ticks at Warm speed, and temperatures are in °F.
 */
public record ProcessingRecipe(MachineKind kind, List<Input> ingredients, ItemStackTemplate result, int time,
                               int minTemperature, int maxTemperature) implements Recipe<ProcessingRecipe.Slots> {
    private static final int NO_LIMIT = 100_000;

    /** An ingredient and how many of it one operation uses. */
    public record Input(Ingredient ingredient, int count) {
        static final Codec<Input> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Ingredient.CODEC.fieldOf("ingredient").forGetter(Input::ingredient),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Input::count)
        ).apply(instance, Input::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Input> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, Input::ingredient,
                ByteBufCodecs.VAR_INT, Input::count,
                Input::new);

        public boolean matches(ItemStack stack) {
            return stack.getCount() >= count && ingredient.test(stack);
        }
    }

    /** The two input slots of a machine. */
    public record Slots(ItemStack first, ItemStack second) implements RecipeInput {
        @Override
        public ItemStack getItem(int slot) {
            return slot == 0 ? first : second;
        }

        @Override
        public int size() {
            return 2;
        }
    }

    public static RecipeSerializer<ProcessingRecipe> serializer(MachineKind kind) {
        MapCodec<ProcessingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Input.CODEC.listOf(1, 2).fieldOf("ingredients").forGetter(ProcessingRecipe::ingredients),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(ProcessingRecipe::result),
                ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(ProcessingRecipe::time),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("min_temperature").forGetter(ProcessingRecipe::minTemperature),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("max_temperature", NO_LIMIT).forGetter(ProcessingRecipe::maxTemperature)
        ).apply(instance, (inputs, result, time, min, max) -> new ProcessingRecipe(kind, inputs, result, time, min, max)));
        StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec = StreamCodec.composite(
                Input.STREAM_CODEC.apply(ByteBufCodecs.list(2)), ProcessingRecipe::ingredients,
                ItemStackTemplate.STREAM_CODEC, ProcessingRecipe::result,
                ByteBufCodecs.VAR_INT, ProcessingRecipe::time,
                ByteBufCodecs.VAR_INT, ProcessingRecipe::minTemperature,
                ByteBufCodecs.VAR_INT, ProcessingRecipe::maxTemperature,
                (inputs, result, time, min, max) -> new ProcessingRecipe(kind, inputs, result, time, min, max));
        return new RecipeSerializer<>(codec, streamCodec);
    }

    /** Which ingredient the first slot holds, or -1 if the slots don't make this recipe. The order doesn't matter. */
    int firstIngredient(Slots slots) {
        if (ingredients.size() == 1) {
            if (slots.second().isEmpty() && ingredients.getFirst().matches(slots.first())) return 0;
            return -1;
        }
        if (ingredients.get(0).matches(slots.first()) && ingredients.get(1).matches(slots.second())) return 0;
        if (ingredients.get(1).matches(slots.first()) && ingredients.get(0).matches(slots.second())) return 1;
        return -1;
    }

    @Override
    public boolean matches(Slots slots, Level level) {
        return firstIngredient(slots) >= 0;
    }

    @Override
    public ItemStack assemble(Slots slots) {
        return result.create();
    }

    public boolean hasMaxTemperature() {
        return maxTemperature < NO_LIMIT;
    }

    @Override
    public RecipeSerializer<? extends Recipe<Slots>> getSerializer() {
        return ModRecipes.serializer(kind);
    }

    @Override
    public RecipeType<? extends Recipe<Slots>> getType() {
        return ModRecipes.type(kind);
    }

    // Not a crafting table recipe, so the recipe book leaves it alone.

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }
}

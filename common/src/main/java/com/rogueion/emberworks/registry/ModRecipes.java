package com.rogueion.emberworks.registry;

import java.util.EnumMap;
import java.util.Map;

import com.rogueion.emberworks.machine.MachineKind;
import com.rogueion.emberworks.machine.ProcessingRecipe;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** Each machine has its own recipe type, so modpacks can add recipes to it with a data file. */
public final class ModRecipes {
    private static final Map<MachineKind, RecipeType<ProcessingRecipe>> TYPES = new EnumMap<>(MachineKind.class);
    private static final Map<MachineKind, RecipeSerializer<ProcessingRecipe>> SERIALIZERS = new EnumMap<>(MachineKind.class);

    private ModRecipes() {}

    public static RecipeType<ProcessingRecipe> type(MachineKind kind) {
        return TYPES.get(kind);
    }

    public static RecipeSerializer<ProcessingRecipe> serializer(MachineKind kind) {
        return SERIALIZERS.get(kind);
    }

    public static void registerTypes(Registrar<RecipeType<?>> registrar) {
        for (MachineKind kind : MachineKind.values()) {
            TYPES.put(kind, registrar.add(kind.recipes(), key -> named(key)));
        }
    }

    public static void registerSerializers(Registrar<RecipeSerializer<?>> registrar) {
        for (MachineKind kind : MachineKind.values()) {
            SERIALIZERS.put(kind, registrar.add(kind.recipes(), key -> ProcessingRecipe.serializer(kind)));
        }
    }

    private static RecipeType<ProcessingRecipe> named(ResourceKey<RecipeType<?>> key) {
        return new RecipeType<>() {
            @Override
            public String toString() {
                return key.identifier().toString();
            }
        };
    }
}

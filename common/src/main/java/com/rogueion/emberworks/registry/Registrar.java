package com.rogueion.emberworks.registry;

import java.util.function.BiConsumer;
import java.util.function.Function;

import com.rogueion.emberworks.Emberworks;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/** Adds things to one of the game's registries. Fabric and NeoForge each pass in their own way of doing it. */
public record Registrar<T>(ResourceKey<? extends Registry<T>> registry, BiConsumer<ResourceKey<T>, T> sink) {
    public <V extends T> V add(String name, Function<ResourceKey<T>, V> factory) {
        ResourceKey<T> key = ResourceKey.create(registry, Emberworks.id(name));
        V value = factory.apply(key);
        sink.accept(key, value);
        return value;
    }
}

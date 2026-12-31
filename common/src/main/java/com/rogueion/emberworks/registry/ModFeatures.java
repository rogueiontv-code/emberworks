package com.rogueion.emberworks.registry;

import com.mojang.serialization.MapCodec;
import com.rogueion.emberworks.Emberworks;
import com.rogueion.emberworks.deposit.RichDepositFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** What Emberworks adds to newly explored land. NeoForge adds it to biomes with a data file instead of code. */
public final class ModFeatures {
    public static final ResourceKey<PlacedFeature> RICH_DEPOSIT = ResourceKey.create(Registries.PLACED_FEATURE, Emberworks.id("rich_deposit"));

    private ModFeatures() {}

    public static void register(Registrar<MapCodec<? extends Feature>> registrar) {
        registrar.add("rich_deposit", key -> RichDepositFeature.CODEC);
    }
}

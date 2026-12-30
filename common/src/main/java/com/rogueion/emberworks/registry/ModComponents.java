package com.rogueion.emberworks.registry;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;

public final class ModComponents {
    /** Heat stored in a powered tool, in HU. Missing means empty. */
    public static final DataComponentType<Integer> HEAT_CHARGE = new DataComponentType.Builder<Integer>()
            .persistent(ExtraCodecs.NON_NEGATIVE_INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
            .ignoreSwapAnimation()
            .build();

    private ModComponents() {}

    public static void register(Registrar<DataComponentType<?>> registrar) {
        registrar.add("heat_charge", key -> HEAT_CHARGE);
    }
}

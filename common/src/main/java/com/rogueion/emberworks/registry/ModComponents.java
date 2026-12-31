package com.rogueion.emberworks.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.heat.Lining;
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

    public static final Codec<InstalledLining> LINING_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.xmap(Lining::byId, Lining::id).fieldOf("type").forGetter(InstalledLining::type),
            Codec.DOUBLE.fieldOf("condition").forGetter(InstalledLining::condition)
    ).apply(instance, InstalledLining::new));

    /** The lining inside a machine that was picked up. Missing means a new Copper Lining. */
    public static final DataComponentType<InstalledLining> LINING = new DataComponentType.Builder<InstalledLining>()
            .persistent(LINING_CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodecTrusted(LINING_CODEC))
            .build();

    private ModComponents() {}

    public static void register(Registrar<DataComponentType<?>> registrar) {
        registrar.add("heat_charge", key -> HEAT_CHARGE);
        registrar.add("lining", key -> LINING);
    }
}

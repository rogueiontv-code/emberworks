package com.rogueion.emberworks.item;

import java.util.Locale;

import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.world.HeatHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Right-click a conduit or machine to read its temperature. */
public class ThermometerItem extends Item {
    public ThermometerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HeatHolder block)) return InteractionResult.PASS;

        if (!context.getLevel().isClientSide() && context.getPlayer() != null) {
            String temperature = TemperatureUnit.FAHRENHEIT.format(block.heat().temperature());
            HeatNetwork network = block.heat().network();
            context.getPlayer().sendOverlayMessage(network == null
                    ? Component.translatable("message.emberworks.thermometer.alone", temperature)
                    : Component.translatable("message.emberworks.thermometer", temperature,
                            Component.translatable("heat.emberworks." + network.band().name().toLowerCase(Locale.ROOT)),
                            network.conduits().size(), network.devices().size()));
            context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.COMPARATOR_CLICK, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        return InteractionResult.SUCCESS;
    }
}

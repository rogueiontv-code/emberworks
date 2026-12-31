package com.rogueion.emberworks.item;

import java.util.Locale;
import java.util.function.Consumer;

import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.machine.HeatMachineBlockEntity;
import com.rogueion.emberworks.world.HeatHolder;
import com.rogueion.emberworks.world.PlayerUnits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Right-click a conduit or machine to read it. Sneak and right-click the air to switch between °F and °C. */
public class ThermometerItem extends Item {
    public ThermometerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HeatHolder block)) return InteractionResult.PASS;

        if (!context.getLevel().isClientSide() && context.getPlayer() != null) {
            TemperatureUnit unit = PlayerUnits.of(context.getPlayer());
            context.getPlayer().sendOverlayMessage(block instanceof HeatMachineBlockEntity machine ? machine.describe(unit) : describe(block, unit));
            context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.COMPARATOR_CLICK, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        return InteractionResult.SUCCESS;
    }

    private static Component describe(HeatHolder block, TemperatureUnit unit) {
        String temperature = unit.format(block.heat().temperature());
        HeatNetwork network = block.heat().network();
        if (network == null) return Component.translatable("message.emberworks.thermometer.alone", temperature);
        return Component.translatable("message.emberworks.thermometer", temperature,
                Component.translatable("heat.emberworks." + network.band().name().toLowerCase(Locale.ROOT)),
                network.conduits().size(), network.devices().size());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            TemperatureUnit unit = PlayerUnits.toggle(player);
            player.sendOverlayMessage(Component.translatable("message.emberworks.units." + unit.name().toLowerCase(Locale.ROOT)));
            level.playSound(null, player.blockPosition(), SoundEvents.COMPARATOR_CLICK, SoundSource.PLAYERS, 0.4F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.emberworks.thermometer.units").withStyle(ChatFormatting.GRAY));
    }
}

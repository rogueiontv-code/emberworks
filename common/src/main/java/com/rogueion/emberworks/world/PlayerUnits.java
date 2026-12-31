package com.rogueion.emberworks.world;

import com.rogueion.emberworks.heat.TemperatureUnit;
import net.minecraft.world.entity.player.Player;

/** Remembers which players read temperatures in Celsius. It is saved with the player, so a server can have both. */
public final class PlayerUnits {
    private static final String CELSIUS = "emberworks.celsius";

    private PlayerUnits() {}

    public static TemperatureUnit of(Player player) {
        return player.entityTags().contains(CELSIUS) ? TemperatureUnit.CELSIUS : TemperatureUnit.FAHRENHEIT;
    }

    public static TemperatureUnit toggle(Player player) {
        if (!player.removeTag(CELSIUS)) player.addTag(CELSIUS);
        return of(player);
    }
}

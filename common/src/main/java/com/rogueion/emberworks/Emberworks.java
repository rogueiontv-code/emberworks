package com.rogueion.emberworks;

import com.rogueion.emberworks.platform.Platform;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Everything both loaders share. The Fabric and NeoForge parts only connect it to their own events. */
public final class Emberworks {
    public static final String MOD_ID = "emberworks";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private Emberworks() {}

    public static void init() {
        LOGGER.info("Lighting the fire on {}", Platform.INSTANCE.name());
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}

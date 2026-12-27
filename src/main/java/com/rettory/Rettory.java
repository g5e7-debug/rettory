package com.rettory;

import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Rettory — клиентский мод для Minecraft 1.20.1 (Forge 47+).
 * Подсвечивает сундуки сквозь стены (см. {@link com.rettory.client.ChestHighlightClient}).
 */
@Mod(Rettory.MOD_ID)
public class Rettory {
    public static final String MOD_ID = "rettory";
    private static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public Rettory() {
        LOGGER.info("Rettory loaded: chest highlight is active (press H to toggle).");
    }
}

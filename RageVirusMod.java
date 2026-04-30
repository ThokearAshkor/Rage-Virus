package com.ragevirus;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * ============================================================
 *  RageVirusMod.java - The Main Entry Point
 * ============================================================
 *
 * This is the first class NeoForge loads when your mod starts.
 * Think of it as the "front door" of the mod.
 *
 * The @Mod annotation tells NeoForge:
 *   "Hey, this class is a mod, and its ID is 'ragevirus'"
 *
 * The mod ID must exactly match the modId in neoforge.mods.toml.
 */
@Mod(RageVirusMod.MOD_ID)
public class RageVirusMod {

    /** The unique identifier for this mod. Used everywhere. */
    public static final String MOD_ID = "ragevirus";

    /**
     * Logger for printing messages to the console/log file.
     * Use LOGGER.info() for important messages, LOGGER.debug() for details.
     */
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The constructor is called by NeoForge when the mod is loading.
     *
     * @param modEventBus  The event bus used for registration (adding things to the game).
     *                     This is different from the game event bus used in InfectionEvents.
     */
    public RageVirusMod(IEventBus modEventBus) {

        // Register our custom data attachment type.
        // This allows us to store InfectionData on any entity in the game.
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);

        LOGGER.info("====================================================");
        LOGGER.info("  RAGE VIRUS MOD LOADED. The infection begins...");
        LOGGER.info("====================================================");
    }
}

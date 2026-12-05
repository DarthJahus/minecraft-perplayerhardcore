package net.jahus.perplayerhardcore;

import net.jahus.perplayerhardcore.command.HardcoreCommand;
import net.jahus.perplayerhardcore.config.ModConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(PerPlayerHardcore.MOD_ID)
public class PerPlayerHardcore {
    public static final String MOD_ID = "perplayerhardcore";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public PerPlayerHardcore(IEventBus modBus) {
        LOGGER.info("PerPlayerHardcore initializing...");

        ModConfig.load();
        NeoForge.EVENT_BUS.addListener(PerPlayerHardcore::onRegisterCommands);

        LOGGER.info("PerPlayerHardcore loaded successfully.");
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        HardcoreCommand.register(event.getDispatcher(), event.getBuildContext(), event.getCommandSelection());
    }
}

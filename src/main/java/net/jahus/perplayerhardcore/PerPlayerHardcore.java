package net.jahus.perplayerhardcore;

import net.jahus.perplayerhardcore.command.HardcoreCommand;
import net.jahus.perplayerhardcore.config.ModConfig;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(PerPlayerHardcore.MOD_ID)
public class PerPlayerHardcore {
    public static final String MOD_ID = "perplayerhardcore";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public PerPlayerHardcore() {
        LOGGER.info("PerPlayerHardcore initializing...");

        ModConfig.load();
        RegisterCommandsEvent.BUS.addListener(PerPlayerHardcore::onRegisterCommands);

        LOGGER.info("PerPlayerHardcore loaded successfully.");
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        HardcoreCommand.register(event.getDispatcher(), event.getBuildContext(), event.getCommandSelection());
    }
}

// Wiring of the Forge configuration screen: Neo Configuration Screen Port when present, otherwise the toml files stay
// the only way to edit the switches and the mod list draws no Config button.

package com.huziyang520.merlintools.config;

import com.huziyang520.merlintools.Constants;

public final class ForgeConfig {
    private static final String PORT_API = "com.huziyang.neoconfigurationscreenport.forge.ConfigScreenRegistration";

    private ForgeConfig() {
    }

    public static void install() {
        if (!portPresent()) {
            Constants.LOG.info("[MerlinTools] Neo Configuration Screen Port is not installed: client.toml and "
                    + "server.toml are read directly and the mod list has no configuration screen");
            return;
        }
        ForgeSpecs.register();
        ConfigManager.adoptBackend(ForgeSpecs.client());
        ConfigManager.adoptServerBackend(ForgeSpecs.common());
        if (registerScreen()) {
            Constants.LOG.info("[MerlinTools] Neo Configuration Screen Port found: the mod list Config button "
                    + "opens merlintools-client.toml and merlintools-common.toml");
        } else {
            Constants.LOG.warn("[MerlinTools] Neo Configuration Screen Port is installed but the Config button "
                    + "could not be registered");
        }
    }

    private static boolean portPresent() {
        try {
            Class.forName(PORT_API);
            return true;
        } catch (ClassNotFoundException | LinkageError exception) {
            return false;
        }
    }

    private static boolean registerScreen() {
        try {
            Class<?> type = Class.forName(PORT_API);
            Object result = type.getMethod("register", String.class).invoke(null, Constants.MOD_ID);
            return !(result instanceof Boolean accepted) || accepted;
        } catch (ReflectiveOperationException | LinkageError exception) {
            Constants.LOG.warn("[MerlinTools] the Config button could not be registered", exception);
            return false;
        }
    }
}

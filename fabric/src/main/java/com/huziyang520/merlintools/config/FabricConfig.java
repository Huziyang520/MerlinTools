package com.huziyang520.merlintools.config;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.tools.ui.ConfigScreens;
import fuzs.forgeconfigapiport.fabric.api.v6.ModConfigEvents;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import fuzs.forgeconfigapiport.fabric.neoforge.client.gui.ConfigurationScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

public final class FabricConfig {
    private static final String PORT_API = "fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry";
    private static boolean installed;

    private FabricConfig() {
    }

    public static boolean install() {
        if (installed) {
            return true;
        }
        installed = true;
        if (!portPresent()) {
            ConfigManager.setBackend(new TomlBackend("plain"));
            Constants.LOG.info("[MerlinTools] Forge Config API Port is missing: client.toml is read directly and "
                    + "/merlintools config cannot open a screen");
            return false;
        }
        FcapConfigs.install();
        ConfigManager.setBackend(FcapConfigs.clientBackend());

        ConfigManager.setServerBackend(FcapConfigs.commonBackend());
        ModConfigEvents.loading(Constants.MOD_ID).register(FabricConfig::adopt);
        ModConfigEvents.reloading(Constants.MOD_ID).register(FabricConfig::adopt);
        ModContainer container = FabricLoader.getInstance().getModContainer(Constants.MOD_ID).orElse(null);
        if (container != null) {
            ConfigScreens.install(parent -> new ConfigurationScreen(container, parent));
        }
        Constants.LOG.info("[MerlinTools] Forge Config API Port found: the configuration screen is the NeoForge one");
        return true;
    }

    private static void adopt(ModConfig config) {
        if (config.getType() == ModConfig.Type.CLIENT) {
            ConfigManager.setBackend(FcapConfigs.clientBackend());
        } else if (config.getType() == FcapConfigs.sharedType()) {
            ConfigManager.setServerBackend(FcapConfigs.commonBackend());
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
}

// Wiring of the configuration screens on Fabric: Forge Config API Port first, Cloth Config after it.

package com.huziyang520.merlintools.config;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.tools.ui.ConfigScreens;
import fuzs.forgeconfigapiport.fabric.api.v5.ModConfigEvents;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

public final class FabricConfig {
    private static final String PORT_API = "fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry";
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
        // 服务端开关同样走 Forge Config API Port，否则读不到 common 里的值
        ConfigManager.setServerBackend(FcapConfigs.commonBackend());
        ModConfigEvents.loading(Constants.MOD_ID).register(FabricConfig::adopt);
        ModConfigEvents.reloading(Constants.MOD_ID).register(FabricConfig::adopt);
        ConfigScreens.install(parent -> new ConfigurationScreen(Constants.MOD_ID, parent));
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

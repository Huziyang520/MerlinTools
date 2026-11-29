// Opens the configuration screen Neo Configuration Screen Port provides, when that mod is present.

package com.huziyang520.merlintools.client;

import com.huziyang520.merlintools.Constants;
import net.minecraft.client.gui.screens.Screen;

public final class PortConfigScreen {
    private static final String SCREEN = "net.neoforged.neoforge.client.gui.ConfigurationScreen";

    private PortConfigScreen() {
    }

    public static boolean available() {
        try {
            Class.forName(SCREEN);
            return true;
        } catch (ClassNotFoundException | LinkageError exception) {
            return false;
        }
    }

    public static Screen create(Screen parent) {
        if (!available()) {
            return null;
        }
        try {
            Class<?> type = Class.forName(SCREEN);
            return (Screen) type.getConstructor(String.class, Screen.class)
                    .newInstance(Constants.MOD_ID, parent);
        } catch (ReflectiveOperationException | LinkageError exception) {
            Constants.LOG.warn("[MerlinTools] the configuration screen could not be opened", exception);
            return null;
        }
    }
}

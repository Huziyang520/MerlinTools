package com.huziyang520.merlintools.client;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.tools.hud.CombatFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;

/**
 * Registers the combat overlay against whichever layer event the running NeoForge provides.
 */
final class HudLayers {
    private static final String HUD_EVENT = "net.neoforged.neoforge.client.event.RegisterHudLayersEvent";
    private static final String HUD_LAYER = "net.neoforged.neoforge.client.gui.HudLayer";
    private static final String GUI_EVENT = "net.neoforged.neoforge.client.event.RegisterGuiLayersEvent";
    private static final String GUI_LAYER = "net.neoforged.neoforge.client.gui.GuiLayer";
    private static final Identifier OVERLAY = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "combat_overlay");

    private HudLayers() {
    }

    static void register(IEventBus modBus) {
        // 26.4.0.6+ and 26.4.1 ship RegisterHudLayersEvent; earlier 26.4 builds only have RegisterGuiLayersEvent.
        boolean modern = classExists(HUD_EVENT);
        String eventName = modern ? HUD_EVENT : GUI_EVENT;
        String layerName = modern ? HUD_LAYER : GUI_LAYER;
        try {
            Class<?> eventType = Class.forName(eventName);
            Class<?> layerType = Class.forName(layerName);
            Method registerAboveAll = eventType.getMethod("registerAboveAll", Identifier.class, layerType);
            Object layer = Proxy.newProxyInstance(layerType.getClassLoader(), new Class<?>[]{layerType},
                    (proxy, method, args) -> handleLayerCall(proxy, method.getName(), args));
            addListener(modBus, eventType, event -> registerOverlay(registerAboveAll, event, layer));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to register the MerlinTools HUD layer", e);
        }
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, HudLayers.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private static Object handleLayerCall(Object proxy, String name, Object[] args) {
        return switch (name) {
            case "render" -> {
                CombatFeedback.instance().render((GuiGraphicsExtractor) args[0],
                        Minecraft.getInstance().getDeltaTracker());
                yield null;
            }
            case "toString" -> "MerlinTools combat overlay";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> null;
        };
    }

    private static void registerOverlay(Method registerAboveAll, Object event, Object layer) {
        try {
            registerAboveAll.invoke(event, OVERLAY, layer);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to register the MerlinTools HUD layer", e);
        }
        CombatFeedback.announce();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addListener(IEventBus modBus, Class<?> eventType, Consumer<Object> handler) {
        modBus.addListener((Class) eventType, (Consumer) handler);
    }
}

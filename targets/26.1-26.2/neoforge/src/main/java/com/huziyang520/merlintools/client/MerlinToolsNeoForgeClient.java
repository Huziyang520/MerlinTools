// NeoForge client only entrypoint: keys, the combat overlay, the editor screens and the native config screen.

package com.huziyang520.merlintools.client;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.network.DamageFeedbackPayload;
import com.huziyang520.merlintools.network.DamageFeedbackSink;
import com.huziyang520.merlintools.network.ServerSender;
import com.huziyang520.merlintools.tools.HealthEditorItem;
import com.huziyang520.merlintools.tools.hud.CombatFeedback;
import com.huziyang520.merlintools.tools.macro.MacroStorage;
import com.huziyang520.merlintools.tools.ui.ConfigScreens;
import com.huziyang520.merlintools.tools.ui.MerlinScreens;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class MerlinToolsNeoForgeClient {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "main"));

    private static final KeyMapping OPEN_EDITOR = new KeyMapping(
            "key.merlintools.open_editor", InputConstants.Type.KEYSYM, InputConstants.KEY_LEFT, CATEGORY);

    private static final KeyMapping OPEN_MACROS = new KeyMapping(
            "key.merlintools.macros", InputConstants.Type.KEYSYM, InputConstants.KEY_RIGHT, CATEGORY);
    private static boolean editorWasDown;
    private static boolean macrosWereDown;
    private static boolean hotkeyDefaultsChecked;

    public MerlinToolsNeoForgeClient(IEventBus modBus) {
        modBus.addListener(this::onRegisterKeyMappings);
        modBus.addListener(this::onRegisterGuiLayers);
        modBus.addListener(this::onRegisterClientPayloads);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(this::onUseEntity);
        DamageFeedbackSink.setClientSink(payload ->
                CombatFeedback.instance().onServerDamage(payload.damage(), payload.critical(), payload.targetId()));
        ServerSender.setSink(payload ->
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                        (net.minecraft.network.protocol.common.custom.CustomPacketPayload) payload));
        HealthEditorItem.setOpener(target -> MerlinScreens.openHealthEditor(null, target));
        ModContainer container = ModList.get().getModContainerById(Constants.MOD_ID).orElse(null);
        if (container != null) {
            container.registerExtensionPoint(IConfigScreenFactory.class,
                    (IConfigScreenFactory) (mod, parent) -> new ConfigurationScreen(mod, parent));
            ConfigScreens.install(parent -> new ConfigurationScreen(container, parent));
        }
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Constants.MOD_ID)
                .then(Commands.literal("editor")
                        .executes(context -> {
                            MerlinScreens.openItemEditor();
                            return 1;
                        }))
                .then(Commands.literal("health")
                        .executes(context -> {
                            MerlinScreens.openHealthEditorSelf();
                            return 1;
                        }))
                .then(Commands.literal("macro")
                        .executes(context -> {
                            MerlinScreens.openMacroScreen(null);
                            return 1;
                        }))
                .then(Commands.literal("config")
                        .executes(context -> {
                            MerlinScreens.openConfigScreen(null);
                            return 1;
                        })));
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_EDITOR);
        event.register(OPEN_MACROS);
    }

    private void onRegisterClientPayloads(
            net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event) {
        event.register(DamageFeedbackPayload.TYPE, (payload, context) -> DamageFeedbackSink.handle(payload));
    }

    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "combat_overlay"),
                CombatFeedback.instance()::render);
        CombatFeedback.announce();
    }

    private void onClientTick(ClientTickEvent.Post event) {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        if (!hotkeyDefaultsChecked) {
            hotkeyDefaultsChecked = true;
            migrateLegacyHotkeys(minecraft);
        }
        MerlinScreens.tick();
        boolean editorDown = OPEN_EDITOR.isDown();
        if (editorDown && !editorWasDown) {
            MerlinScreens.openItemEditorFromHotkey();
        }
        editorWasDown = editorDown;
        boolean macrosDown = OPEN_MACROS.isDown();
        if (macrosDown && !macrosWereDown && minecraft.player != null) {
            MerlinScreens.openMacroScreen(null);
        }
        macrosWereDown = macrosDown;
        while (OPEN_EDITOR.consumeClick()) {
            editorWasDown = true;
        }
        while (OPEN_MACROS.consumeClick()) {
            macrosWereDown = true;
        }
        if (minecraft.player != null) {
            CombatFeedback.instance().tick(minecraft);
            MacroStorage.tick(minecraft);
        }
    }

    private void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() && event.getEntity().isShiftKeyDown()
                && event.getTarget() instanceof net.minecraft.world.entity.LivingEntity living) {
            MerlinScreens.openHealthEditor(null, living);
        }
    }

    private static void migrateLegacyHotkeys(net.minecraft.client.Minecraft minecraft) {
        Path marker = minecraft.gameDirectory.toPath()
                .resolve("config").resolve(Constants.CONFIG_DIRECTORY).resolve(".keybindings_v2");
        if (Files.exists(marker)) {
            return;
        }
        boolean changed = remapLegacyKey(OPEN_EDITOR, InputConstants.KEY_P, InputConstants.KEY_LEFT)
                | remapLegacyKey(OPEN_MACROS, InputConstants.KEY_O, InputConstants.KEY_RIGHT);
        if (changed) {
            KeyMapping.resetMapping();
            minecraft.options.save();
            Constants.LOG.info("[MerlinTools] moved the legacy P/O hotkeys to left/right");
        }
        try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "1");
        } catch (IOException exception) {
            Constants.LOG.warn("[MerlinTools] could not write the keybinding migration marker", exception);
        }
    }

    private static boolean remapLegacyKey(KeyMapping mapping, int legacyKey, int fixedKey) {
        if (!mapping.saveString().equals(InputConstants.Type.KEYSYM.getOrCreate(legacyKey).getName())) {
            return false;
        }
        mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(fixedKey));
        return true;
    }
}

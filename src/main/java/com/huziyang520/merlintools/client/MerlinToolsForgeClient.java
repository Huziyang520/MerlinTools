// Client only entrypoint for MerlinTools on 1.20.1.

package com.huziyang520.merlintools.client;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.config.ConfigManager;
import com.huziyang520.merlintools.network.DamageFeedbackSink;
import com.huziyang520.merlintools.network.ServerSender;
import com.huziyang520.merlintools.network.ToolOpenSink;
import com.huziyang520.merlintools.tools.HealthEditorItem;
import com.huziyang520.merlintools.tools.hud.CombatFeedback;
import com.huziyang520.merlintools.tools.macro.MacroStorage;
import com.huziyang520.merlintools.tools.ui.MerlinScreens;
import com.huziyang520.merlintools.tools.ui.MerlinUi;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MerlinToolsForgeClient {
    // The same label key the 26.x key categories use, so the Controls screen shows one name.
    private static final String CATEGORY = "key.category.merlintools.main";

    private static final KeyMapping OPEN_EDITOR = new KeyMapping(
            "key.merlintools.open_editor", InputConstants.Type.KEYSYM, MerlinUi.KEY_LEFT, CATEGORY);

    private static final KeyMapping OPEN_MACROS = new KeyMapping(
            "key.merlintools.macros", InputConstants.Type.KEYSYM, MerlinUi.KEY_RIGHT, CATEGORY);

    private static boolean editorWasDown;
    private static boolean macrosWereDown;

    private MerlinToolsForgeClient() {
    }

    static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_EDITOR);
        event.register(OPEN_MACROS);
        Constants.LOG.info("[MerlinTools] the item editor hotkey is {}", OPEN_EDITOR.saveString());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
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

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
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
                            if (MerlinScreens.openConfigScreen(null)) {
                                return 1;
                            }
                            context.getSource().sendFailure(
                                    Component.translatable("message.merlintools.config.needs_screen"));
                            return 0;
                        })));
    }

    // The ported configuration screen writes the spec in place and saves the file, which does not
    // reload the switches this mod reads; do it once the screen goes away.
    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        Screen screen = event.getScreen();
        if (screen.getClass().getName().startsWith("net.neoforged.neoforge.client.gui.ConfigurationScreen")) {
            ConfigManager.reload();
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        CombatFeedback.instance().render(event.getGuiGraphics(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() && event.getEntity().isShiftKeyDown()
                && event.getTarget() instanceof LivingEntity living) {
            MerlinScreens.openHealthEditor(null, living);
        }
    }

    public static void install() {
        DamageFeedbackSink.setClientSink(payload ->
                CombatFeedback.instance().onServerDamage(payload.damage(), payload.critical(), payload.targetId()));

        ToolOpenSink.setClientSink(MerlinScreens::openFromCommand);
        MacroStorage.load();
        HealthEditorItem.setOpener(target -> MerlinScreens.openHealthEditor(null, target));
        CombatFeedback.announce();
        Constants.LOG.info("[MerlinTools] client side toolkit installed ({} key binding(s))", 2);
    }

    public static int editorKeyCode() {
        return OPEN_EDITOR.getKey().getValue();
    }

    public static int macroKeyCode() {
        return OPEN_MACROS.getKey().getValue();
    }

    @SubscribeEvent
    public static void onAttack(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        CombatFeedback.instance().onLocalSwing(event.getEntity(),
                event.getTarget(), CombatFeedback.isCritical(event.getEntity()));
    }
}

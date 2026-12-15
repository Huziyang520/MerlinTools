package com.huziyang520.merlintools.client;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.config.FabricConfig;
import com.huziyang520.merlintools.network.DamageFeedbackPayload;
import com.huziyang520.merlintools.network.DamageFeedbackSink;
import com.huziyang520.merlintools.network.ServerSender;
import com.huziyang520.merlintools.tools.HealthEditorItem;
import com.huziyang520.merlintools.tools.hud.CombatFeedback;
import com.huziyang520.merlintools.tools.macro.MacroStorage;
import com.huziyang520.merlintools.tools.ui.MerlinScreens;
import com.huziyang520.merlintools.tools.ui.MerlinUi;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public class MerlinToolsFabricClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "main"));

    private static final KeyMapping OPEN_EDITOR = new KeyMapping(
            "key.merlintools.open_editor", MerlinUi.KEY_LEFT, CATEGORY);

    private static final KeyMapping OPEN_MACROS = new KeyMapping(
            "key.merlintools.macros", MerlinUi.KEY_RIGHT, CATEGORY);
    private static boolean editorWasDown;
    private static boolean macrosWereDown;

    @Override
    public void onInitializeClient() {
        FabricConfig.install();
        KeyMappingHelper.registerKeyMapping(OPEN_EDITOR);
        KeyMappingHelper.registerKeyMapping(OPEN_MACROS);

        Constants.LOG.info("[MerlinTools] the item editor hotkey is {}", OPEN_EDITOR.saveString());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            MerlinScreens.tick();
            boolean editorDown = OPEN_EDITOR.isDown();
            if (editorDown && !editorWasDown) {
                MerlinScreens.openItemEditorFromHotkey();
            }
            editorWasDown = editorDown;
            boolean macrosDown = OPEN_MACROS.isDown();
            if (macrosDown && !macrosWereDown) {
                MerlinScreens.openMacroScreen(null);
            }
            macrosWereDown = macrosDown;
            while (OPEN_EDITOR.consumeClick()) {
                editorWasDown = true;
            }
            while (OPEN_MACROS.consumeClick()) {
                macrosWereDown = true;
            }
            CombatFeedback.instance().tick(client);
            MacroStorage.tick(client);
        });

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(Constants.MOD_ID, "combat_overlay"),
                graphics -> CombatFeedback.instance().render(graphics, Minecraft.getInstance().getDeltaTracker()));
        CombatFeedback.announce();

        DamageFeedbackSink.setClientSink(payload ->
                CombatFeedback.instance().onServerDamage(payload.damage(), payload.critical(), payload.targetId()));
        ClientPlayNetworking.registerGlobalReceiver(DamageFeedbackPayload.TYPE, (payload, context) ->
                DamageFeedbackSink.handle(payload));
        ServerSender.setSink(payload -> ClientPlayNetworking.send((CustomPacketPayload) payload));
        HealthEditorItem.setOpener(target -> MerlinScreens.openHealthEditor(null, target));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(
                ClientCommands.literal(Constants.MOD_ID)
                        .then(ClientCommands.literal("editor")
                                .executes(context -> {
                                    MerlinScreens.openItemEditor();
                                    return 1;
                                }))
                        .then(ClientCommands.literal("health")
                                .executes(context -> {
                                    MerlinScreens.openHealthEditorSelf();
                                    return 1;
                                }))
                        .then(ClientCommands.literal("macro")
                                .executes(context -> {
                                    MerlinScreens.openMacroScreen(null);
                                    return 1;
                                }))
                        .then(ClientCommands.literal("config")
                                .executes(context -> {
                                    if (MerlinScreens.openConfigScreen(null)) {
                                        return 1;
                                    }
                                    context.getSource().sendError(
                                            Component.translatable("message.merlintools.config.needs_screen"));
                                    return 0;
                                }))));

        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() && player.isShiftKeyDown()
                    && entity instanceof net.minecraft.world.entity.LivingEntity living
                    && MerlinScreens.openHealthEditor(null, living)) {
                return net.minecraft.world.InteractionResult.SUCCESS;
            }
            return net.minecraft.world.InteractionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()) {
                CombatFeedback.instance().onLocalSwing(player, entity, CombatFeedback.isCritical(player));
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
    }
}

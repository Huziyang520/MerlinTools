// Client side entry points for the MerlinTools screens, and the one place that decides whether a screen may open on this ...

package com.huziyang520.merlintools.tools.ui;

import com.huziyang520.merlintools.Constants;
import com.huziyang520.merlintools.client.PortConfigScreen;
import com.huziyang520.merlintools.config.ConfigManager;
import com.huziyang520.merlintools.impl.PermissionGate;
import com.huziyang520.merlintools.network.OpenToolPayload;
import com.huziyang520.merlintools.tools.HealthEditorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

public final class MerlinScreens {
    private static Screen pendingScreen;

    private MerlinScreens() {
    }

    private static void show(Screen screen) {
        pendingScreen = screen;
    }

    // Screens are opened from the next client tick: a command runs inside the chat screen, which
    // closes right after it and would take a screen opened here with it.
    public static void tick() {
        Screen next = pendingScreen;
        if (next == null) {
            return;
        }
        pendingScreen = null;
        Minecraft.getInstance().setScreen(next);
    }

    private static boolean mayOpenEditorLocally(Player player, boolean health) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return true;
        }
        ServerPlayer authoritative = server.getPlayerList().getPlayer(player.getUUID());
        if (authoritative == null) {
            return true;
        }
        boolean allowed = health
                ? PermissionGate.canOpenHealthEditor(authoritative)
                : PermissionGate.canOpenEditor(authoritative);
        if (!allowed) {
            String which = health ? "health editor" : "item editor";
            Constants.LOG.info("[MerlinTools] the {} was refused locally: this server requires command permission "
                    + "for it (server.toml: security.*_requires_permission = true)", which);
            player.displayClientMessage(Component.translatable("message.merlintools.no_permission"), true);
        }
        return allowed;
    }

    public static boolean mayUseToolsLocally(Player player) {
        if (player == null) {
            return false;
        }
        if (!ConfigManager.server().testingToolkitEnabled()) {
            Constants.LOG.info("[MerlinTools] {} was requested but the testing toolkit is switched off "
                    + "(server.toml: tools.enable_testing_toolkit = false)", "a toolkit screen");
            return false;
        }
        return true;
    }

    public static boolean mayEdit(Player player, ItemStack stack) {
        if (!mayUseToolsLocally(player)) {
            return false;
        }
        if (ConfigManager.server().allowEditingAllItems() || isEquippableToolOrWeapon(stack)) {
            return true;
        }
        Constants.LOG.info("[MerlinTools] {} is not a weapon, tool or piece of equipment, so the item editor "
                + "refused it (server.toml: tools.allow_editing_all_items = false)", stack.getItem());
        return false;
    }

    private static boolean isEquippableToolOrWeapon(ItemStack stack) {
        return !stack.getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty()
                || stack.getItem() instanceof DiggerItem
                || stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof ProjectileWeaponItem
                || stack.getItem() instanceof TridentItem
                || stack.getItem() instanceof ShieldItem
                || stack.getItem() instanceof ArmorItem
                || stack.isDamageableItem();
    }

    public static void openItemEditor() {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            Constants.LOG.info("[MerlinTools] the item editor was requested with an empty hand");
            return;
        }
        if (!mayEdit(player, held)) {
            return;
        }
        if (!mayOpenEditorLocally(player, false)) {
            return;
        }
        show(new ItemEditorScreen(null, held));
    }

    public static void openItemEditorFromHotkey() {
        if (!ConfigManager.client().editorHotkeyEnabled()) {
            return;
        }
        openItemEditor();
    }

    public static void openFromCommand(int tool) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) {
            return;
        }
        switch (tool) {
            case OpenToolPayload.EDITOR -> {
                if (player.getMainHandItem().isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.merlintools.tools.empty_hand"), true);
                    return;
                }
                openItemEditor();
            }
            case OpenToolPayload.HEALTH -> openHealthEditorSelf();
            case OpenToolPayload.MACRO -> openMacroScreen(null);
            default -> Constants.LOG.warn("[MerlinTools] the client was asked to open unknown screen {}", tool);
        }
    }

    public static void openHealthEditorSelf() {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || !mayUseToolsLocally(player)) {
            return;
        }
        if (!mayOpenEditorLocally(player, true)) {
            return;
        }
        show(new HealthEditorScreen(null, player));
    }

    public static void openMacroScreen(Screen parent) {
        Player player = Minecraft.getInstance().player;
        if (!mayUseToolsLocally(player)) {
            return;
        }
        if (!ConfigManager.client().macrosEnabled()) {
            Constants.LOG.info("[MerlinTools] the macro screen was requested but macros are switched off "
                    + "(client.toml: macros.enabled = false)");
            return;
        }
        show(new MacroScreen(parent));
    }


    public static boolean openConfigScreen(Screen parent) {
        Screen screen = PortConfigScreen.create(parent);
        if (screen == null) {
            return false;
        }
        show(screen);
        return true;
    }

    public static boolean hasConfigScreen() {
        return PortConfigScreen.available();
    }

    public static boolean openHealthEditor(Screen parent, LivingEntity target) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || target == null) {
            return false;
        }
        if (!mayUseToolsLocally(player)) {
            return false;
        }
        boolean holdingItem = player.getMainHandItem().getItem() instanceof HealthEditorItem;
        if (target == player && !holdingItem) {
            Constants.LOG.info("[MerlinTools] a self edit was refused: the health editor item must be held to "
                    + "edit yourself");
            return false;
        }
        if (ConfigManager.server().healthEditorRequiresItem() && !holdingItem) {
            Constants.LOG.info("[MerlinTools] the health editor needs the health editor item held "
                    + "(server.toml: tools.health_editor_requires_item = true)");
            return false;
        }

        if (!mayOpenEditorLocally(player, true)) {
            return false;
        }
        show(new HealthEditorScreen(parent, target));
        return true;
    }
}

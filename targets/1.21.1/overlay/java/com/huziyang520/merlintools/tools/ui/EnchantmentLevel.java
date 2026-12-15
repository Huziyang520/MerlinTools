package com.huziyang520.merlintools.tools.ui;

import com.huziyang520.merlintools.tools.ui.vanilla.VanillaUi;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;

public record EnchantmentLevel(Enchantment enchantment, int level) {
    public String label() {
        return this.enchantment.description().getString() + " "
                + VanillaUi.roman(this.level);
    }
}

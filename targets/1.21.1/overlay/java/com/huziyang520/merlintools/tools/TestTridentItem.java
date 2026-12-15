package com.huziyang520.merlintools.tools;

import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

public class TestTridentItem extends TridentItem {
    public TestTridentItem(Properties properties) {
        super(properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.huziyang520.merlintools.client.TestTridentRenderer.instance();
            }
        });
    }
}

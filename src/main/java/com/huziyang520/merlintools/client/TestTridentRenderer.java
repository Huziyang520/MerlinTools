// Draws the testing trident the way the vanilla renderer draws Items.TRIDENT, and keeps the flat
// sprite wherever the item is shown as a picture.

package com.huziyang520.merlintools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.TridentModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

public final class TestTridentRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation SPRITE = new ResourceLocation("merlintools", "item/test_trident");
    // Depth the generated item models bake their quad at, in the same 0..1 item space.
    private static final float SPRITE_Z = 7.5F / 16.0F;

    private static TestTridentRenderer instance;
    private final TridentModel model;

    private TestTridentRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        this.model = new TridentModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.TRIDENT));
    }

    public static TestTridentRenderer instance() {
        TestTridentRenderer active = instance;
        if (active == null) {
            active = new TestTridentRenderer();
            instance = active;
        }
        return active;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffer, int light, int overlay) {
        if (isFlat(context)) {
            renderSprite(stack, pose, buffer, light, overlay);
            return;
        }
        pose.pushPose();
        pose.scale(1.0F, -1.0F, -1.0F);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                buffer, this.model.renderType(TridentModel.TEXTURE), false, stack.hasFoil());
        this.model.renderToBuffer(pose, consumer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
    }

    // The contexts the model file shows as a picture; the ones it does not cover are the hand.
    private static boolean isFlat(ItemDisplayContext context) {
        return context == ItemDisplayContext.GUI
                || context == ItemDisplayContext.GROUND
                || context == ItemDisplayContext.FIXED;
    }

    private static void renderSprite(ItemStack stack, PoseStack pose, MultiBufferSource buffer,
                                     int light, int overlay) {
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(SPRITE);
        RenderType type = ItemBlockRenderTypes.getRenderType(stack, false);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(buffer, type, false, stack.hasFoil());
        Matrix4f matrix = pose.last().pose();
        quad(consumer, matrix, sprite, light, overlay);
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, TextureAtlasSprite sprite,
                             int light, int overlay) {
        vertex(consumer, matrix, 0.0F, 1.0F, sprite.getU0(), sprite.getV0(), light, overlay);
        vertex(consumer, matrix, 0.0F, 0.0F, sprite.getU0(), sprite.getV1(), light, overlay);
        vertex(consumer, matrix, 1.0F, 0.0F, sprite.getU1(), sprite.getV1(), light, overlay);
        vertex(consumer, matrix, 1.0F, 1.0F, sprite.getU1(), sprite.getV0(), light, overlay);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y,
                               float u, float v, int light, int overlay) {
        consumer.vertex(matrix, x, y, SPRITE_Z)
                .color(1.0F, 1.0F, 1.0F, 1.0F)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(0.0F, 0.0F, 1.0F)
                .endVertex();
    }
}

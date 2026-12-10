package com.maniaccity.client;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The shopping cart a mall shopper pushes, drawn from the cart model, with the goods piling up inside. */
public class CartLayer extends RenderLayer<CitizenEntity, CitizenModel> {
    private static final ItemStack[] GOODS = {
        new ItemStack(Items.BREAD), new ItemStack(Items.MELON), new ItemStack(Items.APPLE)};
    private ItemStack cart;

    public CartLayer(RenderLayerParent<CitizenEntity, CitizenModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buf, int light, CitizenEntity c, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        int fill = c.getMallCart();
        if (fill <= 0 || c.isMallSitting() || c.isInvisible()) return;
        if (cart == null) cart = new ItemStack(ModItems.SHOPPING_CART.get());
        var items = Minecraft.getInstance().getItemRenderer();
        pose.pushPose();
        pose.translate(0.0F, 1.501F, 0.0F);   // to the feet
        pose.scale(-1.0F, -1.0F, 1.0F);       // back to world axes; the shopper faces -Z here
        pose.translate(0.0F, 0.5F, -1.0F);
        items.renderStatic(cart, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buf, c.level(), c.getId());
        for (int i = 0; i < fill - 1 && i < GOODS.length; i++) {
            pose.pushPose();
            pose.translate(-0.18F + 0.18F * i, 0.32F + 0.06F * i, -0.15F + 0.12F * (i & 1));
            pose.scale(0.75F, 0.75F, 0.75F);
            items.renderStatic(GOODS[i], ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buf, c.level(), c.getId() + i);
            pose.popPose();
        }
        pose.popPose();
    }
}

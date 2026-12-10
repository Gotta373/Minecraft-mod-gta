package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.CorpseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Draws the citizen model lying face up. */
public class CorpseRenderer extends EntityRenderer<CorpseEntity> {
    private final PlayerModel<LivingEntity> model;

    public CorpseRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
        this.shadowRadius = 0.4F;
    }

    @Override
    public void render(CorpseEntity corpse, float yaw, float partial, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - corpse.getYRot()));
        pose.translate(0.0D, 0.13D, 0.9D);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0D, -1.501D, 0.0D);
        boolean layers = corpse.getSkin() >= 0;
        model.jacket.visible = layers;
        model.leftSleeve.visible = layers;
        model.rightSleeve.visible = layers;
        model.leftPants.visible = layers;
        model.rightPants.visible = layers;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(corpse)));
        model.renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, 0.8F, 0.75F, 0.75F, 1.0F);
        pose.popPose();
        super.render(corpse, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CorpseEntity corpse) {
        ResourceLocation prof = ResourceLocation.tryParse(corpse.getProfessionId());
        String path = prof == null ? "civilian" : prof.getPath();
        return new ResourceLocation(ManiacCity.MODID, com.maniaccity.entity.Skins.texture(corpse.getSkin(), path, corpse.getLook()));
    }
}

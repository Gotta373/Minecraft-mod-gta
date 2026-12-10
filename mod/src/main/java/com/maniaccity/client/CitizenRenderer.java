package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.Skins;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

public class CitizenRenderer extends HumanoidMobRenderer<CitizenEntity, CitizenModel> {
    public CitizenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CitizenModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this,
            new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
            new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
            ctx.getModelManager()));
        addLayer(new CartLayer(this));
    }

    @Override
    protected void scale(CitizenEntity c, com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
        super.scale(c, pose, partial);
        if (c.isMallSitting()) pose.translate(0.0F, 0.55F, 0.0F); // down onto the bench (model space: +y is down)
        float s = c.getScale();
        pose.scale(s, s, s);
    }

    @Override
    public ResourceLocation getTextureLocation(CitizenEntity citizen) {
        return new ResourceLocation(ManiacCity.MODID, Skins.texture(citizen));
    }
}

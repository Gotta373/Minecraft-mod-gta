package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.WallArtEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renders {@link WallArtEntity} as a crisp, background-free transparent decal flush against building walls.
 * Neon skyscraper/downtown advertisements (variants 6..11) render at full brightness so they glow day & night!
 */
public class WallArtRenderer extends EntityRenderer<WallArtEntity> {
    private static final ResourceLocation[] TEX = {
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/graffiti_0.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/graffiti_1.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/graffiti_2.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/graffiti_3.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/graffiti_4.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/graffiti_5.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/ad_0.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/ad_1.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/ad_2.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/ad_3.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/ad_4.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/ad_5.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_main.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_korzina.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_cifrograd.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_karat.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_igrushkin.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_sladkoezhka.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_papa_pizza.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_kurochka.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_shaurma.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_kola_kofe.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_kopeyka.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_chempion.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_aristokrat.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_kinozvezda.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_sale.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_foodcourt.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/entity/wall_art/mall_screen.png")
    };

    public WallArtRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(WallArtEntity entity) {
        return TEX[Math.floorMod(entity.getVariant(), TEX.length)];
    }

    @Override
    public void render(WallArtEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buf, int packedLight) {
        pose.pushPose();
        // Rotate to match wall normal: 0=North(-Z), 1=South(+Z), 2=West(-X), 3=East(+X)
        float rot = switch (e.getFacing()) {
            case 0 -> 180.0F;
            case 2 -> 270.0F;
            case 3 -> 90.0F;
            default -> 0.0F;
        };
        pose.mulPose(Axis.YP.rotationDegrees(rot));
        pose.translate(0.0D, 0.0D, 0.03D);

        float hw = e.getArtW() * 0.5F;
        float hh = e.getArtH() * 0.5F;
        int light = e.isNeonAd() ? LightTexture.FULL_BRIGHT : packedLight;

        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(getTextureLocation(e)));
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        Matrix3f n = last.normal();

        // Front face (+Z)
        vc.vertex(m, -hw, -hh, 0.0F).color(255, 255, 255, 255).uv(0.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(m,  hw, -hh, 0.0F).color(255, 255, 255, 255).uv(1.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(m,  hw,  hh, 0.0F).color(255, 255, 255, 255).uv(1.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(m, -hw,  hh, 0.0F).color(255, 255, 255, 255).uv(0.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, 1.0F).endVertex();

        // Back face (-Z) so it is never culled regardless of winding order
        vc.vertex(m, -hw,  hh, -0.005F).color(255, 255, 255, 255).uv(0.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(m,  hw,  hh, -0.005F).color(255, 255, 255, 255).uv(1.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(m,  hw, -hh, -0.005F).color(255, 255, 255, 255).uv(1.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(m, -hw, -hh, -0.005F).color(255, 255, 255, 255).uv(0.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0.0F, 0.0F, -1.0F).endVertex();

        pose.popPose();
        super.render(e, yaw, partialTick, pose, buf, packedLight);
    }
}

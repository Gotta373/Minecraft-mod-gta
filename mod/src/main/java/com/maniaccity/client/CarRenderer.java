package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.car.CarDef;
import com.maniaccity.car.CarMesh;
import com.maniaccity.car.Cars;
import com.maniaccity.car.Mat;
import com.maniaccity.entity.CarEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws a car straight from its catalogue geometry ({@link CarMesh}): one opaque pass, one translucent pass for the glass,
 * wheels that spin and steer. Every colour comes from the 8x4 swatch atlas; paint, accent and upholstery are vertex tints.
 */
public class CarRenderer extends EntityRenderer<CarEntity> {
    public static final ResourceLocation ATLAS = new ResourceLocation(ManiacCity.MODID, "textures/entity/car/atlas.png");

    public CarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.1F;
    }

    @Override
    public boolean shouldRender(CarEntity car, Frustum frustum, double x, double y, double z) {
        return car.shouldRender(x, y, z) && frustum.isVisible(car.getBoundingBox().inflate(4.2D, 1.0D, 4.2D));
    }

    @Override
    public void render(CarEntity car, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        CarDef def = car.getModel();
        boolean inside = mc.player != null && car.hasPassenger(mc.player) && mc.options.getCameraType().isFirstPerson();
        // The imported showroom shells have painted windows. Inside, use the model's open catalogue
        // cabin with real glass, pillars and seats. The junker already has a fully authored interior.
        if (def.bbId != null && (!inside || Cars.SCRAP.equals(def.id) || Cars.FUEL_TANKER.equals(def.id))) {
            this.shadowRadius = def.hitHeight > 2.0F ? 1.65F : 1.15F;
            BbCarMesh bbm = BbCarMesh.get(def.bbId);
            boolean on = car.isEngineOn();
            float spin = Mth.lerp(partial, car.wheelRotO, car.wheelRot);
            float steer = Mth.clamp(-car.steerVis * 0.22F, -20.0F, 20.0F);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, car.yRotO, car.getYRot())));
            var painted = PaintedCarTexture.get(def, car.getColor(), bbm.texture);
            VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(painted));
            BbCarMesh.draw(bbm.body, pose.last(), solid, light, on, 255);
            for (int i = 0; i < bbm.wheels.length; i++) {
                if (bbm.wheels[i].quads.isEmpty()) continue;
                pose.pushPose();
                pose.translate(bbm.wheelCenter[i][0], bbm.wheelCenter[i][1], bbm.wheelCenter[i][2]);
                if (i < 2) pose.mulPose(Axis.YP.rotationDegrees(steer));
                pose.mulPose(Axis.XP.rotation(spin));
                BbCarMesh.draw(bbm.wheels[i], pose.last(), solid, light, on, 255);
                pose.popPose();
            }
            if (!bbm.glass.quads.isEmpty()) {
                BbCarMesh.draw(bbm.glass, pose.last(), buffers.getBuffer(RenderType.entityTranslucent(bbm.texture)), light, on, inside ? 32 : 165);
            }
            pose.popPose();
            super.render(car, yaw, partial, pose, buffers, light);
            return;
        }
        CarMesh mesh = def.mesh();
        this.shadowRadius = def.hitHeight > 2.0F ? 1.5F : 1.1F;
        int body = car.bodyRgb(), accent = def.accent, seat = def.seatColor;
        boolean on = car.isEngineOn();
        int phase = (car.tickCount / 4) & 1; // police light bar: red, blue, red...
        float spin = Mth.lerp(partial, car.wheelRotO, car.wheelRot);
        float steer = Mth.clamp(-car.steerVis * 0.3F, -30.0F, 30.0F);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, car.yRotO, car.getYRot())));

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS));
        draw(mesh.body, pose.last(), solid, light, body, accent, seat, on, phase,255);
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(mesh.wheelPos[i * 3], mesh.wheelPos[i * 3 + 1], mesh.wheelPos[i * 3 + 2]);
            if (i < 2) pose.mulPose(Axis.YP.rotationDegrees(steer));
            pose.mulPose(Axis.XP.rotation(spin));
            draw(i < 2 ? mesh.wheelFront : mesh.wheelRear, pose.last(), solid, light, body, accent, seat, on, phase,255);
            pose.popPose();
        }
        if (mesh.glass.count > 0) {
            draw(mesh.glass, pose.last(), buffers.getBuffer(RenderType.entityTranslucent(ATLAS)), light, body, accent, seat, on, phase,inside?48:255);
        }
        pose.popPose();
        super.render(car, yaw, partial, pose, buffers, light);
    }

    private static void draw(CarMesh.Part part, PoseStack.Pose pose, VertexConsumer vc, int light, int body, int accent, int seat,
                             boolean engineOn, int phase,int alpha) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float[] p = part.pos, nr = part.nrm;
        for (int i = 0; i < part.count; i++) {
            int mat = part.mat[i];
            int sw = Mat.swatch(mat);
            float u = ((sw % Mat.COLS) * Mat.CELL + Mat.CELL / 2.0F) / Mat.ATLAS_W;
            float v = ((sw / Mat.COLS) * Mat.CELL + Mat.CELL / 2.0F) / Mat.ATLAS_H;
            int rgb = switch (Mat.tint(mat)) {
                case 1 -> body;
                case 2 -> accent;
                case 3 -> seat;
                default -> 0xFFFFFF;
            };
            float k = 1.0F;
            int l = light;
            if ((mat & Mat.EMIT) != 0 && engineOn) l = LightTexture.FULL_BRIGHT; // head and tail lights glow while the engine runs
            if ((mat & Mat.FLASH_RED) != 0) {
                if (engineOn && phase == 0) l = LightTexture.FULL_BRIGHT; else k = 0.5F;
            }
            if ((mat & Mat.FLASH_BLUE) != 0) {
                if (engineOn && phase == 1) l = LightTexture.FULL_BRIGHT; else k = 0.5F;
            }
            int r = (int) (((rgb >> 16) & 255) * k), g = (int) (((rgb >> 8) & 255) * k), b = (int) ((rgb & 255) * k);
            float nx = nr[i * 3], ny = nr[i * 3 + 1], nz = nr[i * 3 + 2];
            for (int j = 0; j < 4; j++) {
                int o = i * 12 + j * 3;
                vc.vertex(m, p[o], p[o + 1], p[o + 2]).color(r, g, b, alpha).uv(u, v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(l).normal(n, nx, ny, nz).endVertex();
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CarEntity car) {
        return ATLAS;
    }
}

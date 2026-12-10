package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * Detailed 3D clothing models: tight base fit plus sculpted 3D silhouettes for caps (visor + button),
 * beanies (folded cuff + pom-pom), berets (tilted crown), hoodies (draped hood + kangaroo pocket),
 * jackets (collar, lapels & cuffs), and boots/sneakers (thick soles & ankle cuffs).
 */
public final class ClothingModels {
    private ClothingModels() {}

    public static final ModelLayerLocation OUTER = loc("outer");
    public static final ModelLayerLocation INNER = loc("inner");
    public static final ModelLayerLocation CAP = loc("cap");
    public static final ModelLayerLocation BEANIE = loc("beanie");
    public static final ModelLayerLocation BERET = loc("beret");
    public static final ModelLayerLocation HOODIE = loc("hoodie");
    public static final ModelLayerLocation JACKET = loc("jacket");
    public static final ModelLayerLocation BOOTS = loc("boots");

    private static ModelLayerLocation loc(String part) {
        return new ModelLayerLocation(new ResourceLocation(ManiacCity.MODID, "clothing"), part);
    }

    public static LayerDefinition outer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.32F), 0.0F);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition inner() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.16F), 0.0F);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition cap() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.34F), 0.0F);
        PartDefinition head = mesh.getRoot().getChild("head");
        // 3D protruding baseball visor + top button
        head.addOrReplaceChild("cap_visor", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.2F, -5.8F, -7.8F, 8.4F, 1.0F, 3.8F, new CubeDeformation(0.05F))
            .texOffs(8, 0).addBox(-0.6F, -8.8F, -0.6F, 1.2F, 0.7F, 1.2F),
            PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition beanie() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.34F), 0.0F);
        PartDefinition head = mesh.getRoot().getChild("head");
        // 3D thick folded ribbed cuff + top pom-pom
        head.addOrReplaceChild("beanie_cuff", CubeListBuilder.create()
            .texOffs(0, 8).addBox(-4.3F, -6.2F, -4.3F, 8.6F, 2.2F, 8.6F, new CubeDeformation(0.28F))
            .texOffs(8, 0).addBox(-1.3F, -10.2F, -1.3F, 2.6F, 2.0F, 2.6F),
            PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition beret() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.30F), 0.0F);
        PartDefinition head = mesh.getRoot().getChild("head");
        // 3D sculpted beret crown slightly tilted to the side + top stem
        head.addOrReplaceChild("beret_crown", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.8F, -8.8F, -4.5F, 9.4F, 2.3F, 9.0F, new CubeDeformation(0.15F))
            .texOffs(10, 0).addBox(-0.5F, -9.8F, -0.5F, 1.0F, 1.0F, 1.0F),
            PartPose.offsetAndRotation(0.5F, -0.2F, 0.0F, 0.0F, 0.0F, -0.14F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition hoodie() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.35F), 0.0F);
        PartDefinition body = mesh.getRoot().getChild("body");
        // 3D draped hood behind neck/shoulders + front kangaroo pocket
        body.addOrReplaceChild("hoodie_extras", CubeListBuilder.create()
            .texOffs(16, 16).addBox(-3.8F, -0.6F, 2.1F, 7.6F, 4.2F, 2.2F, new CubeDeformation(0.12F))
            .texOffs(20, 22).addBox(-3.0F, 6.8F, -2.65F, 6.0F, 3.6F, 0.8F, new CubeDeformation(0.08F)),
            PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition jacket() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.36F), 0.0F);
        PartDefinition body = mesh.getRoot().getChild("body");
        // 3D raised collar + shoulder structure + waist hem
        body.addOrReplaceChild("jacket_collar", CubeListBuilder.create()
            .texOffs(16, 16).addBox(-4.2F, -1.2F, -2.2F, 8.4F, 1.5F, 4.6F, new CubeDeformation(0.22F))
            .texOffs(16, 26).addBox(-4.1F, 10.2F, -2.2F, 8.2F, 1.6F, 4.4F, new CubeDeformation(0.24F)),
            PartPose.ZERO);
        PartDefinition ra = mesh.getRoot().getChild("right_arm");
        ra.addOrReplaceChild("ra_cuff", CubeListBuilder.create()
            .texOffs(40, 24).addBox(-3.1F, 8.0F, -2.1F, 4.2F, 2.0F, 4.2F, new CubeDeformation(0.24F)),
            PartPose.ZERO);
        PartDefinition la = mesh.getRoot().getChild("left_arm");
        la.addOrReplaceChild("la_cuff", CubeListBuilder.create()
            .texOffs(40, 24).addBox(-1.1F, 8.0F, -2.1F, 4.2F, 2.0F, 4.2F, new CubeDeformation(0.24F)),
            PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition boots() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.34F), 0.0F);
        PartDefinition rl = mesh.getRoot().getChild("right_leg");
        rl.addOrReplaceChild("rb_sole", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-2.2F, 10.6F, -2.5F, 4.4F, 1.6F, 4.8F, new CubeDeformation(0.18F))
            .texOffs(0, 20).addBox(-2.1F, 6.2F, -2.1F, 4.2F, 1.6F, 4.2F, new CubeDeformation(0.26F)),
            PartPose.ZERO);
        PartDefinition ll = mesh.getRoot().getChild("left_leg");
        ll.addOrReplaceChild("lb_sole", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-2.2F, 10.6F, -2.5F, 4.4F, 1.6F, 4.8F, new CubeDeformation(0.18F))
            .texOffs(0, 20).addBox(-2.1F, 6.2F, -2.1F, 4.2F, 1.6F, 4.2F, new CubeDeformation(0.26F)),
            PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static HumanoidModel<LivingEntity> outerModel, innerModel, capModel, beanieModel, beretModel, hoodieModel, jacketModel, bootsModel;
    private static Object bakedFor;

    /** Returns the sculpted 3D model matching this garment & equipment slot. */
    public static HumanoidModel<?> model(EquipmentSlot slot, String garmentName) {
        Object sets = Minecraft.getInstance().getEntityModels();
        if (outerModel == null || bakedFor != sets) {
            var em = Minecraft.getInstance().getEntityModels();
            outerModel = new HumanoidModel<>(em.bakeLayer(OUTER));
            innerModel = new HumanoidModel<>(em.bakeLayer(INNER));
            capModel = new HumanoidModel<>(em.bakeLayer(CAP));
            beanieModel = new HumanoidModel<>(em.bakeLayer(BEANIE));
            beretModel = new HumanoidModel<>(em.bakeLayer(BERET));
            hoodieModel = new HumanoidModel<>(em.bakeLayer(HOODIE));
            jacketModel = new HumanoidModel<>(em.bakeLayer(JACKET));
            bootsModel = new HumanoidModel<>(em.bakeLayer(BOOTS));
            bakedFor = sets;
        }
        if (slot == EquipmentSlot.LEGS) return innerModel;
        if (garmentName != null) {
            return switch (garmentName) {
                case "cap" -> capModel;
                case "beanie" -> beanieModel;
                case "beret" -> beretModel;
                case "hoodie" -> hoodieModel;
                case "leather_jacket", "suit_jacket", "army_jacket", "tracksuit" -> jacketModel;
                case "boots", "army_boots", "sneakers" -> bootsModel;
                default -> outerModel;
            };
        }
        return outerModel;
    }

    public static HumanoidModel<?> model(EquipmentSlot slot) {
        return model(slot, null);
    }
}

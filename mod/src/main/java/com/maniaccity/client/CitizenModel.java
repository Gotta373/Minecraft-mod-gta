package com.maniaccity.client;

import com.maniaccity.entity.CitizenEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Player-shaped model (classic arms, 64x64 skin with the jacket, sleeve and trouser layers) that adds the
 * body language of the citizens: waving, talking with the hands, hands up, flailing when hurt.
 */
public class CitizenModel extends PlayerModel<CitizenEntity> {
    public CitizenModel(ModelPart root) {
        super(root, false);
    }

    @Override
    public void setupAnim(CitizenEntity c, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
        // the old uniform textures have no second skin layer: hide it for them
        boolean layers = c.getSkin() >= 0;
        jacket.visible = layers;
        leftSleeve.visible = layers;
        rightSleeve.visible = layers;
        leftPants.visible = layers;
        rightPants.visible = layers;

        if (c.isMallSitting()) riding = true;
        super.setupAnim(c, limbSwing, limbSwingAmount, age, netHeadYaw, headPitch);
        if (c.getMallCart() > 0 && !c.isMallSitting()) {
            // both hands on the shopping cart handle
            rightArm.xRot = leftArm.xRot = -1.05F;
            rightArm.yRot = -0.12F;
            leftArm.yRot = 0.12F;
            rightArm.zRot = leftArm.zRot = 0.0F;
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }

        if (riding || c.isSleeping()) return;
        boolean hasGun = c.getMainHandItem().getItem() instanceof com.maniaccity.item.GunItem;
        if (c.getGesture() == CitizenEntity.GESTURE_AIM || (hasGun && c.isAggressive())) {
            // Proper two-handed / aimed pistol stance pointing straight ahead
            rightArm.xRot = -1.52F + head.xRot * 0.7F;
            rightArm.yRot = head.yRot - 0.08F;
            rightArm.zRot = 0.0F;
            leftArm.xRot = -1.42F + head.xRot * 0.7F;
            leftArm.yRot = head.yRot + 0.38F;
            leftArm.zRot = 0.0F;
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
            return;
        }
        if (hasGun && c.getGesture() == CitizenEntity.GESTURE_NONE) {
            // Casual low-ready weapon hold while patrolling
            rightArm.xRot = -0.55F;
            rightArm.yRot = -0.10F;
            rightSleeve.copyFrom(rightArm);
            return;
        }
        if (c.isAggressive()) return;
        switch (c.getGesture()) {
            case CitizenEntity.GESTURE_WAVE -> {
                rightArm.xRot = -2.7F;
                rightArm.zRot = 0.2F + Mth.sin(age * 0.6F) * 0.5F;
            }
            case CitizenEntity.GESTURE_TALK -> {
                rightArm.xRot = -0.9F + Mth.sin(age * 0.25F) * 0.35F;
                rightArm.zRot = 0.1F;
                leftArm.xRot = -0.6F + Mth.sin(age * 0.2F + 1.0F) * 0.3F;
                leftArm.zRot = -0.1F;
                head.xRot += Mth.sin(age * 0.3F) * 0.06F;
            }
            case CitizenEntity.GESTURE_HANDS_UP -> {
                rightArm.xRot = -2.9F;
                rightArm.zRot = 0.2F + Mth.sin(age * 0.5F) * 0.04F;
                leftArm.xRot = -2.9F;
                leftArm.zRot = -0.2F - Mth.sin(age * 0.5F) * 0.04F;
            }
            case CitizenEntity.GESTURE_FLEE -> {
                rightArm.xRot = -0.4F + Mth.sin(age * 0.9F) * 1.3F;
                leftArm.xRot = -0.4F - Mth.sin(age * 0.9F) * 1.3F;
                rightArm.zRot = 0.15F;
                leftArm.zRot = -0.15F;
            }
            default -> { return; }
        }
        leftSleeve.copyFrom(leftArm);
        rightSleeve.copyFrom(rightArm);
    }
}

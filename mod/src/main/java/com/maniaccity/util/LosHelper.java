package com.maniaccity.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Vision model for citizens: range shrinks in the dark, ~156 degree field of view, walls block sight. */
public final class LosHelper {
    private LosHelper() {}

    public static boolean canSee(LivingEntity viewer, Vec3 target, double range) {
        if (viewer.isSleeping()) return false;
        Level level = viewer.level();
        int light = level.getMaxLocalRawBrightness(BlockPos.containing(target));
        double r = range * (0.45 + 0.55 * light / 15.0);
        Vec3 eye = viewer.getEyePosition();
        if (eye.distanceToSqr(target) > r * r) return false;
        Vec3 dir = target.subtract(eye);
        if (dir.lengthSqr() > 1.0 && viewer.getViewVector(1.0F).dot(dir.normalize()) < 0.2) return false;
        return level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS;
    }
}

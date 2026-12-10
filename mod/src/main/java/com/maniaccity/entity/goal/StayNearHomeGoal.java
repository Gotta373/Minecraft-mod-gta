package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.data.CityInfo;
import com.maniaccity.world.SidewalkRouter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.function.Supplier;

/** Wanders around a home position and walks back when too far away. */
public class StayNearHomeGoal extends Goal {
    private final PathfinderMob mob;
    private final Supplier<BlockPos> home;
    private final double speed;
    private final int radius;
    @Nullable private Vec3 target;
    private int retryAt;

    public StayNearHomeGoal(PathfinderMob mob, Supplier<BlockPos> home, double speed, int radius) {
        this.mob = mob;
        this.home = home;
        this.speed = speed;
        this.radius = radius;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        BlockPos h = home.get();
        if (h == null || mob.isVehicle() || mob.isPassenger() || mob.tickCount < retryAt) return false;
        double current = mob.blockPosition().distSqr(h);
        int radius = mob instanceof CitizenEntity c && c.getPersistentData().contains("HallGuardPost") ? 3 : this.radius;
        CityInfo city = mob instanceof CitizenEntity c ? c.homeCity() : null;
        boolean outside = city != null && !SidewalkRouter.inside(city, mob.getX(), mob.getZ());
        boolean far = current > (double) radius * radius || outside;
        if (!far && mob.getRandom().nextInt(120) != 0) return false;
        retryAt = mob.tickCount + 12;
        Vec3 pos = far
            ? DefaultRandomPos.getPosTowards(mob, 12, 4, Vec3.atBottomCenterOf(h), Math.PI / 2.0D)
            : DefaultRandomPos.getPos(mob, 10, 4);
        if (pos == null) return false;
        double next = BlockPos.containing(pos).distSqr(h);
        if (far ? next >= current : next > (double) radius * radius) return false;
        if (city != null && !outside && !SidewalkRouter.inside(city, pos.x, pos.z)) return false;
        target = pos;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        if (target != null) mob.getNavigation().moveTo(target.x, target.y, target.z, speed);
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        target = null;
    }
}

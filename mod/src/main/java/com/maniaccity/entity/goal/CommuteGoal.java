package com.maniaccity.entity.goal;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Drives to work and back when the citizen's own car is parked nearby: walks to the car, gets in and the car
 * follows the road grid to the office car park (morning) or to its home spot (evening).
 */
public class CommuteGoal extends Goal {
    private final CitizenEntity c;
    @Nullable private CarEntity car;
    @Nullable private ScheduleGoal.Phase phase;
    private int ticks, cooldown;

    public CommuteGoal(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private static boolean isOwnCar(CitizenEntity c,CarEntity e) {
        BlockPos h = c.getHome();
        return !e.isEmergency() && h != null && e.getHomePos() != null && e.getHomePos().distSqr(h) < 25 * 25;
    }
    public static List<CarEntity> availableCars(CitizenEntity c) {
        return c.level().getEntitiesOfClass(CarEntity.class,c.getBoundingBox().inflate(14),e->e.isFreeForNpc()&&isOwnCar(c,e));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) { cooldown--; return false; }
        if (c.isPassenger() || c.isResponding() || c.getHome() == null || c.getRandom().nextInt(40) != 0) return false;
        ScheduleGoal.Phase p = ScheduleGoal.phaseOf(c, c.level().getDayTime());
        if (p != ScheduleGoal.Phase.WORK && p != ScheduleGoal.Phase.HOME) return false;
        BlockPos dest = ScheduleGoal.anchorOf(c, p);
        if (dest == null || c.blockPosition().distSqr(dest) < 45 * 45) return false;
        List<CarEntity> cars = availableCars(c);
        car = cars.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(c))).orElse(null);
        phase = p;
        return car != null;
    }

    @Override
    public boolean canContinueToUse() {
        return car != null && car.isAlive() && !c.isPassenger() && car.isFreeForNpc() && ticks < 400
            && phase == ScheduleGoal.phaseOf(c, c.level().getDayTime());
    }

    @Override
    public void start() {
        ticks = 0;
        if (car != null) c.getNavigation().moveTo(car, 1.0D);
    }

    @Override
    public void tick() {
        ticks++;
        if (car == null || !(c.level() instanceof ServerLevel level)) return;
        if (c.distanceToSqr(car) < 12.0D) {
            Vec3 dest = destination(level);
            if (dest != null && c.startRiding(car, true)) {
                if (!car.startRoute(level, dest)) {
                    c.stopRiding();
                    cooldown = 600;
                }
            } else {
                cooldown = 600;
            }
            car = null;
            return;
        }
        if (ticks % 20 == 0) c.getNavigation().moveTo(car, 1.0D);
    }

    @Nullable
    private Vec3 destination(ServerLevel level) {
        if (car == null) return null;
        if (phase == ScheduleGoal.Phase.HOME) return car.getHomePos() == null ? null : Vec3.atBottomCenterOf(car.getHomePos());
        CityData data = CityData.get(level.getServer());
        int idx = data.nearestCity(Levels.dimOf(level), car.position(), 400.0D);
        if (idx < 0) return null;
        CityInfo info = data.cities.get(idx);
        return Vec3.atBottomCenterOf(CityLayout.of(info).officeParkingSpot(car.getId()));
    }

    @Override
    public void stop() {
        if (!c.isPassenger()) c.getNavigation().stop();
        car = null;
    }
}

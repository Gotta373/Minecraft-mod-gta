package com.maniaccity.entity.goal;

import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Responders (police, firefighters, medics) drive emergency vehicles with sirens to calls, then engage on foot. */
public class RespondToCallGoal extends Goal {
    static final double PARK_DISTANCE_SQR=12*12;
    private final CitizenEntity unit;
    private int recalc, carTries;
    private CarEntity car;
    private Vec3 drivingTo;
    private Vec3 vehicleProgress;
    private long vehicleProgressAt;

    @Override public boolean requiresUpdateEveryTick() { return true; }

    public RespondToCallGoal(CitizenEntity unit) {
        this.unit = unit;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        Vec3 t = unit.getRespondPos();
        return t != null && unit.distanceToSqr(t) > 25.0D;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        recalc = 0;
        carTries = 0;
        vehicleProgress = null;
    }

    @Override
    public void stop() {
        unit.getNavigation().stop();
        car = null;
        drivingTo = null;
    }

    private String carFor(DispatchType type) {
        return switch (type) { case POLICE -> "police"; case MEDIC -> "ambulance"; case FIRE -> "fire_truck"; };
    }

    @Override
    public void tick() {
        Vec3 t = unit.getRespondPos();
        if (t == null) return;
        if (unit.isPassenger()) {
            if (!(unit.getVehicle() instanceof CarEntity veh)) {
                unit.stopRiding();
            } else if (unit.distanceToSqr(t) <= PARK_DISTANCE_SQR) {
                veh.parkNow();
            } else if (veh.getFirstPassenger() == unit && unit.level() instanceof ServerLevel sl) {
                long now = sl.getGameTime();
                if (vehicleProgress == null || unit.distanceToSqr(vehicleProgress) > 4) {
                    vehicleProgress = unit.position();
                    vehicleProgressAt = now;
                }
                if (now - vehicleProgressAt >= 100L) {
                    veh.parkNow();
                    carTries = 3;
                    recalc = 0;
                } else if (--recalc <= 0 && (drivingTo == null || drivingTo.distanceToSqr(t) > 12 * 12)) {
                    recalc = 40;
                    drivingTo = t;
                    if (!veh.startRoute(sl, t)) { veh.parkNow(); carTries = 3; }
                }
            }
            return;
        }
        // Take a service vehicle whenever the call is more than 22 blocks away (search up to 48 blocks)
        if (unit.level() instanceof ServerLevel level && unit.getProfession().responds() != null
            && unit.distanceToSqr(t) > 22.0D * 22.0D && carTries < 3) {
            if (car == null || !car.isAlive() || !car.isFreeForNpc()) {
                String v = carFor(unit.getProfession().responds());
                car = level.getEntitiesOfClass(CarEntity.class, unit.getBoundingBox().inflate(48.0D),
                    e -> e.getModel().id.equals(v) && e.isFreeForNpc()).stream()
                    .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(unit))).orElse(null);
                if (car == null) carTries = 3;
            }
            if (car != null) {
                if (unit.distanceToSqr(car) < 14.0D) {
                    carTries++;
                    if (unit.startRiding(car, true)) {
                        drivingTo = t;
                        vehicleProgress = null;
                        if (!car.startRoute(level, t)) { unit.stopRiding(); carTries = 3; }
                    }
                    car = null;
                } else if (--recalc <= 0) {
                    recalc = 10;
                    if (!unit.getNavigation().moveTo(car, 1.45D)) {carTries=3;car=null;}
                }
                return;
            }
        }
        if (--recalc <= 0) {
            recalc = 10;
            Vec3 d = t.subtract(unit.position());
            Vec3 next = d.length() > 45 ? unit.position().add(d.normalize().scale(32)) : t;
            unit.getNavigation().moveTo(next.x, next.y, next.z, 1.45D);
        }
    }
}

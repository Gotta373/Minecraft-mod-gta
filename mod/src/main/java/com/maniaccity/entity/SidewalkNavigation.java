package com.maniaccity.entity;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.util.Levels;
import com.maniaccity.world.SidewalkRouter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;

import java.util.ArrayDeque;

/**
 * Ground navigation of a citizen that keeps to the pavement. A calm walk (speed up to 1.05) inside a city is split into
 * waypoints by {@link SidewalkRouter}: along the walkway around the lots and over the zebra crossings. Running, chasing
 * and rescue trips (higher speed) and walks outside cities use the plain pathfinder.
 */
public class SidewalkNavigation extends GroundPathNavigation {
    private final ArrayDeque<BlockPos> legs = new ArrayDeque<>();
    private BlockPos current;
    private double legSpeed;
    private int retries;
    private int retryCooldown;
    private boolean internal;
    private CityInfo cachedCity;
    private long cityCacheUntil;

    public SidewalkNavigation(Mob mob, Level level) {
        super(mob, level);
        setCanOpenDoors(true);
    }

    @Override
    public boolean moveTo(double x, double y, double z, double speed) {
        if (internal) return super.moveTo(x, y, z, speed);
        if (!permitted(x,z)) return false;
        legs.clear();
        current = null;
        if (speed <= 1.05D && level instanceof ServerLevel sl) {
            BlockPos from = mob.blockPosition(), to = BlockPos.containing(x, y, z);
            long now = sl.getGameTime();
            if (now >= cityCacheUntil) {
                CityData data = CityData.get(sl.getServer());
                int idx = data.nearestCity(Levels.dimOf(sl), mob.position(), CityInfo.SIZE * 0.75D);
                cachedCity = idx >= 0 ? data.cities.get(idx) : null;
                cityCacheUntil = now + 200L;
            }
            if (cachedCity != null && SidewalkRouter.inside(cachedCity, from.getX(), from.getZ()) && SidewalkRouter.inside(cachedCity, to.getX(), to.getZ())) {
                legs.addAll(SidewalkRouter.route(cachedCity, from, to));
            }
        }
        if (legs.isEmpty()) return super.moveTo(x, y, z, speed);
        legSpeed = speed;
        retries = 0;
        return startNextLeg();
    }

    private boolean permitted(double x, double z) {
        if (!(mob instanceof CitizenEntity c) || c.isResponding() || c.getBoss() != null || c.getLureTarget() != null) return true;
        CityInfo city = c.homeCity();
        if (city == null || SidewalkRouter.inside(city,x,z)) return true;
        BlockPos work = c.getWork();
        if (work != null && Math.abs(x-work.getX()) < 2 && Math.abs(z-work.getZ()) < 2) return true;
        if (SidewalkRouter.inside(city,c.getX(),c.getZ())) return false;
        BlockPos home = c.getHome();
        return Math.hypot(x-home.getX(),z-home.getZ()) < Math.hypot(c.getX()-home.getX(),c.getZ()-home.getZ());
    }

    private boolean startNextLeg() {
        while (!legs.isEmpty()) {
            current = legs.poll();
            internal = true;
            boolean ok;
            try {
                ok = super.moveTo(current.getX() + 0.5D, current.getY(), current.getZ() + 0.5D, legSpeed);
            } finally {
                internal = false;
            }
            if (ok) return true;
            // this waypoint cannot be reached: skip it
        }
        current = null;
        return false;
    }

    @Override
    public void tick() {
        if (retryCooldown > 0) retryCooldown--;
        if (current != null && super.isDone() && retryCooldown == 0) {
            double dx = mob.getX() - (current.getX() + 0.5D), dz = mob.getZ() - (current.getZ() + 0.5D);
            if (dx * dx + dz * dz <= 12.0D || retries >= 3) {
                retries = 0;
                if (!startNextLeg()) { current = null; legs.clear(); }
            } else {                                               // the pathfinder stopped short (long way): wait briefly before retrying
                retries++;
                retryCooldown = 15;
                boolean ok;
                internal = true;
                try {
                    ok = super.moveTo(current.getX() + 0.5D, current.getY(), current.getZ() + 0.5D, legSpeed);
                } finally {
                    internal = false;
                }
                if (!ok) { current = null; legs.clear(); }         // no way to that point: give up the route
            }
        }
        // PathNavigation.tick() reads the next node of the path whenever isDone() is false. While it runs, isDone() must
        // say exactly what the vanilla navigation thinks, otherwise it reads a node past the end of a finished path
        // (or of a null path) and the game crashes. Our route is only visible to the goals, from outside the tick.
        inTick = true;
        try {
            super.tick();
        } finally {
            inTick = false;
        }
    }

    private boolean inTick;

    @Override
    public boolean isDone() {
        boolean done = super.isDone();
        return inTick ? done : done && current == null;
    }

    @Override
    public void stop() {
        legs.clear();
        current = null;
        super.stop();
    }

    @Override
    public boolean moveTo(Path path, double speed) {
        if (!internal) {                                           // somebody else took over: forget the route
            if (path != null && !permitted(path.getTarget().getX()+.5,path.getTarget().getZ()+.5)) return false;
            legs.clear();
            current = null;
        }
        return super.moveTo(path, speed);
    }
}

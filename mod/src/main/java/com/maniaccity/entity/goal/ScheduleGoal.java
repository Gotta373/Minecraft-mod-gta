package com.maniaccity.entity.goal;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

/**
 * The daily routine: work during the day (desk, farm gate), park after work, home in the evening and at night.
 * Between trips the citizen idles around the current anchor.
 */
public class ScheduleGoal extends Goal {
    public enum Phase { WORK, LEISURE, SHOPS, CLUB, HOME }

    private final CitizenEntity c;
    @Nullable private Phase startedIn;
    @Nullable private Vec3 target;
    private boolean far;
    private int nextCheck;
    @Nullable private BlockPos cachedClub;
    private boolean clubChecked;

    public ScheduleGoal(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    public static Phase phaseOf(CitizenEntity c, long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        if (c.isYouth()) {
            long homeTime = c.getProfession() == Professions.PRESCHOOLER ? 9100 : 11000;
            return c.getWork() != null && t < homeTime ? Phase.WORK : Phase.HOME;
        }
        Phase p = t >= Tuning.WORK_START && t < Tuning.WORK_END ? Phase.WORK
            : t >= Tuning.WORK_END && t < Tuning.EVENING ? Phase.LEISURE : Phase.HOME;
        if (p == Phase.LEISURE && c.getProfession().isScheduled() && (c.getUUID().hashCode() & 1) == 0) p = Phase.SHOPS;
        else if (p == Phase.LEISURE && c.getProfession() == Professions.OFFICE_WORKER) p = Phase.HOME;
        if (p == Phase.WORK && c.getWork() == null) p = Phase.LEISURE;
        if (p == Phase.HOME && t >= Tuning.EVENING && t < Tuning.CLUB_END && isClubber(c)) p = Phase.CLUB;
        return p;
    }

    @Nullable
    public static BlockPos anchorOf(CitizenEntity c, Phase p) {
        return switch (p) {
            case WORK -> c.getWork();
            case HOME -> c.getHome();
            case LEISURE -> leisureOf(c);
            case SHOPS -> {
                var city=c.homeCity();if(city==null)yield c.getHome();
                var l=CityLayout.of(city);var shop=l.shops()[0];
                yield l.abs(shop[0]+(shop[2]-1)/2,0,shop[1]-1);
            }
            case CLUB -> clubOf(c);
        };
    }

    public static int radiusOf(Phase p) {
        return switch (p) { case WORK -> 4; case LEISURE -> 9; case HOME, SHOPS -> 3; case CLUB -> 5; };
    }

    /** Roughly a quarter of the commuters go clubbing in the evening. */
    private static boolean isClubber(CitizenEntity c) {
        return c.getProfession().isScheduled() && (c.getUUID().hashCode() & 3) == 0;
    }

    @Nullable
    private static BlockPos clubOf(CitizenEntity c) {
        if (!(c.level() instanceof ServerLevel level)) return c.getHome();
        CityInfo info = c.homeCity();
        return info == null ? c.getHome() : CityLayout.of(info).clubCenter();
    }

    /** A favourite spot in the city park, picked once. */
    @Nullable
    private static BlockPos leisureOf(CitizenEntity c) {
        if (c.getLeisure() != null) return c.getLeisure();
        if (!(c.level() instanceof ServerLevel level)) return c.getHome();
        CityInfo info = c.homeCity();
        if (info == null) return c.getHome();
        BlockPos spot = CityLayout.of(info).abs(CityLayout.lotX(1) + 6 + c.getRandom().nextInt(15), 0,
            CityLayout.lotZ(1) + 6 + c.getRandom().nextInt(15));
        c.setLeisure(spot);
        return spot;
    }

    @Override
    public boolean canUse() {
        if (c.isPassenger() || c.isResponding() || c.isBound() || c.getHome() == null) return false;
        // Vanilla evaluates new goals on alternating server ticks. An exact entity-age modulus can miss every check.
        if (c.tickCount < nextCheck) return false;
        nextCheck = c.tickCount + 4;
        Phase p = phaseOf(c, c.level().getDayTime());
        BlockPos a;
        if (p == Phase.CLUB) {
            if (!clubChecked) { cachedClub = clubOf(c); clubChecked = true; }
            a = cachedClub;
        } else {
            a = anchorOf(c, p);
        }
        if (a == null) return false;
        if (p == Phase.WORK && (c.getProfession() == Professions.PUPIL || c.getProfession() == Professions.PRESCHOOLER)) {
            // In class, stay around the assigned indoor spot instead of allowing random paths out of the building.
            if (c.blockPosition().distSqr(a) <= 2.0D || !c.level().isLoaded(a)) return false;
            far = true;
            BlockPos seat = a;
            if (!c.level().getBlockState(seat).getCollisionShape(c.level(), seat).isEmpty()) {
                seat = a.north();
                if (!c.level().getBlockState(seat).getCollisionShape(c.level(), seat).isEmpty()) seat = a.south();
            }
            target = Vec3.atBottomCenterOf(seat);
            startedIn = p;
            return true;
        }
        int r = radiusOf(p);
        far = c.blockPosition().distSqr(a) > (double) r * r;
        if (!far && c.getRandom().nextInt(35) != 0) return false;
        if (far) {
            target = Vec3.atBottomCenterOf(a);
        } else {
            Vec3 pos = DefaultRandomPos.getPosTowards(c, r + 2, 3, Vec3.atBottomCenterOf(a), Math.PI);
            if (pos == null || BlockPos.containing(pos).distSqr(a) > (double) r * r * 2.0D) return false;
            target = pos;
        }
        startedIn = p;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !c.isPassenger() && !c.isBound() && !c.getNavigation().isDone()
            && startedIn == phaseOf(c, c.level().getDayTime());
    }

    @Override
    public void start() {
        if (target != null && !c.getNavigation().moveTo(target.x, target.y, target.z, far ? 1.0D : 0.7D)) {
            nextCheck = c.tickCount + 40;
        }
    }

    @Override
    public void stop() {
        c.getNavigation().stop();
        target = null;
    }
}

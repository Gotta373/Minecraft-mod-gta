package com.maniaccity.entity.goal;

import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.InvestigationMechanic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** Police and detectives walk to reported evidence and examine it. */
public class InvestigateGoal extends Goal {
    private static final int BASE_TICKS = 100;

    private final CitizenEntity officer;
    @Nullable private Evidence work;
    private int progress;
    private int cooldown;

    public InvestigateGoal(CitizenEntity officer) {
        this.officer = officer;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(officer.level() instanceof ServerLevel level)) return false;
        cooldown = 20 + officer.getRandom().nextInt(20);
        if (com.maniaccity.mechanic.CityForces.regrouping(officer)) return false;
        work = CityData.get(level.getServer()).nearestWork(level, officer.position(), 64.0D);
        return work != null;
    }

    @Override
    public boolean canContinueToUse() {
        return work != null && !work.destroyed && !work.analyzed && !com.maniaccity.mechanic.CityForces.regrouping(officer);
    }

    @Override
    public void start() {
        progress = 0;
    }

    @Override
    public void stop() {
        officer.getNavigation().stop();
        work = null;
    }

    @Override
    public void tick() {
        if (work == null || !(officer.level() instanceof ServerLevel level)) return;
        double dx = work.x, dy = work.y, dz = work.z;
        if (officer.distanceToSqr(dx, dy, dz) > 9.0D) {
            if (officer.tickCount % 10 == 0) officer.getNavigation().moveTo(dx, dy, dz, 1.1D);
            return;
        }
        officer.getNavigation().stop();
        officer.getLookControl().setLookAt(dx, dy, dz);
        progress++;
        int needed = (int) (BASE_TICKS / officer.getProfession().investigationSkill());
        if (progress >= needed) {
            InvestigationMechanic.analyze(level, work, officer);
            work = null;
        }
    }
}

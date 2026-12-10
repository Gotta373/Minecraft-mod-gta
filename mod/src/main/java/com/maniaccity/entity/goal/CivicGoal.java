package com.maniaccity.entity.goal;

import com.maniaccity.civic.CivicTasks;
import com.maniaccity.civic.Civic;
import com.maniaccity.civic.Elections;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.Government;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.EnumSet;

/**
 * Every citizen can be called by the city: to walk to a street booth and cast a vote during an election, or to the square in
 * front of the town hall to join a rally. What to do and where is decided by {@link CivicTasks}; this goal only walks.
 */
public class CivicGoal extends Goal {
    private final CitizenEntity c;
    @Nullable private BlockPos target;
    private int kind, timer, cooldown, check;

    public CivicGoal(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(c.level() instanceof ServerLevel)) return false;
        cooldown = 40 + c.getRandom().nextInt(40);
        CivicTasks.Task t = CivicTasks.taskFor(c);
        if (t == null) return false;
        target = t.pos();
        kind = t.kind();
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (target == null || c.isBound() || c.isTalking() || ++timer > 2400) return false;
        if (++check % 20 == 0) return CivicTasks.stillActive(c, kind);
        return true;
    }

    @Override
    public void start() {
        timer = 0;
        check = 0;
        if (target != null) c.getNavigation().moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 1.0D);
    }

    @Override
    public void tick() {
        if (target == null) return;
        double d = c.distanceToSqr(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D);
        if (kind == CivicTasks.VOTE) {
            if (d < 6.0D) {
                c.getNavigation().stop();
                c.getLookControl().setLookAt(target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D);
                if (timer % 30 == 0 && c.getServer() != null) {
                    CityInfo info = c.level() instanceof ServerLevel sl ? Government.cityAt(sl, c.position(), 300.0D) : null;
                    if (info != null && Civic.inside(info, c.getX(), c.getZ(), 12)) Elections.castNpc(c.getServer(), info, c);
                    timer = 2400;
                }
            } else if (c.getNavigation().isDone() || c.tickCount % 40 == 0) {
                c.getNavigation().moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 1.0D);
            }
        } else {
            if (d > 30.0D) {
                if (c.getNavigation().isDone() || c.tickCount % 40 == 0) {
                    c.getNavigation().moveTo(target.getX() + 0.5D + (c.getRandom().nextDouble() - 0.5D) * 7.0D, target.getY(),
                        target.getZ() + 0.5D + (c.getRandom().nextDouble() - 0.5D) * 7.0D, 1.0D);
                }
            } else {
                c.getNavigation().stop();
                if (c.tickCount % 60 == 0) c.gesture(CitizenEntity.GESTURE_HANDS_UP, 50);
            }
        }
    }

    @Override
    public void stop() {
        target = null;
        cooldown = 100;
        c.getNavigation().stop();
    }
}

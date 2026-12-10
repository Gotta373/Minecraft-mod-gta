package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** A citizen who trusts a player and agreed to come along follows them for a while. */
public class FollowLureGoal extends Goal {
    private final CitizenEntity citizen;
    private final double speed;
    private Player target;
    private int recalc;

    public FollowLureGoal(CitizenEntity citizen, double speed) {
        this.citizen = citizen;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        Player p = citizen.getLureTarget();
        if (p == null || !p.isAlive() || citizen.distanceToSqr(p) < 9.0D) return false;
        target = p;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        Player p = citizen.getLureTarget();
        return p != null && p == target && p.isAlive() && citizen.distanceToSqr(p) > 6.0D
            && citizen.distanceToSqr(p) < 40.0D * 40.0D;
    }

    @Override
    public void start() {
        recalc = 0;
    }

    @Override
    public void stop() {
        citizen.getNavigation().stop();
        target = null;
    }

    @Override
    public void tick() {
        citizen.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--recalc <= 0) {
            recalc = 10;
            citizen.getNavigation().moveTo(target, speed);
        }
    }
}

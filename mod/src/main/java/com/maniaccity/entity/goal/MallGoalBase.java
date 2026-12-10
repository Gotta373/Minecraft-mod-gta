package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mall.MallService;
import com.maniaccity.world.Mall;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Shared walking and going-home logic of the shopping mall NPCs. */
abstract class MallGoalBase extends Goal {
    protected final CitizenEntity c;
    protected BlockPos base;
    protected BlockPos target;
    protected int walkTicks;
    private int repath;
    private int leaveStage, leaveTicks;

    MallGoalBase(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!c.getPersistentData().contains(MallService.BASE) || c.isBound() || c.isTalking()) return false;
        base = BlockPos.of(c.getPersistentData().getLong(MallService.BASE));
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return c.isAlive() && !c.isBound() && !c.isTalking();
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() {
        if (c.isMallSitting()) c.setMallSitting(false);
        c.getNavigation().stop();
        repath = 0;
    }

    protected BlockPos pt(int[] p) { return base.offset(p[0], p[1], p[2]); }
    protected BlockPos pt(int x, int y, int z) { return base.offset(x, y, z); }

    protected boolean closed() { return !Mall.isOpen(c.level().getDayTime()); }

    protected void walkTo(BlockPos to, double speed) {
        if (!to.equals(target)) { target = to; walkTicks = 0; repath = 0; }
        walkTicks++;
        if (--repath <= 0 || c.getNavigation().isDone()) {
            repath = 30;
            if (!arrived(to, 0.9D)) c.getNavigation().moveTo(to.getX() + 0.5D, to.getY(), to.getZ() + 0.5D, speed);
        }
    }

    protected boolean arrived(BlockPos to, double r) {
        double dx = c.getX() - (to.getX() + 0.5D), dz = c.getZ() - (to.getZ() + 0.5D);
        return dx * dx + dz * dz < r * r && Math.abs(c.getY() - to.getY()) < 1.6D;
    }

    protected void face(float yaw) {
        c.setYRot(yaw);
        c.yBodyRot = yaw;
        c.yHeadRot = yaw;
    }

    protected boolean playerNear(double r) {
        return c.level().getNearestPlayer(c, r) != null;
    }

    /** Out of the door, to the street and away. Returns true once the NPC is gone. */
    protected boolean goHome() {
        if (c.isMallSitting()) c.setMallSitting(false);
        leaveTicks++;
        if (leaveStage == 0) {
            BlockPos street = pt(Mall.STREET);
            walkTo(street, 1.0D);
            if (arrived(street, 1.6D)) {
                if (!playerNear(12.0D)) { MallService.despawn(c); return true; }
                leaveStage = 1;
            }
        } else {
            BlockPos far = pt(Mall.FAR);
            walkTo(far, 1.0D);
            if ((arrived(far, 2.0D) || leaveTicks > 900) && (!playerNear(8.0D) || leaveTicks > 1500)) {
                MallService.despawn(c);
                return true;
            }
        }
        if (leaveTicks > 2400 && !playerNear(20.0D)) { MallService.despawn(c); return true; }
        return false;
    }

    protected void resetLeave() { leaveStage = 0; leaveTicks = 0; }
}

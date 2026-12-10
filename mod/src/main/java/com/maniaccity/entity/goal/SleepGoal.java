package com.maniaccity.entity.goal;

import com.maniaccity.Tuning;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** At night a citizen who is at home walks to a free bed and sleeps until morning. Sleepers are blind (see LosHelper). */
public class SleepGoal extends Goal {
    private final CitizenEntity c;
    @Nullable private BlockPos bed;
    @Nullable private BlockPos anchor;
    private int giveUp, retryAt;

    public SleepGoal(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    public static boolean isNight(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= Tuning.SLEEP_START && t < Tuning.SLEEP_END;
    }

    @Nullable
    private BlockPos findBed(BlockPos home) {
        if (!c.level().isLoaded(home)) return null;
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-8, -2, -8), home.offset(8, 2, 8))) {
            if (!c.level().isLoaded(p)) continue;
            BlockState s = c.level().getBlockState(p);
            if (s.getBlock() instanceof BedBlock && s.getValue(BedBlock.PART) == BedPart.HEAD
                && !s.getValue(BedBlock.OCCUPIED)) {
                double d = p.distSqr(home);
                if (d < bd) { bd = d; best = p.immutable(); }
            }
        }
        return best;
    }

    @Override
    public boolean canUse() {
        if (c.isPassenger() || c.isResponding() || c.isBound() || c.getHome() == null || c.tickCount < retryAt) return false;
        if (!isNight(c.level().getDayTime())) return false;
        retryAt = c.tickCount + 65 + c.getRandom().nextInt(40);
        anchor = c.getHome();
        if (c.blockPosition().distSqr(anchor) <= 14 * 14) {
            bed = findBed(anchor);
            // Legacy shopkeepers used their counter as their home. Keep it as their daytime post.
            if (bed == null && !c.getProfession().isScheduled() && c.homeCity() != null) {
                var layout = com.maniaccity.world.CityLayout.of(c.homeCity());
                var house = layout.houses().stream().filter(h -> h.style() != com.maniaccity.world.Homes.ABANDONED)
                    .min(java.util.Comparator.comparingDouble(h -> layout.propertySign(h).distSqr(c.getHome()))).orElse(null);
                if (house != null) anchor = house.style() == com.maniaccity.world.Homes.PANEL
                    ? layout.flatSpot(house, 1 + Math.floorMod(c.getUUID().hashCode(),4))
                    : com.maniaccity.world.Homes.homeSpot(layout, house);
            }
        }
        return bed != null || c.blockPosition().distSqr(anchor) > 4;
    }

    @Override
    public boolean canContinueToUse() {
        return !c.isPassenger() && !c.isResponding() && !c.isBound() && isNight(c.level().getDayTime())
            && (c.isSleeping() || giveUp < 600);
    }

    @Override
    public void start() {
        giveUp = 0;
    }

    @Override
    public void tick() {
        if (c.isSleeping() || anchor == null) return;
        giveUp++;
        if (bed == null && giveUp % 20 == 1 && c.blockPosition().distSqr(anchor) <= 14 * 14) {
            bed = findBed(anchor);
            if (bed == null) { giveUp = 600; return; }
        }
        BlockPos to = bed == null ? anchor : bed;
        if (giveUp % 20 == 1) c.getNavigation().moveTo(to.getX()+0.5,to.getY(),to.getZ()+0.5,0.9D);
        if (bed == null) return;
        if (c.distanceToSqr(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5) < 3.5D) {
            BlockState s = c.level().getBlockState(bed);
            if (s.getBlock() instanceof BedBlock && !s.getValue(BedBlock.OCCUPIED)) {
                c.getNavigation().stop();
                c.startSleeping(bed);
            } else {
                giveUp = 600;
            }
        }
    }

    @Override
    public void stop() {
        if (c.isSleeping()) c.stopSleeping();
        c.getNavigation().stop();
        anchor = null;
        bed = null;
    }
}

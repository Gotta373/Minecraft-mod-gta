package com.maniaccity.entity.goal;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.PoliceDogEntity;
import com.maniaccity.mechanic.SmellMechanic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** While a case is open the dog follows the strongest smell it can pick up and marks what it finds. */
public class SniffGoal extends Goal {
    private final PoliceDogEntity dog;
    @Nullable private Evidence target;
    private int cooldown;

    public SniffGoal(PoliceDogEntity dog) {
        this.dog = dog;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(dog.level() instanceof ServerLevel level)) return false;
        cooldown = 40;
        CityData data = CityData.get(level.getServer());
        if (!data.hasOpenCase()) return false;
        long now = level.getGameTime();
        Evidence best = null;
        double bestScore = 0.0D;
        for (Evidence e : data.evidence.values()) {
            if (e.destroyed || e.discovered || e.foundByDog || !e.inLevel(level)) continue;
            float smell = SmellMechanic.smellOf(data, e, level, now);
            if (smell < Tuning.DOG_MIN_SMELL) continue;
            double dist = Math.sqrt(dog.distanceToSqr(e.x, e.y, e.z));
            if (dist > smell) continue;
            double score = smell - dist;
            if (score > bestScore) {
                bestScore = score;
                best = e;
            }
        }
        target = best;
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && !target.destroyed && !target.foundByDog;
    }

    @Override
    public void stop() {
        dog.getNavigation().stop();
        target = null;
    }

    @Override
    public void tick() {
        if (target == null || !(dog.level() instanceof ServerLevel level)) return;
        dog.getLookControl().setLookAt(target.x, target.y, target.z);
        if (dog.distanceToSqr(target.x, target.y, target.z) > 6.25D) {
            if (dog.tickCount % 10 == 0) dog.getNavigation().moveTo(target.x, target.y, target.z, 1.2D);
            return;
        }
        CityData data = CityData.get(level.getServer());
        target.foundByDog = true;
        target.reported = true;
        target.discovered = true;
        data.openOrAttach(target, level.getGameTime());
        data.setDirty();
        level.playSound(null, dog.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        target = null;
    }
}

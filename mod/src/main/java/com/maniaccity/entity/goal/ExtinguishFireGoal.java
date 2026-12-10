package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.NearbyFire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** Firefighters put out fires and burning people nearby. */
public class ExtinguishFireGoal extends Goal {
    private final CitizenEntity fighter;
    @Nullable private BlockPos fire;
    @Nullable private LivingEntity burning;
    private int cooldown;

    public ExtinguishFireGoal(CitizenEntity fighter) {
        this.fighter = fighter;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(fighter.level() instanceof ServerLevel level)) return false;
        cooldown = 20;
        fire = null;
        burning = null;

        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, fighter.getBoundingBox().inflate(16.0D),
            x -> x != fighter && x.isOnFire() && x.isAlive())) {
            burning = e;
            return true;
        }

        fire = NearbyFire.find(level, fighter.blockPosition(), 12);
        return fire != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (burning != null) return burning.isAlive() && burning.isOnFire();
        return fire != null && fighter.level().getBlockState(fire).is(BlockTags.FIRE);
    }

    @Override
    public void stop() {
        fighter.getNavigation().stop();
        fire = null;
        burning = null;
    }

    @Override
    public void tick() {
        if (!(fighter.level() instanceof ServerLevel level)) return;
        if (burning != null) {
            fighter.getLookControl().setLookAt(burning, 30.0F, 30.0F);
            if (fighter.distanceToSqr(burning) > 6.25D) {
                if (fighter.tickCount % 10 == 0) fighter.getNavigation().moveTo(burning, 1.3D);
            } else {
                burning.clearFire();
                level.sendParticles(ParticleTypes.SPLASH, burning.getX(), burning.getY() + 1.0D, burning.getZ(), 20, 0.3, 0.5, 0.3, 0.1);
                level.playSound(null, burning.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.NEUTRAL, 0.8F, 1.0F);
            }
            return;
        }
        if (fire == null) return;
        fighter.getLookControl().setLookAt(fire.getX() + 0.5D, fire.getY() + 0.5D, fire.getZ() + 0.5D);
        if (fighter.distanceToSqr(fire.getX() + 0.5D, fire.getY(), fire.getZ() + 0.5D) > 9.0D) {
            if (fighter.tickCount % 10 == 0) fighter.getNavigation().moveTo(fire.getX() + 0.5D, fire.getY(), fire.getZ() + 0.5D, 1.3D);
        } else if (fighter.tickCount % 5 == 0) {
            level.removeBlock(fire, false);
            level.sendParticles(ParticleTypes.CLOUD, fire.getX() + 0.5D, fire.getY() + 0.5D, fire.getZ() + 0.5D, 8, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, fire, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.8F, 1.0F);
            fire = null;
        }
    }
}

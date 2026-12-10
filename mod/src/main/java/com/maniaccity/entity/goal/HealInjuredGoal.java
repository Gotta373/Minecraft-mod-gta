package com.maniaccity.entity.goal;

import com.maniaccity.data.CityData;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;

/**
 * Medics heal hurt citizens & players, and when a corpse is found nearby they actually lift it up,
 * carry it to the nearest ambulance, load it in the back, and drive it back to the hospital!
 */
public class HealInjuredGoal extends Goal {
    private final CitizenEntity medic;
    @Nullable private LivingEntity patient;
    @Nullable private CorpseEntity corpse;
    @Nullable private CarEntity ambulance;
    private int cooldown;
    private int healCooldown;
    private int nextPath, lastProgress, retryAfter;
    private double bestDistance;
    @Nullable private net.minecraft.world.entity.Entity walkingTo;
    @Nullable private java.util.UUID unreachable;
    private boolean stalled;

    public HealInjuredGoal(CitizenEntity medic) {
        this.medic = medic;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(medic.level() instanceof ServerLevel level)) return false;
        cooldown = 12;
        patient = null;
        corpse = null;
        ambulance = null;
        // 1. Living hurt patients always take priority
        double best = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, medic.getBoundingBox().inflate(28.0D),
            x -> x != medic && x.isAlive() && !x.isSpectator() && canRetry(x) && (x instanceof CitizenEntity || x instanceof Player)
                && x.getHealth() < x.getMaxHealth() - 0.5F)) {
            double d = medic.distanceToSqr(e);
            if (d < best) { best = d; patient = e; }
        }
        if (patient != null) return true;
        // 2. Recover corpses on the street and transport them in the ambulance!
        double bestC = Double.MAX_VALUE;
        for (CorpseEntity c : level.getEntitiesOfClass(CorpseEntity.class, medic.getBoundingBox().inflate(26.0D),
            x -> x.isAlive() && !x.isPassenger() && canRetry(x))) {
            double d = medic.distanceToSqr(c);
            if (d < bestC) { bestC = d; corpse = c; }
        }
        return corpse != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (stalled) return false;
        if (patient != null) {
            return patient.isAlive() && patient.getHealth() < patient.getMaxHealth()
                && medic.distanceToSqr(patient) < 34.0D * 34.0D;
        }
        return corpse != null && corpse.isAlive() && (!corpse.isPassenger() || corpse.getVehicle() == medic)
            && !medic.isPassenger() && medic.distanceToSqr(corpse) < 36.0D * 36.0D;
    }

    @Override
    public void start() {
        stalled = false;
        walkingTo = null;
        if (medic.getVehicle() instanceof CarEntity veh) veh.parkNow();
    }

    private boolean canRetry(net.minecraft.world.entity.Entity e) {
        return medic.tickCount >= retryAfter || !e.getUUID().equals(unreachable);
    }

    private void approach(net.minecraft.world.entity.Entity goal, double speed) {
        int now = medic.tickCount;
        double d = medic.distanceTo(goal);
        if (walkingTo != goal || d < bestDistance - 0.5) {
            if (walkingTo != goal) nextPath = now;
            walkingTo = goal; bestDistance = d; lastProgress = now;
        } else if (now - lastProgress >= 80) {
            unreachable = (patient != null ? patient : corpse).getUUID();
            retryAfter = now + 300;
            stalled = true;
            return;
        }
        if (now >= nextPath) {
            nextPath = now + 16;
            medic.getNavigation().moveTo(goal, speed);
        }
    }

    @Override
    public void stop() {
        medic.getNavigation().stop();
        if (corpse != null && corpse.getVehicle() == medic) corpse.stopRiding();
        patient = null;
        corpse = null;
        ambulance = null;
    }

    @Override
    public void tick() {
        if (!(medic.level() instanceof ServerLevel level)) return;
        if (patient != null) {
            if (medic.getVehicle() instanceof CarEntity veh) veh.parkNow();
            medic.getLookControl().setLookAt(patient, 30.0F, 30.0F);
            if (medic.distanceToSqr(patient) > 7.5D || !medic.hasLineOfSight(patient)) {
                approach(patient, 1.35D);
                return;
            }
            medic.getNavigation().stop();
            if (--healCooldown <= 0) {
                healCooldown = 18;
                medic.swing(InteractionHand.MAIN_HAND);
                patient.heal(6.0F);
                if (patient.isOnFire()) patient.clearFire();
                level.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 1.5D, patient.getZ(), 6, 0.35, 0.35, 0.35, 0.02);
                level.playSound(null, patient.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.7F, 1.3F);
            }
            return;
        }
        if (corpse == null || !corpse.isAlive()) return;
        // Phase A: walk to corpse and lift it onto the medic
        if (corpse.getVehicle() != medic) {
            medic.getLookControl().setLookAt(corpse, 30.0F, 30.0F);
            if (medic.distanceToSqr(corpse) > 6.25D) {
                approach(corpse, 1.25D);
                return;
            }
            medic.swing(InteractionHand.MAIN_HAND);
            corpse.startRiding(medic, true);
            level.playSound(null, medic.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 0.9F, 0.85F);
            return;
        }
        // Phase B: carry the corpse to the nearest ambulance and drive back to the hospital!
        if (ambulance == null || !ambulance.isAlive() || !ambulance.isFreeForNpc()) {
            ambulance = level.getEntitiesOfClass(CarEntity.class, medic.getBoundingBox().inflate(42.0D),
                e -> e.getModel().id.equals("ambulance") && e.isFreeForNpc()).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(medic))).orElse(null);
        }
        if (ambulance == null) {
            // No ambulance nearby: bag and clear body after carrying it aside
            corpse.stopRiding();
            corpse.collect();
            corpse = null;
            return;
        }
        if (medic.distanceToSqr(ambulance) > 12.0D) {
            approach(ambulance, 1.15D);
            return;
        }
        // Load corpse into ambulance, board it, and drive to the hospital!
        corpse.stopRiding();
        medic.swing(InteractionHand.MAIN_HAND);
        medic.startRiding(ambulance, true);
        corpse.startRiding(ambulance, true);
        // The scene is served. Do not let RespondToCallGoal turn the loaded ambulance back around.
        if (medic.getVehicle() == ambulance && corpse.getVehicle() == ambulance) medic.clearRespond();
        CityData cd = CityData.get(level.getServer());
        int idx = cd.nearestCity(Levels.dimOf(level), medic.position(), 500.0D);
        BlockPos dest = ambulance.getHomePos();
        if (dest == null && idx >= 0) dest = CityLayout.of(cd.cities.get(idx)).serviceSpot(DispatchType.MEDIC);
        if (dest != null) {
            ambulance.setHomePos(dest);
            ambulance.startRoute(level, Vec3.atBottomCenterOf(dest));
        }
        corpse = null;
        ambulance = null;
    }
}

package com.maniaccity.entity.goal;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.InvestigationMechanic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** Police: hunt wanted players (and framed citizens) and arrest them on contact. */
public class ArrestGoal extends Goal {
    private final CitizenEntity cop;
    @Nullable private LivingEntity target;
    private int cooldown;
    private int recalc;
    private int shootCooldown;

    public ArrestGoal(CitizenEntity cop) {
        this.cop = cop;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(cop.level() instanceof ServerLevel level)) return false;
        cooldown = 10;
        if (cop.isBound() || com.maniaccity.mechanic.CityForces.regrouping(cop)) return false;
        CityData data = CityData.get(level.getServer());

        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        var pursuit = data.calls.stream().filter(c -> c.id.equals(cop.getRespondCall()) && c.suspect != null && !c.resolved)
            .findFirst().orElse(null);
        if (pursuit != null) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(pursuit.suspect);
            double handoff = cop.isPassenger() ? 22 : 40;
            if (p == null || p.level() != level || cop.distanceToSqr(p) > handoff * handoff
                || !com.maniaccity.mechanic.DispatchMechanic.canPursue(data, p)) return false;
            target = p;
            return true;
        }
        if (approachingCall()) return false;
        for (ServerPlayer p : level.players()) {
            if (!com.maniaccity.mechanic.DispatchMechanic.canPursue(data, p)) continue;
            double d = cop.distanceToSqr(p);
            if (d > 32.0D * 32.0D) continue;
            if (d > 16.0D * 16.0D && !cop.hasLineOfSight(p)) continue;
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        if (best == null) {
            for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, cop.getBoundingBox().inflate(40.0D))) {
                if (c == cop || !c.isAlive() || c.getProfession().isLaw()) continue;
                boolean isBandit = c.getProfession() == com.maniaccity.library.Professions.BANDIT;
                if (isBandit && com.maniaccity.mechanic.CityForces.regrouping(c)) continue;
                if (!isBandit && data.suspicionOf(c.getUUID()) < Tuning.CITIZEN_ARREST_SUSPICION) continue;
                double d = cop.distanceToSqr(c);
                if (d < bestD) {
                    bestD = d;
                    best = c;
                }
            }
        }
        target = best;
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (target == null || !target.isAlive() || target.level() != cop.level() || cop.isBound()
            || cop.distanceToSqr(target) > 48.0D * 48.0D) return false;
        if (com.maniaccity.mechanic.CityForces.regrouping(cop) || target instanceof CitizenEntity c && com.maniaccity.mechanic.CityForces.regrouping(c)) return false;
        if (target instanceof ServerPlayer p && cop.level() instanceof ServerLevel level) {
            return com.maniaccity.mechanic.DispatchMechanic.canPursue(CityData.get(level.getServer()), p);
        }
        return !approachingCall();
    }

    private boolean approachingCall() {
        var scene=cop.getRespondPos();
        return scene!=null && cop.distanceToSqr(scene) > (cop.isPassenger()?RespondToCallGoal.PARK_DISTANCE_SQR:22*22);
    }

    @Override
    public void start() {
        recalc = 0;
        if (cop.getVehicle() instanceof com.maniaccity.entity.CarEntity veh) veh.parkNow();
        else if (cop.isPassenger()) cop.stopRiding();
    }

    @Override
    public void stop() {
        cop.getNavigation().stop();
        cop.setAggressive(false);
        cop.gesture(CitizenEntity.GESTURE_NONE, 0);
        target = null;
    }

    @Override
    public void tick() {
        if (target == null) return;
        cop.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--recalc <= 0) {
            recalc = 8;
            cop.getNavigation().moveTo(target, 1.38D);
        }
        if (cop.getVehicle() instanceof com.maniaccity.entity.CarEntity veh && cop.distanceToSqr(target) < 22.0D * 22.0D) {
            veh.parkNow();
        }
        double distSq = cop.distanceToSqr(target);
        boolean hasGun = cop.getMainHandItem().getItem() instanceof com.maniaccity.item.GunItem;
        if (!(target instanceof ServerPlayer) && hasGun && distSq > 6.25D && distSq < 28.0D * 28.0D && cop.hasLineOfSight(target)
            && cop.level() instanceof ServerLevel sl) {
            cop.setAggressive(true);
            cop.gesture(CitizenEntity.GESTURE_AIM, 30);
            if (--shootCooldown <= 0) {
                boolean smg = cop.getMainHandItem().is(com.maniaccity.registry.ModItems.SUBMACHINE_GUN.get());
                shootCooldown = smg ? 7 : 14;
                com.maniaccity.item.GunItem.fireNpc(sl, cop, target, smg ? 11.0F : 14.0F, smg ? 5.0F : 7.0F, smg ? 0.09D : 0.06D);
            }
        }
        if (distSq < 3.2D * 3.2D && cop.hasLineOfSight(target)
            && cop.level() instanceof ServerLevel level) {
            cop.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if (target instanceof ServerPlayer sp) {
                InvestigationMechanic.arrestPlayer(level, sp, cop);
                target = null;
            } else if (target instanceof CitizenEntity c) {
                if (c.getProfession() == com.maniaccity.library.Professions.BANDIT && c.getHealth() > 10.0F) {
                    // Subdue resisting bandit before arresting
                    boolean baton = com.maniaccity.item.PoliceBatonItem.isBaton(cop.getMainHandItem());
                    c.hurt(cop.damageSources().mobAttack(cop), baton ? com.maniaccity.item.PoliceBatonItem.DAMAGE : 7.0F);
                    if (baton) cop.getMainHandItem().getItem().hurtEnemy(cop.getMainHandItem().copy(), c, cop);
                    recalc = 6;
                } else {
                    InvestigationMechanic.arrestCitizen(level, c, cop);
                    target = null;
                }
            }
        }
    }
}

package com.maniaccity.entity.goal;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.item.GunItem;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.CityProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Armed ghetto/poor-district stickup event:
 * A bandit stops the player at gunpoint and demands $300. The player can click [Pay] or [Refuse] in chat
 * (via /city mug pay|refuse). Refusing, running away, attacking, or stalling causes the bandit to open lethal fire!
 */
public class RobGoal extends Goal {
    private static final int DEMAND = 300;
    private static final Map<UUID, RobGoal> ACTIVE = new ConcurrentHashMap<>();

    private final CitizenEntity thug;
    @Nullable private ServerPlayer target;
    @Nullable private CitizenEntity copTarget;
    private int cooldown, flee, standoffTicks, shootCooldown;
    private boolean hostile;

    public RobGoal(CitizenEntity thug) {
        this.thug = thug;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Called by /city mug pay | refuse when the player responds to an active armed stickup. */
    public static boolean respond(ServerPlayer sp, boolean pay) {
        RobGoal g = ACTIVE.get(sp.getUUID());
        if (g == null || !g.thug.isAlive() || g.target != sp) return false;
        if (pay) {
            long taken = Economy.takeUpTo(sp, DEMAND);
            sp.sendSystemMessage(Component.translatable("msg.maniaccity.mug_paid", taken).withStyle(ChatFormatting.YELLOW));
            ACTIVE.remove(sp.getUUID());
            g.thug.gesture(CitizenEntity.GESTURE_NONE, 0);
            g.flee = 140;
            g.cooldown = 1200;
            g.hostile = false;
        } else {
            sp.sendSystemMessage(Component.translatable("msg.maniaccity.mug_shoot").withStyle(ChatFormatting.RED));
            g.hostile = true;
            g.shootCooldown = 0;
        }
        return true;
    }

    private boolean inBadDistrict(ServerLevel level) {
        CityData cd = CityData.get(level.getServer());
        int idx = cd.nearestCity(Levels.dimOf(level), thug.position(), 360.0D);
        if (idx < 0) return false;
        CityInfo info = cd.cities.get(idx);
        int col = Math.floorDiv((int) thug.getX() - info.ox(), CityLayout.PITCH);
        int row = Math.floorDiv((int) thug.getZ() - info.oz(), CityLayout.PITCH);
        CityLayout l = CityLayout.of(info);
        if (l.lot(col, row) == CityLayout.LotKind.GHETTO) return true;
        return CityProfile.of(info).lotWealth(col, row) == 0;
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(thug.level() instanceof ServerLevel level)) return false;
        cooldown = 18;
        if (com.maniaccity.mechanic.CityForces.regrouping(thug)) return false;
        copTarget = null;
        // 1. Fight back against raiding police OR rival street gang members on sight!
        int myGang = thug.getGang();
        for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, thug.getBoundingBox().inflate(20.0D),
            e -> e != thug && e.isAlive() && !com.maniaccity.mechanic.CityForces.regrouping(e) && thug.hasLineOfSight(e)
                && (e.getProfession().isLaw()
                    || (myGang > 0 && e.getProfession() == com.maniaccity.library.Professions.BANDIT && e.getGang() > 0 && e.getGang() != myGang)))) {
            copTarget = c;
            target = null;
            return true;
        }
        // 2. Otherwise, mug a survival player in a ghetto/poor district
        if (!inBadDistrict(level)) return false;
        Player p = level.getNearestPlayer(thug, 13.0D);
        if (!(p instanceof ServerPlayer sp) || sp.isSpectator() || sp.isCreative() || !thug.hasLineOfSight(sp)) return false;
        if (ACTIVE.containsKey(sp.getUUID())) return false;
        target = sp;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (flee > 0) return true;
        if (com.maniaccity.mechanic.CityForces.regrouping(thug)) return false;
        if (copTarget != null) return copTarget.isAlive() && !com.maniaccity.mechanic.CityForces.regrouping(copTarget) && thug.distanceToSqr(copTarget) < 26.0D * 26.0D;
        return target != null && target.isAlive() && thug.distanceToSqr(target) < 28.0D * 28.0D;
    }

    @Override
    public void start() {
        flee = 0;
        standoffTicks = 220; // 11 seconds to pay before bandit opens lethal fire
        shootCooldown = 0;
        hostile = false;
        if (target != null) {
            ACTIVE.put(target.getUUID(), this);
            thug.gesture(CitizenEntity.GESTURE_AIM, 240);
            thug.level().playSound(null, thug.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.HOSTILE, 1.2F, 0.7F);
            MutableComponent payBtn = Component.translatable("msg.maniaccity.mug_pay_btn", DEMAND)
                .withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/city mug pay")));
            MutableComponent refBtn = Component.translatable("msg.maniaccity.mug_refuse_btn")
                .withStyle(s -> s.withColor(ChatFormatting.RED).withBold(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/city mug refuse")));
            target.sendSystemMessage(Component.translatable("msg.maniaccity.mug_demand", DEMAND)
                .withStyle(ChatFormatting.RED).append(" ").append(payBtn).append(" ").append(refBtn));
        }
    }

    @Override
    public void tick() {
        if (!(thug.level() instanceof ServerLevel sl)) return;
        if (copTarget != null) {
            thug.setAggressive(true);
            thug.getLookControl().setLookAt(copTarget, 40.0F, 40.0F);
            thug.gesture(CitizenEntity.GESTURE_AIM, 30);
            double dSq = thug.distanceToSqr(copTarget);
            if (dSq > 144.0D && thug.tickCount % 8 == 0) thug.getNavigation().moveTo(copTarget, 1.25D);
            else thug.getNavigation().stop();
            if (--shootCooldown <= 0 && thug.hasLineOfSight(copTarget)) {
                shootCooldown = 16;
                GunItem.fireNpc(sl, thug, copTarget, 10.0F, 5.0F, 0.08D);
            }
            return;
        }
        if (target == null) return;
        if (flee > 0) {
            flee--;
            if (thug.tickCount % 10 == 0) {
                Vec3 away = thug.position().subtract(target.position()).normalize().scale(14.0D).add(thug.position());
                thug.getNavigation().moveTo(away.x, away.y, away.z, 1.35D);
            }
            return;
        }
        thug.getLookControl().setLookAt(target, 40.0F, 40.0F);
        thug.gesture(CitizenEntity.GESTURE_AIM, 30);
        double dSq = thug.distanceToSqr(target);

        if (!hostile) {
            // Keep intimidating distance (~5 blocks) while aiming at player
            if (dSq > 36.0D && thug.tickCount % 8 == 0) thug.getNavigation().moveTo(target, 1.15D);
            else thug.getNavigation().stop();
            // If player runs away (>14 blocks), attacks the bandit, or stalls until timer expires -> OPEN FIRE!
            if (dSq > 14.0D * 14.0D || thug.getLastHurtByMob() == target || --standoffTicks <= 0) {
                hostile = true;
                target.sendSystemMessage(Component.translatable("msg.maniaccity.mug_shoot").withStyle(ChatFormatting.RED));
            }
            return;
        }

        // Hostile: lethal firearm execution!
        if (dSq > 100.0D && thug.tickCount % 8 == 0) thug.getNavigation().moveTo(target, 1.35D);
        else thug.getNavigation().stop();
        if (--shootCooldown <= 0 && thug.hasLineOfSight(target)) {
            shootCooldown = 14;
            GunItem.fireNpc(sl, thug, target, 24.0F, 14.0F, 0.03D);
        }
    }

    @Override
    public void stop() {
        if (target != null) ACTIVE.remove(target.getUUID(), this);
        thug.setAggressive(false);
        thug.gesture(CitizenEntity.GESTURE_NONE, 0);
        target = null;
        copTarget = null;
        flee = 0;
        hostile = false;
    }
}

package com.maniaccity.entity.goal;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.util.LosHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * A hidden killer living among the citizens. At night, when nobody is watching, he stalks the nearest
 * civilian, strikes, and (usually) buries the body. Witnesses and discovered evidence feed the normal
 * investigation system, so police can catch him like any player.
 */
public class ManiacGoal extends Goal {
    private final CitizenEntity maniac;
    @Nullable private CitizenEntity target;
    private int giveUp;
    private long cooldownUntil;

    public ManiacGoal(CitizenEntity maniac) {
        this.maniac = maniac;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private static boolean night(ServerLevel level) {
        long t = level.getDayTime() % 24000L;
        return t > 13000L && t < 23000L;
    }

    private boolean observed(ServerLevel level) {
        if (!level.getEntitiesOfClass(CitizenEntity.class, maniac.getBoundingBox().inflate(Tuning.WITNESS_RADIUS),
            c -> c != maniac && c != target && c.isAlive() && LosHelper.canSee(c, maniac.getEyePosition(), Tuning.WITNESS_RADIUS)).isEmpty()) {
            return true;
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(maniac) < (double) Tuning.WITNESS_RADIUS * Tuning.WITNESS_RADIUS
                && !p.isSpectator() && LosHelper.canSee(p, maniac.getEyePosition(), Tuning.WITNESS_RADIUS)) return true;
        }
        return false;
    }

    @Override
    public boolean canUse() {
        if (!(maniac.level() instanceof ServerLevel level) || maniac.isResponding()) return false;
        if (level.getGameTime() < cooldownUntil || !night(level) || maniac.getRandom().nextInt(100) != 0) return false;
        if (maniac.getProfession().isLaw()) return false;
        List<CitizenEntity> list = level.getEntitiesOfClass(CitizenEntity.class, maniac.getBoundingBox().inflate(28.0D),
            c -> c != maniac && c.isAlive() && !c.getProfession().isLaw() && !c.isManiac());
        target = list.stream().min((a, b) -> Double.compare(a.distanceToSqr(maniac), b.distanceToSqr(maniac))).orElse(null);
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive() && giveUp > 0;
    }

    @Override
    public void start() {
        giveUp = 1200;
    }

    @Override
    public void stop() {
        target = null;
        maniac.getNavigation().stop();
        if (maniac.level() instanceof ServerLevel level) cooldownUntil = level.getGameTime() + 6000L + maniac.getRandom().nextInt(6000);
    }

    @Override
    public void tick() {
        giveUp--;
        if (target == null || !(maniac.level() instanceof ServerLevel level)) return;
        maniac.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (maniac.distanceToSqr(target) > 4.0D) {
            if (maniac.tickCount % 10 == 0) maniac.getNavigation().moveTo(target, 1.0D);
            return;
        }
        if (observed(level)) { // somebody is looking: pretend nothing, try again later
            giveUp = 0;
            return;
        }
        LivingEntity victim = target;
        victim.hurt(level.damageSources().mobAttack(maniac), 1000.0F);
        giveUp = 0;
        if (maniac.getRandom().nextFloat() < 0.6f) bury(level, victim);
    }

    private void bury(ServerLevel level, LivingEntity victim) {
        AABB box = victim.getBoundingBox().inflate(2.0D);
        for (CorpseEntity corpse : level.getEntitiesOfClass(CorpseEntity.class, box)) {
            if (corpse.getEvidenceId() == null) continue;
            Evidence ev = CityData.get(level.getServer()).evidence.get(corpse.getEvidenceId());
            if (ev == null) continue;
            ev.type = EvidenceTypes.GRAVE.id();
            ev.exposed = false;
            ev.reported = false;
            ev.discovered = false;
            corpse.discard();
            CityData.get(level.getServer()).setDirty();
        }
    }
}

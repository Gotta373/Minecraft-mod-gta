package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Evidences;
import com.maniaccity.util.LosHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

/**
 * Violence is only noticed by eyes. Witnesses report later (and only if they are still alive),
 * so nobody gets a wanted level the instant a victim drops.
 */
public class WitnessMechanic extends BaseMechanic {
    // Weak keys let unloaded victims go; expired attacker entries are removed on the next hit.
    private final java.util.Map<CitizenEntity, java.util.Map<java.util.UUID, Long>> assaultReports = new java.util.WeakHashMap<>();

    public WitnessMechanic() {
        super("witness");
    }

    /** The killer may be a player or a maniac citizen; null for anything else (zombies, fall damage...). */
    private static Entity killerOf(net.minecraft.world.damagesource.DamageSource src) {
        Entity e = src.getEntity();
        if (e instanceof ServerPlayer) return e;
        if (e instanceof CitizenEntity c && c.isManiac()) return e;
        return null;
    }

    private static List<CitizenEntity> witnesses(ServerLevel level, CitizenEntity victim, Entity culprit) {
        return level.getEntitiesOfClass(CitizenEntity.class, victim.getBoundingBox().inflate(Tuning.WITNESS_RADIUS),
            c -> c != victim && c != culprit && c.isAlive() && LosHelper.canSee(c, culprit.getEyePosition(), Tuning.WITNESS_RADIUS));
    }

    public static void reportIfSeen(ServerLevel level, Entity actor, float weight) {
        var watchers = level.getEntitiesOfClass(CitizenEntity.class, actor.getBoundingBox().inflate(Tuning.WITNESS_RADIUS),
            c -> c.isAlive() && !c.isBound() && LosHelper.canSee(c, actor.getEyePosition(), Tuning.WITNESS_RADIUS));
        if (!watchers.isEmpty()) InvestigationMechanic.schedule(level, watchers.get(0), null, actor.getUUID(), weight);
    }

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof CitizenEntity victim) || victim.level().isClientSide) return;
        Entity k = killerOf(event.getSource());
        if (k == null) return;
        ServerLevel level = (ServerLevel) victim.level();
        if (k instanceof ServerPlayer p) victim.addTrust(p.getUUID(), -100f);
        float mult = victim.getProfession().isFamous() ? Tuning.FAMOUS_REPORT_MULT : 1f;
        boolean masked = k instanceof ServerPlayer mp && mp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof com.maniaccity.item.ClothingItem ci && ci.masks();
        CitizenEntity witness = null;
        if (event.getAmount() < victim.getHealth() && !victim.isSleeping() && victim.hasLineOfSight(k)) {
            witness = victim;
        } else {
            witness = witnesses(level, victim, k).stream()
                .filter(w -> !w.isBound() && w.getProfession() != com.maniaccity.library.Professions.BUM)
                .filter(w -> !masked || level.random.nextFloat() >= 0.6f)
                .min(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(victim))).orElse(null);
        }
        if (witness == null || event.getAmount() >= victim.getHealth()) return;
        long now = level.getGameTime();
        var recent = assaultReports.computeIfAbsent(victim, ignored -> new java.util.HashMap<>());
        recent.values().removeIf(t -> t <= now);
        if (recent.putIfAbsent(k.getUUID(), now + 200L) != null) return;
        InvestigationMechanic.schedule(level, witness, null, k.getUUID(), 24f * mult);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CitizenEntity victim) || victim.level().isClientSide) return;
        ServerLevel level = (ServerLevel) victim.level();
        CityData data = CityData.get(level.getServer());
        long now = level.getGameTime();
        Entity killer = killerOf(event.getSource());

        data.markDead(victim.getUUID(), now);
        data.suspicion.remove(victim.getUUID());

        // Disease and the state's own shooting (see civic/Decay): the body lies where it fell, but nobody is to blame, so there is
        // no evidence, no blood and no witnesses to report anything.
        if (victim.getPersistentData().getBoolean("civic_natural")) {
            CorpseEntity body = ModEntities.CORPSE.get().create(level);
            if (body != null) {
                body.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
                body.setProfessionId(victim.getProfession().id().toString());
                body.setSkin(victim.getSkin());
                body.setLook(victim.getLook());
                body.setVictimName(victim.getBaseName());
                body.setVictimId(victim.getUUID());
                level.addFreshEntity(body);
            }
            return;
        }

        // Corpse entity + its evidence record.
        Evidence ev = Evidences.create(level, EvidenceTypes.CORPSE, victim.position(),
            victim.getUUID(), killer == null ? null : killer.getUUID());
        ev.label = victim.getBaseName();
        boolean famous = victim.getProfession().isFamous();
        if (famous) ev.weightOverride = Tuning.FAMOUS_CORPSE_WEIGHT;
        CorpseEntity corpse = ModEntities.CORPSE.get().create(level);
        if (corpse != null) {
            corpse.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
            corpse.setProfessionId(victim.getProfession().id().toString());
            corpse.setSkin(victim.getSkin());
            corpse.setLook(victim.getLook());
            corpse.setVictimName(victim.getBaseName());
            corpse.setVictimId(victim.getUUID());
            corpse.setEvidenceId(ev.id);
            level.addFreshEntity(corpse);
        }

        BloodMechanic.spill(level, victim.blockPosition(), victim.getUUID(), killer == null ? null : killer.getUUID(), 3);

        if (killer != null) {
            if (killer instanceof ServerPlayer kp) BloodMechanic.markBloody(kp, Tuning.BLOODY_TICKS);
            // One report per incident; the corpse can still be investigated separately.
            witnesses(level, victim, killer).stream()
                .filter(w -> !w.isBound() && w.getProfession() != com.maniaccity.library.Professions.BUM)
                .min(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(victim)))
                .ifPresent(w -> InvestigationMechanic.schedule(level, w, ev, killer.getUUID(),
                    45f * (famous ? Tuning.FAMOUS_REPORT_MULT : 1f)));
        }
        if (famous) SocialMechanic.celebrityDied(level, victim);
    }
}

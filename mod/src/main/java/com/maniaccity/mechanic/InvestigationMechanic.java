package com.maniaccity.mechanic;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.api.EvidenceType;
import com.maniaccity.data.CaseFile;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CitizenRecord;
import com.maniaccity.data.Evidence;
import com.maniaccity.data.PendingReport;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.item.ButcherBagItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Levels;
import com.maniaccity.util.Locker;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The heart of the law system: delivers witness reports, analyses evidence, raises and lowers suspicion,
 * announces wanted stars, and handles arrests. Wanted stars are derived from pooled suspicion.
 */
public class InvestigationMechanic extends BaseMechanic {
    private final Map<UUID, Integer> lastStars = new HashMap<>();
    private final Map<UUID, Long> starGraceUntil = new HashMap<>();

    public InvestigationMechanic() {
        super("investigation");
    }

    // ---- API used by other mechanics and goals ----

    /** A witness will pass this on to the police after a delay (if they are still alive then). */
    public static void schedule(ServerLevel level, CitizenEntity witness, @Nullable Evidence ev,
                                @Nullable UUID culprit, float suspicion) {
        CityData data = CityData.get(level.getServer());
        float s = suspicion;
        if (culprit != null) {
            // People who like you find it hard to believe the worst of you.
            s *= 1f - witness.getTrust(culprit) / 200f;
        }
        int span = Math.max(1, Tuning.REPORT_DELAY_MAX - Tuning.REPORT_DELAY_MIN);
        long due = level.getGameTime() + Tuning.REPORT_DELAY_MIN + witness.getRandom().nextInt(span);
        if (culprit != null && !witness.getProfession().isLaw() && !culprit.equals(witness.getBoss())) {
            ServerPlayer sp = level.getServer().getPlayerList().getPlayer(culprit);
            if (sp != null) due = SocialMechanic.tryWitnessBlackmail(level, sp, witness, s, due);
        }
        data.reports.add(new PendingReport(witness.getUUID(), ev == null ? null : ev.id, culprit, s, due));
        data.setDirty();
    }

    /** Called by police/detectives after examining evidence for a while. */
    public static void analyze(ServerLevel level, Evidence e, CitizenEntity officer) {
        CityData data = CityData.get(level.getServer());
        e.analyzed = true;
        EvidenceType t = EvidenceTypes.REGISTRY.get(e.type);
        if (t != null && e.culprit != null) {
            float chance = Math.min(0.95f, t.clueChance() * officer.getProfession().investigationSkill());
            if (level.random.nextFloat() < chance) {
                float w = e.weightOverride >= 0f ? e.weightOverride : t.suspicionWeight();
                data.addSuspicion(e.culprit, w);
                ManiacCity.LOGGER.debug("Clue found in {} -> suspicion +{} on {}", e.type, w, e.culprit);
            }
        }
        data.setDirty();
    }

    public static void arrestPlayer(ServerLevel level, ServerPlayer p, CitizenEntity cop) {
        CityData data = CityData.get(level.getServer());
        if (!DispatchMechanic.canPursue(data, p)) return;
        p.stopRiding();
        data.reports.removeIf(report -> p.getUUID().equals(report.culprit()));
        float strength = data.suspicionOf(p.getUUID());
        data.setSuspicion(p.getUUID(), 0f);
        data.closeCasesFor(p.getUUID());
        Locker.confiscate(data, p);
        p.removeAllEffects();
        p.displayClientMessage(Component.translatable("msg.maniaccity.arrested"), false);
        level.playSound(null, p.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 1.0F, 0.7F);
        TrialMechanic.openForPlayer(level, p, strength);
        data.setDirty();
    }

    public static void arrestCitizen(ServerLevel level, CitizenEntity c, CitizenEntity cop) {
        if (!c.isAlive()) return;
        CityData data = CityData.get(level.getServer());
        float strength = data.suspicionOf(c.getUUID());
        data.closeCasesFor(c.getUUID());
        data.suspicion.remove(c.getUUID());
        data.citizens.remove(c.getUUID());
        TrialMechanic.openForCitizen(level, c, strength);
        Component msg = Component.translatable("msg.maniaccity.citizen_arrested", c.getBaseName());
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(c) < 64.0D * 64.0D) p.displayClientMessage(msg, false);
        }
        level.playSound(null, c.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.NEUTRAL, 1.0F, 0.7F);
        c.discard();
        data.setDirty();
    }

    // ---- tick ----

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        CityData data = CityData.get(server);
        deliverReports(server, data, now);
        announceStars(server, data, now);
        if (now % 200 == 0) {
            decay(server, data, now);
            closeStaleCases(data, now);
        }
        starGraceUntil.values().removeIf(until -> until <= now);
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        lastStars.clear();
        starGraceUntil.clear();
    }

    private void deliverReports(MinecraftServer server, CityData data, long now) {
        List<PendingReport> postponed = new ArrayList<>();
        boolean dirty = false;
        Iterator<PendingReport> it = data.reports.iterator();
        while (it.hasNext()) {
            PendingReport r = it.next();
            if (r.due() > now) continue;
            it.remove();
            dirty = true;
            CitizenRecord rec = data.citizens.get(r.witness());
            if (rec != null && rec.dead) continue; // the witness was silenced

            Entity w = Levels.findEntity(server, r.witness());
            if (w == null || !w.isAlive()) {
                if (r.retries() < 120) {
                    postponed.add(new PendingReport(r.witness(), r.evidenceId(), r.culprit(), r.suspicion(), now + 200L, r.retries() + 1));
                }
                continue;
            }
            if (r.evidenceId() != null) {
                Evidence ev = data.evidence.get(r.evidenceId());
                if (ev != null && !ev.destroyed) {
                    ev.reported = true;
                    ev.discovered = true;
                    data.openOrAttach(ev, now);
                }
            }
            Dispatcher.call((ServerLevel) w.level(), DispatchType.POLICE, w.position(), null);
            if (r.culprit() != null && r.suspicion() > 0f
                && !data.trials.containsKey(r.culprit()) && !data.jail.containsKey(r.culprit())) {
                data.addSuspicion(r.culprit(), r.suspicion());
            }
        }
        data.reports.addAll(postponed);
        if (dirty) data.setDirty();
    }

    /**
     * Wanted stars fade with time instead of staying until the player returns to a city (it was 1 point a minute, i.e.
     * half an hour per star). Now 6 points a minute in town and three times faster far from any city: a chase that
     * ends in the wilderness is forgotten sooner. Called every 10 seconds.
     */
    private void decay(MinecraftServer server, CityData data, long now) {
        for (UUID id : new ArrayList<>(data.suspicion.keySet())) {
            if (starGraceUntil.getOrDefault(id, 0L) > now) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && data.calls.stream().filter(c -> id.equals(c.suspect) && !c.resolved)
                .flatMap(c -> c.responders.stream()).anyMatch(officer ->
                    p.serverLevel().getEntity(officer) instanceof CitizenEntity cop && cop.distanceToSqr(p) <= 48 * 48
                        && cop.hasLineOfSight(p))) continue;
            float perMinute = Tuning.SUSPICION_DECAY_PER_MINUTE;
            if (p != null && data.nearestCity(com.maniaccity.util.Levels.dimOf(p.level()), p.position(), Tuning.FAR_FROM_CITY) < 0) {
                perMinute = Tuning.SUSPICION_DECAY_FAR_PER_MINUTE;
            }
            data.setSuspicion(id, data.suspicionOf(id) - perMinute / 6.0f);
        }
    }

    private void closeStaleCases(CityData data, long now) {
        for (CaseFile c : data.cases.values()) {
            if (c.closed || now - c.opened < 6000L) continue;
            boolean pending = false;
            for (Evidence e : data.evidence.values()) {
                if (c.id.equals(e.caseId) && !e.destroyed && !e.analyzed) {
                    pending = true;
                    break;
                }
            }
            if (!pending) {
                c.closed = true;
                data.setDirty();
            }
        }
    }

    private void announceStars(MinecraftServer server, CityData data, long now) {
        lastStars.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int stars = data.stars(p.getUUID());
            int before = lastStars.getOrDefault(p.getUUID(), 0);
            if (stars == before) continue;
            if (stars > before) starGraceUntil.put(p.getUUID(), now + 600L);
            lastStars.put(p.getUUID(), stars);
            if (stars == 0) {
                p.displayClientMessage(Component.translatable("msg.maniaccity.wanted_cleared"), true);
            } else {
                String bar = "★".repeat(stars) + "☆".repeat(5 - stars);
                p.displayClientMessage(Component.translatable("msg.maniaccity.wanted", bar), true);
            }
        }
    }
}

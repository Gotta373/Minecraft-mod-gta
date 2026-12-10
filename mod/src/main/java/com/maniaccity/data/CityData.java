package com.maniaccity.data;

import com.maniaccity.Tuning;
import com.maniaccity.api.BusinessType;
import com.maniaccity.dispatch.DispatchCall;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Global state of the city simulation: evidence, cases, suspicion, citizen records, pending reports. */
public class CityData extends SavedData {
    private static final String NAME = "maniaccity_city";

    public final Map<UUID, Evidence> evidence = new LinkedHashMap<>();
    public final Map<UUID, CaseFile> cases = new LinkedHashMap<>();
    /** Suspicion by subject (player or citizen UUID). Stars are derived from it. */
    public final Map<UUID, Float> suspicion = new HashMap<>();
    public final Map<UUID, CitizenRecord> citizens = new HashMap<>();
    public final List<PendingReport> reports = new ArrayList<>();
    /** Active business terminals. Not saved: block entities re-register when they load. */
    public final List<BusinessSite> businesses = new ArrayList<>();

    /** Generated cities (saved). Queued by worldgen and registered on the main thread. */
    public final List<CityInfo> cities = new ArrayList<>();
    /** Chunks already built for cities (both worldgen & outer-chunk expansion), keyed as dim|cx|cz. */
    public final java.util.Set<String> builtChunks = new java.util.HashSet<>();
    public final java.util.Set<String> streetResidents = new java.util.HashSet<>();
    public boolean isChunkBuilt(String key) { return builtChunks.contains(key); }
    public void markChunkBuilt(String key) { if (builtChunks.add(key)) setDirty(); }
    /** Court cases by defendant. */
    public final Map<UUID, Trial> trials = new LinkedHashMap<>();
    /** Convicted players currently serving time. */
    public final Map<UUID, JailTerm> jail = new HashMap<>();
    /** Belongings confiscated at arrest, returned on release. */
    public final Map<UUID, ListTag> lockers = new HashMap<>();
    /** Open emergency calls. Not saved. */
    public final List<DispatchCall> calls = new ArrayList<>();

    public record BusinessSite(String dim, BlockPos pos, BusinessType type, UUID owner) {}

    public static CityData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(CityData::load, CityData::new, NAME);
    }

    // ---- cities ----
    public int addCity(CityInfo c) {
        for (int i = 0; i < cities.size(); i++) {
            if (cities.get(i).same(c)) return i;
        }
        cities.add(c);
        setDirty();
        return cities.size() - 1;
    }

    /** Index of the nearest city whose center is within maxDist, or -1. */
    public int nearestCity(String dim, Vec3 pos, double maxDist) {
        int best = -1;
        double bestD = maxDist * maxDist;
        for (int i = 0; i < cities.size(); i++) {
            CityInfo c = cities.get(i);
            if (!c.dim().equals(dim)) continue;
            double d = c.center().distanceToSqr(pos);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    // ---- evidence ----
    public void addEvidence(Evidence e) {
        evidence.put(e.id, e);
        setDirty();
    }

    public void destroy(@Nullable UUID id) {
        if (id == null) return;
        Evidence e = evidence.get(id);
        if (e != null) {
            e.destroyed = true;
            setDirty();
        }
    }

    public void destroyAt(String dim, BlockPos pos, ResourceLocation type) {
        for (Evidence e : evidence.values()) {
            if (!e.destroyed && e.type.equals(type) && e.dim.equals(dim)
                && Math.floor(e.x) == pos.getX() && Math.floor(e.y) == pos.getY() && Math.floor(e.z) == pos.getZ()) {
                e.destroyed = true;
            }
        }
        setDirty();
    }

    // ---- suspicion ----
    public float suspicionOf(UUID id) { return suspicion.getOrDefault(id, 0f); }

    public void addSuspicion(UUID id, float delta) {
        setSuspicion(id, suspicionOf(id) + delta);
    }

    public void setSuspicion(UUID id, float value) {
        if (value <= 0f) suspicion.remove(id); else suspicion.put(id, value);
        setDirty();
    }

    public int stars(UUID id) {
        float s = suspicionOf(id);
        int n = 0;
        for (float t : Tuning.STAR_THRESHOLDS) if (s >= t) n++;
        return n;
    }

    // ---- cases ----
    public boolean hasOpenCase() {
        for (CaseFile c : cases.values()) if (!c.closed) return true;
        return false;
    }

    /** An acquitted citizen is free again and the police pick the old cases back up. */
    public void reopenCasesFor(UUID culprit) {
        for (Evidence e : evidence.values()) {
            if (culprit.equals(e.culprit) && e.caseId != null) {
                CaseFile c = cases.get(e.caseId);
                if (c != null) {
                    c.closed = false;
                    c.solved = false;
                }
            }
        }
        setDirty();
    }

    /** A framed citizen was arrested: close their cases and make the police relax. */
    public void closeCasesFor(UUID culprit) {
        for (Evidence e : evidence.values()) {
            if (culprit.equals(e.culprit) && e.caseId != null) {
                CaseFile c = cases.get(e.caseId);
                if (c != null) {
                    c.closed = true;
                    c.solved = true;
                }
            }
        }
        for (UUID id : new ArrayList<>(suspicion.keySet())) {
            if (!id.equals(culprit)) setSuspicion(id, suspicionOf(id) * 0.35f);
        }
        setDirty();
    }

    public CaseFile openOrAttach(Evidence e, long now) {
        if (e.caseId != null) {
            CaseFile c = cases.get(e.caseId);
            if (c != null) return c;
        }
        for (CaseFile c : cases.values()) {
            if (!c.closed && c.dim.equals(e.dim) && c.distanceSqr(e.pos()) < 64.0 * 64.0) {
                e.caseId = c.id;
                setDirty();
                return c;
            }
        }
        CaseFile c = new CaseFile(UUID.randomUUID(), now, e.dim, e.pos());
        c.victim = e.victim;
        cases.put(c.id, c);
        e.caseId = c.id;
        setDirty();
        return c;
    }

    /** Nearest reported-but-unanalysed evidence in an open case, for detectives and police. */
    @Nullable
    public Evidence nearestWork(ServerLevel level, Vec3 from, double range) {
        Evidence best = null;
        double bestD = range * range;
        for (Evidence e : evidence.values()) {
            if (!e.discovered || e.analyzed || e.destroyed || e.caseId == null || !e.inLevel(level)) continue;
            CaseFile c = cases.get(e.caseId);
            if (c == null || c.closed) continue;
            double d = e.pos().distanceToSqr(from);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    // ---- citizens ----
    public void touch(CitizenEntity c, long now) {
        CitizenRecord r = citizens.computeIfAbsent(c.getUUID(), CitizenRecord::new);
        r.name = c.getBaseName();
        r.dim = c.level().dimension().location().toString();
        r.x = c.getX();
        r.y = c.getY();
        r.z = c.getZ();
        r.lastSeen = now;
        r.dead = false;
        setDirty();
    }

    /** A mall visitor went home: no record, so nobody reports them missing. */
    public void forget(UUID citizen) {
        if (citizens.remove(citizen) != null) setDirty();
    }

    public void markDead(UUID citizen, long now) {
        CitizenRecord r = citizens.get(citizen);
        if (r != null) {
            r.dead = true;
            r.lastSeen = now;
            setDirty();
        }
    }

    public void markWith(UUID citizen, UUID player, long now) {
        CitizenRecord r = citizens.get(citizen);
        if (r != null) {
            r.lastWith = player;
            r.lastWithTick = now;
            setDirty();
        }
    }

    // ---- businesses ----
    public void registerBusiness(String dim, BlockPos pos, BusinessType type, UUID owner) {
        unregisterBusiness(dim, pos);
        businesses.add(new BusinessSite(dim, pos.immutable(), type, owner));
    }

    public void unregisterBusiness(String dim, BlockPos pos) {
        businesses.removeIf(b -> b.dim().equals(dim) && b.pos().equals(pos));
    }

    /** Total smell mask (0..0.85) provided by businesses within 24 blocks of pos. */
    public float smellMaskAt(String dim, Vec3 pos) {
        float mask = 0f;
        for (BusinessSite b : businesses) {
            if (b.dim().equals(dim) && Vec3.atCenterOf(b.pos()).distanceToSqr(pos) <= 24.0 * 24.0) {
                mask += b.type().smellMask();
            }
        }
        return Math.min(0.85f, mask);
    }

    // ---- persistence ----
    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag el = new ListTag();
        for (Evidence e : evidence.values()) if (!e.destroyed) el.add(e.save());
        tag.put("Evidence", el);

        ListTag cl = new ListTag();
        for (CaseFile c : cases.values()) cl.add(c.save());
        tag.put("Cases", cl);

        ListTag sl = new ListTag();
        suspicion.forEach((id, v) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id);
            t.putFloat("V", v);
            sl.add(t);
        });
        tag.put("Suspicion", sl);

        ListTag rl = new ListTag();
        for (CitizenRecord r : citizens.values()) rl.add(r.save());
        tag.put("Citizens", rl);

        ListTag pl = new ListTag();
        for (PendingReport p : reports) pl.add(p.save());
        tag.put("Reports", pl);

        ListTag cities = new ListTag();
        for (CityInfo c : this.cities) cities.add(c.save());
        tag.put("Cities", cities);

        ListTag trials = new ListTag();
        for (Trial t : this.trials.values()) trials.add(t.save());
        tag.put("Trials", trials);

        ListTag jail = new ListTag();
        for (JailTerm j : this.jail.values()) jail.add(j.save());
        tag.put("Jail", jail);

        CompoundTag lk = new CompoundTag();
        lockers.forEach((id, list) -> lk.put(id.toString(), list));
        tag.put("Lockers", lk);
        ListTag bc = new ListTag();
        for (String ck : builtChunks) bc.add(net.minecraft.nbt.StringTag.valueOf(ck));
        tag.put("BuiltChunks", bc);
        ListTag sr = new ListTag();
        for (String slot : streetResidents) sr.add(net.minecraft.nbt.StringTag.valueOf(slot));
        tag.put("StreetResidentsV1", sr);
        com.maniaccity.world.MallSites.save(this, tag);
        return tag;
    }

    public static CityData load(CompoundTag tag) {
        CityData d = new CityData();
        for (Tag t : tag.getList("Evidence", Tag.TAG_COMPOUND)) {
            Evidence e = Evidence.load((CompoundTag) t);
            d.evidence.put(e.id, e);
        }
        for (Tag t : tag.getList("Cases", Tag.TAG_COMPOUND)) {
            CaseFile c = CaseFile.load((CompoundTag) t);
            d.cases.put(c.id, c);
        }
        for (Tag t : tag.getList("Suspicion", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.suspicion.put(c.getUUID("Id"), c.getFloat("V"));
        }
        for (Tag t : tag.getList("Citizens", Tag.TAG_COMPOUND)) {
            CitizenRecord r = CitizenRecord.load((CompoundTag) t);
            d.citizens.put(r.id, r);
        }
        for (Tag t : tag.getList("Reports", Tag.TAG_COMPOUND)) {
            d.reports.add(PendingReport.load((CompoundTag) t));
        }
        for (Tag t : tag.getList("Cities", Tag.TAG_COMPOUND)) d.cities.add(CityInfo.load((CompoundTag) t));
        for (Tag t : tag.getList("Trials", Tag.TAG_COMPOUND)) {
            Trial tr = Trial.load((CompoundTag) t);
            d.trials.put(tr.defendant, tr);
        }
        for (Tag t : tag.getList("Jail", Tag.TAG_COMPOUND)) {
            JailTerm j = JailTerm.load((CompoundTag) t);
            d.jail.put(j.player(), j);
        }
        CompoundTag lk = tag.getCompound("Lockers");
        for (String key : lk.getAllKeys()) {
            try {
                d.lockers.put(UUID.fromString(key), lk.getList(key, Tag.TAG_COMPOUND));
            } catch (IllegalArgumentException ignored) {
            }
        }
        for (Tag t : tag.getList("BuiltChunks", Tag.TAG_STRING)) d.builtChunks.add(t.getAsString());
        for (Tag t : tag.getList("StreetResidentsV1", Tag.TAG_STRING)) d.streetResidents.add(t.getAsString());
        com.maniaccity.world.MallSites.load(d, tag);
        return d;
    }
}

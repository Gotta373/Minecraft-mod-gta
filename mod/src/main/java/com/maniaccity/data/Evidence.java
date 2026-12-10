package com.maniaccity.data;

import com.maniaccity.api.EvidenceType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** One piece of evidence in the world: a corpse, a blood spot, a body part, a grave... */
public class Evidence {
    public final UUID id;
    public ResourceLocation type;
    public String dim;
    public double x, y, z;
    public long created;

    @Nullable public UUID victim;
    /** Who the evidence points to (real killer, or the framed citizen when planted). */
    @Nullable public UUID culprit;
    @Nullable public UUID caseId;

    /** reported = a witness saw it and will tell the police; discovered = police know about it. */
    public boolean reported, discovered, analyzed, destroyed, foundByDog, planted;
    /** Lying in the open (can be seen). Hidden/sealed evidence is not exposed. */
    public boolean exposed = true;
    /** 1 = raw, lower = sealed (reduces smell). */
    public float packaging = 1f;
    /** If >= 0, replaces the type's suspicion weight. */
    public float weightOverride = -1f;
    public String label = "";

    public Evidence(UUID id, ResourceLocation type, ResourceKey<Level> dim, Vec3 pos, long created) {
        this.id = id;
        this.type = type;
        this.dim = dim.location().toString();
        this.created = created;
        setPos(pos);
    }

    private Evidence(UUID id) {
        this.id = id;
    }

    public void setPos(Vec3 p) { this.x = p.x; this.y = p.y; this.z = p.z; }
    public Vec3 pos() { return new Vec3(x, y, z); }
    public boolean inLevel(ServerLevel level) { return level.dimension().location().toString().equals(dim); }

    public boolean isVisibleNow(EvidenceType t, long now) {
        if (destroyed || !exposed || !t.visible()) return false;
        return t.visibleTicks() == 0 || now - created < t.visibleTicks();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Type", type.toString());
        t.putString("Dim", dim);
        t.putDouble("X", x);
        t.putDouble("Y", y);
        t.putDouble("Z", z);
        t.putLong("Created", created);
        if (victim != null) t.putUUID("Victim", victim);
        if (culprit != null) t.putUUID("Culprit", culprit);
        if (caseId != null) t.putUUID("Case", caseId);
        t.putBoolean("Reported", reported);
        t.putBoolean("Discovered", discovered);
        t.putBoolean("Analyzed", analyzed);
        t.putBoolean("Exposed", exposed);
        t.putBoolean("FoundByDog", foundByDog);
        t.putBoolean("Planted", planted);
        t.putFloat("Packaging", packaging);
        t.putFloat("Weight", weightOverride);
        t.putString("Label", label);
        return t;
    }

    public static Evidence load(CompoundTag t) {
        Evidence e = new Evidence(t.getUUID("Id"));
        e.type = new ResourceLocation(t.getString("Type"));
        e.dim = t.getString("Dim");
        e.x = t.getDouble("X");
        e.y = t.getDouble("Y");
        e.z = t.getDouble("Z");
        e.created = t.getLong("Created");
        e.victim = t.hasUUID("Victim") ? t.getUUID("Victim") : null;
        e.culprit = t.hasUUID("Culprit") ? t.getUUID("Culprit") : null;
        e.caseId = t.hasUUID("Case") ? t.getUUID("Case") : null;
        e.reported = t.getBoolean("Reported");
        e.discovered = t.getBoolean("Discovered");
        e.analyzed = t.getBoolean("Analyzed");
        e.exposed = t.getBoolean("Exposed");
        e.foundByDog = t.getBoolean("FoundByDog");
        e.planted = t.getBoolean("Planted");
        e.packaging = t.getFloat("Packaging");
        e.weightOverride = t.getFloat("Weight");
        e.label = t.getString("Label");
        return e;
    }
}

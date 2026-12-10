package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** What the city "knows" about a citizen even when the entity is gone: last seen time/place/company. */
public class CitizenRecord {
    public final UUID id;
    public String name = "";
    public String dim = "minecraft:overworld";
    public double x, y, z;
    public long lastSeen;
    public boolean dead, missingReported;
    /** The player the citizen was last seen walking with. */
    @Nullable public UUID lastWith;
    public long lastWithTick;

    public CitizenRecord(UUID id) {
        this.id = id;
    }

    public Vec3 pos() { return new Vec3(x, y, z); }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Name", name);
        t.putString("Dim", dim);
        t.putDouble("X", x);
        t.putDouble("Y", y);
        t.putDouble("Z", z);
        t.putLong("LastSeen", lastSeen);
        t.putBoolean("Dead", dead);
        t.putBoolean("MissingReported", missingReported);
        if (lastWith != null) t.putUUID("LastWith", lastWith);
        t.putLong("LastWithTick", lastWithTick);
        return t;
    }

    public static CitizenRecord load(CompoundTag t) {
        CitizenRecord r = new CitizenRecord(t.getUUID("Id"));
        r.name = t.getString("Name");
        r.dim = t.getString("Dim");
        r.x = t.getDouble("X");
        r.y = t.getDouble("Y");
        r.z = t.getDouble("Z");
        r.lastSeen = t.getLong("LastSeen");
        r.dead = t.getBoolean("Dead");
        r.missingReported = t.getBoolean("MissingReported");
        r.lastWith = t.hasUUID("LastWith") ? t.getUUID("LastWith") : null;
        r.lastWithTick = t.getLong("LastWithTick");
        return r;
    }
}

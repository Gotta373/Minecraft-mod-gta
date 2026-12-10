package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** An open police investigation around some evidence. */
public class CaseFile {
    public final UUID id;
    public final long opened;
    public final String dim;
    public final double x, y, z;
    @Nullable public UUID victim;
    public boolean closed, solved;

    public CaseFile(UUID id, long opened, String dim, Vec3 center) {
        this.id = id;
        this.opened = opened;
        this.dim = dim;
        this.x = center.x;
        this.y = center.y;
        this.z = center.z;
    }

    public double distanceSqr(Vec3 p) {
        double dx = p.x - x, dy = p.y - y, dz = p.z - z;
        return dx * dx + dy * dy + dz * dz;
    }

    public Vec3 center() { return new Vec3(x, y, z); }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putLong("Opened", opened);
        t.putString("Dim", dim);
        t.putDouble("X", x);
        t.putDouble("Y", y);
        t.putDouble("Z", z);
        if (victim != null) t.putUUID("Victim", victim);
        t.putBoolean("Closed", closed);
        t.putBoolean("Solved", solved);
        return t;
    }

    public static CaseFile load(CompoundTag t) {
        CaseFile c = new CaseFile(t.getUUID("Id"), t.getLong("Opened"), t.getString("Dim"),
            new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z")));
        c.victim = t.hasUUID("Victim") ? t.getUUID("Victim") : null;
        c.closed = t.getBoolean("Closed");
        c.solved = t.getBoolean("Solved");
        return c;
    }
}

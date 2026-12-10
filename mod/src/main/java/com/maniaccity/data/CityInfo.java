package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** A generated city. The whole layout is derived from (origin, groundY, seed), see CityLayout. */
public record CityInfo(String dim, int ox, int oz, int gy, long seed) {
    public static final int SIZE = 535;

    public int sizeX() { return SIZE; }
    public int sizeZ() { return SIZE; }

    public Vec3 center() {
        return new Vec3(ox + SIZE / 2.0D, gy + 1.0D, oz + SIZE / 2.0D);
    }

    public boolean same(CityInfo o) {
        return dim.equals(o.dim) && ox == o.ox && oz == o.oz;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Dim", dim);
        t.putInt("Ox", ox);
        t.putInt("Oz", oz);
        t.putInt("Gy", gy);
        t.putLong("Seed", seed);
        return t;
    }

    public static CityInfo load(CompoundTag t) {
        return new CityInfo(t.getString("Dim"), t.getInt("Ox"), t.getInt("Oz"), t.getInt("Gy"), t.getLong("Seed"));
    }
}

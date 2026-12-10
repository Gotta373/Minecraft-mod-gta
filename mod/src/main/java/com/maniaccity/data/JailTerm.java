package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/** A convicted player serving time. Leaving the prison compound before releaseAt is an escape. */
public record JailTerm(UUID player, long releaseAt, int city) {
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Player", player);
        t.putLong("ReleaseAt", releaseAt);
        t.putInt("City", city);
        return t;
    }

    public static JailTerm load(CompoundTag t) {
        return new JailTerm(t.getUUID("Player"), t.getLong("ReleaseAt"), t.getInt("City"));
    }
}

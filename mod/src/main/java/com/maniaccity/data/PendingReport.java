package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * A witness who will tell the police later (if still alive then).
 * Delayed reports are what makes "no instant wanted level" work.
 */
public record PendingReport(UUID witness, @Nullable UUID evidenceId, @Nullable UUID culprit,
                            float suspicion, long due, int retries) {

    public PendingReport(UUID witness, @Nullable UUID evidenceId, @Nullable UUID culprit,
                         float suspicion, long due) {
        this(witness, evidenceId, culprit, suspicion, due, 0);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Witness", witness);
        if (evidenceId != null) t.putUUID("Evidence", evidenceId);
        if (culprit != null) t.putUUID("Culprit", culprit);
        t.putFloat("Suspicion", suspicion);
        t.putLong("Due", due);
        t.putInt("Retries", retries);
        return t;
    }

    public static PendingReport load(CompoundTag t) {
        return new PendingReport(t.getUUID("Witness"),
            t.hasUUID("Evidence") ? t.getUUID("Evidence") : null,
            t.hasUUID("Culprit") ? t.getUUID("Culprit") : null,
            t.getFloat("Suspicion"), t.getLong("Due"), t.getInt("Retries"));
    }
}

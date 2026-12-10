package com.maniaccity.dispatch;

import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One open emergency call. Lives in memory only: calls are short-lived. */
public class DispatchCall {
    public final UUID id = UUID.randomUUID();
    public final DispatchType type;
    public final String dim;
    public Vec3 pos;
    public final long created;
    @Nullable public final UUID caller;
    @Nullable public UUID suspect;
    public final Set<UUID> responders = new HashSet<>();
    public long arrivedTicks;
    public record Progress(Vec3 pos, long since) {}
    public final java.util.Map<UUID, Progress> progress = new java.util.HashMap<>();
    public final java.util.Map<UUID, Long> retryOfficerAfter = new java.util.HashMap<>();
    public long lastBackup;
    public long lastSpawnTry;
    public boolean resolved;

    public DispatchCall(DispatchType type, String dim, Vec3 pos, long created, @Nullable UUID caller) {
        this.type = type;
        this.dim = dim;
        this.pos = pos;
        this.created = created;
        this.caller = caller;
    }
}

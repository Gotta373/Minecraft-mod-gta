package com.maniaccity.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

public final class StreetCleanup {
    private StreetCleanup() {}
    public static final int DISTANCE = 88;
    static boolean outOfSight(ServerLevel level, Entity e) {
        for (var p : level.players()) if (p.distanceToSqr(e) <= DISTANCE * DISTANCE) return false;
        return true;
    }
}

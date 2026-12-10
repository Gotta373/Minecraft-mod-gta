package com.maniaccity.util;

import net.minecraft.server.level.ServerLevel;

/** Oil deposits: a deterministic rating 0..99 per 32x32 block region, nothing is stored in the world. */
public final class OilField {
    private OilField() {}

    public static final int REGION = 32;

    public static int rating(ServerLevel level, int regionX, int regionZ) {
        long h = level.getSeed() ^ (regionX * 341873128712L) ^ (regionZ * 132897987541L) ^ 0x0A11F1E1DL;
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L; h ^= h >>> 33;
        return (int) Math.floorMod(h >>> 8, 100L);
    }

    public static int ratingAt(ServerLevel level, int x, int z) {
        return rating(level, Math.floorDiv(x, REGION), Math.floorDiv(z, REGION));
    }

    /** Barrels per derrick interval: 0 below rating 55, then 1..4. */
    public static int yield(int rating) {
        return rating < 55 ? 0 : 1 + (rating - 55) / 12;
    }
}

package com.maniaccity.world;

import com.maniaccity.api.Profession;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import com.maniaccity.util.Levels;

import java.util.List;

/**
 * Keeps the sidewalks of a city alive around every player: people walk somewhere alone, in pairs (couples or friends),
 * as families (parent with a child) and in small groups. They are created near the player, walk from place to place
 * ({@code PedestrianGoal}) and disappear when the player is far away. Marked with {@link #KEY} in their persistent data.
 */
public final class PedestrianService {
    private PedestrianService() {}

    public static final String KEY = "PedKey", LEADER = "PedLeader";

    /** Called every two seconds. */
    public static void tick(MinecraftServer server, long now) {
        CityData data = CityData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel sl = p.serverLevel();
            int idx = data.nearestCity(Levels.dimOf(sl), p.position(), 330.0D);
            if (idx < 0) continue;
            BlockPos pp = p.blockPosition();
            AABB box = new AABB(pp.getX() - 90, pp.getY() - 40, pp.getZ() - 90, pp.getX() + 90, pp.getY() + 40, pp.getZ() + 90);
            List<CitizenEntity> mine = sl.getEntitiesOfClass(CitizenEntity.class, box,
                c -> c.isAlive() && c.getPersistentData().contains(KEY));
            long t = Math.floorMod(sl.getDayTime(), 24000L);
            boolean night = t >= 13000L && t < 23000L;
            int target = night ? 5 : 22;
            if (mine.size() >= target) continue;
            spawnGroup(sl, data, pp, sl.random);
            if (mine.size() + 3 < target) spawnGroup(sl, data, pp, sl.random); // fill up faster after arriving
        }
    }

    private static void spawnGroup(ServerLevel sl, CityData data, BlockPos player, RandomSource r) {
        BlockPos at = findSidewalk(sl, data, player, r);
        if (at == null) return;
        int wealth = r.nextInt(5) == 0 ? 0 : r.nextInt(4) == 0 ? 2 : 1;
        int roll = r.nextInt(100);
        if (roll < 42) { // alone
            boolean woman = r.nextBoolean();
            spawn(sl, at, woman ? Professions.WALKER_WOMAN : Professions.WALKER, wealth, woman, null, r);
        } else if (roll < 66) { // a couple or two friends
            boolean friends = r.nextInt(3) == 0;
            CitizenEntity him = spawn(sl, at, friends && r.nextBoolean() ? Professions.WALKER_WOMAN : Professions.WALKER, wealth, false, null, r);
            if (him == null) return;
            spawn(sl, side(sl, at, 1), friends && !him.getProfession().id().getPath().endsWith("woman")
                ? Professions.WALKER : Professions.WALKER_WOMAN, wealth, true, him, r);
        } else if (roll < 82) { // a parent and a child, sometimes both parents
            boolean mum = r.nextBoolean();
            CitizenEntity lead = spawn(sl, at, mum ? Professions.WALKER_WOMAN : Professions.WALKER, wealth, mum, null, r);
            if (lead == null) return;
            spawn(sl, side(sl, at, 1), Professions.WALKER_CHILD, wealth, r.nextBoolean(), lead, r);
            if (r.nextBoolean()) spawn(sl, side(sl, at, -1), mum ? Professions.WALKER : Professions.WALKER_WOMAN, wealth, !mum, lead, r);
        } else if (roll < 92) { // a group of three friends
            CitizenEntity lead = spawn(sl, at, Professions.WALKER, wealth, false, null, r);
            if (lead == null) return;
            spawn(sl, side(sl, at, 1), r.nextBoolean() ? Professions.WALKER : Professions.WALKER_WOMAN, wealth, r.nextBoolean(), lead, r);
            spawn(sl, side(sl, at, -1), Professions.WALKER_WOMAN, wealth, true, lead, r);
        } else { // an elderly person out for a walk
            spawn(sl, at, Professions.WALKER, 1, r.nextBoolean(), null, r);
        }
    }

    private static BlockPos side(ServerLevel sl, BlockPos at, int dir) {
        BlockPos[] tries = {at.offset(dir, 0, 0), at.offset(0, 0, dir), at.offset(-dir, 0, 0), at.offset(0, 0, -dir), at};
        for (BlockPos b : tries) if (isSidewalk(sl, b)) return b;
        return at;
    }

    private static CitizenEntity spawn(ServerLevel sl, BlockPos at, Profession p, int wealth, boolean female,
                                       CitizenEntity leader, RandomSource r) {
        CitizenEntity c = ModEntities.CITIZEN.get().create(sl);
        if (c == null) return null;
        c.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, r.nextFloat() * 360.0F, 0.0F);
        c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        c.setSocialClass(wealth);
        c.setProfession(p);
        c.setBaseName(CitizenEntity.randomName(r, female));
        c.setHome(at);
        var range = c.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) range.setBaseValue(48.0D);
        CompoundTag d = c.getPersistentData();
        d.putBoolean(KEY, true);
        if (leader != null) d.putUUID(LEADER, leader.getUUID());
        c.setPersistenceRequired();
        return sl.addFreshEntity(c) ? c : null;
    }

    /** Forget a pedestrian: gone from the world and from the city records. */
    public static void despawn(CitizenEntity c) {
        if (c.level() instanceof ServerLevel sl) CityData.get(sl.getServer()).forget(c.getUUID());
        c.discard();
    }

    public static boolean isSidewalk(ServerLevel sl, BlockPos p) {
        return sl.isLoaded(p) && sl.getBlockState(p.below()).is(Blocks.POLISHED_ANDESITE)
            && sl.isEmptyBlock(p) && sl.isEmptyBlock(p.above());
    }

    /** A sidewalk block on the surface at x, z (or null). */
    public static BlockPos sidewalkAt(ServerLevel sl, int x, int z) {
        if (!sl.isLoaded(new BlockPos(x, 64, z))) return null;
        int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos p = new BlockPos(x, y - dy, z);
            if (isSidewalk(sl, p)) return p;
        }
        return null;
    }

    /** A sidewalk 28 to 56 blocks from the player, inside the city. */
    private static BlockPos findSidewalk(ServerLevel sl, CityData data, BlockPos player, RandomSource r) {
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble() * Math.PI * 2.0D, d = 28.0D + r.nextDouble() * 28.0D;
            int x = player.getX() + (int) Math.round(Math.cos(a) * d), z = player.getZ() + (int) Math.round(Math.sin(a) * d);
            String chunkKey = Levels.dimOf(sl) + "|" + (x >> 4) + "|" + (z >> 4);
            if (!data.isChunkBuilt(chunkKey)) continue;
            BlockPos p = sidewalkAt(sl, x, z);
            if (p != null) return p;
        }
        return null;
    }
}

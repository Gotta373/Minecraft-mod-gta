package com.maniaccity.mall;

import com.maniaccity.api.Profession;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.Mall;
import com.maniaccity.world.MallSites;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Runs the shopping mall while a player is near it. From 8:00 to 22:00 sellers stand at their counters, three guards
 * walk their rounds and visitors come in from the street: people alone (often with a cart), couples and families of
 * father, mother and child. At closing time everybody walks out and goes home, so at night the mall is empty.
 * Mall NPCs carry {@link #KEY} in their persistent data; their behaviour is {@code MallVisitGoal} / {@code MallStaffGoal}.
 */
public final class MallService {
    private MallService() {}

    public static final String KEY = "MallKey", ROLE = "MallRole", BASE = "MallBase", LEADER = "MallLeader",
        MEMBER = "MallMember", UNTIL = "MallUntil", TABLE = "MallTable";

    /** Last game tick a staff role was seen at work: a killed seller is replaced only after a minute. */
    private static final Map<String, Long> LAST_SEEN = new HashMap<>();
    private static final Map<String, Long> NEXT_GROUP = new HashMap<>();

    public static void clear() {
        LAST_SEEN.clear();
        NEXT_GROUP.clear();
    }

    /** Called about once a second from the city mechanic. */
    public static void tick(MinecraftServer server, long now) {
        CityData data = CityData.get(server);
        Set<String> done = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel sl = p.serverLevel();
            int idx = data.nearestCity(Levels.dimOf(sl), p.position(), 460.0D);
            if (idx < 0) continue;
            CityInfo city = data.cities.get(idx);
            CityLayout l = CityLayout.of(city);
            int[] lot = l.mallLot();
            if (lot == null) continue;
            BlockPos centre = Mall.at(l, lot, 17, 0, 20);
            if (p.distanceToSqr(centre.getX(), centre.getY(), centre.getZ()) > 120.0D * 120.0D) continue;
            String key = MallSites.key(city);
            if (!done.add(key) || !ready(sl, l, lot)) continue;
            run(sl, l, lot, key, now);
        }
    }

    /** All chunks and their entities loaded, and the mall really stands there. */
    private static boolean ready(ServerLevel sl, CityLayout l, int[] lot) {
        BlockPos a = Mall.at(l, lot, -3, 0, -3), b = Mall.at(l, lot, 37, 0, 37);
        for (int cx = a.getX() >> 4; cx <= b.getX() >> 4; cx++)
            for (int cz = a.getZ() >> 4; cz <= b.getZ() >> 4; cz++)
                if (!sl.hasChunk(cx, cz) || !sl.areEntitiesLoaded(ChunkPos.asLong(cx, cz))) return false;
        return sl.getBlockState(Mall.at(l, lot, Mall.MARKER)).is(Blocks.CHISELED_QUARTZ_BLOCK);
    }

    private static void run(ServerLevel sl, CityLayout l, int[] lot, String key, long now) {
        if (!Mall.isOpen(sl.getDayTime())) return; // the goals send everybody home
        BlockPos lo = Mall.at(l, lot, -8, -3, -18), hi = Mall.at(l, lot, 43, 18, 43);
        AABB box = new AABB(lo.getX(), lo.getY(), lo.getZ(), hi.getX(), hi.getY(), hi.getZ());
        List<CitizenEntity> ours = sl.getEntitiesOfClass(CitizenEntity.class, box,
            c -> c.isAlive() && key.equals(c.getPersistentData().getString(KEY)));
        Set<String> roles = new HashSet<>();
        int visitors = 0;
        for (CitizenEntity c : ours) {
            String role = c.getPersistentData().getString(ROLE);
            if (role.equals("visitor")) visitors++;
            else roles.add(role);
        }
        int hired = 0;
        int staff = Mall.SHOPS.size() + Mall.GUARD_POSTS.length;
        for (int i = 0; i < staff + Mall.POLICE_POSTS.length && hired < 18; i++) {
            boolean cop = i >= staff;
            boolean guard = !cop && i >= Mall.SHOPS.size();
            String role = cop ? "police:" + (i - staff) : guard ? "guard:" + (i - Mall.SHOPS.size()) : "shop:" + i;
            String seenKey = key + "#" + role;
            if (roles.contains(role)) { LAST_SEEN.put(seenKey, now); continue; }
            Long seen = LAST_SEEN.get(seenKey);
            if (seen != null && now - seen < 200L) continue;
            Profession p = cop ? Professions.MALL_POLICE : guard ? Professions.MALL_GUARD
                : Professions.REGISTRY.getOrDefault(new net.minecraft.resources.ResourceLocation("maniaccity", Mall.SHOPS.get(i).profession()), null);
            if (p == null) continue;
            if (spawn(sl, l, lot, key, p, 1, sl.random.nextInt(5) == 0, role, 0) != null) {
                LAST_SEEN.put(seenKey, now);
                hired++;
            }
        }
        long t = Math.floorMod(sl.getDayTime(), 24000L);
        int target = t >= 4000L && t < 14000L ? 24 : 12; // busiest from 10:00 to 20:00
        if (visitors < target && now >= NEXT_GROUP.getOrDefault(key, 0L)) {
            spawnGroup(sl, l, lot, key, now);
            NEXT_GROUP.put(key, now + 80L + sl.random.nextInt(140));
        }
    }

    private static void spawnGroup(ServerLevel sl, CityLayout l, int[] lot, String key, long now) {
        RandomSource r = sl.random;
        int roll = r.nextInt(100);
        int wealth = r.nextInt(4) == 0 ? 0 : r.nextInt(3) == 0 ? 2 : 1;
        long until = now + 3600L + r.nextInt(4800);
        if (roll < 45) { // alone, often with a cart
            boolean woman = r.nextBoolean();
            CitizenEntity c = spawn(sl, l, lot, key, woman ? Professions.MALL_WOMAN : Professions.MALL_SHOPPER, wealth, woman, "visitor", 0);
            if (c == null) return;
            c.getPersistentData().putLong(UNTIL, until);
            if (roll < 30) c.setMallCart(1);
        } else if (roll < 72) { // father, mother and a child
            CitizenEntity dad = spawn(sl, l, lot, key, Professions.MALL_SHOPPER, wealth, false, "visitor", 0);
            if (dad == null) return;
            dad.getPersistentData().putLong(UNTIL, until);
            CitizenEntity mum = spawn(sl, l, lot, key, Professions.MALL_WOMAN, wealth, true, "visitor", 1);
            CitizenEntity kid = spawn(sl, l, lot, key, Professions.MALL_CHILD, wealth, r.nextBoolean(), "visitor", 2);
            follow(mum, dad);
            follow(kid, dad);
            if (r.nextBoolean()) dad.setMallCart(1);
        } else { // a couple
            CitizenEntity him = spawn(sl, l, lot, key, Professions.MALL_SHOPPER, wealth, false, "visitor", 0);
            if (him == null) return;
            him.getPersistentData().putLong(UNTIL, until);
            follow(spawn(sl, l, lot, key, Professions.MALL_WOMAN, wealth, true, "visitor", 1), him);
        }
    }

    private static void follow(CitizenEntity member, CitizenEntity leader) {
        if (member == null) return;
        member.getPersistentData().putUUID(LEADER, leader.getUUID());
    }

    private static CitizenEntity spawn(ServerLevel sl, CityLayout l, int[] lot, String key, Profession p, int wealth,
                                       boolean female, String role, int member) {
        BlockPos at = Mall.at(l, lot, Mall.STREET).offset(member - 1, 0, 0);
        try { // staff starts at the post, so a seller is there at once (also on the upper floor)
            if (role.startsWith("shop:")) {
                Mall.Shop s = Mall.SHOPS.get(Integer.parseInt(role.substring(5)));
                at = Mall.at(l, lot, s.x(), s.y(), s.z());
            } else if (role.startsWith("guard:")) {
                at = Mall.at(l, lot, Mall.GUARD_POSTS[Integer.parseInt(role.substring(6)) % Mall.GUARD_POSTS.length]);
            } else if (role.startsWith("police:")) {
                at = Mall.at(l, lot, Mall.POLICE_POSTS[Integer.parseInt(role.substring(7)) % Mall.POLICE_POSTS.length]);
            }
        } catch (RuntimeException ignored) { }
        CitizenEntity c = ModEntities.CITIZEN.get().create(sl);
        if (c == null) return null;
        c.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, 0.0F, 0.0F);
        c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        c.setSocialClass(wealth);
        c.setProfession(p);
        c.setBaseName(CitizenEntity.randomName(sl.random, female));
        c.setHome(Mall.at(l, lot, Mall.OUTSIDE));
        var range = c.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) range.setBaseValue(64.0D);
        CompoundTag d = c.getPersistentData();
        d.putString(KEY, key);
        d.putString(ROLE, role);
        d.putLong(BASE, Mall.at(l, lot, 0, 0, 0).asLong());
        d.putInt(MEMBER, member);
        c.setPersistenceRequired();
        return sl.addFreshEntity(c) ? c : null;
    }

    /** A mall NPC went home: gone from the world and from the city records (nobody reports them missing). */
    public static void despawn(CitizenEntity c) {
        if (c.level() instanceof ServerLevel sl) {
            UUID id = c.getUUID();
            CityData.get(sl.getServer()).forget(id);
        }
        c.discard();
    }
}

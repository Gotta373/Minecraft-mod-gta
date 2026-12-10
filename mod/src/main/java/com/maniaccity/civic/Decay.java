package com.maniaccity.civic;

import com.maniaccity.civic.CivicData.City;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.Skins;
import com.maniaccity.library.Professions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * === WHAT BAD RULE DOES TO THE WORLD ===
 * The numbers of Rules (health, roads, housing, the classes, the ghetto) are turned into things the player can see, but only near
 * players and only a little at a time: potholes in the asphalt, cracked and mossy walls, broken windows, litter in the outer
 * districts, people who fall ill and die in the street, rich citizens who leave, poor ones who become beggars and bandits,
 * and bandits who mug. A paid maintenance crew can restore damage left by this simulation.
 */
public final class Decay {
    private Decay() {}

    private static float bad(float condition) {
        float x = Math.max(0.0F, (80.0F - condition) / 80.0F);
        return (float) Math.pow(x, 1.5D);
    }

    /** Runs every few seconds: one step of decay around every player that stands in a city. */
    public static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            ServerLevel level = p.serverLevel();
            CityInfo info = Civic.districtAt(p);
            if (info == null) continue;
            City c = Civic.city(server, info);
            RandomSource r = level.random;
            repair(level, c, p.blockPosition());
            float roadBad = bad(c.roads);
            int attempts = 1 + (int) (roadBad * 2.0F);
            for (int i = 0; i < attempts; i++) if (r.nextFloat() < roadBad * 0.4F) pothole(level, info, c, p, r);
            float houseBad = bad(c.housing);
            attempts = 1 + (int) (houseBad * 2.0F);
            for (int i = 0; i < attempts; i++) if (r.nextFloat() < houseBad * 0.4F) age(level, info, c, p, r);
            if (c.ghetto > 10.0F && r.nextFloat() < c.ghetto / 200.0F) litter(level, info, c, p, r);
            else if (c.ghetto < 15.0F && !c.decor.isEmpty() && r.nextFloat() < 0.4F) sweep(level, c);
            people(level, info, c, p, r);
            CivicData.get(server).setDirty();
        }
    }

    // ---------------------------------------------------------------- blocks

    private static BlockPos around(ServerPlayer p, RandomSource r, int range, int y) {
        return new BlockPos(p.getBlockX() + r.nextInt(range * 2 + 1) - range, y, p.getBlockZ() + r.nextInt(range * 2 + 1) - range);
    }

    static void damage(ServerLevel level, City c, int sector, BlockPos pos, BlockState after) {
        long key = pos.asLong();
        if (c.damage.size() >= 512 || c.damage.containsKey(key)) return;
        BlockState before = level.getBlockState(pos);
        if (before.equals(after) || !level.setBlock(pos, after, 3)) return;
        c.damage.put(key, new CivicData.Damage(key, sector, before, after));
        if (sector == CivicData.ROADS) c.brokenRoads++;
    }

    static void repair(ServerLevel level, City c, BlockPos near) {
        if (c.roadRepairs <= 0 && c.houseRepairs <= 0) return;
        for (var it = c.damage.values().iterator(); it.hasNext();) {
            var d = it.next();
            boolean road = d.sector() == CivicData.ROADS;
            if ((road ? c.roadRepairs : c.houseRepairs) <= 0) continue;
            BlockPos pos = BlockPos.of(d.pos());
            if (!pos.closerThan(near, 96) || !level.isLoaded(pos)) continue;
            if (level.getBlockState(pos).equals(d.damaged()) && d.original().canSurvive(level, pos)) {
                level.setBlock(pos, d.original(), 3);
                if (road) c.roadRepairs--; else c.houseRepairs--;
            }
            if (road) c.brokenRoads = Math.max(0, c.brokenRoads - 1);
            it.remove(); // a player's replacement cancels the job without consuming a crew credit
            return;
        }
    }

    private static void pothole(ServerLevel level, CityInfo info, City c, ServerPlayer p, RandomSource r) {
        for (int t = 0; t < 8; t++) {
            BlockPos pos = around(p, r, 48, info.gy() - 1);
            if (!Civic.inside(info, pos.getX(), pos.getZ(), 0) || !level.isLoaded(pos)) continue;
            BlockState st = level.getBlockState(pos);
            int pitch = com.maniaccity.world.CityLayout.PITCH, width = com.maniaccity.world.CityLayout.ROAD;
            if ((pos.getX() - info.ox()) % pitch >= width && (pos.getZ() - info.oz()) % pitch >= width) continue;
            if (st.is(Blocks.GRAY_CONCRETE) || st.is(Blocks.BLACK_CONCRETE) || st.is(Blocks.DEEPSLATE_TILES) || st.is(Blocks.COBBLESTONE)) {
                int holes = 1 + r.nextInt(3);
                for (int i = 0; i < holes; i++) {
                    BlockPos q = i == 0 ? pos : pos.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1);
                    if (!level.isLoaded(q) || !level.getBlockState(q).equals(st)) continue;
                    float roll = r.nextFloat();
                    Block b = roll < 0.5F ? Blocks.ANDESITE : roll < 0.8F ? Blocks.COARSE_DIRT : Blocks.GRAVEL;
                    damage(level, c, CivicData.ROADS, q, b.defaultBlockState());
                }
                return;
            }
            if ((st.is(Blocks.YELLOW_CONCRETE) || st.is(Blocks.WHITE_CONCRETE)) && r.nextBoolean()) {
                damage(level, c, CivicData.ROADS, pos, Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
                return;
            }
        }
    }

    @Nullable
    private static BlockState aged(BlockState st, RandomSource r) {
        if (st.is(Blocks.GLASS_PANE) || st.is(Blocks.CYAN_STAINED_GLASS_PANE) || st.is(Blocks.GLASS)) return Blocks.AIR.defaultBlockState();
        if (st.is(Blocks.STONE_BRICKS)) return (r.nextBoolean() ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).defaultBlockState();
        if (st.is(Blocks.COBBLESTONE) && r.nextBoolean()) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (st.is(Blocks.WHITE_CONCRETE) && r.nextBoolean()) return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        if (st.is(Blocks.LIGHT_GRAY_CONCRETE) && r.nextInt(3) == 0) return Blocks.GRAY_CONCRETE.defaultBlockState();
        if (st.is(Blocks.BRICKS) && r.nextInt(4) == 0) return Blocks.COBBLESTONE.defaultBlockState();
        if (st.is(Blocks.LANTERN) && r.nextInt(5) < 2) return Blocks.AIR.defaultBlockState();
        return null;
    }

    private static void age(ServerLevel level, CityInfo info, City c, ServerPlayer p, RandomSource r) {
        for (int t = 0; t < 30; t++) {
            BlockPos pos = around(p, r, 40, info.gy() + r.nextInt(8));
            if (!Civic.inside(info, pos.getX(), pos.getZ(), 0) || !level.isLoaded(pos)) continue;
            BlockState to = aged(level.getBlockState(pos), r);
            if (to != null) {
                damage(level, c, CivicData.HOUSING, pos, to);
                return;
            }
        }
    }

    private static boolean pavement(BlockState below) {
        return below.is(Blocks.POLISHED_ANDESITE) || below.is(Blocks.SMOOTH_STONE) || below.is(Blocks.STONE_BRICKS) || below.is(Blocks.ANDESITE);
    }

    /** Litter, bins and dirty patches, outer districts first: the line moves towards the centre as the ghetto grows. */
    private static void litter(ServerLevel level, CityInfo info, City c, ServerPlayer p, RandomSource r) {
        double reach = (1.0D - c.ghetto / 100.0D) * (CityInfo.SIZE / 2.0D);
        double mid = CityInfo.SIZE / 2.0D;
        for (int t = 0; t < 8; t++) {
            BlockPos pos = around(p, r, 45, info.gy());
            if (!Civic.inside(info, pos.getX(), pos.getZ(), 0) || !level.isLoaded(pos)) continue;
            if (Math.hypot(pos.getX() - info.ox() - mid, pos.getZ() - info.oz() - mid) < reach) continue;
            if (!level.getBlockState(pos).isAir() || !pavement(level.getBlockState(pos.below()))) continue;
            float roll = r.nextFloat();
            BlockPos at = pos;
            if (roll < 0.45F) level.setBlock(pos, (r.nextBoolean() ? Blocks.GRAY_CARPET : Blocks.BROWN_CARPET).defaultBlockState(), 3);
            else if (roll < 0.70F) level.setBlock(pos, Blocks.COMPOSTER.defaultBlockState(), 3);
            else {
                at = pos.below();
                level.setBlock(at, Blocks.COARSE_DIRT.defaultBlockState(), 3);
            }
            c.decor.add(at.asLong());
            while (c.decor.size() > 300) c.decor.remove(0);
            return;
        }
    }

    private static void sweep(ServerLevel level, City c) {
        int i = level.random.nextInt(c.decor.size());
        BlockPos pos = BlockPos.of(c.decor.get(i));
        if (!level.isLoaded(pos)) return;
        BlockState st = level.getBlockState(pos);
        if (st.is(Blocks.GRAY_CARPET) || st.is(Blocks.BROWN_CARPET) || st.is(Blocks.COMPOSTER)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        else if (st.is(Blocks.COARSE_DIRT)) level.setBlock(pos, Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
        c.decor.remove(i);
    }

    // ---------------------------------------------------------------- people

    private static void toProfession(CitizenEntity x, com.maniaccity.api.Profession prof, int cls) {
        int skin = x.getSkin();
        int look = Math.floorMod(skin, Skins.COUNT) / (Skins.VARIANTS * Skins.CLASSES.length);
        int variant = Math.floorMod(skin, Skins.COUNT) % Skins.VARIANTS;
        x.setProfession(prof);
        x.setSkin(Skins.index(look, cls, variant));
    }

    private static void drift(CitizenEntity x, City c, RandomSource r) {
        int skin = x.getSkin();
        if (skin < 0 || !Skins.isCasual(x.getProfession())) return;
        int look = Math.floorMod(skin, Skins.COUNT) / (Skins.VARIANTS * Skins.CLASSES.length);
        int variant = Math.floorMod(skin, Skins.COUNT) % Skins.VARIANTS;
        int cls = Skins.classOf(skin);
        float dPoor = c.poor - c.base[0], dRich = c.rich - c.base[2];
        int to = cls;
        switch (cls) {
            case Skins.MIDDLE -> {
                if (dPoor > 0.0F && r.nextFloat() < dPoor * 1.2F) to = Skins.POOR;
                else if (dRich > 0.0F && r.nextFloat() < dRich) to = Skins.RICH;
            }
            case Skins.POOR -> {
                if (dPoor < 0.0F && r.nextFloat() < -dPoor * 1.2F) to = Skins.MIDDLE;
                else if (r.nextFloat() < c.ghetto / 100.0F * 0.25F) to = Skins.GHETTO;
            }
            case Skins.GHETTO -> {
                if (r.nextFloat() < (1.0F - c.ghetto / 100.0F) * 0.15F) to = Skins.POOR;
            }
            case Skins.RICH -> {
                if (dRich < 0.0F && r.nextFloat() < -dRich) to = Skins.MIDDLE;
            }
            default -> {}
        }
        if (to != cls) x.setSkin(Skins.index(look, to, variant));
    }

    private static void people(ServerLevel level, CityInfo info, City c, ServerPlayer p, RandomSource r) {
        List<CitizenEntity> all = level.getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(70.0D, 24.0D, 70.0D),
            x -> x.isAlive() && Civic.inside(info, x.getX(), x.getZ(), 6) && !x.getProfession().isFamous() && !x.getProfession().isLaw()
                && x.getBoss() == null && !x.isBound() && !x.isTalking());
        if (all.isEmpty()) return;
        int bandits = 0, bums = 0;
        for (CitizenEntity x : all) {
            if (x.getProfession() == Professions.BANDIT) bandits++;
            else if (x.getProfession() == Professions.BUM) bums++;
        }
        float bumRate = Math.max(0.0F, Math.min(0.12F, (c.poor - 0.35F) * 0.25F + c.ghetto / 100.0F * 0.12F));
        float banditRate = Math.max(0.0F, Math.min(0.10F, (c.poor - 0.40F) * 0.15F + (50.0F - c.order) / 100.0F * 0.10F + c.ghetto / 100.0F * 0.08F));
        for (int i = 0; i < 3; i++) {
            CitizenEntity x = all.get(r.nextInt(all.size()));
            drift(x, c, r);
            int cls = x.getSkin() < 0 ? -1 : Skins.classOf(x.getSkin());
            if (x.getProfession() == Professions.CIVILIAN && (cls == Skins.POOR || cls == Skins.GHETTO)) {
                float roll = r.nextFloat();
                if (roll < banditRate && bandits < Math.max(1, all.size() * 0.15D)) {
                    toProfession(x, Professions.BANDIT, Skins.BANDIT);
                    bandits++;
                } else if (roll < banditRate + bumRate && bums < Math.max(1, all.size() * 0.30D)) {
                    toProfession(x, Professions.BUM, r.nextBoolean() ? Skins.POOR : Skins.GHETTO);
                    bums++;
                }
            } else if (x.getProfession() == Professions.BUM && bumRate < 0.02F && r.nextFloat() < 0.08F) {
                toProfession(x, Professions.CIVILIAN, Skins.POOR);
            } else if (x.getProfession() == Professions.BANDIT && banditRate < 0.01F && r.nextFloat() < 0.08F) {
                toProfession(x, Professions.CIVILIAN, Skins.POOR);
            }
        }
        if (c.pendingDeaths >= 1.0F) fall(level, c, p, all, r);
        if (c.pendingLeave >= 1.0F) leave(c, p, all);
        if (c.order < 40.0F && bandits > 0 && r.nextFloat() < 0.15F) mug(level, all, r);
    }

    /** Somebody dies of illness (the poor first). Nobody is to blame: no case is opened, but the body lies where it fell. */
    private static void fall(ServerLevel level, City c, ServerPlayer p, List<CitizenEntity> all, RandomSource r) {
        List<CitizenEntity> sick = new ArrayList<>();
        for (CitizenEntity x : all) {
            int cls = Civic.classOf(x);
            if ((cls == Civic.POOR || x.getProfession() == Professions.BUM) && x.distanceToSqr(p) > 14.0D * 14.0D) sick.add(x);
        }
        if (sick.isEmpty()) {
            for (CitizenEntity x : all) if (x.distanceToSqr(p) > 14.0D * 14.0D && Civic.classOf(x) >= 0) sick.add(x);
        }
        if (sick.isEmpty()) return;
        CitizenEntity v = sick.get(r.nextInt(sick.size()));
        v.getPersistentData().putBoolean("civic_natural", true);
        v.hurt(level.damageSources().generic(), 1000.0F);
        c.pendingDeaths -= 1.0F;
    }

    /** A rich citizen leaves the city for good (only when nobody is looking). */
    private static void leave(City c, ServerPlayer p, List<CitizenEntity> all) {
        for (CitizenEntity x : all) {
            if (Civic.classOf(x) == Civic.RICH && x.distanceToSqr(p) > 26.0D * 26.0D) {
                x.discard();
                c.pendingLeave -= 1.0F;
                return;
            }
        }
        c.pendingLeave = Math.max(0.0F, c.pendingLeave - 0.2F);
    }

    /** A bandit hits a citizen who is nearby; the victim may well die, and that is a murder like any other. */
    private static void mug(ServerLevel level, List<CitizenEntity> all, RandomSource r) {
        for (CitizenEntity b : all) {
            if (b.getProfession() != Professions.BANDIT) continue;
            for (CitizenEntity v : all) {
                if (v == b || v.getProfession() == Professions.BANDIT || b.distanceToSqr(v) > 64.0D || !b.hasLineOfSight(v)) continue;
                v.hurt(level.damageSources().mobAttack(b), 3.0F + r.nextInt(3));
                b.getNavigation().moveTo(v, 1.2D);
                return;
            }
        }
    }
}

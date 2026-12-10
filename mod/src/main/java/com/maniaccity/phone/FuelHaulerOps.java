package com.maniaccity.phone;

import com.maniaccity.Tuning;
import com.maniaccity.car.Cars;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Levels;
import com.maniaccity.util.OilMarket;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;

import java.util.*;
import java.util.function.Consumer;

final class FuelHaulerOps {
    private static final String PREFIX = "cityjob.maniaccity.";

    private FuelHaulerOps() {}

    static double dist2(BlockPos a, BlockPos b) {
        double dx = (double) a.getX() - b.getX(), dz = (double) a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    static List<BlockPos> planRoute(ServerLevel sl, CityLayout l, BlockPos base, RandomSource rng) {
        String dim = Levels.dimOf(sl);
        Set<BlockPos> seen = new LinkedHashSet<>();
        List<BlockPos> hw = new ArrayList<>(), ct = new ArrayList<>();
        var network = connectedRoads(HighwayData.get(sl.getServer()), l.info());
        Set<CityInfo> cities = new LinkedHashSet<>();
        Set<Long> ends = new HashSet<>();
        for (var h : network) {
            ends.add(node(h.ax, h.az)); ends.add(node(h.bx, h.bz));
            for (BlockPos sp : h.stops.values()) {
                double d2 = dist2(base, sp);
                if (d2 >= 90 * 90 && d2 <= 2600 * 2600 && seen.add(sp)) hw.add(sp);
            }
            if (h.cityA != null) cities.add(h.cityA);
            if (h.cityB != null) cities.add(h.cityB);
            if (h.destination != null) cities.add(h.destination);
        }
        for (CityInfo ci : CityData.get(sl.getServer()).cities)
            if (ends.contains(node(ci.ox(), ci.oz()))) cities.add(ci);
        for (CityInfo ci : cities) {
            if (!dim.equals(ci.dim()) || (ci.ox() == l.info().ox() && ci.oz() == l.info().oz())) continue;
            CityLayout cl = CityLayout.of(ci);
            int[] cg = cl.garage();
            BlockPos sp = cl.abs(cg[0] + 4, 0, cg[1] + 15);
            double d2 = dist2(base, sp);
            if (d2 >= 140 * 140 && d2 <= 2800 * 2800 && seen.add(sp)) ct.add(sp);
        }
        hw.sort(Comparator.comparingDouble(p -> dist2(base, p)));
        ct.sort(Comparator.comparingDouble(p -> dist2(base, p)));
        List<BlockPos> pool = new ArrayList<>(hw.subList(0, Math.min(4, hw.size())));
        pool.addAll(ct.subList(0, Math.min(4, ct.size())));
        if (!pool.isEmpty()) {
            BlockPos first = pool.get(rng.nextInt(Math.min(3, pool.size())));
            List<BlockPos> out = new ArrayList<>(List.of(first));
            for (BlockPos o : pool) {
                if (!o.equals(first) && dist2(first, o) >= 130 * 130 && dist2(first, o) <= 1500 * 1500) {
                    out.add(o); break;
                }
            }
            return out;
        }
        return List.of();
    }

    private static long node(int x, int z) { return net.minecraft.world.level.ChunkPos.asLong(x, z); }

    private static Set<HighwayData.Highway> connectedRoads(HighwayData data, CityInfo city) {
        Map<Long, List<HighwayData.Highway>> junctions = new HashMap<>();
        for (var h : data.roads) if (city.dim().equals(h.dim)) {
            junctions.computeIfAbsent(node(h.ax, h.az), k -> new ArrayList<>()).add(h);
            junctions.computeIfAbsent(node(h.bx, h.bz), k -> new ArrayList<>()).add(h);
            for (var r : h.rings.values())
                junctions.computeIfAbsent(node((int)Math.floor(r.x), (int)Math.floor(r.z)), k -> new ArrayList<>()).add(h);
        }
        var queue = new ArrayDeque<Long>();
        queue.add(node(city.ox(), city.oz()));
        Set<HighwayData.Highway> found = new LinkedHashSet<>();
        while (!queue.isEmpty()) {
            var linked = junctions.remove(queue.remove());
            if (linked == null) continue;
            for (var h : linked) if (found.add(h)) {
                queue.add(node(h.ax, h.az)); queue.add(node(h.bx, h.bz));
                for (var r : h.rings.values()) queue.add(node((int)Math.floor(r.x), (int)Math.floor(r.z)));
            }
        }
        return found;
    }

    static int routeBonus(BlockPos base, List<BlockPos> stops) {
        double d = 0;
        BlockPos cur = base;
        for (BlockPos s : stops) { d += Math.sqrt(dist2(cur, s)); cur = s; }
        d += Math.sqrt(dist2(cur, base));
        return Math.min(320, (int) Math.round(d / 100.0 * 15.0));
    }

    static CarEntity prepareTanker(ServerLevel sl, CityLayout l, ServerPlayer p) {
        CarEntity own = findOwn(sl, p.blockPosition(), p, 40.0D);
        if (own == null && sl.hasChunkAt(l.abs(l.garage()[0] + 4, 0, l.garage()[1] + 15))) {
            own = findOwn(sl, l.abs(l.garage()[0] + 4, 0, l.garage()[1] + 15), p, 36.0D);
        }
        if (own != null) return own;
        int[] g = l.garage();
        BlockPos base = l.abs(g[0] + 4, 0, g[1] + 15);
        if (!sl.hasChunkAt(base)) return null;
        return spawnLoan(sl, p, new BlockPos[]{
            l.abs(g[0] + 5, 0, g[1] + 20), l.abs(g[0] + 16, 0, g[1] + 20), l.abs(g[0] + 5, 0, g[1] + 27)});
    }

    private static CarEntity spawnLoan(ServerLevel sl, ServerPlayer p, BlockPos[] spots) {
        for (BlockPos sp : spots) {
            if (!sl.hasChunkAt(sp)) continue;
            CarEntity car = ModEntities.CAR.get().create(sl);
            if (car == null) return null;
            car.setModel(Cars.byId(Cars.FUEL_TANKER));
            car.moveTo(sp.getX() + 0.5D, sp.getY(), sp.getZ() + 0.5D, 90.0F, 0.0F);
            if (!sl.noCollision(car, car.getBoundingBox())
                || !sl.getEntitiesOfClass(CarEntity.class, car.getBoundingBox()).isEmpty()) continue;
            car.setOwner(p.getUUID());
            car.setShiftLoan(true);
            car.setColor(0);
            car.addFuel(car.getTank());
            car.finalizeSpawn(sl, sl.getCurrentDifficultyAt(sp), MobSpawnType.EVENT, null, null);
            if (sl.addFreshEntity(car)) return car;
        }
        return null;
    }

    private static CarEntity findOwn(ServerLevel sl, BlockPos pos, ServerPlayer p, double r) {
        if (p.getVehicle() instanceof CarEntity rc && rc.isTanker() && !rc.isShiftLoan()
            && p.getUUID().equals(rc.getOwner())) return rc;
        return sl.getEntitiesOfClass(CarEntity.class, new AABB(pos).inflate(r),
            e -> e.isAlive() && e.isTanker() && !e.isShiftLoan() && p.getUUID().equals(e.getOwner())).stream()
            .min(Comparator.comparingDouble(e -> e.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)))
            .orElse(null);
    }

    static void release(ServerLevel sl, UUID id) {
        if (id == null) return;
        Entity e = sl.getEntity(id);
        if (e instanceof CarEntity c && c.isShiftLoan()) {
            c.ejectPassengers();
            c.discard();
        } else if (e instanceof CarEntity c && c.isShiftCargo()) {
            c.addCisternFuel(-c.getCisternFuel());
            c.setShiftCargo(false);
        }
    }

    private static CarEntity assignedAt(ServerPlayer p, BlockPos pos, UUID id) {
        if (id == null || !(p.serverLevel().getEntity(id) instanceof CarEntity c)) return null;
        return c.isAlive() && c.isTanker() && p.getUUID().equals(c.getOwner())
            && c.distanceToSqr(pos.getX() + .5, pos.getY(), pos.getZ() + .5) <= 18 * 18 ? c : null;
    }

    static int step(ServerPlayer p, ServerLevel sl, BlockPos base, List<BlockPos> stops, BitSet done,
                    boolean needLoad, UUID tankerId, Consumer<UUID> setTanker) {
        if (needLoad) {
            if (!near2d(p, base, 14)) return fail(p, "not_here");
            CarEntity tanker = assignedAt(p, base, tankerId);
            if (tanker == null && tankerId == null) {
                tanker = spawnLoan(sl, p, new BlockPos[]{base.offset(1, 0, 5), base.offset(12, 0, 5), base.offset(1, 0, 12)});
                if (tanker != null) setTanker.accept(tanker.getUUID());
            }
            if (tanker == null) return fail(p, "need_tanker");
            if (tanker.isEngineOn()) return failRaw(p, "msg.maniaccity.pump_engine_on");
            if (tanker.getCisternFuel() > 0) return fail(p, "empty_tanker");
            tanker.addCisternFuel(CarEntity.CISTERN_CAPACITY);
            tanker.setShiftCargo(true);
            sl.playSound(null, base, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.1F, 0.65F);
            p.sendSystemMessage(Component.translatable(PREFIX + "tanker_loaded", Math.round(tanker.getCisternFuel())));
            return 1;
        }
        if (done.cardinality() == stops.size()) {
            if (!near2d(p, base, 16)) return fail(p, "not_here");
            CarEntity tanker = assignedAt(p, base, tankerId);
            if (tanker == null) return fail(p, "need_tanker");
            tanker.setShiftCargo(false);
            return 3;
        }
        int hit = -1;
        for (int i = 0; i < stops.size(); i++) {
            if (!done.get(i) && near2d(p, stops.get(i), 15)) { hit = i; break; }
        }
        if (hit < 0) return fail(p, "not_here");
        CarEntity tanker = assignedAt(p, stops.get(hit), tankerId);
        if (tanker == null) return fail(p, "need_tanker");
        if (tanker.isEngineOn()) return failRaw(p, "msg.maniaccity.pump_engine_on");
        float share = CarEntity.CISTERN_CAPACITY / Math.max(1, stops.size());
        if (!tanker.isShiftCargo() || tanker.getCisternFuel() < share) return fail(p, "cistern_low");
        float drained = -tanker.addCisternFuel(-share);
        OilMarket.stockIn(PlayerData.get(p.server), Math.max(1, Math.round(drained / Tuning.LITERS_PER_BARREL)));
        done.set(hit);
        sl.playSound(null, stops.get(hit), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.1F, 0.6F);
        p.sendSystemMessage(Component.translatable(PREFIX + "tanker_unloaded",
            Math.round(drained), done.cardinality(), stops.size()));
        return 2;
    }

    private static boolean near2d(ServerPlayer p, BlockPos pos, int r) {
        if (Math.abs(p.getY() - pos.getY()) > 6 || dist2(p.blockPosition(), pos) > r * r) return false;
        // A highway stop stores its island centre; its two pumps are three blocks either side.
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 0, 4))) {
            if (p.serverLevel().hasChunkAt(at) && p.serverLevel().getBlockState(at).is(com.maniaccity.registry.ModBlocks.FUEL_PUMP.get())) return true;
        }
        return false;
    }

    private static int fail(ServerPlayer p, String k) { p.sendSystemMessage(Component.translatable(PREFIX + k)); return -1; }
    private static int failRaw(ServerPlayer p, String k) { p.sendSystemMessage(Component.translatable(k)); return -1; }
}

package com.maniaccity.mechanic;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.api.Profession;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.Canvas;
import com.maniaccity.world.CityProfile;
import com.maniaccity.world.PlotBuilder;
import com.maniaccity.world.RoadBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Cities live and grow on their own: a town hall with a ruler, a treasury fed by taxes and industry, a stock of building
 * materials made by factories, builders who raise new districts ring by ring (four rings), and finally a road to the
 * neighbouring city. The number of builders sets the pace. See Government for the rulers and the player's way to power.
 */
public class GrowthMechanic extends BaseMechanic {
    public static final int ROAD_FORCED = 1 << 20;

    private static final class BuildJob {
        final List<com.maniaccity.world.Canvas.BlockEdit> edits;
        int idx;
        BuildJob(List<com.maniaccity.world.Canvas.BlockEdit> edits) { this.edits = edits; }
    }

    private static final Map<String, BuildJob> BUILD_JOBS = new java.util.HashMap<>();

    private static String jobKey(CityInfo info, GrowthData.Plot p) {
        int[] o = PlotBuilder.plotOrigin(info, p);
        return info.dim() + "|" + o[0] + "|" + o[1] + "|" + p.type;
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        BUILD_JOBS.clear();
    }

    public GrowthMechanic() {
        super("growth");
    }

    public static int day(MinecraftServer server) {
        return (int) (server.overworld().getDayTime() / 24000L);
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 2 == 0) tickBlockBuilds(server, now);
        if (now % 4 == 3) paveHallFrontage(server);
        if (now % Tuning.GROWTH_STAGE_TICKS != 17) return;
        CityData cd = CityData.get(server);
        if (cd.cities.isEmpty()) return;
        GrowthData gd = GrowthData.get(server);
        int day = day(server);
        long time = server.overworld().getGameTime();
        for (CityInfo info : new ArrayList<>(cd.cities)) {
            ServerLevel level = Levels.find(server, info.dim());
            if (level == null) continue;
            try {
                step(server, cd, level, info, gd.of(info), day, time);
            } catch (RuntimeException e) {
                ManiacCity.LOGGER.error("[ManiacCity] growth failed in city {}", info, e);
            }
            gd.setDirty();
        }
    }

    // ---------------------------------------------------------------- one city

    private void step(MinecraftServer server, CityData cd, ServerLevel level, CityInfo info, GrowthData.Growth g, int day, long time) {
        CityProfile prof = CityProfile.of(info);
        if (g.lastDay < 0) init(prof, g, day);
        ensureTownHall(level, info, prof, g, time);
        if (prof.tier >= 2 && !g.suburbBuilt && g.townHall() != null && g.townHall().stage >= 4
            && level.isLoaded(BlockPos.containing(info.center()))) {
            g.suburbBuilt = true;
        }
        int offscreenFinishes = 0;
        for (GrowthData.Plot p : new ArrayList<>(g.plots)) {
            if (p.stage < 4 && p.type != PlotBuilder.TOWN_HALL) {
                if (advance(level, info, prof, g, p, time, offscreenFinishes == 0)) offscreenFinishes++;
            }
        }
        if (day != g.lastDay) {
            g.lastDay = day;
            daily(server, level, info, prof, g, day);
        }
        // City plot-building removed; only intercity & village highways are built.
    }

    private static void init(CityProfile prof, GrowthData.Growth g, int day) {
        g.lastDay = day;
        double k = prof.policeState() ? 2.0D : 1.0D;
        g.treasury = (long) (switch (prof.tier) { case 0 -> 600; case 1 -> 4000; default -> 15000; } * k);
        g.builders = switch (prof.tier) { case 0 -> 2; case 1 -> 3; default -> 5; };
        g.bricks = switch (prof.tier) { case 0 -> 60; case 1 -> 150; default -> 400; };
        g.planks = switch (prof.tier) { case 0 -> 40; case 1 -> 100; default -> 300; };
        g.steel = switch (prof.tier) { case 0 -> 0; case 1 -> 10; default -> 40; };
        g.tax = prof.policeState() ? 25 : 10;
    }

    // ---------------------------------------------------------------- town hall and ruler

    private void ensureTownHall(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, long time) {
        GrowthData.Plot th = g.townHall();
        if (th == null) {
            th = PlotBuilder.centralHall();
            th.startedAt = time;
            th.stageAt = time;
            g.plots.add(th);
        }
        if (th.stage < 4 && PlotBuilder.plotLoaded(level,info,th)) {
            PlotBuilder.stage(level,info,th,th.stage);
            th.stage++;
            th.stageAt = time;
        }
        if (th.stage >= 4 && !g.hallEntryChecked) g.hallEntryChecked = PlotBuilder.repairHallEntry(level,info,th);
        if (th.stage >= 4 && (prof.tier == 2 || prof.policeState()) && g.guardPosts != 3 && PlotBuilder.plotLoaded(level,info,th))
            HallAccess.staff(level, info, th, g);
        if (th.stage >= 4 && g.ruler == null && g.playerRuler == null && !g.vacant
            && level.isLoaded(pos(info,th,PlotBuilder.inside(th.type,th.facing())))) spawnRuler(level, info, prof, g);
    }

    private static void paveHallFrontage(MinecraftServer server) {
        GrowthData data = GrowthData.get(server);
        for (CityInfo info : CityData.get(server).cities) {
            var g = data.cities.get(GrowthData.key(info));
            if (g == null || g.hallFrontage.isEmpty()) continue;
            ServerLevel level = Levels.find(server,info.dim());
            if (level == null) continue;
            for (var it=g.hallFrontage.iterator(); it.hasNext();) {
                ChunkPos cp = new ChunkPos(it.next());
                if (level.getChunkSource().getChunkNow(cp.x,cp.z) == null) continue;
                int side=(int)Math.floorMod(info.seed(),4L);
                PlotBuilder.roadSide(level,info,1,side,g.roadClass,new BoundingBox(cp.getMinBlockX(),info.gy()-12,
                    cp.getMinBlockZ(),cp.getMaxBlockX(),info.gy()+40,cp.getMaxBlockZ()));
                it.remove(); data.setDirty(); return;
            }
        }
    }

    public static BlockPos pos(CityInfo info, GrowthData.Plot p, int[] rel) {
        int[] o = PlotBuilder.plotOrigin(info, p);
        return new BlockPos(o[0] + rel[0], info.gy(), o[1] + rel[1]);
    }

    /** A new NPC ruler at the desk of the town hall (and, in a dictatorship, a guard in front of it). */
    public static void spawnRuler(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g) {
        GrowthData.Plot th = g.townHall();
        if (th == null) return;
        BlockPos mid = pos(info, th, PlotBuilder.inside(th.type, th.facing()));
        BlockPos spot = mid.offset(0, 1, 1);
        CitizenEntity c = spawn(level, spot, Professions.ruler(prof.regime), mid, null);
        if (c != null) {
            g.ruler = c.getUUID();
            g.vacant = false;
        }
    }

    @SubscribeEvent
    public void onRulerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CitizenEntity c) || c.level().isClientSide) return;
        MinecraftServer server = c.getServer();
        if (server == null) return;
        GrowthData gd = GrowthData.get(server);
        UUID id = c.getUUID();
        for (Map.Entry<String, GrowthData.Growth> en : gd.cities.entrySet()) {
            GrowthData.Growth g = en.getValue();
            if (!id.equals(g.ruler)) continue;
            g.ruler = null;
            g.vacant = true;
            g.vacantDay = day(server);
            gd.setDirty();
            Component dead = Component.translatable("msg.maniaccity.ruler_dead", Component.translatable(c.getProfession().translationKey()));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < 400.0D * 400.0D) p.sendSystemMessage(dead);
            }
            if (event.getSource().getEntity() instanceof ServerPlayer killer) {
                killer.sendSystemMessage(Component.translatable("msg.maniaccity.ruler_killed"));
            }
        }
    }

    // ---------------------------------------------------------------- the daily budget

    private static void daily(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, int day) {
        int shops = g.count(PlotBuilder.SHOP), farms = g.count(PlotBuilder.FARM), barracks = g.count(PlotBuilder.BARRACKS);
        int bw = g.count(PlotBuilder.BRICKWORKS), sw = g.count(PlotBuilder.SAWMILL), st = g.count(PlotBuilder.STEELWORKS);
        long bizIncome = 30L * shops + 25L * g.count(PlotBuilder.CAFE) + 35L * g.count(PlotBuilder.GARAGE)
            + 45L * g.count(PlotBuilder.OFFICE) + 50L * g.count(PlotBuilder.HOTEL) + 40L * g.count(PlotBuilder.CINEMA)
            + 70L * g.count(PlotBuilder.MALL) + 85L * g.count(PlotBuilder.BANK) + 90L * g.count(PlotBuilder.CASINO);
        com.maniaccity.civic.CivicData.City cv = com.maniaccity.civic.Civic.city(server, info);
        double pop = com.maniaccity.civic.Civic.population(prof, g, cv);
        int wage = switch (prof.tier) { case 0 -> 6; case 1 -> 14; default -> 28; };
        long income = com.maniaccity.civic.Rules.taxIncome(pop, wage, cv) + bizIncome + 25L * farms + 60L * (bw + sw) + 90L * st;
        long builderCosts = 15L * g.builders + 10L * barracks;
        long[] money = com.maniaccity.civic.Rules.budget(prof, g, cv, pop, income, builderCosts);
        g.treasury += money[0] - money[1];
        if (g.treasury < 0) {                                           // bankrupt: builders are laid off
            g.treasury = 0;
            if (g.builders > 1) g.builders--;
        }
        // factories
        g.bricks = Math.min(5000, g.bricks + 25 * bw);
        g.planks = Math.min(5000, g.planks + 30 * sw);
        g.steel = Math.min(2000, g.steel + 8 * st);
        // no factory: buy on the market
        if (bw == 0 && g.bricks < 40 && g.treasury >= 300) { g.bricks += 30; g.treasury -= 180; }
        if (sw == 0 && g.planks < 40 && g.treasury >= 300) { g.planks += 30; g.treasury -= 150; }
        if (st == 0 && g.steel < 10 && g.treasury >= 500) { g.steel += 5; g.treasury -= 250; }
        // a player at the head of the state draws a salary
        if (g.playerRuler != null) {
            ServerPlayer p = server.getPlayerList().getPlayer(g.playerRuler);
            if (p != null && g.treasury >= Tuning.RULER_SALARY) {
                g.treasury -= Tuning.RULER_SALARY;
                Economy.addIncome(p, Tuning.RULER_SALARY);
                p.sendSystemMessage(Component.translatable("msg.maniaccity.ruler_salary", Tuning.RULER_SALARY));
            }
        }
        // an empty chair is filled again
        if (!prof.lawless() && g.vacant && g.playerRuler == null && cv.election.phase == 0) {
            int wait = prof.policeState() ? 1 : 3;
            if (day - g.vacantDay >= wait) {
                spawnRuler(level, info, prof, g);
                Government.notifyNear(level, info, Component.translatable("msg.maniaccity.new_ruler"));
            }
        }
    }

    // ---------------------------------------------------------------- new plots

    private static boolean taken(GrowthData.Growth g, int ring, int side, int k) {
        for (GrowthData.Plot p : g.plots) if (!p.custom && p.ring == ring && p.side == side && p.k == k) return true;
        return false;
    }

    private static boolean overlapsPlot(CityInfo info, GrowthData.Growth g, int cx, int cz, @javax.annotation.Nullable GrowthData.Plot ignore) {
        int x1 = cx, z1 = cz, x2 = cx + PlotBuilder.PLOT - 1, z2 = cz + PlotBuilder.PLOT - 1;
        // do not overlap the 205x205 city core
        if (x2 >= 0 && x1 < CityInfo.SIZE && z2 >= 0 && z1 < CityInfo.SIZE) return true;
        for (GrowthData.Plot p : g.plots) {
            if (p == ignore) continue;
            int[] o = PlotBuilder.plotOrigin(info, p);
            int ox = o[0] - info.ox(), oz = o[1] - info.oz();
            if (x2 >= ox && x1 <= ox + PlotBuilder.PLOT - 1 && z2 >= oz && z1 <= oz + PlotBuilder.PLOT - 1) return true;
        }
        return false;
    }

    public static int autoZone(CityInfo info, int side) {
        int[] m = {PlotBuilder.RES, PlotBuilder.COM, PlotBuilder.IND, PlotBuilder.RES};
        return m[(side + (int) Math.floorMod(info.seed(), 4L)) & 3];
    }

    public static int zoneOfSide(CityInfo info, GrowthData.Growth g, int side) {
        return g.zones[side] >= 0 ? g.zones[side] : autoZone(info, side);
    }

    /** {ring, side, k} of the next free plot for a building of this type, or null when all four rings are full. */
    private static int[] slot(CityInfo info, GrowthData.Growth g, int type, Random r) {
        int zone = PlotBuilder.zoneOf(type);
        int[] fallback = null;
        for (int ring = 1; ring <= PlotBuilder.RINGS; ring++) {
            List<int[]> best = new ArrayList<>(), ok = new ArrayList<>(), bad = new ArrayList<>();
            for (int side = 0; side < PlotBuilder.SIDES; side++) {
                int[] ks = PlotBuilder.positions(ring, side);
                for (int k = 0; k < ks.length; k++) {
                    if (taken(g, ring, side, k)) continue;
                    int[] s = {ring, side, k};
                    int sz = zoneOfSide(info, g, side);
                    if (sz == zone) best.add(s);
                    else if (g.zones[side] < 0) ok.add(s);
                    else bad.add(s);
                }
            }
            if (!best.isEmpty()) return best.get(r.nextInt(best.size()));
            if (!ok.isEmpty()) return ok.get(r.nextInt(ok.size()));
            if (fallback == null && !bad.isEmpty()) fallback = bad.get(r.nextInt(bad.size()));
        }
        return fallback;
    }

    public static boolean noFreeSlot(CityInfo info, GrowthData.Growth g) {
        for (int ring = 1; ring <= PlotBuilder.RINGS; ring++)
            for (int side = 0; side < PlotBuilder.SIDES; side++) {
                int n = PlotBuilder.positions(ring, side).length;
                for (int k = 0; k < n; k++) if (!taken(g, ring, side, k)) return false;
            }
        return true;
    }

    private static int[] priced(GrowthData.Growth g, int type, CityProfile prof) {
        int[] c = PlotBuilder.cost(type).clone();
        if (prof.policeState()) c[3] = c[3] * 7 / 10;
        return c;
    }

    private static boolean affordable(GrowthData.Growth g, int type, CityProfile prof) {
        int[] c = priced(g, type, prof);
        return g.bricks >= c[0] && g.planks >= c[1] && g.steel >= c[2] && g.treasury >= c[3];
    }

    private static void pay(GrowthData.Growth g, int type, CityProfile prof) {
        int[] c = priced(g, type, prof);
        g.bricks -= c[0];
        g.planks -= c[1];
        g.steel -= c[2];
        g.treasury -= c[3];
    }

    private static int[][] weights(int tier) {
        // type, weight
        return switch (tier) {
            case 0 -> new int[][]{{PlotBuilder.COTTAGE, 40}, {PlotBuilder.FARM, 20}, {PlotBuilder.BRICK, 10}, {PlotBuilder.SHOP, 8},
                {PlotBuilder.PARK, 2}, {PlotBuilder.FLATS, 5}, {PlotBuilder.BRICKWORKS, 7}, {PlotBuilder.SAWMILL, 8}};
            case 1 -> new int[][]{{PlotBuilder.COTTAGE, 20}, {PlotBuilder.BRICK, 25}, {PlotBuilder.FLATS, 15}, {PlotBuilder.SHOP, 15},
                {PlotBuilder.FARM, 8}, {PlotBuilder.PARK, 7}, {PlotBuilder.BRICKWORKS, 5}, {PlotBuilder.SAWMILL, 5}};
            default -> new int[][]{{PlotBuilder.COTTAGE, 8}, {PlotBuilder.BRICK, 30}, {PlotBuilder.FLATS, 22}, {PlotBuilder.SHOP, 18},
                {PlotBuilder.FARM, 2}, {PlotBuilder.PARK, 12}, {PlotBuilder.BRICKWORKS, 4}, {PlotBuilder.STEELWORKS, 4}};
        };
    }

    private static int chooseType(GrowthData.Growth g, CityProfile prof, Random r) {
        int n = g.plots.size();
        int factories = g.count(PlotBuilder.BRICKWORKS) + g.count(PlotBuilder.SAWMILL) + g.count(PlotBuilder.STEELWORKS);
        if (g.count(PlotBuilder.BRICKWORKS) == 0 && n >= 2) return PlotBuilder.BRICKWORKS;     // the economy rests on factories
        if (g.count(PlotBuilder.SAWMILL) == 0 && n >= 3) return PlotBuilder.SAWMILL;
        if (g.count(PlotBuilder.STEELWORKS) == 0 && g.steel < 5 && n >= 7) return PlotBuilder.STEELWORKS;
        int wantBarracks = n / 12 + (prof.policeState() ? 1 : 0);
        if (n >= 5 && g.count(PlotBuilder.BARRACKS) < wantBarracks) return PlotBuilder.BARRACKS;
        if (factories * 5 < n && n >= 10) return r.nextBoolean() ? PlotBuilder.BRICKWORKS : PlotBuilder.SAWMILL;
        int[][] w = weights(prof.tier);
        int sum = 0;
        for (int[] e : w) sum += e[1];
        int x = r.nextInt(sum);
        for (int[] e : w) {
            if ((x -= e[1]) < 0) return e[0];
        }
        return PlotBuilder.COTTAGE;
    }

    private void startPlot(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, long time) {
        GrowthData.Plot th = g.townHall();
        if (th == null || th.stage < 4) return;
        if (g.plots.size() >= Tuning.GROWTH_MAX_PLOTS) return;
        int maxParallel = Math.max(1, Math.min(6, g.builders / 2));
        if (g.activeCount() >= maxParallel) return;
        long interval = Math.max(600L, 24000L / Math.max(1, g.builders));
        if (time - g.lastStart < interval) return;
        Random r = new Random(info.seed() * 31L + g.plots.size() * 7919L + 13L);
        int type;
        boolean queued = !g.queue.isEmpty();
        if (queued) {
            type = PlotBuilder.typeByName(g.queue.get(0));
            if (type < 0 || type == PlotBuilder.TOWN_HALL) { g.queue.remove(0); return; }
            if (!affordable(g, type, prof)) return;                  // wait for money and materials
        } else {
            type = chooseType(g, prof, r);
            if (!affordable(g, type, prof)) {
                int[] cheap = {PlotBuilder.COTTAGE, PlotBuilder.FARM, PlotBuilder.PARK};
                type = -1;
                for (int t : cheap) if (affordable(g, t, prof)) { type = t; break; }
                if (type < 0) return;
            }
        }
        int[] s = slot(info, g, type, r);
        if (s == null) return;                                       // everything is built: the road comes next
        if (queued) g.queue.remove(0);
        pay(g, type, prof);
        GrowthData.Plot p = new GrowthData.Plot();
        p.ring = s[0]; p.side = s[1]; p.k = s[2]; p.type = type;
        p.startedAt = time;
        p.stageAt = time;
        g.plots.add(p);
        g.lastStart = time;
        ensureRoad(level, info, g, p.ring, p.side);
        p.stage = 1;
        ManiacCity.LOGGER.info("[ManiacCity] new {} in ring {} of city {}", PlotBuilder.NAMES[type], p.ring, info);
    }

    /**
     * A building ordered in the construction menu: arg = "type.quality.side.ring.slot[.facing]". The treasury pays (a creative player
     * builds for free); the crew then builds it stage by stage like any other plot.
     */
    public static String placeOrder(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, net.minecraft.server.level.ServerPlayer who, String arg) {
        String[] a = arg.split("\\.");
        if (a.length != 5 && a.length != 6) return "civic.fb.bad";
        int type, q, side, ring, k, rot = -1;
        try {
            type = Integer.parseInt(a[0]); q = Integer.parseInt(a[1]); side = Integer.parseInt(a[2]);
            ring = Integer.parseInt(a[3]); k = Integer.parseInt(a[4]);
            if (a.length == 6) rot = Integer.parseInt(a[5]);
        } catch (NumberFormatException e) {
            return "civic.fb.bad";
        }
        if (type < 0 || type >= PlotBuilder.NAMES.length || type == PlotBuilder.TOWN_HALL || q < 0 || q > 3
            || side < 0 || side > 3 || ring < 1 || ring > PlotBuilder.RINGS || rot < -1 || rot > 3) return "civic.fb.bad";
        int[] slots = PlotBuilder.positions(ring, side);
        if (k < 0 || k >= slots.length) return "civic.fb.bad";
        if (taken(g, ring, side, k)) return "civic.fb.slot_taken";
        boolean free = who.isCreative();
        if (!free && g.plots.size() >= Tuning.GROWTH_MAX_PLOTS) return "civic.fb.plots_max";
        GrowthData.Plot th = g.townHall();
        if (!free && (th == null || th.stage < 4)) return "civic.fb.no_hall";
        int[] c = scaledCost(g, type, prof, q);
        if (!free) {
            if (g.bricks < c[0] || g.planks < c[1] || g.steel < c[2] || g.treasury < c[3]) return "civic.fb.no_treasury";
            g.bricks -= c[0]; g.planks -= c[1]; g.steel -= c[2]; g.treasury -= c[3];
        }
        long time = level.getGameTime();
        GrowthData.Plot p = new GrowthData.Plot();
        p.ring = ring; p.side = side; p.k = k; p.type = type; p.quality = q; p.face = rot == side ? -1 : rot;
        p.startedAt = time;
        p.stageAt = time;
        g.plots.add(p);
        g.lastStart = time;
        ensureRoad(level, info, g, ring, side);
        p.stage = 1;
        return "civic.ok.placed";
    }

    /** Places a building freely anywhere on the planner map: arg = "type.quality.cx.cz.facing". */
    public static String placeFree(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, ServerPlayer who, String arg) {
        String[] a = arg.split("\\.");
        if (a.length != 5) return "civic.fb.bad";
        int type, q, cx, cz, face;
        try {
            type = Integer.parseInt(a[0]); q = Integer.parseInt(a[1]);
            cx = Integer.parseInt(a[2]); cz = Integer.parseInt(a[3]); face = Integer.parseInt(a[4]);
        } catch (NumberFormatException e) {
            return "civic.fb.bad";
        }
        if (type < 0 || type >= PlotBuilder.NAMES.length || type == PlotBuilder.TOWN_HALL || q < 0 || q > 3
            || face < 0 || face > 3 || cx < -300 || cx > 500 || cz < -300 || cz > 500) return "civic.fb.bad";
        if (overlapsPlot(info, g, cx, cz, null)) return "civic.fb.slot_taken";
        boolean free = who.isCreative();
        if (!free && g.plots.size() >= Tuning.GROWTH_MAX_PLOTS) return "civic.fb.plots_max";
        GrowthData.Plot th = g.townHall();
        if (!free && (th == null || th.stage < 4)) return "civic.fb.no_hall";
        int[] c = scaledCost(g, type, prof, q);
        if (!free) {
            if (g.bricks < c[0] || g.planks < c[1] || g.steel < c[2] || g.treasury < c[3]) return "civic.fb.no_treasury";
            g.bricks -= c[0]; g.planks -= c[1]; g.steel -= c[2]; g.treasury -= c[3];
        }
        long time = level.getGameTime();
        GrowthData.Plot p = new GrowthData.Plot();
        p.custom = true; p.cx = cx; p.cz = cz; p.type = type; p.quality = q; p.face = face; p.side = face;
        p.startedAt = time; p.stageAt = time; p.stage = 1;
        g.plots.add(p);
        g.lastStart = time;
        return "civic.ok.placed";
    }

    /** Moves an existing building on the map: arg = "plotIndex.cx.cz.facing". */
    public static String movePlot(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, ServerPlayer who, String arg) {
        String[] a = arg.split("\\.");
        if (a.length != 4) return "civic.fb.bad";
        int idx, cx, cz, face;
        try {
            idx = Integer.parseInt(a[0]); cx = Integer.parseInt(a[1]); cz = Integer.parseInt(a[2]); face = Integer.parseInt(a[3]);
        } catch (NumberFormatException e) {
            return "civic.fb.bad";
        }
        if (idx < 0 || idx >= g.plots.size() || face < 0 || face > 3 || cx < -300 || cx > 500 || cz < -300 || cz > 500) return "civic.fb.bad";
        GrowthData.Plot p = g.plots.get(idx);
        if (p.type == PlotBuilder.TOWN_HALL) return "civic.fb.bad";
        if (overlapsPlot(info, g, cx, cz, p)) return "civic.fb.slot_taken";
        BUILD_JOBS.remove(jobKey(info, p));
        PlotBuilder.clearPlot(level, info, p);
        p.custom = true;
        p.cx = cx;
        p.cz = cz;
        p.face = face;
        p.side = face;
        p.stage = 1;
        p.stageAt = level.getGameTime();
        return "civic.ok.moved";
    }

    /** Draws a custom city road from the planner map: arg = "x1.z1.x2.z2.quality". */
    public static String drawCustomRoad(ServerLevel level, CityInfo info, GrowthData.Growth g, ServerPlayer who, String arg) {
        String[] a = arg.split("\\.");
        if (a.length != 5) return "civic.fb.bad";
        int x1, z1, x2, z2, q;
        try {
            x1 = Integer.parseInt(a[0]); z1 = Integer.parseInt(a[1]);
            x2 = Integer.parseInt(a[2]); z2 = Integer.parseInt(a[3]); q = Integer.parseInt(a[4]);
        } catch (NumberFormatException e) {
            return "civic.fb.bad";
        }
        if (q < 0 || q > 3 || Math.abs(x1) > 520 || Math.abs(z1) > 520 || Math.abs(x2) > 520 || Math.abs(z2) > 520) return "civic.fb.bad";
        double len = Math.hypot(x2 - x1, z2 - z1);
        if (len < 3.0D || len > 350.0D) return "civic.fb.bad";
        long price = (long) Math.ceil(len) * HighwayMechanic.PRICE[q];
        if (!who.isCreative()) {
            if (price > g.treasury) return "civic.fb.no_treasury";
            g.treasury -= price;
        }
        PlotBuilder.customRoad(level, info, x1, z1, x2, z2, q);
        g.customRoads.add(new int[]{x1, z1, x2, z2, q});
        return "civic.ok.custom_road";
    }

    /** Demolishes an existing building on the map (50% refund in Survival): arg = "plotIndex". */
    public static String demolishPlot(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, ServerPlayer who, String arg) {
        int idx;
        try {
            idx = Integer.parseInt(arg.trim());
        } catch (NumberFormatException e) {
            return "civic.fb.bad";
        }
        if (idx < 0 || idx >= g.plots.size()) return "civic.fb.bad";
        GrowthData.Plot p = g.plots.get(idx);
        if (p.type == PlotBuilder.TOWN_HALL) return "civic.fb.bad";
        BUILD_JOBS.remove(jobKey(info, p));
        PlotBuilder.clearPlot(level, info, p);
        g.plots.remove(idx);
        if (!who.isCreative()) {
            int[] c = scaledCost(g, p.type, prof, p.quality);
            g.treasury += c[3] / 2;
        }
        return "civic.ok.demolished";
    }

    /** {bricks, planks, steel, money} of a building of this condition. */
    public static int[] scaledCost(GrowthData.Growth g, int type, CityProfile prof, int quality) {
        int[] c = priced(g, type, prof);
        double f = com.maniaccity.world.Weathering.PRICE[Math.max(0, Math.min(3, quality))];
        for (int i = 0; i < 4; i++) c[i] = (int) Math.ceil(c[i] * f);
        return c;
    }

    private static void ensureRoad(ServerLevel level, CityInfo info, GrowthData.Growth g, int ring, int side) {
        int bit = 1 << ((ring - 1) * 4 + side);
        if ((g.roadMask & bit) != 0) return;
        g.roadMask |= bit;
        PlotBuilder.roadSide(level, info, ring, side, g.roadClass);
    }

    /** Lays every ring road that exists again in the current road class. Returns how many sides were redone. */
    public static int repaveRings(ServerLevel level, CityInfo info, GrowthData.Growth g) {
        int n = 0;
        for (int ring = 1; ring <= PlotBuilder.RINGS; ring++) {
            for (int side = 0; side < 4; side++) {
                if ((g.roadMask & (1 << ((ring - 1) * 4 + side))) == 0) continue;
                PlotBuilder.roadSide(level, info, ring, side, g.roadClass);
                n++;
            }
        }
        g.hallFrontage.clear();
        return n;
    }

    // ---------------------------------------------------------------- construction

    private static boolean playerNear(ServerLevel level, double x, double z) {
        double r = Tuning.GROWTH_PLAYER_NEAR;
        for (ServerPlayer pl : level.players()) {
            double dx = pl.getX() - x, dz = pl.getZ() - z;
            if (dx * dx + dz * dz < r * r) return true;
        }
        return false;
    }

    /** Advances all active plots block-by-block so players watch buildings rise layer by layer. */
    private static void tickBlockBuilds(MinecraftServer server, long now) {
        CityData cd = CityData.get(server);
        if (cd.cities.isEmpty()) return;
        GrowthData gd = GrowthData.get(server);
        boolean dirty = false;
        for (CityInfo info : cd.cities) {
            GrowthData.Growth g = gd.cities.get(GrowthData.key(info));
            if (g == null || g.activeCount() == 0) continue;
            ServerLevel level = Levels.find(server, info.dim());
            if (level == null) continue;
            CityProfile prof = CityProfile.of(info);
            int perPlot = Math.max(2, (g.builders * 2) / Math.max(1, g.activeCount()));
            for (GrowthData.Plot p : new ArrayList<>(g.plots)) {
                if (p.stage >= 4 || p.type == PlotBuilder.TOWN_HALL) continue;
                BlockPos front = pos(info, p, PlotBuilder.front(p.type, p.facing()));
                if (!level.isLoaded(front)) continue;
                if (!playerNear(level, front.getX(), front.getZ())) continue;
                if (!PlotBuilder.plotLoaded(level,info,p)) continue;
                String jk = jobKey(info, p);
                BuildJob job = BUILD_JOBS.computeIfAbsent(jk, k -> new BuildJob(PlotBuilder.planAll(level, info, p)));
                int placed = 0;
                BlockPos lastPlaced = null;
                BlockState lastState = null;
                while (job.idx < job.edits.size() && placed < perPlot) {
                    com.maniaccity.world.Canvas.BlockEdit e = job.edits.get(job.idx++);
                    BlockState cur = level.getBlockState(e.pos());
                    if (cur.equals(e.state())) continue;
                    level.setBlock(e.pos(), e.state(), Canvas.WRITE_FLAGS);
                    placed++;
                    lastPlaced = e.pos();
                    lastState = e.state();
                }
                if (lastPlaced != null && !lastState.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, lastState),
                        lastPlaced.getX() + 0.5D, lastPlaced.getY() + 0.5D, lastPlaced.getZ() + 0.5D, 4, 0.25D, 0.25D, 0.25D, 0.05D);
                    if (now % 8 == 0) {
                        var st = lastState.getSoundType();
                        level.playSound(null, lastPlaced, st.getPlaceSound(), SoundSource.BLOCKS, 0.45F, st.getPitch());
                    }
                }
                int total = Math.max(1, job.edits.size());
                int newStage = Math.min(3, 1 + (job.idx * 3) / total);
                if (newStage > p.stage) { p.stage = newStage; p.stageAt = now; dirty = true; }
                if (job.idx >= job.edits.size()) {
                    for (com.maniaccity.world.Canvas.BlockEdit e : job.edits) {
                        Block b = e.state().getBlock();
                        if (b instanceof IronBarsBlock || b instanceof FenceBlock || b instanceof WallBlock) {
                            BlockState cur = level.getBlockState(e.pos());
                            BlockState upd = Block.updateFromNeighbourShapes(cur, level, e.pos());
                            if (upd != cur) level.setBlock(e.pos(), upd, Canvas.WRITE_FLAGS);
                        }
                    }
                    BUILD_JOBS.remove(jk);
                    finish(level, info, prof, g, p);
                    dirty = true;
                }
            }
        }
        if (dirty) gd.setDirty();
    }

    private static boolean advance(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, GrowthData.Plot p, long time, boolean allowInstant) {
        BlockPos front = pos(info, p, PlotBuilder.front(p.type, p.facing()));
        if (!level.isLoaded(front) || !PlotBuilder.plotLoaded(level,info,p)) return false;
        boolean watched = playerNear(level, front.getX(), front.getZ());
        if (!watched) {                                              // nobody is looking: finish at most 1 plot per tick
            if (!allowInstant) return false;
            BUILD_JOBS.remove(jobKey(info, p));
            while (p.stage < 4) PlotBuilder.stage(level, info, p, p.stage++);
            finish(level, info, prof, g, p);
            return true;
        }
        CitizenEntity builder = p.builder == null ? null : (level.getEntity(p.builder) instanceof CitizenEntity c && c.isAlive() ? c : null);
        if (builder == null) {
            builder = spawn(level, front.offset(0, 1, 0), Professions.BUILDER, front, front);
            p.builder = builder == null ? null : builder.getUUID();
        } else {
            builder.setWork(front);
        }
        return false;
    }

    private static BlockPos homeFor(CityInfo info, GrowthData.Growth g, Random r) {
        List<GrowthData.Plot> homes = new ArrayList<>();
        for (GrowthData.Plot p : g.plots) {
            if (p.stage >= 4 && PlotBuilder.zoneOf(p.type) == PlotBuilder.RES) homes.add(p);
        }
        if (homes.isEmpty()) return null;
        GrowthData.Plot h = homes.get(r.nextInt(homes.size()));
        return pos(info, h, PlotBuilder.inside(h.type, h.facing()));
    }

    private static void finish(ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, GrowthData.Plot p) {
        p.stage = 4;
        if (p.type == PlotBuilder.MAST) {                                // the antenna of a mast plot is a modern one
            int[] b = PlotBuilder.box(p.type, p.facing());
            BlockPos top = pos(info, p, new int[]{(b[0] + b[2]) / 2, (b[1] + b[3]) / 2}).above(3 + 13);
            com.maniaccity.data.PlayerData pd = com.maniaccity.data.PlayerData.get(level.getServer());
            com.maniaccity.phone.Coverage.register(pd, com.maniaccity.util.Levels.dimOf(level), top, p.quality == 3 ? 2 : p.quality == 0 ? 0 : 2);
        }
        com.maniaccity.world.Weathering.apply(level, info, p);          // ruin / cheap / renovated, as ordered in the construction menu
        BlockPos mid = pos(info, p, PlotBuilder.inside(p.type, p.facing()));
        if (p.builder != null && level.getEntity(p.builder) instanceof CitizenEntity b) {
            b.setWork(null);
            b.setHome(pos(info, p, PlotBuilder.front(p.type, p.facing())));
        }
        p.builder = null;
        Random r = new Random(info.seed() + p.ring * 131L + p.side * 17L + p.k);
        switch (p.type) {
            case PlotBuilder.BARRACKS -> {
                spawn(level, mid.offset(0, 1, 0), Professions.RECRUITER, mid, null);
                int n = prof.policeState() ? 5 : 3;
                for (int i = 0; i < n; i++) spawn(level, mid.offset(i - n / 2, 1, 1), Professions.SOLDIER, mid, null);
            }
            case PlotBuilder.SHOP -> spawn(level, mid.offset(0, 1, 0), Professions.FOOD_SELLER, mid, null);
            case PlotBuilder.FARM -> {
                spawn(level, mid.offset(0, 1, 0), Professions.FARMER, mid, null);
                spawn(level, mid.offset(1, 1, 0), Professions.CIVILIAN, mid, null);
            }
            case PlotBuilder.FLATS -> {
                for (int k = 0; k < 3; k++) {
                    BlockPos home = mid.offset(0, 4 * k, 0);
                    spawn(level, home.offset(0, 1, 0), Professions.CIVILIAN, home, null);
                }
            }
            case PlotBuilder.BRICKWORKS, PlotBuilder.SAWMILL, PlotBuilder.STEELWORKS -> {
                for (int i = 0; i < 3; i++) {
                    BlockPos home = homeFor(info, g, r);
                    spawn(level, mid.offset(i - 1, 1, 0), Professions.WORKER, home == null ? mid : home, mid);
                }
            }
            case PlotBuilder.PARK -> {
                Profession who = prof.tier == 0 && !prof.policeState() ? Professions.BUM : Professions.CIVILIAN;
                spawn(level, mid.offset(0, 1, 0), who, mid, null);
            }
            case PlotBuilder.CAFE -> spawn(level, mid.offset(0, 1, 0), Professions.FOOD_SELLER, mid, null);
            case PlotBuilder.GARAGE -> spawn(level, mid.offset(0, 1, 0), Professions.MECHANIC, mid, null);
            case PlotBuilder.CASINO -> spawn(level, mid.offset(0, 1, 0), Professions.CROUPIER, mid, null);
            case PlotBuilder.OFFICE, PlotBuilder.BANK -> {
                spawn(level, mid.offset(0, 1, 0), Professions.OFFICE_WORKER, mid, null);
                spawn(level, mid.offset(1, 1, 0), Professions.OFFICE_WORKER, mid, null);
            }
            case PlotBuilder.HOSPITAL, PlotBuilder.CLINIC -> {
                spawn(level, mid.offset(0, 1, 0), Professions.MEDIC, mid, null);
                if (p.type == PlotBuilder.HOSPITAL) spawn(level, mid.offset(1, 1, 0), Professions.MEDIC, mid, null);
            }
            case PlotBuilder.POLICE_POST -> {
                spawn(level, mid.offset(0, 1, 0), Professions.POLICE, mid, null);
                spawn(level, mid.offset(1, 1, 0), Professions.POLICE, mid, null);
            }
            case PlotBuilder.FIRE_POST -> {
                spawn(level, mid.offset(0, 1, 0), Professions.FIREFIGHTER, mid, null);
                spawn(level, mid.offset(1, 1, 0), Professions.FIREFIGHTER, mid, null);
            }
            case PlotBuilder.HOTEL -> {
                for (int k = 0; k < 4; k++) {
                    BlockPos home = mid.offset(0, 4 * k, 0);
                    spawn(level, home.offset(0, 1, 0), Professions.CIVILIAN, home, null);
                }
            }
            case PlotBuilder.MALL -> {
                spawn(level, mid.offset(0, 1, 0), Professions.FOOD_SELLER, mid, null);
                spawn(level, mid.offset(1, 1, 0), Professions.CLOTHES_SELLER, mid, null);
            }
            case PlotBuilder.TOWN_HALL, PlotBuilder.FOUNTAIN, PlotBuilder.MONUMENT, PlotBuilder.ALLEY, PlotBuilder.PARKING, PlotBuilder.SPORT, PlotBuilder.STADIUM -> { }
            default -> {
                spawn(level, mid.offset(0, 1, 0), Professions.CIVILIAN, mid, null);
                spawn(level, mid.offset(1, 1, 0), Professions.CIVILIAN, mid, null);
            }
        }
        ManiacCity.LOGGER.info("[ManiacCity] {} finished in city {}", PlotBuilder.NAMES[p.type], info);
    }

    // ---------------------------------------------------------------- the road to the neighbour

    private static void roadStep(CityData cd, ServerLevel level, CityInfo info, GrowthData.Growth g) {
        if (true) return;   // intercity roads are planned and built by HighwayMechanic now (terrain-fitted, no waiting for the city to grow)
        if (g.roadDone) return;
        boolean forced = (g.roadMask & ROAD_FORCED) != 0;
        boolean ready = forced || g.plots.size() >= Tuning.GROWTH_MAX_PLOTS || (g.plots.size() > 8 && noFreeSlot(info, g));
        if (!ready) return;
        CityInfo target = null;
        if (g.roadTarget != null) {
            for (CityInfo c : cd.cities) if (GrowthData.key(c).equals(g.roadTarget)) target = c;
            if (target == null) { g.roadTarget = null; return; }
        } else {
            double best = (double) Tuning.ROAD_MAX_DIST * Tuning.ROAD_MAX_DIST;
            for (CityInfo c : cd.cities) {
                if (c.same(info)) continue;
                if (!c.dim().equals(info.dim())) continue;
                double d = c.center().distanceToSqr(info.center());
                if (d < best) { best = d; target = c; }
            }
            if (target == null) return;                              // no neighbour yet
            g.roadTarget = GrowthData.key(target);
            g.roadTx = target.ox();
            g.roadTz = target.oz();
            g.roadProgress = 0;
            g.roadLength = RoadBuilder.length(RoadBuilder.route(info, target));
            Government.notifyNear(level, info, Component.translatable("msg.maniaccity.road_start", g.roadLength));
        }
        int n = (int) Math.min(g.builders, g.treasury / Tuning.ROAD_BLOCK_COST);
        if (n <= 0) return;
        int built = RoadBuilder.build(level, info, target, g.roadProgress, g.roadProgress + n);
        g.roadProgress += n;
        g.treasury -= (long) built * Tuning.ROAD_BLOCK_COST;
        if (g.roadProgress >= g.roadLength) {
            g.roadDone = true;
            Government.notifyNear(level, info, Component.translatable("msg.maniaccity.road_done"));
        }
    }

    // ---------------------------------------------------------------- spawning

    public static CitizenEntity spawn(ServerLevel level, BlockPos pos, Profession prof, BlockPos home, BlockPos work) {
        CitizenEntity c = ModEntities.CITIZEN.get().create(level);
        if (c == null) return null;
        c.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.random.nextInt(360), 0.0F);
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
        c.setPersistenceRequired();
        c.setProfession(prof);
        if (home != null) c.setHome(home);
        if (work != null) c.setWork(work);
        level.addFreshEntity(c);
        return c;
    }
}

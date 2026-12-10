package com.maniaccity.mechanic;

import com.maniaccity.ManiacCity;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.data.HighwayData.VillageInfo;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Levels;
import com.maniaccity.world.HighwayBuilder;
import com.maniaccity.world.HighwayPlanner;
import com.maniaccity.world.CityPiece;
import com.maniaccity.world.RoadsideStation;
import com.maniaccity.world.VillageStructure;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rural bypasses, signed links to confirmed city starts and continued carriageways.
 * Terrain planning runs on workers; paving and settlement registration run on the server thread.
 */
public class HighwayMechanic extends BaseMechanic {
    private static final int SCAN_RADIUS = 20000;          // 20,000 blocks around player
    private static final double MAX_DIST = 12000.0D;        // Max link length between neighboring cities
    private static final int NEIGHBOURS = 3;
    private static final int BUILD_RANGE = 280;
    private static final long MAX_TICK_NANOS = 2_500_000L;
    private static final double HIGHWAY_TRAFFIC_SPEED = 0.78D; // ~56 km/h

    public static final int[] PRICE = {1, 3, 6, 12};
    public static final int FORCED_BUDGET = 24;
    private static final TicketType<ChunkPos> ROAD_CREW = TicketType.create("maniaccity_road_crew", java.util.Comparator.comparingLong(ChunkPos::toLong));
    private ServerLevel crewLevel;
    private ChunkPos crewChunk;
    private int crewRadius;

    private record Result(String key, Highway road, int quality) {}
    private record Site(Structure structure, RandomSpreadStructurePlacement spread, boolean city) {}
    private record Candidate(Site site, ChunkPos cp, double distance) {}

    private final Queue<Result> finished = new ConcurrentLinkedQueue<>();
    private final Set<String> failed = ConcurrentHashMap.newKeySet();
    private final Set<String> scannedCells = ConcurrentHashMap.newKeySet();
    private final List<CityInfo> confirmedCities = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final List<VillageInfo> predictedVillages = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final AtomicBoolean scanning = new AtomicBoolean(false);
    private final AtomicInteger planning = new AtomicInteger();
    private final AtomicInteger localPlanning = new AtomicInteger();
    private final AtomicInteger regionalPlanning = new AtomicInteger();
    private final Set<NodeKey> surveyed = ConcurrentHashMap.newKeySet();
    private final AtomicInteger generation = new AtomicInteger();
    private volatile long retrySurveyAfter;

    public HighwayMechanic() {
        super("highway");
    }

    public static long estimate(CityInfo a, CityInfo b, int q) { return Math.round(a.center().distanceTo(b.center()) * PRICE[q]); }
    public static long estimateVillage(CityInfo a, VillageInfo v, int q) { return Math.round(Math.hypot(a.center().x - v.x, a.center().z - v.z) * PRICE[q]); }
    public static boolean connected(MinecraftServer server, CityInfo a, CityInfo b) {
        return HighwayData.get(server).knows(Highway.key(a.dim(), a.ox(), a.oz(), b.ox(), b.oz()));
    }
    public static boolean connectedVillage(MinecraftServer server, CityInfo a, VillageInfo v) {
        return HighwayData.get(server).knows(Highway.key(a.dim(), a.ox(), a.oz(), v.x, v.z));
    }
    /** Manual contracts are charged only after a usable plan exists, on the server thread. */
    public static boolean order(ServerPlayer mayor, CityInfo from, CityInfo city, VillageInfo village, int q) {
        if (q < 0 || q >= PRICE.length || (city == null) == (village == null)) return false;
        ServerLevel level = mayor.serverLevel();
        int x = city == null ? village.x : city.ox(), z = city == null ? village.z : city.oz();
        if (!from.dim().equals(Levels.dimOf(level)) || !from.dim().equals(city == null ? village.dim : city.dim())
            || (city != null && from.same(city)) || Math.hypot(x - from.ox(), z - from.oz()) > MAX_DIST) return false;
        var server = level.getServer();
        var data = HighwayData.get(server);
        String key = Highway.key(from.dim(), from.ox(), from.oz(), x, z);
        long price = mayor.isCreative() ? 0 : city == null ? estimateVillage(from, village, q) : estimate(from, city, q);
        java.util.function.Predicate<Highway> apply = h -> {
            if (h.forced && !h.finished() && h.quality == q) return false;
            var gd = com.maniaccity.data.GrowthData.get(server);
            var growth = gd.of(from);
            if (growth.treasury < price && price > 0) return false;
            growth.treasury -= price;
            gd.setDirty();
            if (h.quality != q || h.finished()) h.reset();
            h.quality = q;
            h.forced = true;
            data.setDirty();
            return true;
        };
        for (Highway h : data.roads) if (key.equals(h.key())) return apply.test(h);
        if (data.knows(key)) return false;
        data.reserve(key);
        var villages = List.copyOf(data.villages);
        java.util.concurrent.CompletableFuture.supplyAsync(() -> city == null
            ? HighwayPlanner.planCityToPoint(level, from, x, village.y, z)
            : HighwayPlanner.plan(level, from, city, villages), Util.backgroundExecutor()).whenCompleteAsync((h, err) -> {
                if (h != null && err == null && apply.test(h)) data.add(h);
                else {
                    data.release(key);
                    mayor.sendSystemMessage(net.minecraft.network.chat.Component.translatable(h == null ? "civic.fb.bad" : "civic.fb.no_treasury"));
                }
            }, server);
        return true;
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        HighwayData roads = HighwayData.get(server);
        if (now % 10 == 2) {
            Result r;
            while ((r = finished.poll()) != null) {
                if (r.road() != null) {
                    r.road().quality = r.quality();
                    roads.add(r.road());
                    ManiacCity.LOGGER.info("[ManiacCity] Auto-highway READY: {} blocks ({} -> {})", r.road().length(), r.road().ax + "," + r.road().az, r.road().bx + "," + r.road().bz);
                } else {
                    failed.add(r.key());
                    roads.release(r.key());
                }
            }
            // Trigger 20,000-block background structure discovery around any player entering a new 4,000-block cell
            if (!scanning.get()) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    ServerLevel sl = p.serverLevel();
                    if(surveyAt(sl,p.blockPosition())) break;
                }
            }
            // The road at the village being visited must not queue behind the 20k survey or a distant city link.
            if (now % 20 == 2 && localPlanning.get() == 0) {
                planVillageRoad(server, roads, false);
            }
            if (regionalPlanning.get()==0 && !planVillageRoad(server,roads,true)) extendFrontier(server,roads);
            if (now % 40 == 2 && planning.get()==0 && !scanning.get()) planNextCityLink(server,roads);
            if (now % 40 == 2) approachCity(server,roads,now);
        }
        build(server, roads);
        if(now%3==0)roads.roundabouts.visit(server);
        if (now % 8 == 5) RoadsideStation.visit(server,roads);
        if (now % 14 == 3) for(var p:server.getPlayerList().getPlayers()) fillTraffic(p,roads);
    }

    @SubscribeEvent
    public void naturalSpawn(net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck e){
        if(e.getSpawnType()!=MobSpawnType.NATURAL || !(e.getLevel() instanceof ServerLevel sl))return;
        if(HighwayData.get(sl.getServer()).onBuiltRoad(Levels.dimOf(sl),BlockPos.containing(e.getX(),e.getY(),e.getZ())))
            e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    boolean surveyAt(ServerLevel level,BlockPos pos) {
        String dim=Levels.dimOf(level);
        String key=dim+"|"+Math.floorDiv(pos.getX(),4000)+"|"+Math.floorDiv(pos.getZ(),4000);
        if(scanning.get() || System.currentTimeMillis()<retrySurveyAfter || !scannedCells.add(key)) return false;
        startBackgroundScan(level,dim,pos.getX(),pos.getZ(),key);
        return true;
    }

    /** Survey nearest first. Only candidate city starts are requested, never full terrain chunks. */
    private void startBackgroundScan(ServerLevel level, String dim, int centerX, int centerZ,String cellKey) {
        if (!scanning.compareAndSet(false, true)) return;
        final int gen = generation.get();
        var state = level.getChunkSource().getGeneratorState();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Site> sites = new ArrayList<>();
        if (level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            for (String id : List.of("city", "village")) {
                registry.getHolder(ResourceKey.create(Registries.STRUCTURE, new ResourceLocation("maniaccity", id))).ifPresent(holder -> {
                    for (var placement : state.getPlacementsForStructure(holder))
                        if (placement instanceof RandomSpreadStructurePlacement spread) sites.add(new Site(holder.value(), spread, id.equals("city")));
                });
            }
        }
        Util.backgroundExecutor().execute(() -> {
            try {
                List<Candidate> candidates = new ArrayList<>();
                for (Site s : sites) {
                    int radius = SCAN_RADIUS, step = s.spread.spacing();
                    for (int rx = Math.floorDiv((centerX - radius) >> 4, step); rx <= Math.floorDiv((centerX + radius) >> 4, step); rx++)
                        for (int rz = Math.floorDiv((centerZ - radius) >> 4, step); rz <= Math.floorDiv((centerZ + radius) >> 4, step); rz++) {
                            ChunkPos cp = s.spread.getPotentialStructureChunk(level.getSeed(), rx * step, rz * step);
                            double d = Math.hypot(cp.getMiddleBlockX() - centerX, cp.getMiddleBlockZ() - centerZ);
                            if (d <= radius) candidates.add(new Candidate(s, cp, d));
                        }
                }
                candidates.sort(java.util.Comparator.comparingDouble(c -> c.site.city ? c.distance : c.distance+2600));
                int citiesHere=0;
                for (Candidate candidate : candidates) {
                    if (generation.get() != gen) return;
                    Site s = candidate.site;
                    ChunkPos cp = candidate.cp;
                    if (s.city && citiesHere>=3) continue;
                    NodeKey siteKey=new NodeKey(dim+(s.city?"/c":"/v"),cp.x,cp.z);
                    if (surveyed.contains(siteKey)) {
                        if(s.city && confirmedCities.stream().anyMatch(c->c.dim().equals(dim) &&
                            c.ox()+CityInfo.SIZE/2==cp.getMiddleBlockX() && c.oz()+CityInfo.SIZE/2==cp.getMiddleBlockZ())) citiesHere++;
                        continue;
                    }
                    BlockPos p = predict(level, s.structure, s.spread, cp);
                    if (generation.get() != gen) return;
                    if(p==null) {surveyed.add(siteKey);continue;}
                    int x = p.getX(), z = p.getZ();
                    if (s.city) {
                        // In a 0.13.2 save this chunk may already exist with NO city. The actual start
                        // (possibly still in a protochunk) is authoritative, including its saved elevation.
                        CityInfo city=confirmedStart(level,s.structure,cp);
                        if(generation.get()!=gen) return;
                        if(city!=null) {rememberCity(city); citiesHere++;}
                    } else {
                        int kind = VillageConversionMechanic.villageKind(level, x, z);
                        addPredictedVillage(new VillageInfo(dim, x, p.getY(), z, kind, VillageConversionMechanic.villageName(level, x, z, kind)));
                    }
                    surveyed.add(siteKey);
                }
                ManiacCity.LOGGER.info("[ManiacCity] 20k auto-highway scan complete: {} cities, {} villages indexed",
                    confirmedCities.size(), predictedVillages.size());
            } catch (RuntimeException t) {
                if(generation.get()==gen) {
                    scannedCells.remove(cellKey); retrySurveyAfter=System.currentTimeMillis()+5000;
                    ManiacCity.LOGGER.warn("[ManiacCity] highway survey temporarily unavailable; will retry", t);
                }
            } finally {
                if (generation.get() == gen) scanning.set(false);
            }
        });
    }

    static BlockPos predict(ServerLevel level, Structure structure, RandomSpreadStructurePlacement spread, ChunkPos cp) {
        var state = level.getChunkSource().getGeneratorState();
        if (!spread.isStructureChunk(state, cp.x, cp.z)) return null;
        var cg = level.getChunkSource().getGenerator();
        var ctx = new Structure.GenerationContext(level.registryAccess(), cg, cg.getBiomeSource(), state.randomState(),
            level.getStructureManager(), level.getSeed(), cp, level, structure.biomes()::contains);
        return structure.findValidGenerationPoint(ctx).map(Structure.GenerationStub::position).orElse(null);
    }

    static CityInfo confirmedStart(ServerLevel level,Structure city,ChunkPos cp) {
        var result=level.getChunkSource().getChunkFuture(cp.x,cp.z,
            net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS,true).orTimeout(60,java.util.concurrent.TimeUnit.SECONDS).join();
        var chunk=result.left().orElse(null);
        if(chunk==null) return null;
        var start=chunk.getStartForStructure(city);
        if(start!=null && start.isValid()) for(var piece:start.getPieces())
            if(piece instanceof CityPiece p) return p.info(Levels.dimOf(level));
        return null;
    }

    private void rememberCity(CityInfo c) {
        for (CityInfo e : confirmedCities) {
            if (e.dim().equals(c.dim()) && Math.abs(e.ox() - c.ox()) < 120 && Math.abs(e.oz() - c.oz()) < 120) return;
        }
        confirmedCities.add(c);
    }

    private void addPredictedVillage(VillageInfo v) {
        for (VillageInfo e : predictedVillages) {
            if (e.dim.equals(v.dim) && Math.abs(e.x - v.x) < 120 && Math.abs(e.z - v.z) < 120) return;
        }
        predictedVillages.add(v);
    }

    private List<CityInfo> allCities(MinecraftServer server) {
        List<CityInfo> all = new ArrayList<>(CityData.get(server).cities);
        for (CityInfo p : confirmedCities) {
            boolean dup = false;
            for (CityInfo e : all) {
                if (e.dim().equals(p.dim()) && Math.abs(e.ox() - p.ox()) < 120 && Math.abs(e.oz() - p.oz()) < 120) { dup = true; break; }
            }
            if (!dup) all.add(p);
        }
        return all;
    }

    private record NodeKey(String dim, int x, int z) {}
    private static int root(int[] parent, int i) {
        while (parent[i] != i) { parent[i] = parent[parent[i]]; i = parent[i]; }
        return i;
    }

    /** Prefer the shortest missing bridge between connected components over a fourth local loop. */
    static CityInfo[] nextBridge(List<CityInfo> cities, HighwayData roads, Set<String> failed) {
        int n = cities.size();
        int[] parent = new int[n];
        var nodes = new java.util.HashMap<NodeKey,Integer>();
        for (int i=0;i<n;i++) {
            var c=cities.get(i); parent[i]=i; nodes.put(new NodeKey(c.dim(),c.ox(),c.oz()),i);
        }
        for (var h : roads.roads) {
            Integer a=nodes.get(new NodeKey(h.dim,h.ax,h.az)), b=nodes.get(new NodeKey(h.dim,h.bx,h.bz));
            if (a!=null && b!=null) parent[root(parent,a)] = root(parent,b);
        }
        double best = (2.0*SCAN_RADIUS)*(2.0*SCAN_RADIUS);
        CityInfo[] pair = null;
        for (int i=0;i<n;i++) for (int j=i+1;j<n;j++) {
            var a=cities.get(i); var b=cities.get(j);
            if (!a.dim().equals(b.dim()) || root(parent,i)==root(parent,j)) continue;
            double dx=(double)a.ox()-b.ox(), dz=(double)a.oz()-b.oz(), d=dx*dx+dz*dz;
            if (d>=best) continue;
            String key=Highway.key(a.dim(),a.ox(),a.oz(),b.ox(),b.oz());
            if (!roads.knows(key) && !failed.contains(key)) { best=d; pair=new CityInfo[]{a,b}; }
        }
        return pair;
    }

    private boolean planNextCityLink(MinecraftServer server, HighwayData roads) {
        List<CityInfo> cities = allCities(server);
        if (cities.size() < 2) return false;
        // Adopt pre-0.14 city links as soon as their actual structure starts are identified.
        for(var h:roads.roads)if(h.cityA==null||h.cityB==null)for(var c:cities)if(h.dim.equals(c.dim())){
            if(h.cityA==null&&h.ax==c.ox()&&h.az==c.oz()){h.cityA=c;roads.setDirty();}
            if(h.cityB==null&&h.bx==c.ox()&&h.bz==c.oz()){h.cityB=c;roads.setDirty();}
        }
        // Prioritize cities closest to any online player so nearby highways are ready first!
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (!players.isEmpty()) {
            Vec3 ref = players.get(0).position();
            cities.sort((a, b) -> Double.compare(a.center().distanceToSqr(ref), b.center().distanceToSqr(ref)));
        }
        CityInfo[] bridge = nextBridge(cities, roads, failed);
        for (CityInfo a : bridge == null ? cities : List.of(bridge[0])) {
            List<CityInfo> near = new ArrayList<>();
            if (bridge != null) near.add(bridge[1]);
            else for (CityInfo c : cities) {
                if (c.same(a) || !c.dim().equals(a.dim())) continue;
                if (c.center().distanceTo(a.center()) <= MAX_DIST) near.add(c);
            }
            near.sort((p, q) -> Double.compare(p.center().distanceToSqr(a.center()), q.center().distanceToSqr(a.center())));
            for (int k = 0; k < Math.min(NEIGHBOURS, near.size()); k++) {
                CityInfo b = near.get(k);
                String key = Highway.key(a.dim(), a.ox(), a.oz(), b.ox(), b.oz());
                if (roads.knows(key) || failed.contains(key)) continue;
                ServerLevel level = Levels.find(server, a.dim());
                if (level == null) continue;
                final CityInfo from = a.ox() < b.ox() || (a.ox() == b.ox() && a.oz() < b.oz()) ? a : b;
                final CityInfo to = from == a ? b : a;
                var villages = allVillages(roads);
                return schedule(roads,key,planning,() -> HighwayPlanner.plan(level,from,to,villages));
            }
        }
        return false;
    }

    private List<VillageInfo> allVillages(HighwayData roads) {
        List<VillageInfo> allV = new ArrayList<>(roads.villages);
        for (VillageInfo pv : predictedVillages) {
            boolean dup = false;
            for (VillageInfo ev : allV) {
                if (ev.dim.equals(pv.dim) && Math.abs(ev.x - pv.x) < 120 && Math.abs(ev.z - pv.z) < 120) { dup = true; break; }
            }
            if (!dup) allV.add(pv);
        }
        return allV;
    }

    private boolean schedule(HighwayData data, String key, AtomicInteger lane, java.util.function.Supplier<Highway> job) {
        if (data.knows(key) || failed.contains(key)) return false;
        data.reserve(key);
        int gen = generation.get();
        lane.incrementAndGet();
        Util.backgroundExecutor().execute(() -> {
            Highway h = null;
            try { h = job.get(); }
            catch (RuntimeException e) { ManiacCity.LOGGER.error("[ManiacCity] planning {}",key,e); }
            finally {
                if (generation.get()==gen) {
                    finished.add(new Result(key,h,2));
                    lane.decrementAndGet();
                }
            }
        });
        return true;
    }

    private static BlockPos point(Highway h, int i) { return new BlockPos(h.xs[i]>>4,h.ys[i],h.zs[i]>>4); }

    private static BlockPos passingRoad(HighwayData roads, VillageInfo v, Highway skip, double radius, Set<NodeKey> villages) {
        BlockPos best = null;
        double best2 = radius*radius;
        for (Highway h : roads.roads) {
            if (h==skip || !v.dim.equals(h.dim) || villages.contains(new NodeKey(h.dim,h.bx,h.bz))) continue;
            for (int i=0;i<h.segments();i+=4) {
                if ((i&63)==0 && !h.runNear(i,v.x,v.z,radius)) { i+=60; continue; }
                if (i<14 || i>h.segments()-14) continue;
                int dx=(h.xs[i]>>4)-v.x, dz=(h.zs[i]>>4)-v.z;
                if (Math.max(Math.abs(dx),Math.abs(dz)) < VillageStructure.SIZE/2+16) continue;
                double d=(double)dx*dx+(double)dz*dz;
                if (d<best2) { best2=d; best=point(h,i); }
            }
        }
        return best;
    }

    private record Visit(ServerLevel level, VillageInfo village, double distance) {}

    private boolean planVillageRoad(MinecraftServer server, HighwayData roads, boolean regional) {
        List<VillageInfo> all = allVillages(roads);
        var centers = new java.util.HashSet<NodeKey>();
        var visits = new ArrayList<Visit>();
        for (VillageInfo v : all) centers.add(new NodeKey(v.dim,v.x,v.z));
        // Predicted village sites are useful obstacles, but only an actual settlement gets an exit.
        for (VillageInfo v : roads.villages) {
            ServerLevel level=Levels.find(server,v.dim);
            if (level==null) continue;
            double nearest=Double.MAX_VALUE;
            for (ServerPlayer p : level.players()) nearest=Math.min(nearest,Math.hypot(p.getX()-v.x,p.getZ()-v.z));
            if (nearest<=BUILD_RANGE+96) visits.add(new Visit(level,v,nearest));
        }
        visits.sort(java.util.Comparator.comparingDouble(Visit::distance));
        for (Visit visit : visits) {
            var level=visit.level; var v=visit.village;
            var line=HighwayPlanner.villageBypass(level.getSeed(),v);
            String key=line.key(v.dim);
            Highway local=roads.roads.stream().filter(h->key.equals(h.key())).findFirst().orElse(null);
            if (regional) {
                if (local!=null && extendBypass(server,level,roads,local,all)) return true;
                continue;
            }
            BlockPos j=local==null ? passingRoad(roads,v,null,116,centers) : point(local,local.segments()/2);
            if (j==null) {
                if (schedule(roads,key,localPlanning,()->HighwayPlanner.planBypass(level,v,line))) return true;
            } else {
                // An older save can already have a working ramp onto this same carriageway.
                if (roads.roads.stream().anyMatch(h->v.dim.equals(h.dim) && h.bx==v.x && h.bz==v.z
                    && Math.hypot(h.ax-j.getX(),h.az-j.getZ())<24)) continue;
                String ramp=Highway.key(v.dim,j.getX(),j.getZ(),v.x,v.z);
                if (schedule(roads,ramp,localPlanning,()->HighwayPlanner.planBranch(level,v.dim,
                    j.getX(),j.getY(),j.getZ(),v.x,v.y,v.z))) return true;
            }
        }
        return false;
    }

    static boolean occupied(HighwayData roads,Highway local,BlockPos tip) {
        for(var h:roads.roads) if(h!=local && h.dim.equals(local.dim) &&
            (point(h,0).equals(tip) || point(h,h.segments()).equals(tip))) return true;
        return false;
    }

    private List<CityInfo> nearbyCities(MinecraftServer server,String dim,BlockPos p) {
        return allCities(server).stream().filter(c->dim.equals(c.dim()) && c.center().distanceToSqr(Vec3.atCenterOf(p))<4.0*SCAN_RADIUS*SCAN_RADIUS)
            .sorted(java.util.Comparator.comparingDouble(c->c.center().distanceToSqr(Vec3.atCenterOf(p)))).toList();
    }

    private boolean extendBypass(MinecraftServer server,ServerLevel level,HighwayData roads,Highway local,List<VillageInfo> villages) {
        int n=local.segments();
        BlockPos a=point(local,0), b=point(local,n), mid=point(local,n/2);
        boolean usedA=occupied(roads,local,a), usedB=occupied(roads,local,b);
        var cities=nearbyCities(server,local.dim,mid);
        // Older saves may have two long spurs, BOTH ending inside villages. Give even that bypass
        // a real city turn, without moving either old connection or the village ramp at its midpoint.
        if(!cities.isEmpty()) {
            var city=cities.get(0);
            boolean signed=false;
            for(var h:roads.roads) if(h.destination!=null && local.dim.equals(h.dim)) {
                var at=point(h,h.segments());
                for(int k:new int[]{0,n,n/4,3*n/4}) if(at.equals(point(local,k))) signed=true;
            }
            if(!signed) {
                boolean nearA=city.center().distanceToSqr(Vec3.atCenterOf(a))<=city.center().distanceToSqr(Vec3.atCenterOf(b));
                int k=usedA && usedB ? (nearA?n/4:3*n/4) : !usedA && (usedB || nearA) ? 0:n;
                BlockPos tip=point(local,k);
                int dx=Integer.signum(b.getX()-a.getX()), dz=Integer.signum(b.getZ()-a.getZ());
                if(k==0) {dx=-dx; dz=-dz;}
                else if(k!=n) {
                    int s=(city.center().x-tip.getX())*(-dz)+(city.center().z-tip.getZ())*dx>=0?1:-1;
                    int old=dx; dx=-dz*s; dz=old*s;
                }
                if(toCity(level,roads,city,tip,dx,dz,villages)) return true;
            }
        }
        if(!usedA && forward(level,roads,local,0,cities,villages)) return true;
        return !usedB && forward(level,roads,local,n,cities,villages);
    }

    private boolean toCity(ServerLevel level,HighwayData roads,CityInfo city,BlockPos tip,int dx,int dz,List<VillageInfo> villages) {
        String key=Highway.key(city.dim(),city.ox(),city.oz(),tip.getX(),tip.getZ());
        return schedule(roads,key,regionalPlanning,()->HighwayPlanner.planCityToJunction(level,city,tip,villages,dx,dz));
    }

    private boolean forward(ServerLevel level,HighwayData roads,Highway local,int i,List<CityInfo> cities,List<VillageInfo> villages) {
        BlockPos tip=point(local,i), prev=point(local,i==0?8:i-8);
        if(level.players().stream().noneMatch(p->Math.hypot(p.getX()-tip.getX(),p.getZ()-tip.getZ())<420)) return false;
        int dx=Integer.signum(tip.getX()-prev.getX()), dz=Integer.signum(tip.getZ()-prev.getZ());
        if(dx==0 && dz==0) return false;
        for(var city:cities) {
            double x=city.center().x-tip.getX(), z=city.center().z-tip.getZ();
            if(x*dx+z*dz<.25*Math.hypot(x,z)) continue;
            if(toCity(level,roads,city,tip,dx,dz,villages)) return true;
        }
        String key=Highway.key(local.dim,tip.getX(),tip.getZ(),tip.getX()+640*dx,tip.getZ()+640*dz);
        return schedule(roads,key,regionalPlanning,()->HighwayPlanner.planForward(level,local.dim,tip,dx,dz,villages));
    }

    private void extendFrontier(MinecraftServer server,HighwayData roads) {
        for(var h:roads.roads) if(h.frontier) {
            var sl=Levels.find(server,h.dim);
            BlockPos tip=point(h,h.segments());
            if(sl!=null && sl.players().stream().anyMatch(p->Math.hypot(p.getX()-tip.getX(),p.getZ()-tip.getZ())<420)
                && !occupied(roads,h,tip) && forward(sl,roads,h,h.segments(),nearbyCities(server,h.dim,tip),allVillages(roads))) return;
        }
    }

    private void approachCity(MinecraftServer server,HighwayData roads,long now) {
        var data=CityData.get(server);
        for(var h:roads.roads) if(h.destination!=null) {
            var sl=Levels.find(server,h.dim);
            if(sl==null) continue;
            for(var p:sl.players()) {
                var city=h.destination;
                if(Math.max(Math.abs(city.center().x-p.getX()),Math.abs(city.center().z-p.getZ()))<CityInfo.SIZE/2+160 &&
                    data.cities.stream().noneMatch(city::same)) data.addCity(city);
                var gate=point(h,0);
                if(Math.hypot(p.getX()-gate.getX(),p.getZ()-gate.getZ())<112) {
                    // The street can be sixteen chunks from its structure start, outside vanilla's
                    // eight-chunk reference radius. Give the gate precedence over distant city lots.
                    int x=gate.getX()-Integer.signum((h.xs[8]>>4)-gate.getX())*5;
                    int z=gate.getZ()-Integer.signum((h.zs[8]>>4)-gate.getZ())*5;
                    CityRegistryMechanic.buildLoadedSlice(sl,data,city,x>>4,z>>4);
                    CityRegistryMechanic.buildLoadedSlice(sl,data,city,gate.getX()>>4,gate.getZ()>>4);
                }
            }
        }
        if(now%80!=2) return;
        for(var sl:server.getAllLevels()) for(var p:sl.players()) if(p.getVehicle() instanceof CarEntity) {
            Highway best=null; double near=250*250; int index=0;
            for(var h:roads.roads) if(h.destination!=null && Levels.dimOf(sl).equals(h.dim)) {
                for(int i=h.segments();i>=0;i-=8) {
                    if(i<h.segments()-16 && !h.runNear(i,p.getX(),p.getZ(),60)) {i-=56;continue;}
                    var at=point(h,i); double d=at.distToCenterSqr(p.position());
                    if(d<near && (i==h.segments() || d<60*60)) {near=d;best=h;index=i;}
                }
            }
            if(best==null || index<12) continue;
            var aim=point(best,index==best.segments() && near>26*26?index:Math.max(0,index-35));
            double yaw=Math.atan2(aim.getX()+.5-p.getX(),p.getZ()-aim.getZ()-.5);
            int bearing=Math.floorMod((int)Math.round(yaw/(Math.PI/4)),8);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("highway.maniaccity.city",
                com.maniaccity.civic.Civic.cityName(best.destination),
                net.minecraft.network.chat.Component.translatable("highway.maniaccity.dir."+bearing),index+(int)Math.sqrt(near)),true);
        }
    }

    private record Entry(Highway road,int section,int dir,double score){}

    /** Seed both carriageways ahead of a moving vehicle. Traffic already passed must not consume its forward quota. */
    static void fillTraffic(ServerPlayer p,HighwayData roads){
        if(roads.roads.isEmpty())return;
        var sl=p.serverLevel();var vehicle=p.getVehicle();
        double speed=vehicle instanceof CarEntity car?car.trafficSpeed():vehicle instanceof com.maniaccity.transit.BusEntity b?b.kmh()/72.:0;
        boolean driving=vehicle instanceof CarEntity || vehicle instanceof com.maniaccity.transit.BusEntity;
        var heading=Vec3.directionFromRotation(0,driving?vehicle.getYRot():p.getYRot()).scale(speed<-.08?-1:1);
        int reach=Math.min(152,Math.max(60,p.server.getPlayerList().getSimulationDistance()*16-8));
        var nearby=sl.getEntitiesOfClass(CarEntity.class,p.getBoundingBox().inflate(reach+16,14,reach+16));
        long total=nearby.stream().filter(CarEntity::isAmbient).count();
        long ahead=nearby.stream().filter(c->c.isAmbient()&&c.position().subtract(p.position()).dot(heading)>15).count();
        if(total>=14 || (total>=9&&(!driving||ahead>=4)))return;
        double prefer=Math.min(reach-6,64+Math.abs(speed)*26+sl.random.nextInt(20));
        var entries=new ArrayList<Entry>();
        roads.nearby(Levels.dimOf(sl),p.getBlockX(),p.getBlockZ(),reach,s->{
            int i=s.section();var h=s.road();
            if((i&7)!=0||i<3||i>=h.segments()-3||!h.isDone(i)||Math.abs(s.y()-p.getY())>12)return;
            double dx=s.x()-p.getX(),dz=s.z()-p.getZ(),d=Math.hypot(dx,dz),along=dx*heading.x+dz*heading.z;
            if(d<36||d>reach||driving&&along<d*.25)return;
            int first=sl.random.nextBoolean()?1:-1;
            double score=Math.abs(d-prefer)+(driving?(d-along)*.75:0)+sl.random.nextDouble()*12;
            entries.add(new Entry(h,i,first,score));entries.add(new Entry(h,i,-first,score+4));
        });
        entries.sort(java.util.Comparator.comparingDouble(Entry::score));
        for(var entry:entries){
            var h=entry.road;int i=entry.section,dir=entry.dir;
            Vec3 sp=lanePoint(h,i,dir);var bp=BlockPos.containing(sp);
            if(!sl.isPositionEntityTicking(bp)||sl.hasNearbyAlivePlayer(sp.x,sp.y,sp.z,28)
                ||nearby.stream().anyMatch(c->c.distanceToSqr(sp)<13*13) || !sl.getBlockState(bp.below()).blocksMotion())continue;
            var pts=trafficPath(h,i,dir);if(pts.size()<5)continue;
            var car=ModEntities.CAR.get().create(sl);var driver=ModEntities.CITIZEN.get().create(sl);
            if(car==null||driver==null)return;
            var v=pts.get(1).subtract(sp);float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
            car.setModel(com.maniaccity.car.Cars.randomFor(new java.util.Random(sl.random.nextLong()),1));
            car.setColor(sl.random.nextInt(car.getModel().palette.length));car.setAmbient(true);
            car.moveTo(sp.x,sp.y,sp.z,yaw,0);
            if(!sl.noCollision(car,car.getBoundingBox()))continue;
            driver.moveTo(sp.x,sp.y,sp.z,yaw,0);
            driver.finalizeSpawn(sl,sl.getCurrentDifficultyAt(bp),MobSpawnType.EVENT,null,null);
            driver.setProfession(Professions.CIVILIAN);car.setTrafficDriver(driver);
            car.startHighwayRoute(pts,HIGHWAY_TRAFFIC_SPEED*(.88+.18*sl.random.nextDouble()));
            if(!sl.addFreshEntity(car))return;
            if(!sl.addFreshEntity(driver)||!driver.startRiding(car,true)){driver.discard();car.discard();}
            return;
        }
    }

    static List<Vec3> trafficPath(Highway h,int start,int dir){
        List<Vec3> pts=new ArrayList<>();
        for(int step=0;step<180;step++){
            int i=start+dir*step;
            if(i<2||i>=h.length()-2||!h.isDone(i))break;
            var ring=com.maniaccity.world.Roundabouts.near(h,i,26);
            if(ring!=null){
                var at=BlockPos.containing(ring.point(h,i,dir));
                if(!ring.ready(at.getX()>>4,at.getZ()>>4))break;
            }
            if(step%(ring==null?6:2)==0)pts.add(lanePoint(h,i,dir));
        }
        return pts;
    }
    static Vec3 lanePoint(Highway h, int i, int dir) {
        return com.maniaccity.world.Roundabouts.lane(h,i,dir);
    }

    private void crewAt(ServerLevel level, ChunkPos chunk, int radius) {
        if (crewLevel == level && crewRadius == radius && java.util.Objects.equals(crewChunk, chunk)) return;
        if (crewLevel != null) crewLevel.getChunkSource().removeRegionTicket(ROAD_CREW, crewChunk, crewRadius, crewChunk);
        crewLevel = level;
        crewChunk = chunk;
        crewRadius = radius;
        if (level != null) level.getChunkSource().addRegionTicket(ROAD_CREW, chunk, radius, chunk);
    }

    private void buildOrder(MinecraftServer server, HighwayData roads, long deadline) {
        for (Highway h : roads.roads) {
            if (!h.forced || h.finished()) continue;
            ServerLevel level = Levels.find(server, h.dim);
            if (level == null) continue;
            int i = h.firstUnbuilt();
            for (int count = 0; i < h.segments() && count < FORCED_BUDGET; i = h.firstUnbuilt(), count++) {
                crewAt(level, new ChunkPos(h.xs[i] >> 8, h.zs[i] >> 8), HighwayBuilder.crewRadius(h,i));
                if (!HighwayBuilder.loaded(level, h, i)) return;
                HighwayBuilder.build(level, h, i);
                h.markDone(i);
                roads.setDirty();
                if (System.nanoTime() >= deadline) return;
            }
            if (h.finished()) crewAt(null, null, 0);
            return;
        }
        crewAt(null, null, 0);
    }

    private record Work(ServerLevel level,Highway road,int index,int dir) {}

    /** Choose the closest loaded work front, including the next few seconds of a moving car's route. */
    private Work nextWork(ServerLevel level,ServerPlayer p,HighwayData roads) {
        double vx=0,vz=0;
        if(p.getVehicle() instanceof CarEntity car) {
            var forward=Vec3.directionFromRotation(0,car.getYRot()).scale(car.trafficSpeed());
            vx=forward.x; vz=forward.z;
            double speed=Math.hypot(vx,vz);
            if(speed>0.05 && speed<6) {double lead=Math.min(118,48+speed*36);vx*=lead/speed;vz*=lead/speed;}
            else {vx=0;vz=0;}
        }
        double x=p.getX()+vx,z=p.getZ()+vz, best=BUILD_RANGE*BUILD_RANGE;
        Work work=null;
        String dim=Levels.dimOf(level);
        for(var h:roads.roads) {
            if(h.finished() || !dim.equals(h.dim)) continue;
            for(int i=0;i<h.segments();i++) {
                if((i&63)==0 && (h.done[i>>6]==-1L || !h.runNear(i,x,z,Math.sqrt(best)))) {i+=63;continue;}
                if(h.isDone(i)) continue;
                double rx=h.xs[i]/16.0-x, rz=h.zs[i]/16.0-z;
                double score=Math.min(rx*rx+rz*rz, (rx+vx)*(rx+vx)+(rz+vz)*(rz+vz)+64);
                if(score>=best || !HighwayBuilder.loaded(level,h,i)) continue;
                best=score;
                int dir=(h.xs[i+1]-h.xs[i])*vx+(h.zs[i+1]-h.zs[i])*vz<0?-1:1;
                // If the closest unfinished section ends a strip, finish that strip towards its other end.
                if(i+dir<0 || i+dir>=h.segments() || h.isDone(i+dir)) dir=-dir;
                work=new Work(level,h,i,dir);
            }
        }
        return work;
    }

    private void build(MinecraftServer server, HighwayData roads) {
        long deadline = System.nanoTime() + MAX_TICK_NANOS;
        buildOrder(server, roads, deadline - MAX_TICK_NANOS / 2);
        for(var level:server.getAllLevels()) {
            var players=level.players();
            for(int k=0;k<players.size();k++) {
                if(System.nanoTime()>=deadline) return;
                var player=players.get(Math.floorMod(server.getTickCount()+k,players.size()));
                var w=nextWork(level,player,roads);
                if(w==null) continue;
                var h=w.road;
                int i=w.index;
                for(int n=0;n<32 && i>=0 && i<h.segments() && !h.isDone(i) && HighwayBuilder.loaded(level,h,i);n++,i+=w.dir) {
                    HighwayBuilder.build(level,h,i);
                    h.markDone(i); roads.setDirty();
                    if(System.nanoTime()>=deadline) return;
                }
            }
        }
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        crewLevel = null;
        crewChunk = null;
        generation.incrementAndGet();
        planning.set(0);
        localPlanning.set(0);
        regionalPlanning.set(0);
        surveyed.clear();
        scanning.set(false);
        finished.clear();
        failed.clear();
        scannedCells.clear();
        confirmedCities.clear();
        retrySurveyAfter=0;
        predictedVillages.clear();
    }
}

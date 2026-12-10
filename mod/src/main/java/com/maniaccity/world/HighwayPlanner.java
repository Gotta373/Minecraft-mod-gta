package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.data.HighwayData.VillageInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Plans the road between two cities without loading a single chunk: heights come from the world generator's own noise
 * ({@link ChunkGenerator#getBaseHeight}), so the plan can be made (on a worker thread) for land nobody has visited.
 *
 * 1. leave each city straight along one of its streets,
 * 2. A* over a coarse grid between the two leads: cost = distance + steepness + a heavy toll for water,
 * 3. round the corners (Chaikin), resample to one point per block,
 * 4. fit long grades with level junctions, using the bed height to recognise water crossings.
 */
public final class HighwayPlanner {
    private HighwayPlanner() {}

    private static final int LEAD = 24;                // straight blocks outside each city
    private static final int[] STREETS = {192, 240, 288};

    /** Heights from the generator, cached. Thread-safe enough: one planner works on one instance. */
    private static final class Terrain {
        final ChunkGenerator gen;
        final RandomState rs;
        final ServerLevel level;
        final Map<Long, Integer> cache = new HashMap<>();

        Terrain(ServerLevel level) {
            this.level = level;
            this.gen = level.getChunkSource().getGenerator();
            this.rs = level.getChunkSource().randomState();
        }

        int at(int x, int z) {
            long k = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
            Integer v = cache.get(k);
            if (v == null) {
                v = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, rs);
                cache.put(k, v);
            }
            return v;
        }
    }

    private record Node(int gx, int gz, double f) {}


    /** Finds the exact local coordinate where the active paved street at streetIdx ends on the non-square city silhouette. */
    private static double activeEdge(CityInfo c, boolean horiz, int streetIdx, boolean positiveDir) {
        CityLayout l = CityLayout.of(c);
        int last = positiveDir ? 0 : CityLayout.GRID - 1;
        if (positiveDir) {
            for (int k = 0; k < CityLayout.GRID; k++) {
                boolean active = horiz ? (l.hasLot(k, streetIdx - 1) || l.hasLot(k, streetIdx))
                                       : (l.hasLot(streetIdx - 1, k) || l.hasLot(streetIdx, k));
                if (active) last = k;
            }
            return CityLayout.PITCH * (last + 1) + CityLayout.ROAD + 0.5D;
        } else {
            for (int k = CityLayout.GRID - 1; k >= 0; k--) {
                boolean active = horiz ? (l.hasLot(k, streetIdx - 1) || l.hasLot(k, streetIdx))
                                       : (l.hasLot(streetIdx - 1, k) || l.hasLot(streetIdx, k));
                if (active) last = k;
            }
            return CityLayout.PITCH * last - 0.5D;
        }
    }

    /** Plans the road from city a to city b; null if no way was found. */
    public static Highway plan(ServerLevel level, CityInfo a, CityInfo b) {
        return plan(level,a,b,List.of());
    }

    public static Highway plan(ServerLevel level, CityInfo a, CityInfo b, List<VillageInfo> villages) {
        Terrain terrain = new Terrain(level);
        int L = CityInfo.SIZE;
        double dx = b.ox() - a.ox(), dz = b.oz() - a.oz();
        boolean ew = Math.abs(dx) >= Math.abs(dz);
        // the pair of streets that line up best
        int bestA = 240, bestB = 240, best = Integer.MAX_VALUE;
        for (int s : STREETS) for (int t : STREETS) {
            int diff = ew ? Math.abs((a.oz() + s) - (b.oz() + t)) : Math.abs((a.ox() + s) - (b.ox() + t));
            if (diff < best) { best = diff; bestA = s; bestB = t; }
        }
        double ax, az, bx, bz, oax, oaz, obx, obz;     // exit points (outside the city, on a street axis) and outward directions
        int idxA = bestA / CityLayout.PITCH, idxB = bestB / CityLayout.PITCH;
        if (ew) {
            az = a.oz() + bestA + 3.5D; bz = b.oz() + bestB + 3.5D;
            ax = a.ox() + activeEdge(a, true, idxA, dx > 0);
            bx = b.ox() + activeEdge(b, true, idxB, dx <= 0);
            oax = dx > 0 ? 1 : -1; oaz = 0; obx = dx > 0 ? -1 : 1; obz = 0;
        } else {
            ax = a.ox() + bestA + 3.5D; bx = b.ox() + bestB + 3.5D;
            az = a.oz() + activeEdge(a, false, idxA, dz > 0);
            bz = b.oz() + activeEdge(b, false, idxB, dz <= 0);
            oax = 0; oaz = dz > 0 ? 1 : -1; obx = 0; obz = dz > 0 ? -1 : 1;
        }
        double sx = ax + oax * LEAD, sz = az + oaz * LEAD, ex = bx + obx * LEAD, ez = bz + obz * LEAD;

        List<double[]> grid = astar(terrain, level.getSeaLevel(), sx, sz, ex, ez);
        if (grid == null) return null;

        // polyline: city edge, lead, A* nodes, lead, city edge
        List<double[]> poly = new ArrayList<>();
        poly.add(new double[]{ax, az});
        poly.add(new double[]{sx, sz});
        for (int i = 1; i < grid.size() - 1; i++) poly.add(grid.get(i));
        poly.add(new double[]{ex, ez});
        poly.add(new double[]{bx, bz});
        for (int pass = 0; pass < 3; pass++) poly = chaikin(poly);
        List<double[]> pts = resample(poly);
        if (!villages.isEmpty()) pts = bypass(pts, a.dim(), villages);
        int n = pts.size();
        if (n < 40) return null;

        Highway h=road(terrain,a.dim(),new BlockPos(a.ox(),a.gy(),a.oz()),new BlockPos(b.ox(),b.gy(),b.oz()),pts);
        h.cityA=a;h.cityB=b;return h;
    }

    /** Keep a passing carriageway (including its embankment) outside the 88x88 village.
     * Pull a nearby line towards a junction at the same time. Endpoints stay pinned to city streets. */
    private static List<double[]> bypass(List<double[]> pts, String dim, List<VillageInfo> villages) {
        int end=pts.size()-1;
        for (var v : villages) {
            if (!v.dim.equals(dim)) continue;
            int k=0; double nearest=100;
            for (int i=0;i<=end;i+=8) {
                var p=pts.get(i); double d=Math.hypot(p[0]-v.x,p[1]-v.z);
                if (d<nearest) {nearest=d;k=i;}
            }
            if (k<48 || k>end-48) continue;
            var a=pts.get(k-24); var b=pts.get(k+24);
            double dx=b[0]-a[0], dz=b[1]-a[1], len=Math.hypot(dx,dz);
            if (len<1) continue;
            double nx=-dz/len, nz=dx/len;
            var closest=pts.get(k);
            double side=(closest[0]-v.x)*nx+(closest[1]-v.z)*nz<0?-1:1;
            for (int i=Math.max(1,k-700);i<=Math.min(end-1,k+700);i++) {
                var p=pts.get(i);
                double along=Math.abs(((p[0]-v.x)*dx+(p[1]-v.z)*dz)/len);
                double w=Math.max(0,Math.min(1,(400-along)/310));
                w=w*w*(3-2*w)*Math.min(1,Math.min(i,end-i)/40.0);
                if (w==0) continue;
                double off=(p[0]-v.x)*nx+(p[1]-v.z)*nz;
                double shift=(side*90-off)*w;
                pts.set(i,new double[]{p[0]+nx*shift,p[1]+nz*shift});
            }
        }
        return resample(pts);
    }



    /**
     * Plans a highway from the OUTSIDE EDGE of city {@code a} (continuing straight off a city street) to an external
     * point (bx, by, bz) such as a village edge — NEVER cutting through the city interior!
     */
    public static Highway planCityToPoint(ServerLevel level, CityInfo a, int bx, int by, int bz) {
        return planCityExit(level, a, new BlockPos(bx, by, bz), true, List.of(),0,0);
    }

    public static Highway planCityToJunction(ServerLevel level, CityInfo a, BlockPos tip, List<VillageInfo> villages) {
        return planCityExit(level, a, tip, false, villages,0,0);
    }

    public static Highway planCityToJunction(ServerLevel level, CityInfo a, BlockPos tip, List<VillageInfo> villages, int tx, int tz) {
        return planCityExit(level,a,tip,false,villages,tx,tz);
    }

    private static Highway planCityExit(ServerLevel level, CityInfo a, BlockPos end, boolean village, List<VillageInfo> villages, int tx, int tz) {
        Terrain terrain = new Terrain(level);
        int bx=end.getX(), by=end.getY(), bz=end.getZ();
        int L = CityInfo.SIZE;
        double cx = a.ox() + L / 2.0D, cz = a.oz() + L / 2.0D;
        double dx = bx - cx, dz = bz - cz;
        boolean ew = Math.abs(dx) >= Math.abs(dz);
        int bestA = 240, best = Integer.MAX_VALUE;
        for (int s : STREETS) {
            int diff = ew ? Math.abs((a.oz() + s) - bz) : Math.abs((a.ox() + s) - bx);
            if (diff < best) { best = diff; bestA = s; }
        }
        double ax, az, oax, oaz;
        int idxA = bestA / CityLayout.PITCH;
        if (ew) {
            az = a.oz() + bestA + 3.5D;
            ax = a.ox() + activeEdge(a, true, idxA, dx > 0);
            oax = dx > 0 ? 1 : -1; oaz = 0;
        } else {
            ax = a.ox() + bestA + 3.5D;
            az = a.oz() + activeEdge(a, false, idxA, dz > 0);
            oax = 0; oaz = dz > 0 ? 1 : -1;
        }
        double sx = ax + oax * LEAD, sz = az + oaz * LEAD;
        List<double[]> grid = village ? villageApproach(terrain, sx, sz, bx, bz)
            : astar(terrain, level.getSeaLevel(), sx, sz, bx + .5 + tx*LEAD, bz + .5 + tz*LEAD);
        if (tx!=0 || tz!=0) grid.add(new double[]{bx+.5,bz+.5});
        List<double[]> poly = new ArrayList<>();
        poly.add(new double[]{ax, az});
        poly.addAll(grid);
        for (int pass = 0; pass < 3; pass++) poly = chaikin(poly);
        List<double[]> pts = resample(poly);
        if (!villages.isEmpty()) pts = bypass(pts, a.dim(), villages);
        Highway h=road(terrain, a.dim(), new BlockPos(a.ox(),a.gy(),a.oz()), end, pts);
        if(h!=null) {h.cityA=a;h.wideB=!village; if(!village) h.destination=a;}
        return h;
    }

    // The village builder paves local blocks 2..85 along two straight axes (41..46).
    // Approach the nearest arm head-on; a radial endpoint on a diagonal lands in a garden.
    private static List<double[]> villageApproach(Terrain t, double sx, double sz, int cx, int cz) {
        double dx = sx - cx, dz = sz - cz;
        int nx = Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? -1 : 1) : 0;
        int nz = nx == 0 ? (dz < 0 ? -1 : 1) : 0;
        double inset = VillageStructure.SIZE / 2.0D - 2.5D;
        double x = cx + nx * inset, z = cz + nz * inset;
        double lead = Math.min(LEAD, Math.max(0, (Math.max(Math.abs(dx), Math.abs(dz)) - inset) * 0.5D));
        List<double[]> path = astar(t, t.level.getSeaLevel(), sx, sz, x + nx * lead, z + nz * lead);
        path.add(new double[]{x, z});
        return path;
    }

    /** Connect a highway point to a village, keyed by its permanent centre rather than by a moving spur tip. */
    public static Highway planBranch(ServerLevel level, String dim, int ax, int ay, int az, int bx, int by, int bz) {
        Terrain terrain = new Terrain(level);
        List<double[]> grid = villageApproach(terrain, ax + 0.5D, az + 0.5D, bx, bz);
        if (grid == null || grid.size() < 2) return null;
        List<double[]> poly = new ArrayList<>(grid);
        for (int pass = 0; pass < 3; pass++) poly = chaikin(poly);
        List<double[]> pts = resample(poly);
        return road(terrain, dim, new BlockPos(ax,ay,az), new BlockPos(bx,by,bz), pts);
    }

    /** A repeatable through-road outside the village footprint. Its two ends are also network junctions. */
    public record Bypass(BlockPos a, BlockPos b) {
        public String key(String dim) { return Highway.key(dim,a.getX(),a.getZ(),b.getX(),b.getZ()); }
    }

    public static Bypass villageBypass(long seed, VillageInfo v) {
        var random = new java.util.Random(seed ^ net.minecraft.util.Mth.getSeed(v.x,0,v.z));
        int side = random.nextInt(4);
        int nx = side == 0 ? 1 : side == 1 ? -1 : 0;
        int nz = side == 2 ? 1 : side == 3 ? -1 : 0;
        BlockPos center = new BlockPos(v.x + 72*nx,v.y,v.z + 72*nz);
        return new Bypass(center.offset(-96*nz,0,96*nx),center.offset(96*nz,0,-96*nx));
    }

    public static Highway planBypass(ServerLevel level, VillageInfo v, Bypass line) {
        Terrain t = new Terrain(level);
        int sea = level.getSeaLevel();
        BlockPos a = line.a(), b = line.b();
        a = a.atY(Math.max(sea+1,t.at(a.getX(),a.getZ())));
        b = b.atY(Math.max(sea+1,t.at(b.getX(),b.getZ())));
        List<double[]> pts = resample(List.of(new double[]{a.getX()+.5,a.getZ()+.5},new double[]{b.getX()+.5,b.getZ()+.5}));
        int mid=(pts.size()-1)/2;
        int junction=Math.max(v.y-2,Math.min(v.y+2,t.at((a.getX()+b.getX())>>1,(a.getZ()+b.getZ())>>1)));
        Highway h = road(t,v.dim,a,b,pts,mid,junction);
        h.wideA=h.wideB=true;
        return h;
    }

    public static Highway planRuralLink(ServerLevel level, String dim, BlockPos a, BlockPos b, List<VillageInfo> villages) {
        Terrain t = new Terrain(level);
        List<double[]> poly = astar(t,level.getSeaLevel(),a.getX()+.5,a.getZ()+.5,b.getX()+.5,b.getZ()+.5);
        for (int i=0;i<3;i++) poly=chaikin(poly);
        return road(t,dim,a,b,bypass(resample(poly),dim,villages));
    }

    /** Continue the same carriageway until the next survey can turn it toward a city. */
    public static Highway planForward(ServerLevel level,String dim,BlockPos a,int dx,int dz,List<VillageInfo> villages) {
        Terrain t=new Terrain(level);
        BlockPos end=a.offset(dx*640,0,dz*640);
        end=end.atY(Math.max(level.getSeaLevel()+1,t.at(end.getX(),end.getZ())));
        var pts=resample(List.of(new double[]{a.getX()+.5,a.getZ()+.5},new double[]{end.getX()+.5,end.getZ()+.5}));
        Highway h=road(t,dim,a,end,bypass(pts,dim,villages));
        h.wideA=h.wideB=h.frontier=true;
        return h;
    }

    private static Highway road(Terrain t, String dim, BlockPos a, BlockPos b, List<double[]> pts) {
        return road(t,dim,a,b,pts,-1,0);
    }

    private static Highway road(Terrain t, String dim, BlockPos a, BlockPos b, List<double[]> pts,int junction,int y) {
        int n=pts.size();
        if (n<2) return null;
        var pins=new java.util.TreeMap<Integer,Integer>();
        pins.put(0,a.getY()); pins.put(n-1,b.getY());
        if(junction>0) pins.put(junction,y);
        Highway h = new Highway();
        h.dim = dim;
        h.ax = a.getX(); h.az = a.getZ(); h.ay = a.getY();
        h.bx = b.getX(); h.bz = b.getZ(); h.by = b.getY();
        h.xs = new int[n]; h.zs = new int[n]; h.ys = RoadGrade.fit(survey(t,pts),pins);
        for (int i = 0; i < n; i++) {
            h.xs[i] = (int) Math.round(pts.get(i)[0] * 16.0D);
            h.zs[i] = (int) Math.round(pts.get(i)[1] * 16.0D);
        }
        h.done = new long[(n + 63) / 64];
        return h;
    }

    // ------------------------------------------------------------------ route finding

    private static List<double[]> astar(Terrain t, int sea, double sx, double sz, double ex, double ez) {
        double len = Math.hypot(ex - sx, ez - sz);
        // the grid gets coarser with the distance (about 170 cells from end to end at most), so a road across 10 000 blocks
        // is planned as fast as one across 500; the fine fitting to the terrain is done by the height profile and the builder
        final int step = (int) Math.max(16, Math.min(128, Math.ceil(len / 46.0D / 8.0D) * 8.0D));
        double band = Math.min(1200.0D, Math.max(64.0D, len * 0.30D));
        int sgx = 0, sgz = 0;
        int egx = (int) Math.round((ex - sx) / step), egz = (int) Math.round((ez - sz) / step);
        int maxNodes = 2200;
        Map<Long, Double> best = new HashMap<>();
        Map<Long, Long> from = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((p, q) -> Double.compare(p.f(), q.f()));
        best.put(key(sgx, sgz), 0.0D);
        open.add(new Node(sgx, sgz, heuristic(sgx, sgz, egx, egz, step)));
        int expanded = 0;
        double ux = (ex - sx) / Math.max(1.0D, len), uz = (ez - sz) / Math.max(1.0D, len);
        while (!open.isEmpty() && expanded++ < maxNodes) {
            Node cur = open.poll();
            if (cur.gx() == egx && cur.gz() == egz) {
                List<double[]> out = new ArrayList<>();
                long k = key(egx, egz);
                while (true) {
                    int gx = (int) (k >> 32), gz = (int) k;
                    out.add(0, new double[]{sx + gx * step, sz + gz * step});
                    Long p = from.get(k);
                    if (p == null) break;
                    k = p;
                }
                // pin the true end points (the grid node is only close to the lead end)
                if (out.size() == 1) out.add(new double[]{ex, ez});
                out.set(0, new double[]{sx, sz});
                out.set(out.size() - 1, new double[]{ex, ez});
                return out;
            }
            double gCur = best.get(key(cur.gx(), cur.gz()));
            if (cur.f() - heuristic(cur.gx(), cur.gz(), egx, egz, step) > gCur + 1e-6) continue;       // stale entry
            int curH = t.at((int) (sx + cur.gx() * step), (int) (sz + cur.gz() * step));
            for (int ngx = -1; ngx <= 1; ngx++) for (int ngz = -1; ngz <= 1; ngz++) {
                if (ngx == 0 && ngz == 0) continue;
                int gx = cur.gx() + ngx, gz = cur.gz() + ngz;
                double wx = sx + gx * step, wz = sz + gz * step;
                // stay in a corridor around the straight line
                double along = (wx - sx) * ux + (wz - sz) * uz, side = Math.abs(-(wx - sx) * uz + (wz - sz) * ux);
                if (side > band || along < -band * 0.5D || along > len + band * 0.5D) continue;
                int h = t.at((int) wx, (int) wz);
                double dist = (ngx != 0 && ngz != 0 ? 1.4142D : 1.0D) * step;
                double dh = Math.abs(h - curH);
                double cost = dist + 4.0D * dh + dist * side / Math.max(96,len*.2);
                if (h < sea) cost += dist * 6.0D;                                 // water: a causeway is dear
                if (h < sea - 12) cost += dist * 6.0D;                            // deep water: dearer still
                double g = gCur + cost;
                long k = key(gx, gz);
                Double old = best.get(k);
                if (old == null || g < old) {
                    best.put(k, g);
                    from.put(k, key(cur.gx(), cur.gz()));
                    open.add(new Node(gx, gz, g + heuristic(gx, gz, egx, egz, step)));
                }
            }
        }
        // Guaranteed fallback: smooth straight multi-segment causeway so a highway never fails over ocean/mountains
        List<double[]> direct = new ArrayList<>();
        int segs = Math.max(4, (int) Math.ceil(len / 80.0D));
        for (int i = 0; i <= segs; i++) {
            double f = i / (double) segs;
            direct.add(new double[]{sx + (ex - sx) * f, sz + (ez - sz) * f});
        }
        return direct;
    }

    private static double heuristic(int gx, int gz, int egx, int egz, int step) {
        return Math.hypot(egx - gx, egz - gz) * step;
    }

    private static long key(int gx, int gz) {
        return ((long) gx << 32) | (gz & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------ geometry

    /** Corner cutting of an open polyline; the end points stay. */
    private static List<double[]> chaikin(List<double[]> in) {
        List<double[]> out = new ArrayList<>();
        out.add(in.get(0));
        for (int i = 0; i + 1 < in.size(); i++) {
            double[] p = in.get(i), q = in.get(i + 1);
            out.add(new double[]{0.75D * p[0] + 0.25D * q[0], 0.75D * p[1] + 0.25D * q[1]});
            out.add(new double[]{0.25D * p[0] + 0.75D * q[0], 0.25D * p[1] + 0.75D * q[1]});
        }
        out.add(in.get(in.size() - 1));
        return out;
    }

    /** One point per block of arc length. */
    private static List<double[]> resample(List<double[]> poly) {
        List<double[]> out = new ArrayList<>();
        out.add(poly.get(0));
        double carry = 0.0D;                                 // distance already walked since the last point
        for (int i = 0; i + 1 < poly.size(); i++) {
            double[] p = poly.get(i), q = poly.get(i + 1);
            double seg = Math.hypot(q[0] - p[0], q[1] - p[1]);
            if (seg < 1e-9) continue;
            double pos = 1.0D - carry;
            while (pos <= seg) {
                double f = pos / seg;
                out.add(new double[]{p[0] + (q[0] - p[0]) * f, p[1] + (q[1] - p[1]) * f});
                pos += 1.0D;
            }
            carry = seg - (pos - 1.0D);
        }
        double[] last = poly.get(poly.size() - 1), tail = out.get(out.size() - 1);
        if (Math.hypot(last[0] - tail[0], last[1] - tail[1]) > 0.09D) out.add(last);
        else out.set(out.size() - 1, last);
        return out;
    }

    // ------------------------------------------------------------------ height profile

    private static double[] survey(Terrain t, List<double[]> pts) {
        int n = pts.size();
        double[] raw = new double[n];
        for(int i=0;;) {
            var p=pts.get(i);
            raw[i]=Math.max(t.level.getSeaLevel()+1,t.at((int)Math.floor(p[0]),(int)Math.floor(p[1])));
            if(i>0) {
                int prev=(i-1)/12*12;
                for(int j=prev+1;j<i;j++) raw[j]=raw[prev]+(raw[i]-raw[prev])*(j-prev)/(i-prev);
            }
            if(i==n-1) return raw;
            i=Math.min(n-1,i+12);
        }
    }
}

package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Roads between neighbouring cities and branch connectors to villages. A highway is planned once (a smooth centre line
 * with a height for every block of its length, fitted to the terrain) and then built piece by piece wherever its chunks
 * are loaded; one bit per cross-section remembers what is already built.
 */
public class HighwayData extends SavedData {
    private static final String NAME = "maniaccity_highways";
    private static final int SURFACE_VERSION = 2; // version 1 (no key) had five blocks of asphalt

    /** A discovered village along the world's countryside (peaceful, craft, or bandit-ruled). */
    public static final class VillageInfo {
        public String dim;
        public int x, y, z;
        public int kind; // 0 = farming, 1 = craft, 2 = bandit-ruled
        public String name;

        public VillageInfo() {}

        public VillageInfo(String dim, int x, int y, int z, int kind, String name) {
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
            this.kind = kind;
            this.name = name;
        }

        public boolean isBandit() { return kind == 2; }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", dim);
            t.putInt("X", x);
            t.putInt("Y", y);
            t.putInt("Z", z);
            t.putInt("Kind", kind);
            t.putString("Name", name == null ? "Village" : name);
            return t;
        }

        static VillageInfo load(CompoundTag t) {
            return new VillageInfo(
                t.getString("Dim"),
                t.getInt("X"), t.getInt("Y"), t.getInt("Z"),
                t.getInt("Kind"),
                t.getString("Name")
            );
        }
    }

    public static final class Highway {
        public String dim;
        /** Origins of the two endpoints (the key of the pair) and their ground levels. */
        public int ax, az, ay, bx, bz, by;
        /** Centre line, one entry per block of length: x and z in sixteenths of a block, y = height of the first free block. */
        public int[] xs, zs, ys;
        public long[] done;
        /** Road class 0 destroyed .. 3 premium; forced = ordered by a mayor. */
        public int quality = 2;
        public boolean forced;
        public boolean wideA, wideB, frontier;
        /** City at the A end of a signed route. Remains usable after restarting the survey. */
        public CityInfo destination;
        public CityInfo cityA,cityB; // confirmed endpoints, including cities players have not visited yet
        /** One successful forecourt per service interval; rejected sites may be rechecked next session. */
        public final java.util.Map<Integer,net.minecraft.core.BlockPos> stops = new java.util.HashMap<>();
        public final java.util.BitSet triedStops = new java.util.BitSet();
        public int doneCount;
        public final java.util.NavigableMap<Integer,com.maniaccity.world.Roundabouts.Ring> rings=new java.util.TreeMap<>();
        private int cursor; // rebuilt lazily from the saved bits

        public int length() { return xs.length; }
        public int segments() { return Math.max(0, length() - 1); }

        /** One test skips at most 64 consecutive one-block segments, even on a hairpin. */
        public boolean runNear(int first, double x, double z, double range) {
            double dx = xs[first] / 16.0D - x, dz = zs[first] / 16.0D - z;
            return dx * dx + dz * dz <= (range + 66) * (range + 66);
        }

        public boolean isDone(int i) { return (done[i >> 6] >>> (i & 63) & 1L) != 0L; }

        public void markDone(int i) {
            if (!isDone(i)) {
                done[i >> 6] |= 1L << (i & 63);
                doneCount++;
            }
        }

        public boolean finished() { return doneCount >= segments(); }

        public int firstUnbuilt() {
            while (cursor < segments() && isDone(cursor)) cursor++;
            return cursor;
        }

        /** Start over (a new road class was ordered): everything is drawn again. */
        public void reset() {
            java.util.Arrays.fill(done, 0L);
            doneCount = 0;
            cursor = 0;
        }

        public String key() { return key(dim, ax, az, bx, bz); }

        public static String key(String dim, int ax, int az, int bx, int bz) {
            boolean swap = ax > bx || (ax == bx && az > bz);
            return swap ? dim + "|" + bx + "|" + bz + "|" + ax + "|" + az : dim + "|" + ax + "|" + az + "|" + bx + "|" + bz;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", dim);
            t.putInt("Ax", ax); t.putInt("Az", az); t.putInt("Ay", ay);
            t.putInt("Bx", bx); t.putInt("Bz", bz); t.putInt("By", by);
            t.putIntArray("Xs", xs); t.putIntArray("Zs", zs); t.putIntArray("Ys", ys);
            t.putLongArray("Done", done);
            t.putInt("SurfaceVersion", SURFACE_VERSION);
            t.putInt("Q", quality);
            t.putBoolean("Forced", forced);
            t.putInt("GradeVersion",1);
            t.putBoolean("WideA",wideA); t.putBoolean("WideB",wideB); t.putBoolean("Frontier",frontier);
            if(destination!=null) t.put("Destination",destination.save());
            if(cityA!=null)t.put("CityA",cityA.save());
            if(cityB!=null)t.put("CityB",cityB.save());
            ListTag sites=new ListTag();
            stops.forEach((slot,p)->{var s=new CompoundTag(); s.putInt("Slot",slot); s.putLong("Pos",p.asLong()); sites.add(s);});
            t.put("Stops",sites);
            return t;
        }

        static Highway load(CompoundTag t) {
            Highway h = new Highway();
            h.dim = t.getString("Dim");
            h.ax = t.getInt("Ax"); h.az = t.getInt("Az"); h.ay = t.getInt("Ay");
            h.bx = t.getInt("Bx"); h.bz = t.getInt("Bz"); h.by = t.getInt("By");
            h.xs = t.getIntArray("Xs"); h.zs = t.getIntArray("Zs"); h.ys = t.getIntArray("Ys");
            h.done = t.getLongArray("Done");
            h.quality = t.contains("Q") ? t.getInt("Q") : 2;
            h.forced = t.getBoolean("Forced");
            h.wideA=t.getBoolean("WideA"); h.wideB=t.getBoolean("WideB"); h.frontier=t.getBoolean("Frontier");
            if(t.contains("Destination")) h.destination=CityInfo.load(t.getCompound("Destination"));
            if(t.contains("CityA"))h.cityA=CityInfo.load(t.getCompound("CityA"));
            if(t.contains("CityB"))h.cityB=CityInfo.load(t.getCompound("CityB"));
            for(var e:t.getList("Stops",Tag.TAG_COMPOUND)) {
                var s=(CompoundTag)e; h.stops.put(s.getInt("Slot"),net.minecraft.core.BlockPos.of(s.getLong("Pos")));
            }
            if (h.done.length < (h.xs.length + 63) / 64) h.done = java.util.Arrays.copyOf(h.done, (h.xs.length + 63) / 64);
            if (t.getInt("SurfaceVersion") < SURFACE_VERSION) h.reset();
            // Old versions also marked the last point (which has no outgoing segment).
            for (int i = 0; i < h.segments(); i++) if (h.isDone(i)) h.doneCount++;
            return h;
        }
    }

    public final List<Highway> roads = new ArrayList<>();
    public final com.maniaccity.world.Roundabouts roundabouts=new com.maniaccity.world.Roundabouts();
    public final List<VillageInfo> villages = new ArrayList<>();
    public record Sample(Highway road,int section,int x,int y,int z) {}
    private final java.util.Map<String,java.util.Map<Long,List<Sample>>> roadGrid=new java.util.HashMap<>();
    private static long cell(int x,int z) {return ((long)x<<32)^(z&0xffffffffL);}

    private void index(Highway h) {
        roundabouts.index(h);
        var grid=roadGrid.computeIfAbsent(h.dim,k->new java.util.HashMap<>());
        for(int i=0;i<h.length();i+=4) {
            int x=h.xs[i]>>4,z=h.zs[i]>>4;
            grid.computeIfAbsent(cell(x>>4,z>>4),k->new ArrayList<>()).add(new Sample(h,i,x,h.ys[i],z));
        }
    }

    public void nearby(String dim,int x,int z,int range,java.util.function.Consumer<Sample> visit) {
        var grid=roadGrid.get(dim);if(grid==null)return;
        for(int cx=(x-range)>>4;cx<=(x+range)>>4;cx++)for(int cz=(z-range)>>4;cz<=(z+range)>>4;cz++){
            var samples=grid.get(cell(cx,cz));if(samples!=null)samples.forEach(visit);
        }
    }

    public boolean onBuiltRoad(String dim,net.minecraft.core.BlockPos feet){
        var grid=roadGrid.get(dim);if(grid==null)return false;
        int x=feet.getX(),z=feet.getZ();
        for(int cx=(x-22)>>4;cx<=(x+22)>>4;cx++)for(int cz=(z-22)>>4;cz<=(z+22)>>4;cz++){
            var list=grid.get(cell(cx,cz));if(list==null)continue;
            for(var s:list){
                if(Math.abs(s.y-feet.getY())>3)continue;
                var h=s.road;var ring=com.maniaccity.world.Roundabouts.near(h,s.section,30);
                if(ring!=null&&ring.ready(x>>4,z>>4)&&Math.hypot(x+.5-ring.x,z+.5-ring.z)<=17.5&&Math.abs(feet.getY()-ring.y)<=1)return true;
                if(Math.abs(s.x-x)>13||Math.abs(s.z-z)>13)continue;
                for(int i=s.section;i<Math.min(s.section+4,h.segments());i++)
                    if(h.isDone(i)&&com.maniaccity.world.HighwayBuilder.onDeck(h,i,feet))return true;
            }
        }
        return false;
    }

    /** Make nearby decks meet at grade even if two old curves cross away from their saved endpoints. */
    private void fitCrossings(Highway h,java.util.TreeMap<Integer,Integer> pins,boolean migrate) {
        pins.put(0,h.ys[0]); pins.put(h.segments(),h.ys[h.segments()]);
        if(h.wideA && h.wideB && !h.frontier && h.segments()==192) pins.put(96,h.ys[96]);
        var grid=roadGrid.get(h.dim); boolean changed=false;
        if(grid!=null) for(int i=8;i<h.segments()-7;i+=8) {
            if(pins.containsKey(i)) continue;
            int x=h.xs[i]>>4,z=h.zs[i]>>4,best=15*15,height=h.ys[i];
            for(int cx=(x-15)>>4;cx<=(x+15)>>4;cx++) for(int cz=(z-15)>>4;cz<=(z+15)>>4;cz++) {
                var samples=grid.get(cell(cx,cz)); if(samples==null) continue;
                for(var p:samples) {
                    int dx=p.x-x,dz=p.z-z,d=dx*dx+dz*dz;
                    if(d<best && Math.abs(p.y-h.ys[i])<=5) {best=d;height=p.y;}
                }
            }
            if(best<15*15) {pins.put(i,height); changed|=height!=h.ys[i];}
        }
        if(changed || migrate)
            h.ys=com.maniaccity.world.RoadGrade.fit(java.util.Arrays.stream(h.ys).asDoubleStream().toArray(),pins);
    }
    /** Pairs already planned or being planned right now (not saved: rebuilt from the roads). */
    private final Set<String> known = new HashSet<>();

    public static HighwayData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(HighwayData::load, HighwayData::new, NAME);
    }

    public boolean knows(String key) {
        if (known.isEmpty()) for (Highway h : roads) known.add(h.key());
        return known.contains(key);
    }

    public void reserve(String key) {
        knows(key);
        known.add(key);
    }

    public void release(String key) {
        known.remove(key);
    }

    public void add(Highway h) {
        if(h.xs!=null && h.length()>1) {fitCrossings(h,new java.util.TreeMap<>(),false);index(h);}
        roads.add(h);
        known.add(h.key());
        setDirty();
    }

    /** Registers a village if none is already known within 140 blocks. */
    public VillageInfo registerVillage(String dim, int x, int y, int z, int kind, String name) {
        for (VillageInfo v : villages) {
            if (!v.dim.equals(dim)) continue;
            long dx = v.x - x, dz = v.z - z;
            if (dx * dx + dz * dz < 140L * 140L) return v;
        }
        VillageInfo v = new VillageInfo(dim, x, y, z, kind, name);
        villages.add(v);
        setDirty();
        return v;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.put("RoundaboutChunks",roundabouts.save());
        ListTag list = new ListTag();
        for (Highway h : roads) list.add(h.save());
        tag.put("Roads", list);
        ListTag vlist = new ListTag();
        for (VillageInfo v : villages) vlist.add(v.save());
        tag.put("Villages", vlist);
        return tag;
    }

    public static HighwayData load(CompoundTag tag) {
        HighwayData d = new HighwayData();
        var legacy=new ArrayList<Highway>();
        for (Tag x : tag.getList("Roads", Tag.TAG_COMPOUND)) {
            CompoundTag road = (CompoundTag)x;
            Highway h=Highway.load(road);
            d.roads.add(h);
            if(!road.contains("GradeVersion") && h.segments()>0) legacy.add(h);
            if (road.getInt("SurfaceVersion") < SURFACE_VERSION) d.setDirty();
        }
        for (Tag x : tag.getList("Villages", Tag.TAG_COMPOUND)) d.villages.add(VillageInfo.load((CompoundTag) x));
        if(!legacy.isEmpty()) {
            // An existing village ramp can join the middle of an older road. Pin every such physical
            // endpoint before refitting any heights; keys alone may instead denote settlement centres.
            record Node(String dim,int x,int z){}
            var seams=new HashSet<Node>();
            for(Highway h:d.roads) for(int i:new int[]{0,h.segments()})
                seams.add(new Node(h.dim,h.xs[i]>>4,h.zs[i]>>4));
            var old=Set.copyOf(legacy);
            for(Highway h:d.roads) {
                if(!old.contains(h)) {d.index(h);continue;}
                // Rural through-roads in 0.13.2 tapered at both ends, like a village street.
                if(h.segments()==192 && (Math.abs(h.ax-h.bx)==192 && h.az==h.bz || Math.abs(h.az-h.bz)==192 && h.ax==h.bx))
                    h.wideA=h.wideB=true;
                var pins=new java.util.TreeMap<Integer,Integer>();
                for(int i=0;i<h.length();i++) if(seams.contains(new Node(h.dim,h.xs[i]>>4,h.zs[i]>>4))) pins.put(i,h.ys[i]);
                d.fitCrossings(h,pins,true);
                h.reset(); d.index(h);
            }
            d.setDirty();
        } else for(var h:d.roads) d.index(h);
        d.roundabouts.restore(tag.getCompound("RoundaboutChunks"));return d;
    }
}

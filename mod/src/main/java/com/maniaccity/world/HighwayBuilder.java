package com.maniaccity.world;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.util.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/** A fifteen-block carriageway with two lanes each way, kerbs, embankments and supported bridge decks. */
public final class HighwayBuilder {
    private HighwayBuilder() {}

    private static final double HALF_ROAD = 7.5D, SLOPE_MARGIN = 7.5D, MAX_RADIUS = HALF_ROAD + SLOPE_MARGIN;
    private static final int PIER_EVERY = 6, FILL_MAX = 9;
    private static final BlockState ASPHALT = Blocks.GRAY_CONCRETE.defaultBlockState(), LINE = Blocks.YELLOW_CONCRETE.defaultBlockState(),
        WHITE = Blocks.WHITE_CONCRETE.defaultBlockState(), DIRT = Blocks.DIRT.defaultBlockState(), PIER = Blocks.STONE_BRICKS.defaultBlockState();

    /** The last sixteen blocks merge into the existing city/village street, without cutting into its gardens. */
    private static double roadHalf(Highway h, double along) {
        return 3.0D + (HALF_ROAD - 3.0D) * Mth.clamp(Math.min(h.wideA?16:along, h.wideB?16:h.segments()-along) / 16.0D, 0.0D, 1.0D);
    }

    /** Centre of the outside travel lane; the inside lane remains available for passing. */
    public static double trafficOffset(Highway h, int i) {
        return Math.max(1.35D, roadHalf(h, i) - 2.0D);
    }

    public static boolean onDeck(Highway h,int i,BlockPos feet){
        var s=new Segment(h,i);double x=feet.getX()+.5,z=feet.getZ()+.5;
        double u=Mth.clamp(s.projection(x,z),0,1),half=roadHalf(h,i+u)+1;
        return s.invLen2!=0&&s.distance2(x,z,u)<=half*half
            &&Math.abs(feet.getY()-Math.round(Mth.lerp(u,h.ys[i],h.ys[i+1])))<=1;
    }

    private record Area(int x0, int z0, int x1, int z1) {}

    private static Area area(Highway h, int i) {
        double ax = h.xs[i] / 16.0D, az = h.zs[i] / 16.0D, bx = h.xs[i+1] / 16.0D, bz = h.zs[i+1] / 16.0D;
        // Test block centres, including the far end of a section crossing a chunk boundary.
        return new Area(Mth.ceil(Math.min(ax,bx)-MAX_RADIUS-0.5D), Mth.ceil(Math.min(az,bz)-MAX_RADIUS-0.5D),
            Mth.floor(Math.max(ax,bx)+MAX_RADIUS-0.5D), Mth.floor(Math.max(az,bz)+MAX_RADIUS-0.5D));
    }

    public static boolean loaded(ServerLevel level, Highway h, int i) {
        Area a = area(h, i);
        var chunks = level.getChunkSource();
        for (int x = a.x0 >> 4; x <= a.x1 >> 4; x++)
            for (int z = a.z0 >> 4; z <= a.z1 >> 4; z++)
                if (chunks.getChunkNow(x,z) == null) return false;
        return true;
    }

    public static int crewRadius(Highway h, int i) {
        Area a = area(h, i);
        int cx = h.xs[i] >> 8, cz = h.zs[i] >> 8;
        return Math.max(Math.max(cx-(a.x0>>4), (a.x1>>4)-cx), Math.max(cz-(a.z0>>4), (a.z1>>4)-cz));
    }

    private static final class Segment {
        final double x, z, dx, dz, invLen2;
        Segment(Highway h, int i) {
            x = h.xs[i] / 16.0D; z = h.zs[i] / 16.0D;
            dx = h.xs[i+1] / 16.0D - x; dz = h.zs[i+1] / 16.0D - z;
            invLen2 = dx == 0 && dz == 0 ? 0 : 1.0D / (dx*dx + dz*dz);
        }
        double projection(double px, double pz) { return ((px-x)*dx + (pz-z)*dz) * invLen2; }
        double distance2(double px, double pz, double s) {
            double rx = px-x-s*dx, rz = pz-z-s*dz;
            return rx*rx + rz*rz;
        }
        double distance2(double px, double pz) {
            return invLen2 == 0 ? Double.POSITIVE_INFINITY : distance2(px, pz, Mth.clamp(projection(px,pz),0,1));
        }
    }

    /** Ring-road crews can arrive after the highway. Keep the height, shoulders and markings of an existing crossing. */
    static BitSet pavedWithin(ServerLevel level, BoundingBox clip) {
        var mask = new BitSet();
        String dim = Levels.dimOf(level);
        int w=clip.getXSpan(), hgt=clip.getZSpan();
        for(var r:HighwayData.get(level.getServer()).roundabouts.all)if(r.a.dim.equals(dim)&&r.x+28>=clip.minX()&&r.x-28<=clip.maxX()&&r.z+28>=clip.minZ()&&r.z-28<=clip.maxZ()){
            for(int z=clip.minZ();z<=clip.maxZ();z++)for(int x=clip.minX();x<=clip.maxX();x++)
                if(r.owns(x+.5,z+.5))mask.set((z-clip.minZ())*w+x-clip.minX());
        }
        double cx=clip.minX()+w*.5D, cz=clip.minZ()+hgt*.5D, reach=Math.hypot(w,hgt)*.5D+HALF_ROAD+2;
        for (Highway h : HighwayData.get(level.getServer()).roads) {
            if (h.doneCount==0 || !dim.equals(h.dim)) continue;
            for (int i=0;i<h.segments();i++) {
                if ((i&63)==0 && (h.done[i>>6]==0 || !h.runNear(i,cx,cz,reach))) { i+=63; continue; }
                if (!h.isDone(i)) continue;
                int x=h.xs[i]>>4, z=h.zs[i]>>4, r=(int)Math.ceil(HALF_ROAD+2);
                if (x+r<clip.minX() || x-r>clip.maxX() || z+r<clip.minZ() || z-r>clip.maxZ()) continue;
                Segment s=new Segment(h,i);
                if (s.invLen2==0) continue;
                for (int xx=Math.max(clip.minX(),x-r);xx<=Math.min(clip.maxX(),x+r);xx++)
                    for (int zz=Math.max(clip.minZ(),z-r);zz<=Math.min(clip.maxZ(),z+r);zz++) {
                        double px=xx+.5D, pz=zz+.5D, u=s.projection(px,pz);
                        // At bends include the outside of the join; do not extend a straight section past its ends.
                        if (u<0 || (u>1 && (i+1==h.segments() ||
                            (h.xs[i+1]-h.xs[i])*(h.zs[i+2]-h.zs[i+1])==(h.zs[i+1]-h.zs[i])*(h.xs[i+2]-h.xs[i+1])))) continue;
                        double along=Mth.clamp(u,0,1), d=Math.sqrt(s.distance2(px,pz,along));
                        if ((pz-s.z)*s.dx < (px-s.x)*s.dz) d=-d;
                        if (inStrip(d,roadHalf(h,i+along)+1)) mask.set((zz-clip.minZ())*w+xx-clip.minX());
                    }
            }
        }
        return mask;
    }

    /** Each column belongs to its nearest section; the earlier one wins ties at a seam. */
    public static void build(ServerLevel level, Highway h, int i) {
        if (i < 0 || i >= h.segments()) return;
        Area a = area(h, i);
        int reach = (int)(2 * MAX_RADIUS) + 2, start = Math.max(0,i-reach), end = Math.min(h.segments()-1,i+reach);
        Segment[] segments = new Segment[end-start+1];
        for (int j=start; j<=end; j++) segments[j-start] = new Segment(h,j);
        int self = i-start;
        Segment seg = segments[self];
        if (seg.invLen2 == 0) return;
        boolean straightBefore=self>0 && aligned(segments[self-1],seg);
        boolean straightAfter=self+1<segments.length && aligned(segments[self+1],seg);
        List<CityLayout> cities = new ArrayList<>();
        String dim = Levels.dimOf(level);
        for (CityInfo city : CityData.get(level.getServer()).cities)
            if (city.dim().equals(dim) && a.x1 >= city.ox() && a.x0 < city.ox()+CityInfo.SIZE && a.z1 >= city.oz() && a.z0 < city.oz()+CityInfo.SIZE)
                cities.add(CityLayout.of(city));

        int lampEvery = h.quality == 3 ? 12 : 16;
        boolean lights = h.quality > 0 && i % lampEvery == lampEvery/2 && i > 16 && i < h.segments()-16;
        boolean left = false, right = false;
        Column col = new Column(level);
        var platforms=com.maniaccity.transit.TransitStops.get(level);
        var ring=Roundabouts.near(h,i,45);
        for (int x=a.x0; x<=a.x1; x++) {
            columns: for (int z=a.z0; z<=a.z1; z++) {
                double px=x+0.5D, pz=z+0.5D, u=seg.projection(px,pz);
                if (i == 0 && u < 0 || i == h.segments()-1 && u > 1) continue;
                if(straightBefore && u<=0 || straightAfter && u>1) continue;
                double s=Mth.clamp(u,0,1), d2=seg.distance2(px,pz,s);
                if (d2 > MAX_RADIUS*MAX_RADIUS) continue;
                if(platforms.reserved(x,z,h.ys[i]))continue;
                if(ring!=null&&ring.owns(px,pz))continue;
                // Most candidates lose immediately to an adjacent segment. Only the surviving strip tests the full bend.
                for (int k=1; self-k>=0 || self+k<segments.length; k++) {
                    if (self-k>=0 && segments[self-k].distance2(px,pz) <= d2+1e-9) continue columns;
                    if (self+k<segments.length && segments[self+k].distance2(px,pz) < d2-1e-9) continue columns;
                }
                for (CityLayout city : cities)
                    if (city.containsBlock(x-city.info().ox(), z-city.info().oz())) continue columns;
                double d=Math.sqrt(d2), half=roadHalf(h,i+s);
                if (d > half + SLOPE_MARGIN) continue;
                boolean positive = (pz-seg.z)*seg.dx - (px-seg.x)*seg.dz >= 0;
                double lateral = positive ? d : -d;
                boolean lamp=false;
                if (lights && !inStrip(lateral,half) && inStrip(lateral,half+1)) {
                    if (positive && !left) { left=true; lamp=true; }
                    if (!positive && !right) { right=true; lamp=true; }
                }
                col.at(x,z);
                col.build((int)Math.round(h.ys[i]+(h.ys[i+1]-h.ys[i])*s), lateral, half, i, lamp, h.quality);
            }
        }
    }

    private static boolean aligned(Segment a,Segment b) {
        return a.dx*b.dz==a.dz*b.dx && a.dx*b.dx+a.dz*b.dz>0;
    }

    // Half-open strips stay exactly 15 blocks wide even when the centre line lies between two blocks.
    private static boolean inStrip(double lateral, double half) { return lateral >= -half && lateral < half; }

    private static BlockState surface(int q, int x, int z, double lateral, double half, int i) {
        int r = (x*73856093 ^ z*19349663) & 255;
        boolean road = inStrip(lateral,half);
        if (q == 0) {
            if (!road) return r < 128 ? DIRT : Blocks.COARSE_DIRT.defaultBlockState();
            if (r < 60) return Blocks.DIRT_PATH.defaultBlockState();
            if (r < 110) return Blocks.COARSE_DIRT.defaultBlockState();
            if (r < 170) return Blocks.GRAVEL.defaultBlockState();
            return r < 215 ? Blocks.ANDESITE.defaultBlockState() : ASPHALT;
        }
        if (q == 1) return road && r < 200 ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
        if (!road) return (q == 3 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState();
        boolean dash = (i / 4) % 2 == 0;
        if (inStrip(lateral,0.5D) && dash) return LINE;
        if ((dash && half >= 6.5D && (inStrip(lateral-4,0.5D) || inStrip(lateral+4,0.5D)))
            || (q == 3 && !inStrip(lateral,half-1))) return WHITE;
        return q == 3 ? Blocks.BLACK_CONCRETE.defaultBlockState() : ASPHALT;
    }

    /** Reads stay in a loaded chunk. Writes still go through ServerLevel for saving, lighting and client updates. */
    private static final class Column {
        final ServerLevel level;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final int min, max;
        LevelChunk chunk;
        int x, z;
        Column(ServerLevel level) { this.level=level; min=level.getMinBuildHeight(); max=level.getMaxBuildHeight()-1; }
        void at(int x, int z) {
            this.x=x; this.z=z;
            if (chunk==null || chunk.getPos().x!=(x>>4) || chunk.getPos().z!=(z>>4)) chunk=level.getChunk(x>>4,z>>4);
        }
        BlockState get(int y) { return chunk.getBlockState(pos.set(x,y,z)); }
        void set(int y, BlockState state) {
            if (y >= min && y <= max && get(y) != state) level.setBlock(pos,state,Canvas.WRITE_FLAGS);
        }
        void build(int p, double lateral, double half, int i, boolean lamp, int quality) {
            double d=Math.abs(lateral);
            // Read before placing the deck: in a deep valley the heightmap skips dozens of empty/water blocks.
            int floor = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,x&15,z&15);
            // A sloping embankment or kerb must never bury an existing driving lane. Overlapping
            // rural roads from older saves can cross obliquely, several blocks from either centre.
            if(!inStrip(lateral,half)) for(int y=Math.min(p+3,floor);y>=p-5;y--) {
                BlockState old=get(y);
                if(old==ASPHALT || old==LINE || old==WHITE || old.is(Blocks.BLACK_CONCRETE)) return;
            }
            if (inStrip(lateral,half+1)) {
                // WORLD_SURFACE also sees non-colliding plants (e.g. the upper blocks of sugar cane).
                int top=Math.min(max, Math.min(p+36,chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15)));
                BlockState existing=get(p-1);
                // A ramp and through-road can stream in either order. Their shared driving lanes
                // take precedence over a kerb or a new lamp at the edge of the other strip.
                boolean sharedLane=!inStrip(lateral,half) && (existing==ASPHALT || existing==LINE
                    || existing==WHITE || existing.is(Blocks.BLACK_CONCRETE));
                if (!sharedLane) set(p-1,surface(quality,x,z,lateral,half,i));
                for (int y=p; y<=top; y++) {
                    BlockState state=get(y);
                    if (!state.isAir() && (y<=p+32 || isGrowth(state))) level.setBlock(pos,Blocks.AIR.defaultBlockState(),Canvas.WRITE_FLAGS);
                }
                support(p-2,floor,i,d,half);
                if (lamp && !sharedLane) {
                    for (int y=p; y<=p+3; y++) set(y,Blocks.COBBLESTONE_WALL.defaultBlockState());
                    set(p+4,Blocks.LANTERN.defaultBlockState());
                }
            } else {
                if (d <= half+4) {
                    int top=Math.min(max,Math.min(p+22,chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15)));
                    for (int y=p; y<=top; y++) {
                        BlockState state=get(y);
                        if (!state.isAir() && isGrowth(state)) level.setBlock(pos,Blocks.AIR.defaultBlockState(),Canvas.WRITE_FLAGS);
                    }
                }
                int target=p-2-(int)Math.floor(d-half-1);
                int bottom=Math.max(min,target-12), ground=Math.min(floor,target);
                while (ground>=bottom && soft(get(ground))) ground--;
                if (ground>=bottom) for (int y=target; y>ground; y--) set(y,y==target ? Blocks.GRASS_BLOCK.defaultBlockState() : DIRT);
            }
        }
        void support(int from, int floor, int i, double d, double half) {
            if (from<min || !soft(get(from))) return;
            boolean pier = i % PIER_EVERY == 0 && Math.abs(d-(half-0.5D))<=0.85D;
            int bottom=Math.max(min,from-(pier ? 48 : FILL_MAX)), ground=Math.min(floor,from-1);
            while (ground>=bottom && soft(get(ground))) ground--;
            if (ground<bottom) { set(from,PIER); return; }
            boolean deep = from-ground > FILL_MAX;
            for (int y=from; y>ground; y--) set(y,deep ? PIER : y>=from-3 ? DIRT : Blocks.STONE.defaultBlockState());
        }
    }

    private static boolean soft(BlockState s) { return s.isAir() || !s.getFluidState().isEmpty() || isGrowth(s); }
    private static boolean isGrowth(BlockState s) {
        return s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.FLOWERS)
            || s.is(Blocks.VINE) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.SNOW)
            || s.is(Blocks.BAMBOO) || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MUDDY_MANGROVE_ROOTS);
    }
}

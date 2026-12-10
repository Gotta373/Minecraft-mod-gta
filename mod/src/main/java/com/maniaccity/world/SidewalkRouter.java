package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Walking routes of pedestrians on the city grid: along the paved walkway around every lot and across the road only on
 * the zebra crossings (the first crossing block of every segment, see {@link Streets}). A route is a list of waypoints;
 * the pathfinder only has to connect neighbouring waypoints, so it never decides to cut across the asphalt itself.
 */
public final class SidewalkRouter {
    private SidewalkRouter() {}

    private static final int PITCH = CityLayout.PITCH, ROAD = CityLayout.ROAD, GRID = CityLayout.GRID, LOT = CityLayout.LOT;

    /** Is this city-relative coordinate inside a road corridor (of the road running across it)? */
    public static boolean onRoad(int v) {
        return v >= 0 && v < CityInfo.SIZE && Math.floorMod(v, PITCH) < ROAD;
    }

    /** Lot index 0..4 (the nearest lot when v lies on a road). */
    public static int lot(int v) {
        int c = Math.floorDiv(v - ROAD, PITCH);
        int within = v - ROAD - PITCH * c;                       // 0..39, the lot is 0..34, the road 35..39
        if (within >= LOT) c = within <= LOT + ROAD / 2 ? c : c + 1;
        return Math.max(0, Math.min(GRID - 1, c));
    }

    public static boolean inside(CityInfo info, double x, double z) {
        return CityLayout.of(info).containsBlock((int)Math.floor(x) - info.ox(), (int)Math.floor(z) - info.oz());
    }

    private static int lo(int idx) { return ROAD + PITCH * idx; }

    private static int activeCell(CityLayout layout, int x, int z) {
        int c = lot(x), r = lot(z);
        if (layout.hasLot(c,r)) return r * GRID + c;
        int best = -1, distance = Integer.MAX_VALUE;
        for (int j = Math.max(0,r-1); j <= Math.min(GRID-1,r+1); j++)
            for (int i = Math.max(0,c-1); i <= Math.min(GRID-1,c+1); i++) if (layout.hasLot(i,j)) {
                int d = Math.abs(x - (lo(i)+LOT/2)) + Math.abs(z - (lo(j)+LOT/2));
                if (d < distance) { best = j*GRID+i; distance = d; }
            }
        return best;
    }

    /**
     * Waypoints (absolute positions, standing height) from a to b, or an empty list when the straight walk stays inside one
     * lot and needs no road crossing. The last waypoint is b itself.
     */
    public static List<BlockPos> route(CityInfo info, BlockPos a, BlockPos b) {
        List<BlockPos> out = new ArrayList<>();
        int ax = a.getX() - info.ox(), az = a.getZ() - info.oz(), bx = b.getX() - info.ox(), bz = b.getZ() - info.oz();
        boolean startOnRoad = onRoad(ax) || onRoad(az);
        CityLayout layout = CityLayout.of(info);
        int from = activeCell(layout,ax,az), to = activeCell(layout,bx,bz);
        if (from < 0 || to < 0) return out;
        int c = from % GRID, r = from / GRID, c2 = to % GRID, r2 = to / GRID;
        if (c == c2 && r == r2 && !startOnRoad) return out;
        int y = info.gy();
        if (startOnRoad) {                                         // step off the asphalt onto the nearest walkway first
            int sx = Math.max(lo(c), Math.min(lo(c) + LOT - 1, ax)), sz = Math.max(lo(r), Math.min(lo(r) + LOT - 1, az));
            out.add(new BlockPos(info.ox() + sx, y, info.oz() + sz));
        }
        // Search the connected lots, not the bounding rectangle (an L-shaped city's corner is farmland).
        int[] prev = new int[GRID*GRID], queue = new int[GRID*GRID];
        java.util.Arrays.fill(prev,-1);
        prev[from] = from; queue[0] = from;
        for (int head=0, tail=1; head<tail && prev[to]<0;) {
            int cell=queue[head++], x=cell%GRID, z=cell/GRID;
            for (int k=0;k<4;k++) {
                int nx=x+(k==0?1:k==1?-1:0), nz=z+(k==2?1:k==3?-1:0);
                if (!layout.hasLot(nx,nz)) continue;
                int n=nz*GRID+nx;
                if (prev[n]<0) { prev[n]=cell; queue[tail++]=n; }
            }
        }
        if (prev[to]<0) return out;
        int len=0;
        for (int n=to;n!=from;n=prev[n]) queue[len++]=n;
        while (len>0) {
          int n=queue[--len], nc=n%GRID, nr=n/GRID;
          if (nc != c) {
            int dir = nc - c;
            int road = dir > 0 ? PITCH * (c + 1) : PITCH * c;
            int z = lo(r) + 1;
            out.add(new BlockPos(info.ox() + (dir > 0 ? road - 1 : road + ROAD), y, info.oz() + z));
            out.add(new BlockPos(info.ox() + (dir > 0 ? road + ROAD : road - 1), y, info.oz() + z));
            c = nc;
          } else {
            int dir = nr - r;
            int road = dir > 0 ? PITCH * (r + 1) : PITCH * r;
            int x = lo(c) + 1;
            out.add(new BlockPos(info.ox() + x, y, info.oz() + (dir > 0 ? road - 1 : road + ROAD)));
            out.add(new BlockPos(info.ox() + x, y, info.oz() + (dir > 0 ? road + ROAD : road - 1)));
            r = nr;
          }
        }
        out.add(b);
        return out;
    }
}

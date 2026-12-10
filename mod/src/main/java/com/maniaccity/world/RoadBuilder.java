package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.HashMap;
import java.util.Map;

/**
 * An intercity road: three axis-aligned legs from a street of one city to a street of the other, five blocks wide,
 * following the terrain (smoothed), with an embankment over gaps and lamp posts. Built a few cross-sections at a time.
 */
public final class RoadBuilder {
    private RoadBuilder() {}

    private static final int[] STREETS = {0, 40, 80, 120, 160, 200};

    /** Polyline of road centre points in absolute x, z. */
    public static int[][] route(CityInfo a, CityInfo b) {
        int L = CityInfo.SIZE;
        double dx = b.ox() - a.ox(), dz = b.oz() - a.oz();
        boolean ew = Math.abs(dx) >= Math.abs(dz);
        int bestA = 80, bestB = 80, best = Integer.MAX_VALUE;
        for (int s : STREETS) for (int t : STREETS) {
            int diff = ew ? Math.abs((a.oz() + s) - (b.oz() + t)) : Math.abs((a.ox() + s) - (b.ox() + t));
            if (diff < best) { best = diff; bestA = s; bestB = t; }
        }
        if (ew) {
            int za = a.oz() + bestA + 2, zb = b.oz() + bestB + 2;
            int xa = dx > 0 ? a.ox() + L : a.ox() - 1, xb = dx > 0 ? b.ox() - 1 : b.ox() + L;
            int xm = (xa + xb) / 2;
            return new int[][]{{xa, za}, {xm, za}, {xm, zb}, {xb, zb}};
        }
        int xa = a.ox() + bestA + 2, xb = b.ox() + bestB + 2;
        int za = dz > 0 ? a.oz() + L : a.oz() - 1, zb = dz > 0 ? b.oz() - 1 : b.oz() + L;
        int zm = (za + zb) / 2;
        return new int[][]{{xa, za}, {xa, zm}, {xb, zm}, {xb, zb}};
    }

    public static int length(int[][] pts) {
        int n = 0;
        for (int i = 0; i + 1 < pts.length; i++) n += Math.abs(pts[i + 1][0] - pts[i][0]) + Math.abs(pts[i + 1][1] - pts[i][1]);
        return n;
    }

    /** x, z and axis (0 = along x, 1 = along z) of the cross-section with the given index. */
    private static int[] at(int[][] pts, int idx) {
        int left = idx;
        for (int i = 0; i + 1 < pts.length; i++) {
            int lx = pts[i + 1][0] - pts[i][0], lz = pts[i + 1][1] - pts[i][1];
            int len = Math.abs(lx) + Math.abs(lz);
            if (left < len) {
                return new int[]{pts[i][0] + Integer.signum(lx) * left, pts[i][1] + Integer.signum(lz) * left, lx != 0 ? 0 : 1};
            }
            left -= len;
        }
        int[] e = pts[pts.length - 1];
        return new int[]{e[0], e[1], 0};
    }

    private static int surface(ServerLevel level, Map<Long, Integer> cache, int x, int z) {
        long k = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        Integer v = cache.get(k);
        if (v == null) {
            v = Math.max(level.getSeaLevel(), level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
            cache.put(k, v);
        }
        return v;
    }

    private static int levelAt(ServerLevel level, Map<Long, Integer> cache, int[][] pts, int i, int len, CityInfo a, CityInfo b) {
        long sum = 0;
        int n = 0;
        for (int d = -4; d <= 4; d++) {
            int j = Math.max(0, Math.min(len - 1, i + d));
            int[] p = at(pts, j);
            sum += surface(level, cache, p[0], p[1]);
            n++;
        }
        double avg = sum / (double) n;
        double w = Math.min(1.0D, Math.min(i, len - 1 - i) / 24.0D);
        int end = i < len / 2 ? a.gy() : b.gy();
        return (int) Math.round(w * avg + (1.0D - w) * end);
    }

    private static boolean soft(BlockState s) {
        return s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS);
    }

    /** Builds cross-sections [from, to). Returns how many were built. */
    public static int build(ServerLevel level, CityInfo a, CityInfo b, int from, int to) {
        int[][] pts = route(a, b);
        int len = length(pts);
        BoundingBox clip = new BoundingBox(a.ox() - 2000, level.getMinBuildHeight(), a.oz() - 2000,
            a.ox() + 2000, level.getMaxBuildHeight() - 1, a.oz() + 2000);
        Canvas c = new Canvas(level, clip, a);
        c.profile = CityProfile.of(a);
        c.wealthOverride = c.profile.policeState() ? Math.max(1, c.profile.tier) : c.profile.tier;
        Map<Long, Integer> cache = new HashMap<>();
        int built = 0;
        for (int i = from; i < Math.min(to, len); i++) {
            int[] p = at(pts, i);
            int ry = levelAt(level, cache, pts, i, len, a, b) - a.gy();
            for (int w = -2; w <= 2; w++) {
                int rx = p[0] - a.ox() + (p[2] == 1 ? w : 0), rz = p[1] - a.oz() + (p[2] == 0 ? w : 0);
                for (int y = ry - 2; y >= ry - 16; y--) {
                    if (!soft(c.get(rx, y, rz))) break;
                    c.set(rx, y, rz, Blocks.DIRT);
                }
                c.set(rx, ry - 1, rz, Blocks.GRAY_CONCRETE);
                for (int y = ry; y <= ry + 5; y++) {
                    if (!c.get(rx, y, rz).isAir()) c.set(rx, y, rz, Canvas.air());
                }
            }
            if (i % 16 == 8) {
                int lx = p[0] - a.ox() + (p[2] == 1 ? 3 : 0), lz = p[1] - a.oz() + (p[2] == 0 ? 3 : 0);
                c.fill(lx, ry, lz, lx, ry + 2, lz, Blocks.OAK_FENCE);
                c.set(lx, ry + 3, lz, Blocks.LANTERN);
            }
            built++;
        }
        c.flush();
        return built;
    }
}

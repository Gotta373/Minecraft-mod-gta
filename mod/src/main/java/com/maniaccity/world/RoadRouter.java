package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;

/**
 * Right-hand traffic (RHT) road router for the 7-block-wide 2-lane grid & 4-lane central boulevard.
 * Uses active-edge BFS over the 10x10 intersection graph matching {@link Streets} so vehicles NEVER
 * cut through empty carved-out lots or drive off the road on non-square city silhouettes.
 */
public final class RoadRouter {
    private RoadRouter() {}

    private static final int N = CityLayout.GRID + 1; // 10 intersections per axis
    private static final double LANE_OFFSET = 1.8D;
    private static final double[] LANES = new double[N];
    static {
        for (int i = 0; i < N; i++) LANES[i] = CityLayout.PITCH * i + CityLayout.ROAD / 2.0D;
    }

    public static double[] lanes() { return LANES; }

    /** True if the horizontal road segment between intersections (ix, iz) and (ix+1, iz) is paved. */
    public static boolean hasHoriz(CityLayout l, int ix, int iz) {
        if (ix < 0 || ix >= CityLayout.GRID || iz < 0 || iz >= N) return false;
        return l.hasLot(ix, iz - 1) || l.hasLot(ix, iz);
    }

    /** True if the vertical road segment between intersections (ix, iz) and (ix, iz+1) is paved. */
    public static boolean hasVert(CityLayout l, int ix, int iz) {
        if (ix < 0 || ix >= N || iz < 0 || iz >= CityLayout.GRID) return false;
        return l.hasLot(ix - 1, iz) || l.hasLot(ix, iz);
    }

    /** True if intersection (ix, iz) touches at least one active paved road segment. */
    public static boolean activeNode(CityLayout l, int ix, int iz) {
        return hasHoriz(l, ix, iz) || hasHoriz(l, ix - 1, iz) || hasVert(l, ix, iz) || hasVert(l, ix, iz - 1);
    }

    private static int nearestNode(CityLayout l, double x, double z) {
        int bestIx = 5, bestIz = 5;
        double bestD = Double.MAX_VALUE;
        for (int iz = 0; iz < N; iz++) {
            for (int ix = 0; ix < N; ix++) {
                if (!activeNode(l, ix, iz)) continue;
                double d = Math.hypot(x - LANES[ix], z - LANES[iz]);
                if (d < bestD) { bestD = d; bestIx = ix; bestIz = iz; }
            }
        }
        return bestIz * N + bestIx;
    }

    /** Computes right-hand-lane waypoints along active paved roads from a to b (absolute coordinates, y kept from a). */
    public static List<Vec3> route(CityInfo info, Vec3 a, Vec3 b) {
        CityLayout l = CityLayout.of(info);
        double ax = a.x - info.ox(), az = a.z - info.oz(), bx = b.x - info.ox(), bz = b.z - info.oz();
        int start = nearestNode(l, ax, az);
        int goal = nearestNode(l, bx, bz);

        // BFS over active road graph (100 nodes max -> < 0.01 ms)
        int[] parent = new int[N * N];
        Arrays.fill(parent, -1);
        Queue<Integer> q = new ArrayDeque<>();
        parent[start] = start;
        q.add(start);
        while (!q.isEmpty()) {
            int cur = q.poll();
            if (cur == goal) break;
            int ix = cur % N, iz = cur / N;
            // East (+X)
            if (ix + 1 < N && hasHoriz(l, ix, iz) && parent[cur + 1] == -1) { parent[cur + 1] = cur; q.add(cur + 1); }
            // West (-X)
            if (ix - 1 >= 0 && hasHoriz(l, ix - 1, iz) && parent[cur - 1] == -1) { parent[cur - 1] = cur; q.add(cur - 1); }
            // South (+Z)
            if (iz + 1 < N && hasVert(l, ix, iz) && parent[cur + N] == -1) { parent[cur + N] = cur; q.add(cur + N); }
            // North (-Z)
            if (iz - 1 >= 0 && hasVert(l, ix, iz - 1) && parent[cur - N] == -1) { parent[cur - N] = cur; q.add(cur - N); }
        }

        List<double[]> raw = new ArrayList<>();
        if (parent[goal] != -1) {
            List<Integer> nodes = new ArrayList<>();
            for (int c = goal; c != start; c = parent[c]) nodes.add(0, c);
            nodes.add(0, start);
            // Simplify collinear intermediate intersections so legs stay smooth
            for (int i = 0; i < nodes.size(); i++) {
                int id = nodes.get(i);
                int ix = id % N, iz = id / N;
                if (i > 0 && i < nodes.size() - 1) {
                    int px = nodes.get(i - 1) % N, pz = nodes.get(i - 1) / N;
                    int nx = nodes.get(i + 1) % N, nz = nodes.get(i + 1) / N;
                    if ((px == ix && ix == nx) || (pz == iz && iz == nz)) continue;
                }
                raw.add(new double[]{LANES[ix], LANES[iz]});
            }
        } else {
            raw.add(new double[]{LANES[start % N], LANES[start / N]});
        }

        // Apply right-hand traffic (RHT) lane offset to every straight road leg
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < raw.size() - 1; i++) {
            double[] p1 = raw.get(i), p2 = raw.get(i + 1);
            double dx = p2[0] - p1[0], dz = p2[1] - p1[1];
            if (Math.abs(dx) + Math.abs(dz) < 1.0D) continue;
            double ox = 0.0D, oz = 0.0D;
            if (Math.abs(dz) >= Math.abs(dx)) {
                ox = dz > 0 ? -LANE_OFFSET : LANE_OFFSET;
            } else {
                // On the 4-lane boulevard (z near LANES[5]), stay cleanly in the inner/outer 2-block lane
                double off = Math.abs(p1[1] - LANES[5]) < 4.0D ? 2.5D : LANE_OFFSET;
                oz = dx > 0 ? off : -off;
            }
            out.add(new Vec3(info.ox() + p1[0] + ox, a.y, info.oz() + p1[1] + oz));
            out.add(new Vec3(info.ox() + p2[0] + ox, a.y, info.oz() + p2[1] + oz));
        }
        if (out.isEmpty()) {
            double[] last = raw.get(raw.size() - 1);
            out.add(new Vec3(info.ox() + last[0], a.y, info.oz() + last[1]));
        }
        return out;
    }
}

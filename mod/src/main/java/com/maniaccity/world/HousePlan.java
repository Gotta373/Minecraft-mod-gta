package com.maniaccity.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Floor plan of one storey: the outer ring is the exterior wall, the inside is split into rooms by a binary space partition,
 * every split wall gets one doorway. Pure function of size and seed, so every chunk draws the same house.
 */
final class HousePlan {
    static final int WALL = -1, DOOR = -2;

    static final class Room {
        int id, x1, z1, x2, z2;
        Interiors.Kind kind;
        int area() { return (x2 - x1 + 1) * (z2 - z1 + 1); }
        int cx() { return (x1 + x2) / 2; }
        int cz() { return (z1 + z2) / 2; }
    }

    final int w, d;
    final int[][] cell;
    final List<Room> rooms = new ArrayList<>();
    final int frontX;
    private final Random r;
    private final List<int[]> splits = new ArrayList<>();
    private final List<int[]> leaves = new ArrayList<>();
    private final int target;

    HousePlan(int w, int d, long seed) {
        this.w = w;
        this.d = d;
        this.r = new Random(seed);
        this.frontX = w / 2;
        this.cell = new int[w][d];
        for (int[] col : cell) java.util.Arrays.fill(col, WALL);
        this.target = Math.max(16, (int) ((w - 2) * (d - 2) * 0.28D));
        split(1, 1, w - 2, d - 2);
        for (int[] l : leaves) {
            Room rm = new Room();
            rm.id = rooms.size();
            rm.x1 = l[0]; rm.z1 = l[1]; rm.x2 = l[2]; rm.z2 = l[3];
            rooms.add(rm);
            for (int x = rm.x1; x <= rm.x2; x++) for (int z = rm.z1; z <= rm.z2; z++) cell[x][z] = rm.id;
        }
        for (int[] s : splits) carve(s);
        cell[frontX][0] = DOOR;
        assign();
    }

    private void split(int x1, int z1, int x2, int z2) {
        int rw = x2 - x1 + 1, rd = z2 - z1 + 1;
        boolean canV = rw >= 7, canH = rd >= 7;
        if (rw * rd <= target || (!canV && !canH)) { leaves.add(new int[]{x1, z1, x2, z2}); return; }
        boolean vertical = canV && (!canH || rw > rd || (rw == rd && r.nextBoolean()));
        if (vertical) {
            int xs = -1;
            for (int t = 0; t < 10; t++) {
                int cand = x1 + 3 + r.nextInt(rw - 6);
                if (z1 == 1 && Math.abs(cand - frontX) <= 1) continue;      // never wall off the front door
                xs = cand;
                break;
            }
            if (xs < 0) { leaves.add(new int[]{x1, z1, x2, z2}); return; }
            splits.add(new int[]{1, xs, z1, z2});
            split(x1, z1, xs - 1, z2);
            split(xs + 1, z1, x2, z2);
        } else {
            int zs = z1 + 3 + r.nextInt(rd - 6);
            splits.add(new int[]{0, zs, x1, x2});
            split(x1, z1, x2, zs - 1);
            split(x1, zs + 1, x2, z2);
        }
    }

    /** One doorway in a split wall, where both sides are rooms; searched from the middle outwards. */
    private void carve(int[] s) {
        boolean vertical = s[0] == 1;
        int fixed = s[1], from = s[2], to = s[3], mid = (from + to) / 2;
        for (int off = 0; off <= to - from; off++) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                int p = mid + sign * off;
                if (p < from || p > to) continue;
                int ax = vertical ? fixed - 1 : p, az = vertical ? p : fixed - 1;
                int bx = vertical ? fixed + 1 : p, bz = vertical ? p : fixed + 1;
                if (cell[ax][az] >= 0 && cell[bx][bz] >= 0) {
                    cell[vertical ? fixed : p][vertical ? p : fixed] = DOOR;
                    return;
                }
            }
        }
    }

    private void assign() {
        Room front = rooms.get(cell[frontX][1]);
        front.kind = Interiors.Kind.LIVING;
        List<Room> rest = new ArrayList<>(rooms);
        rest.remove(front);
        rest.sort(Comparator.comparingInt(Room::area).reversed());
        if (rest.size() >= 3) {
            rest.remove(rest.size() - 1).kind = Interiors.Kind.BATH;            // the smallest one
        }
        Interiors.Kind[] order = {Interiors.Kind.BEDROOM, Interiors.Kind.KITCHEN, Interiors.Kind.BEDROOM, Interiors.Kind.STUDY,
            Interiors.Kind.BEDROOM, Interiors.Kind.STORAGE};
        for (int i = 0; i < rest.size(); i++) rest.get(i).kind = order[i % order.length];
        if (rest.size() == 1) rest.get(0).kind = Interiors.Kind.BEDROOM;
    }

    Room living() {
        return rooms.get(cell[frontX][1]);
    }

    boolean isRoom(int x, int z) {
        return x >= 0 && z >= 0 && x < w && z < d && cell[x][z] >= 0;
    }
}

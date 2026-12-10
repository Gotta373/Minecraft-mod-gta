package com.maniaccity.phone;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.CityProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cell coverage. The phone works near a tower: the antennas on the roofs of the city's tower blocks and every
 * Cell Tower block a player or a mayor has placed. Signal 0..4 bars falls with the distance; deep underground it is weak.
 * Every tower has a quality: a city's antennas are as good as the city is rich (poor 0: short range and slow internet,
 * middle 1, rich 2: long range, fast), a tower placed by a player is middle, one built by a mayor is modern (2).
 * Where there are no towers (forests, villages, open land) there is no signal at all.
 */
public final class Coverage {
    private Coverage() {}

    /** Distances (blocks) up to which a tower gives 4, 3, 2 and 1 bars. */
    private static final double[] RANGE = {90.0D, 160.0D, 230.0D, 320.0D};

    /** Range factor by tower quality 0 poor, 1 middle, 2 rich. */
    private static final double[] REACH = {0.6D, 1.0D, 1.4D};

    public record Tower(String dim, BlockPos pos, int ground, int quality) {}

    private static final Map<String, List<BlockPos>> CITY_CACHE = new ConcurrentHashMap<>();

    /** Antennas of one city: the top of every residential tower. */
    public static List<BlockPos> cityAntennas(CityInfo info) {
        String key = info.dim() + "|" + info.ox() + "," + info.oz() + "," + info.seed();
        return CITY_CACHE.computeIfAbsent(key, k -> {
            CityLayout l = CityLayout.of(info);
            List<int[]> towers = new ArrayList<>();
            towers.add(l.tower());
            towers.addAll(l.downtownTowers());
            List<BlockPos> out = new ArrayList<>();
            for (int[] t : towers) out.add(l.abs(t[0] + t[2] / 2, antennaY(t[4]), t[1] + t[3] / 2));
            return out;
        });
    }

    /** Height (relative to the ground) of the antenna head of a tower with this many floors. */
    public static int antennaY(int floors) {
        return 4 * floors + 12;
    }

    public static List<Tower> towersFor(ServerPlayer p) {
        List<Tower> out = new ArrayList<>();
        String dim = Levels.dimOf(p.level());
        CityData data = CityData.get(p.server);
        for (CityInfo info : data.cities) {
            if (!info.dim().equals(dim)) continue;
            if (info.center().distanceToSqr(p.position()) > 900.0D * 900.0D) continue;
            int q = CityProfile.of(info).tier;
            for (BlockPos pos : cityAntennas(info)) out.add(new Tower(dim, pos, info.gy(), q));
        }
        for (String k : PlayerData.get(p.server).towers) {
            Tower t = parse(k);
            if (t != null && t.dim().equals(dim)) out.add(t);
        }
        return out;
    }

    /** Key "dim|x,y,z" or "dim|x,y,z#q" (q = quality set by the builder, default middle). */
    @Nullable
    private static Tower parse(String key) {
        try {
            int q = 1;
            int hash = key.indexOf('#');
            if (hash >= 0) {
                q = Math.max(0, Math.min(2, Integer.parseInt(key.substring(hash + 1))));
                key = key.substring(0, hash);
            }
            int bar = key.indexOf('|');
            String[] c = key.substring(bar + 1).split(",");
            BlockPos pos = new BlockPos(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
            return new Tower(key.substring(0, bar), pos, pos.getY(), q);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Registers a tower of the given quality (replaces the plain entry a placed block made). */
    public static void register(PlayerData pd, String dim, BlockPos pos, int quality) {
        String plain = key(dim, pos);
        pd.towers.remove(plain);
        pd.towers.remove(plain + "#0");
        pd.towers.remove(plain + "#1");
        pd.towers.remove(plain + "#2");
        pd.towers.add(quality == 1 ? plain : plain + "#" + quality);
        pd.setDirty();
    }

    /** How many masts built by a mayor (quality 2, placed blocks) stand inside the city. */
    public static int countBuilt(PlayerData pd, CityInfo info) {
        int n = 0;
        for (String k : pd.towers) {
            if (!k.endsWith("#2")) continue;
            Tower t = parse(k);
            if (t == null || !t.dim().equals(info.dim())) continue;
            if (t.pos().getX() >= info.ox() && t.pos().getX() < info.ox() + CityInfo.SIZE
                && t.pos().getZ() >= info.oz() && t.pos().getZ() < info.oz() + CityInfo.SIZE) n++;
        }
        return n;
    }

    /** True if the position (plain key, any quality) is a registered tower. */
    public static boolean isRegistered(PlayerData pd, String dim, BlockPos pos) {
        String plain = key(dim, pos);
        return pd.towers.contains(plain) || pd.towers.contains(plain + "#0") || pd.towers.contains(plain + "#2");
    }

    public static String key(String dim, BlockPos pos) {
        return dim + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    /** Signal bars 0..4 for the player. */
    public static int bars(ServerPlayer p) {
        int best = 0;
        for (Tower t : towersFor(p)) {
            int b = barsFor(p, t);
            if (b > best) best = b;
        }
        return best;
    }

    private static int barsFor(ServerPlayer p, Tower t) {
        double dx = p.getX() - t.pos().getX(), dz = p.getZ() - t.pos().getZ();
        double dist = Math.sqrt(dx * dx + dz * dz) / REACH[t.quality()];
        int bars = 0;
        for (int i = 0; i < RANGE.length; i++) {
            if (dist <= RANGE[i]) { bars = 4 - i; break; }
        }
        if (bars > 0 && p.getY() < t.ground() - 8) bars = Math.max(0, bars - 2);        // basements, tunnels, mines
        return bars;
    }

    /**
     * Internet speed 0 none, 1 slow, 2 normal, 3 fast. Judged by the best tower in reach: a poor city's mast is slow
     * whatever the bars, a rich city's mast is fast close to it.
     */
    public static int speed(ServerPlayer p) {
        int best = 0;
        for (Tower t : towersFor(p)) {
            int bars = barsFor(p, t);
            if (bars <= 0) continue;
            int sp = t.quality() == 0 ? 1 : t.quality() == 1 ? (bars >= 3 ? 2 : 1) : (bars >= 3 ? 3 : 2);
            if (sp > best) best = sp;
        }
        return best;
    }

    /** Chance (0..1) that an online action fails because the connection is poor. */
    public static double dropChance(int speed) {
        return speed <= 1 ? 0.4D : speed == 2 ? 0.08D : 0.0D;
    }

    /** The nearest tower in range of the world (any distance) as {dx, dz, distance}, or null when the player has none around. */
    @Nullable
    public static int[] nearest(ServerPlayer p) {
        Tower best = null;
        double bestD = Double.MAX_VALUE;
        for (Tower t : towersFor(p)) {
            double dx = t.pos().getX() - p.getX(), dz = t.pos().getZ() - p.getZ();
            double d = dx * dx + dz * dz;
            if (d < bestD) { bestD = d; best = t; }
        }
        if (best == null) return null;
        return new int[]{best.pos().getX() - p.getBlockX(), best.pos().getZ() - p.getBlockZ(), (int) Math.sqrt(bestD)};
    }

    /** Compass point (n, ne, e, se, s, sw, w, nw) of an offset; north is -z. */
    public static String dir8(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        if (a < 0) a += 360.0D;
        String[] n = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return n[(int) Math.floor((a + 22.5D) / 45.0D) % 8];
    }
}

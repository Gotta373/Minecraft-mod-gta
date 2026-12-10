package com.maniaccity.world;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityInfo;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.library.Professions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure function of a CityInfo: where every lot, building, cell, door and spawn is. Used by the world generator and
 * by runtime logic (dispatch spawn points, courthouse, prison) so both always agree.
 *
 * Grid: 205 x 205 blocks = 6 roads (5 wide) between 5 x 5 lots (35 each). The inner 3 x 3 lots hold the civic core,
 *   row 1: police | prison | court     row 2: fire | park | hospital     row 3: houses | shops+garage | farm
 * and the 16 lots of the outer ring are districts (suburbs, panel flats, downtown, industry, market square, green, sport).
 * lotX/lotZ take a CORE index (0..2); rawX/rawZ take a grid index (0..4).
 */
public final class CityLayout {
    public static final int ROAD = 7, LOT = 41, PITCH = 48, GRID = 11;

    public enum LotKind { EMPTY, POLICE, PRISON, COURT, FIRE, PARK, HOSPITAL, HOUSES, SHOPS, FARM,
        SUBURB, FLATS, DOWNTOWN, INDUSTRY, PLAZA, GREEN, SPORT, GHETTO, SCHOOL, NURSERY, MALL }

    public enum SpawnKind { CITIZEN, CAR, SHOWROOM_CAR, PIG, DOG }

    /** An entity to spawn when the chunk holding {@code pos} is generated. For citizens, variant = 1 + wealth of the district (0 = unknown). */
    public record Spawn(SpawnKind kind, BlockPos pos, float yaw, String professionId, BlockPos home, boolean maniac, int variant,
                        BlockPos work) {
        public Spawn(SpawnKind kind, BlockPos pos, float yaw, String professionId, BlockPos home, boolean maniac, int variant) {
            this(kind, pos, yaw, professionId, home, maniac, variant, null);
        }
    }

    public record House(int x, int z, int w, int d, int style) {}

    private static final LotKind[][] CORE_GRID = {
        {LotKind.POLICE, LotKind.PRISON, LotKind.COURT},
        {LotKind.FIRE, LotKind.PARK, LotKind.HOSPITAL},
        {LotKind.HOUSES, LotKind.SHOPS, LotKind.FARM}};

    private static final com.google.common.cache.LoadingCache<CityInfo, CityLayout> LAYOUTS =
        com.google.common.cache.CacheBuilder.newBuilder().maximumSize(32)
            .build(com.google.common.cache.CacheLoader.from(CityLayout::new));
    public static void clearCache() { LAYOUTS.invalidateAll(); }

    private final CityInfo info;
    private final LotKind[][] outer;
    private final com.google.common.base.Supplier<List<House>> housing =
        com.google.common.base.Suppliers.memoize(() -> List.copyOf(planHouses()));
    private final com.google.common.base.Supplier<List<int[]>> towers =
        com.google.common.base.Suppliers.memoize(() -> List.copyOf(planTowers()));
    private final com.google.common.base.Supplier<List<Spawn>> residents =
        com.google.common.base.Suppliers.memoize(() -> List.copyOf(planSpawns()));

    private CityLayout(CityInfo info) {
        this.info = info;
        this.outer = assignOuter(info.seed());
        int[] mall = MallSites.siteFor(info, outer);
        if (mall != null) outer[mall[1]][mall[0]] = LotKind.MALL;
    }

    /** The outer ring without the shopping mall: used to choose the mall lot of a city from an older save. */
    static LotKind[][] baseOuter(long seed) { return assignOuter(seed); }

    /**
     * The mall of a new city: a residential, green or industrial lot of the middle or outer ring, never the centre.
     * Returns {col,row} or null. Only reads the plan, so worldgen threads may call it.
     */
    static int[] defaultMallSite(long seed, LotKind[][] grid) {
        List<int[]> sites = mallCandidates(grid);
        if (sites.isEmpty()) return null;
        return sites.get(new Random(seed ^ 0x4D414C4C5349L).nextInt(sites.size()));
    }

    /** Lots that may hold the mall, in a fixed order. */
    static List<int[]> mallCandidates(LotKind[][] grid) {
        List<int[]> sites = new ArrayList<>();
        for (double min : new double[]{2.9D, 2.2D}) {
            for (int row = 0; row < GRID; row++) for (int col = 0; col < GRID; col++) {
                if (col >= 4 && col <= 6 && row >= 4 && row <= 6) continue;
                LotKind k = grid[row][col];
                if (k != LotKind.SUBURB && k != LotKind.FLATS && k != LotKind.GREEN && k != LotKind.INDUSTRY
                    && k != LotKind.SPORT && k != LotKind.GHETTO) continue;
                double d = Math.hypot(col - 5, row - 5);
                if (d >= min && d <= 4.7D) sites.add(new int[]{col, row});
            }
            if (!sites.isEmpty()) break;
        }
        return sites;
    }

    /** Lot corner {x,z} (city-relative) of the shopping mall, or null when this city has none. */
    @javax.annotation.Nullable
    public int[] mallLot() {
        List<int[]> lots = lotsOf(LotKind.MALL);
        if (lots.isEmpty()) return null;
        return new int[]{rawX(lots.get(0)[0]), rawZ(lots.get(0)[1])};
    }

    public static CityLayout of(CityInfo info) {
        return LAYOUTS.getUnchecked(info);
    }

    public CityInfo info() { return info; }

    /** True if this cell belongs to this city's non-square silhouette. */
    public boolean hasLot(int col, int row) {
        if (col < 0 || row < 0 || col >= GRID || row >= GRID) return false;
        return lot(col, row) != LotKind.EMPTY;
    }

    /** Relative block coordinates. The last seven blocks around an active lot are also paved city streets. */
    public boolean containsBlock(int x, int z) {
        if (x < 0 || z < 0 || x >= CityInfo.SIZE || z >= CityInfo.SIZE) return false;
        int col = x / PITCH, row = z / PITCH;
        boolean vertical = x % PITCH < ROAD, horizontal = z % PITCH < ROAD;
        return hasLot(col, row) || (vertical && hasLot(col - 1, row)) || (horizontal && hasLot(col, row - 1))
            || (vertical && horizontal && hasLot(col - 1, row - 1));
    }

    /** True if the given lot cell is part of the organic non-square city shape (4 distinct city silhouettes). */
    public static boolean inShape(long seed, int col, int row) {
        if (col < 0 || row < 0 || col >= GRID || row >= GRID) return false;
        int shape = (int) Math.floorMod(seed >>> 9, 4L);
        return switch (shape) {
            case 0 -> // Massive Twin Offset Squares (535x535 metropolis with grand NE & SW cutouts)
                (col <= 6 && row <= 6) || (col >= 4 && row >= 4);
            case 1 -> // Massive Bold L-Shape (vertical 5x11 wing + horizontal 9x5 wing)
                (col >= 2 && col <= 6) || (col >= 2 && row >= 4 && row <= 8);
            case 2 -> // Massive Elongated Boulevard Metropolis (11x7 rectangle: 535x343 blocks!)
                row >= 2 && row <= 8;
            default -> // Massive Twin Districts + Central Core Bridge (dumbbell metropolis)
                (col <= 4 && row >= 1 && row <= 9) || (col >= 6 && row >= 1 && row <= 9) || (col == 5 && row >= 4 && row <= 6);
        };
    }

    /** What stands on the lot at grid column/row 0..8. */
    public LotKind lot(int col, int row) {
        if (col < 0 || row < 0 || col >= GRID || row >= GRID) return LotKind.EMPTY;
        if (col >= 4 && col <= 6 && row >= 4 && row <= 6) return CORE_GRID[row - 4][col - 4];
        return outer[row][col];
    }

    private static LotKind[][] assignOuter(long seed) {
        Random r = new Random(seed ^ 0x4C4F5453L);
        CityProfile prof = CityProfile.of(new CityInfo("", 0, 0, 64, seed));
        LotKind[][] g = new LotKind[GRID][GRID];
        for (int row = 0; row < GRID; row++) {
            for (int col = 0; col < GRID; col++) {
                if (col >= 4 && col <= 6 && row >= 4 && row <= 6) continue;
                if (!inShape(seed, col, row)) { g[row][col] = LotKind.EMPTY; continue; }
                double d = Math.hypot(col - 5, row - 5);
                int w = prof.lotWealth(col, row);
                if (prof.lawless()) {
                    int roll = r.nextInt(100);
                    g[row][col] = roll < 65 ? LotKind.GHETTO : roll < 82 ? LotKind.INDUSTRY : LotKind.FLATS;
                } else if ((Math.floorMod(seed >>> 15, 7L) == 0 && d <= 3.1D) || d <= 2.1D) {
                    // Inner downtown ring: high-rise skyscrapers, bustling plazas & shops
                    int roll = r.nextInt(100);
                    g[row][col] = roll < 72 ? LotKind.DOWNTOWN : roll < 88 ? LotKind.PLAZA : LotKind.FLATS;
                } else if (d <= 3.35D) {
                    // Calm residential midtown: houses, parks, sports, apartments
                    int roll = r.nextInt(100);
                    g[row][col] = roll < 42 ? LotKind.SUBURB : roll < 64 ? LotKind.FLATS : roll < 80 ? LotKind.GREEN : roll < 92 ? LotKind.SPORT : LotKind.PLAZA;
                } else if (w == 0 && !prof.policeState()) {
                    // Outer poor & ghetto fringe: dilapidated ghetto barracks, slums & gritty industry
                    int roll = r.nextInt(100);
                    g[row][col] = d > 3.75D
                        ? (roll < 72 ? LotKind.GHETTO : roll < 88 ? LotKind.INDUSTRY : LotKind.FLATS)
                        : (roll < 40 ? LotKind.GHETTO : roll < 68 ? LotKind.SUBURB : roll < 86 ? LotKind.FLATS : LotKind.INDUSTRY);
                } else {
                    int roll = r.nextInt(100);
                    g[row][col] = roll < 45 ? LotKind.SUBURB : roll < 70 ? LotKind.FLATS : roll < 85 ? LotKind.INDUSTRY : LotKind.GREEN;
                }
            }
        }
        Random services = new Random(seed ^ 0x45445543415445L);
        if (!prof.lawless()) {
            if (services.nextInt(100) < 55 + 17 * prof.tier) campusSite(g, services, LotKind.SCHOOL);
            if (services.nextInt(100) < 35 + 21 * prof.tier) campusSite(g, services, LotKind.NURSERY);
        }
        return g;
    }

    private static void campusSite(LotKind[][] grid, Random r, LotKind kind) {
        List<int[]> sites = new ArrayList<>();
        for (int row = 1; row < GRID - 1; row++) for (int col = 1; col < GRID - 1; col++) {
            LotKind k = grid[row][col];
            if (k == LotKind.SUBURB || k == LotKind.GREEN || k == LotKind.FLATS || k == LotKind.SPORT)
                sites.add(new int[]{col, row});
        }
        if (!sites.isEmpty()) {
            int[] p = sites.get(r.nextInt(sites.size()));
            grid[p[1]][p[0]] = kind;
        }
    }

    /** Grid positions {col,row} of all lots of a kind. */
    public List<int[]> lotsOf(LotKind kind) {
        List<int[]> out = new ArrayList<>();
        for (int row = 0; row < GRID; row++) for (int col = 0; col < GRID; col++) if (lot(col, row) == kind) out.add(new int[]{col, row});
        return out;
    }

    public static int rawX(int col) { return ROAD + PITCH * col + 3; }
    public static int rawZ(int row) { return ROAD + PITCH * row + 3; }
    public static int lotX(int col) { return ROAD + PITCH * (col + 4) + 3; }
    public static int lotZ(int row) { return ROAD + PITCH * (row + 4) + 3; }

    public BlockPos abs(int rx, int ry, int rz) {
        return new BlockPos(info.ox() + rx, info.gy() + ry, info.oz() + rz);
    }

    // ---- fixed points ----

    /** Where emergency units appear: on the road in front of their station. */
    public BlockPos serviceSpot(DispatchType type) {
        return switch (type) {
            case POLICE -> abs(lotX(0) + 15, 0, PITCH * 4 + 3);
            case FIRE -> abs(PITCH * 4 + 3, 0, lotZ(1) + 15);
            case MEDIC -> abs(PITCH * 7 + 3, 0, lotZ(1) + 15);
        };
    }

    public AABB prisonRegion() {
        int x = info.ox() + lotX(1), z = info.oz() + lotZ(0);
        return new AABB(x, info.gy() - 12, z, x + LOT, info.gy() + 40, z + LOT);
    }

    public BlockPos cellSpawn(int k) {
        return abs(lotX(1) + 8 + 7 * Math.floorMod(k, 3), 0, lotZ(0) + 28);
    }

    public BlockPos prisonExit() {
        return abs(lotX(1) + 17, 0, lotZ(0) - 2);
    }

    public BlockPos courtDock() {
        return abs(lotX(2) + 17, 0, lotZ(0) + 24);
    }

    public BlockPos courtExit() {
        return abs(lotX(2) + 17, 0, lotZ(0) - 2);
    }

    // ---- residential ----

    /** Slot geometry inside a 35 x 35 lot: abandoned houses and panel blocks are 14 wide, every other house 12. */
    private static House slot(int lx, int lz, int i, int style) {
        boolean big = style == Homes.ABANDONED || style == Homes.PANEL;
        int[][] b = {{2, 2}, {19, 2}, {2, 19}, {19, 19}};
        int[][] sm = {{3, 4}, {20, 4}, {3, 20}, {20, 20}};
        int[] o = big ? b[i] : sm[i];
        int size = big ? 14 : 12;
        return new House(lx + o[0], lz + o[1], size, size, style);
    }

    private static int suburbStyle(CityProfile prof, int wealth, Random r) {
        if (wealth == 0) {
            int x = r.nextInt(10);
            return x < 6 ? Homes.SHACK : x < 8 ? Homes.OAK : Homes.ABANDONED;
        }
        if (prof.german()) return r.nextInt(10) < 8 ? Homes.GERMAN : r.nextBoolean() ? Homes.PLASTER : Homes.BRICK;
        return switch (prof.era) {
            case MEDIEVAL -> r.nextBoolean() ? Homes.OAK : Homes.GERMAN;
            case EARLY_1900 -> new int[]{Homes.BRICK, Homes.PLASTER, Homes.OAK, Homes.BRICK}[r.nextInt(4)];
            default -> wealth >= 2 ? new int[]{Homes.MODERN, Homes.PLASTER, Homes.MODERN, Homes.BRICK}[r.nextInt(4)]
                : new int[]{Homes.OAK, Homes.PLASTER, Homes.BRICK, Homes.MODERN}[r.nextInt(4)];
        };
    }

    /** All residential buildings of the city: the old house lot, the suburbs and the panel-block districts. */
    public List<House> houses() { return housing.get(); }
    private List<House> planHouses() {
        List<House> list = new ArrayList<>();
        CityProfile prof = CityProfile.of(info);
        for (int row = 0; row < GRID; row++) {
            for (int col = 0; col < GRID; col++) {
                LotKind k = lot(col, row);
                int lx = rawX(col), lz = rawZ(row);
                Random r = new Random(info.seed() ^ (0x48554553L + col * 31L + row * 977L));
                int wealth = prof.lotWealth(col, row);
                switch (k) {
                    case HOUSES -> {
                        int a = prof.german() ? Homes.GERMAN : r.nextInt(4), c = prof.german() ? Homes.GERMAN : r.nextInt(4);
                        int[] styles = {a, Homes.ABANDONED, c, Homes.PANEL};   // the old lot keeps its abandoned house and its panel block
                        for (int i = 0; i < 4; i++) list.add(slot(lx, lz, i, styles[i]));
                    }
                    case SUBURB -> {
                        for (int i = 0; i < 4; i++) list.add(slot(lx, lz, i, suburbStyle(prof, wealth, r)));
                    }
                    case FLATS -> {
                        list.add(slot(lx, lz, 0, Homes.PANEL));
                        list.add(slot(lx, lz, 1, Homes.PANEL));
                    }
                    default -> { }
                }
            }
        }
        return list;
    }

    /** Extra residential towers of the downtown lots: x, z, width, depth, storeys. */
    public List<int[]> downtownTowers() { return towers.get(); }
    /** Match a glass tower apartment by its entrance column and floor (including reserved floors). */
    public int skyscraperFloorAt(BlockPos pos, int yOffset) {
        int[] tower = skyscraperTowerAt(pos, yOffset);
        return tower == null ? -1 : (pos.getY() - info.gy() - yOffset) / 4;
    }

    public int[] skyscraperTowerAt(BlockPos pos, int yOffset) {
        int y = pos.getY() - info.gy() - yOffset;
        if (y < 4 || y % 4 != 0) return null;
        int floor = y / 4;
        int x = pos.getX() - info.ox(), z = pos.getZ() - info.oz();
        for (int[] tower : downtownTowers()) {
            if (Skyscrapers.isSkyscraper(tower) && floor < tower[4]
                && x == tower[0] + Skyscrapers.FLAT_DOOR_X && z == tower[1] + Skyscrapers.FLAT_DOOR_Z) return tower;
        }
        return null;
    }

    private List<int[]> planTowers() {
        List<int[]> out = new ArrayList<>();
        Random sky = CityProfile.of(info).skyline ? new Random(info.seed() ^ 0x534B5953435241L) : null;
        List<Integer> order = new ArrayList<>();
        for (int s = 0; s < Skyscrapers.STYLES; s++) order.add(s);
        if (sky != null) java.util.Collections.shuffle(order, sky);
        int styleIdx = 0;
        for (int[] g : lotsOf(LotKind.DOWNTOWN)) {
            int lx = rawX(g[0]), lz = rawZ(g[1]);
            Random r = new Random(info.seed() ^ (0x544F574CL + g[0] * 17L + g[1] * 131L));
            boolean rareMega = Math.floorMod(info.seed() >>> 15, 7L) == 0;
            boolean rareTower = rareMega || r.nextInt(8) == 0;
            int f1 = rareTower ? (14 + r.nextInt(9)) : (5 + r.nextInt(4));
            int f2 = rareMega ? (11 + r.nextInt(7)) : (4 + r.nextInt(3));
            if (sky != null) {
                // skyline city: the big tower is always a glass skyscraper, the small one most of the time.
                // Styles go round a shuffled list, so neighbouring towers never share a facade.
                int s1 = order.get(styleIdx++ % order.size()), v1 = sky.nextInt(Skyscrapers.VARIANTS);
                out.add(new int[]{lx + 2, lz + 3, 18, 12, 14 + sky.nextInt(9), 1 + s1, v1});
                if (sky.nextInt(100) < 65) {
                    int s2 = order.get(styleIdx++ % order.size()), v2 = sky.nextInt(Skyscrapers.VARIANTS);
                    out.add(new int[]{lx + 22, lz + 3, 12, 12, 9 + sky.nextInt(7), 1 + s2, v2});
                } else out.add(new int[]{lx + 22, lz + 3, 12, 12, f2});
                continue;
            }
            out.add(new int[]{lx + 2, lz + 3, 18, 12, f1});
            out.add(new int[]{lx + 22, lz + 3, 12, 12, f2});
        }
        return out;
    }

    /** Shops in a downtown lot, three in a row: x, z, width, depth. */
    public static int[][] downtownShops(int lx, int lz) {
        return new int[][]{{lx + 1, lz + 22, 10, 10}, {lx + 12, lz + 22, 10, 10}, {lx + 23, lz + 22, 10, 10}};
    }

    /** Shop footprints: [0] = Food Shop, [1] = Central Gun Shop (x, z, w, d). */
    public int[][] shops() {
        int lx = lotX(1), lz = lotZ(2);
        return new int[][]{{lx + 1, lz + 1, 10, 12}, {lx + 12, lz + 1, 10, 12}};
    }

    /** The casino sits east of the Gun Shop: x, z, w, d. */
    public int[] casino() {
        return new int[]{lotX(1) + 23, lotZ(2) + 1, 11, 12};
    }

    public BlockPos casinoDeed() {
        int[] c = casino();
        return abs(c[0] + 2, 0, c[1] + 2);
    }

    public int[] casinoTable(int k) {
        int[] c = casino();
        return new int[]{c[0] + 3 + (k % 2) * 5, c[1] + 4 + (k / 2) * 4};
    }

    /** Night club in the south-west corner of the park: x, z, w, d. */
    public int[] club() {
        return new int[]{lotX(1) + 2, lotZ(1) + 20, 13, 13};
    }

    public BlockPos clubCenter() {
        int[] c = club();
        return abs(c[0] + 6, 0, c[1] + 6);
    }

    /** Car lift of the garage and where the mechanic stands. */
    public BlockPos garageBay() {
        int[] g = garage();
        return abs(g[0] + 30, 0, g[1] + 8);
    }

    /** Fuel café between the two petrol islands: x, z, w, d. */
    public int[] kiosk() {
        int[] g = garage();
        return new int[]{g[0] + 9, g[1] + 13, 16, 5};
    }

    public int[] farmPen() {
        return new int[]{lotX(2) + 2, lotZ(2) + 2, 11, 12};
    }

    /** Residential tower next to the farm: x, z, width, depth, storeys. */
    public int[] tower() {
        return new int[]{lotX(2) + 16, lotZ(2) + 2, 18, 12, 10};
    }

    /** Office block: x, z, width, depth. Two floors, front door on the north side. */
    public int[] office() {
        return new int[]{lotX(2) + 3, lotZ(2) + 19, 29, 15};
    }

    /** k-th of four parking spots in the office car park. */
    public BlockPos officeParkingSpot(int k) {
        return abs(lotX(2) + 22 + 3 * (k & 3), 0, lotZ(2) + 16);
    }

    /** Where a farmer stands to work: just outside the pen gate. */
    public BlockPos farmWorkSpot() {
        int[] f = farmPen();
        return abs(f[0] + f[2] / 2, 0, f[1] + f[3] + 1);
    }

    /** Desks on the office ground floor (the worker stands one block south of the desk). */
    public List<BlockPos> officeDesks() {
        int[] o = office();
        List<BlockPos> list = new ArrayList<>();
        for (int row = 0; row < 2; row++)
            for (int i = 0; i < 4; i++) list.add(abs(o[0] + 8 + i * 5, 0, o[1] + 6 + row * 4));
        return list;
    }

    /** Position of the sign post in front of a house. */
    public BlockPos propertySign(House h) {
        return abs(h.x() + h.w() / 2 + 2, 0, h.z() - 1);
    }

    public int[] garage() {
        return new int[]{lotX(1) + 1, lotZ(2) + 16, 33, 18};
    }

    // ---- who lives here ----

    public List<Spawn> spawns() { return residents.get(); }
    private List<Spawn> planSpawns() {
        Random r = new Random(info.seed() ^ 0x5350574EL);
        List<Spawn> out = new ArrayList<>();
        BlockPos none = null;

        CityProfile prof = CityProfile.of(info);
        // services (none of the law/government services exist in lawless anarchy cities!)
        if (!prof.lawless()) {
            int pl = lotX(0), pz = lotZ(0);
            for (int i = 0; i < 3; i++) citizen(out, Professions.POLICE.id().toString(), pl + 9 + i * 4, 0, pz + 6);
            citizen(out, Professions.DETECTIVE.id().toString(), pl + 24, 0, pz + 16);
            if (r.nextFloat() < 0.7f) out.add(new Spawn(SpawnKind.DOG, abs(pl + 17, 0, pz + 20), 0, "", none, false, 0));
            out.add(new Spawn(SpawnKind.CAR, abs(pl + 7, 0, pz + 3), 90, "", none, false, com.maniaccity.car.Cars.service("police").index()));
            out.add(new Spawn(SpawnKind.CAR, abs(pl + 13, 0, pz + 3), 90, "", none, false, com.maniaccity.car.Cars.service("police").index()));

            int rl = lotX(1), rz = lotZ(0);
            citizen(out, Professions.GUARD.id().toString(), rl + 15, 0, rz + 22);
            citizen(out, Professions.GUARD.id().toString(), rl + 20, 0, rz + 22);
            citizen(out, Professions.GUARD.id().toString(), rl + 17, 0, rz + 12);
        }
        int fl = lotX(0), fz = lotZ(1);
        if (prof.hasFire()) {
            for (int i = 0; i < 3; i++) citizen(out, Professions.FIREFIGHTER.id().toString(), fl + 10, 0, fz + 9 + i * 7);
            out.add(new Spawn(SpawnKind.CAR, abs(fl + 2, 0, fz + 8), 0, "", none, false, com.maniaccity.car.Cars.service("fire_truck").index()));
            out.add(new Spawn(SpawnKind.CAR, abs(fl + 2, 0, fz + 22), 0, "", none, false, com.maniaccity.car.Cars.service("fire_truck").index()));
        }

        int hl = lotX(2), hz = lotZ(1);
        if (prof.hasHospital()) {
            for (int i = 0; i < 2; i++) citizen(out, Professions.MEDIC.id().toString(), hl + 14, 0, hz + 12 + i * 8);
            out.add(new Spawn(SpawnKind.CAR, abs(hl + 31, 0, hz + 8), 0, "", none, false, com.maniaccity.car.Cars.service("ambulance").index()));
            out.add(new Spawn(SpawnKind.CAR, abs(hl + 31, 0, hz + 24), 0, "", none, false, com.maniaccity.car.Cars.service("ambulance").index()));
        }
        // poor districts: homeless people and bandits; a police state has none of them but patrols everywhere
        for (int row = 0; row < GRID; row++) {
            for (int col = 0; col < GRID; col++) {
                LotKind lk = lot(col, row);
                if (lk == LotKind.EMPTY) continue;
                int lx0 = rawX(col), lz0 = rawZ(row);
                if (prof.policeState()) {
                    if ((row + col) % 2 == 0) citizen(out, Professions.GUARD.id().toString(), lx0 + 3, 0, lz0 + 3);
                    if ((row + col) % 3 == 0) citizen(out, Professions.SOLDIER.id().toString(), lx0 + 31, 0, lz0 + 31);
                } else if (lk == LotKind.GHETTO) {
                    // Ghetto district: homeless + full 3-member street gang crew patrolling the barracks yard
                    citizen(out, Professions.BUM.id().toString(), lx0 + 6 + r.nextInt(18), 0, lz0 + 18 + r.nextInt(2));
                    for (int g = 0; g < 3; g++) {
                        citizen(out, Professions.BANDIT.id().toString(), lx0 + 10 + g * 4, 0, lz0 + 16 + (g & 1));
                    }
                } else if (prof.lotWealth(col, row) == 0) {
                    citizen(out, Professions.BUM.id().toString(), lx0 + 8 + r.nextInt(18), 0, lz0 + 4 + r.nextInt(4));
                    if ((row + col) % 3 == 0) citizen(out, Professions.BANDIT.id().toString(), lx0 + 12 + r.nextInt(10), 0, lz0 + 30);
                }
            }
        }

        if (!prof.lawless()) {
            int cl = lotX(2), cz = lotZ(0);
            citizen(out, Professions.JUDGE.id().toString(), cl + 17, 0, cz + 28);
            citizen(out, Professions.PROSECUTOR.id().toString(), cl + 12, 0, cz + 22);
            citizen(out, Professions.LAWYER.id().toString(), cl + 22, 0, cz + 22);
            citizen(out, Professions.GUARD.id().toString(), cl + 17, 0, cz + 11);
        }

        // residents: some drive to the office, farmers and butchers work at the pen, others have no job
        String[] civil = {Professions.CIVILIAN.id().toString(), Professions.OFFICE_WORKER.id().toString(),
            Professions.OFFICE_WORKER.id().toString(), Professions.OFFICE_WORKER.id().toString(),
            Professions.FARMER.id().toString(), Professions.BUTCHER.id().toString()};
        List<BlockPos> desks = officeDesks();
        int deskIdx = 0;
        List<Integer> residents = new ArrayList<>();
        List<House> housing = houses();
        for (House h : housing) {
            if (h.style() == Homes.ABANDONED) continue;                 // abandoned: nobody lives here
            boolean panel = h.style() == Homes.PANEL;
            int n = panel ? 3 + r.nextInt(3) : h.style() == Homes.SHACK ? 1 + r.nextInt(2) : 1 + r.nextInt(3);
            for (int i = 0; i < n; i++) {
                BlockPos home = panel ? flatSpot(h, i % 5) : Homes.homeSpot(this, h);
                BlockPos at = panel ? home : Homes.entrance(this, h, i);
                String prf = civil[r.nextInt(civil.length)];
                BlockPos work = null;
                if (prf.equals(Professions.OFFICE_WORKER.id().toString())) {
                    work = desks.get(deskIdx++ % desks.size()).south();
                } else if (prf.equals(Professions.FARMER.id().toString()) || prf.equals(Professions.BUTCHER.id().toString())) {
                    work = farmWorkSpot();
                }
                residents.add(out.size());
                int homeWealth = prof.lotWealth(Math.floorDiv(h.x(), PITCH), Math.floorDiv(h.z(), PITCH));
                out.add(new Spawn(SpawnKind.CITIZEN, at, r.nextInt(360), prf, home, false, 1 + homeWealth, work));
            }
        }
        List<int[]> towers = new ArrayList<>();
        towers.add(tower());
        towers.addAll(downtownTowers());
        for (int[] tw : towers) {
            if (Skyscrapers.isSkyscraper(tw)) {
                // glass skyscraper: the ground floor is the lobby, a resident on every third storey from the first,
                // standing in the corridor of his flat (x1+3 is never furnished)
                for (int i = 1; i < tw[4]; i++) {
                    if (!Skyscrapers.residentFloor(i)) continue;
                    BlockPos flat = abs(tw[0] + 3, 4 * i, tw[1] + 6);
                    String prf = (i % 2 == 1) ? Professions.OFFICE_WORKER.id().toString() : getRandomCivilianProfession(r);
                    BlockPos work = prf.equals(Professions.OFFICE_WORKER.id().toString()) ? desks.get(deskIdx++ % desks.size()).south() : null;
                    out.add(new Spawn(SpawnKind.CITIZEN, flat, r.nextInt(360), prf, flat, false, 3, work));
                }
                continue;
            }
            int step = tw[4] > 10 ? 1 : 2;
            for (int i = 0; i < tw[4]; i += step) {                        // a resident on every storey (every other in the new towers)
                BlockPos towerHome = abs(tw[0] + 5, 4 * i, tw[1] + 5);
                String prf = (i % 3 == 1) ? Professions.OFFICE_WORKER.id().toString() : getRandomCivilianProfession(r);
                BlockPos work = prf.equals(Professions.OFFICE_WORKER.id().toString()) ? desks.get(deskIdx++ % desks.size()).south() : null;
                out.add(new Spawn(SpawnKind.CITIZEN, towerHome, r.nextInt(360), prf, towerHome, false, 3, work));
            }
        }
        int[] off = office();
        BlockPos desk = abs(off[0] + 14, 0, off[1] + 3);
        out.add(new Spawn(SpawnKind.CITIZEN, desk, 0, Professions.OFFICE_WORKER.id().toString(), desk, false, 0, desk));
        int[][] shops = shops();
        citizen(out, Professions.FOOD_SELLER.id().toString(), shops[0][0] + 5, 0, shops[0][1] + 4);
        if (shops.length > 1) {
            citizen(out, Professions.GUN_DEALER.id().toString(), shops[1][0] + 5, 0, shops[1][1] + 6);
        }
        int[] kiosk = kiosk();
        citizen(out, Professions.CLOTHES_SELLER.id().toString(), kiosk[0] + 12, 0, kiosk[1] + 2);
        citizen(out, Professions.SHOPKEEPER.id().toString(), kiosk[0] + 13, 0, kiosk[1] + 2);
        BlockPos bay = garageBay();
        out.add(new Spawn(SpawnKind.CITIZEN, bay.south(2), 0, Professions.MECHANIC.id().toString(), bay.south(2), false, 0));
        int[] club = club();
        citizen(out, Professions.BARTENDER.id().toString(), club[0] + 6, 0, club[1] + 11);
        citizen(out, Professions.JOURNALIST.id().toString(), lotX(1) + 8, 0, lotZ(1) + 14);
        int[] cas = casino();
        citizen(out, Professions.CROUPIER.id().toString(), cas[0] + 6, 0, cas[1] + 8);
        citizen(out, Professions.CROUPIER.id().toString(), cas[0] + 8, 0, cas[1] + 8);
        int[] gar = garage();
        citizen(out, Professions.CAR_DEALER.id().toString(), gar[0] + 16, 0, gar[1] + 3);
        int kx = lotX(1), kz = lotZ(1);
        int bloggers = 1 + (r.nextFloat() < 0.5f ? 1 : 0);
        for (int i = 0; i < bloggers; i++) {
            BlockPos bp = abs(kx + 10 + i * 6, 0, kz + 12);
            out.add(new Spawn(SpawnKind.CITIZEN, bp, r.nextInt(360), Professions.BLOGGER.id().toString(), bp, false, 0));
        }
        int[] farm = farmPen();
        for (int i = 0; i < 6; i++) {
            out.add(new Spawn(SpawnKind.PIG, abs(farm[0] + 3 + r.nextInt(farm[2] - 6), 0, farm[1] + 3 + r.nextInt(farm[3] - 6)),
                r.nextInt(360), "", none, false, 0));
        }
        int[] g = garage();
        // the dealer's lot: four different cars of the classes this city's dealer sells
        java.util.List<com.maniaccity.car.CarDef> forSale = new ArrayList<>(com.maniaccity.car.Cars.sellable().subList(0, com.maniaccity.car.Cars.dealerCount(prof.tier)));
        java.util.Collections.shuffle(forSale, new Random(info.seed() ^ 0x4C4F54L));
        for (int i = 0; i < 4; i++) {
            r.nextInt(5); // keeps the random sequence of the rest of the town as it was
            out.add(new Spawn(SpawnKind.SHOWROOM_CAR, abs(g[0] + 4 + i * 7, 0, g[1] + 6), 0, "", none, false, forSale.get(i % forSale.size()).index()));
        }

        // the outer districts
        String[] sellers = {Professions.FOOD_SELLER.id().toString(), Professions.CLOTHES_SELLER.id().toString(),
            Professions.SHOPKEEPER.id().toString()};
        for (int row = 0; row < GRID; row++) {
            for (int col = 0; col < GRID; col++) {
                int lx0 = rawX(col), lz0 = rawZ(row);
                switch (lot(col, row)) {
                    case DOWNTOWN -> {
                        int[][] ds = downtownShops(lx0, lz0);
                        for (int i = 0; i < 3; i++) citizen(out, sellers[(i + col + row) % 3], ds[i][0] + 7, 0, ds[i][1] + 2);
                    }
                    case PLAZA -> {
                        for (int i = 0; i < Districts.STALLS.length; i += 1) {
                            if (i < 3) citizen(out, sellers[i], lx0 + Districts.STALLS[i][0] + 1, 0, lz0 + Districts.STALLS[i][1] + 1);
                        }
                        BlockPos bp = abs(lx0 + 12, 0, lz0 + 27);
                        out.add(new Spawn(SpawnKind.CITIZEN, bp, r.nextInt(360), Professions.BLOGGER.id().toString(), bp, false, 0));
                        for (int i = 0; i < 3; i++) citizen(out, getRandomCivilianProfession(r), lx0 + 10 + i * 7, 0, lz0 + 31);
                    }
                    case INDUSTRY -> {
                        citizen(out, Professions.WORKER.id().toString(), lx0 + 28, 0, lz0 + 10);
                        citizen(out, Professions.WORKER.id().toString(), lx0 + 28, 0, lz0 + 20);
                    }
                    case GREEN, SPORT -> {
                        citizen(out, getRandomCivilianProfession(r), lx0 + 10, 0, lz0 + 12);
                        citizen(out, getRandomCivilianProfession(r), lx0 + 24, 0, lz0 + 24);
                        if (r.nextBoolean()) out.add(new Spawn(SpawnKind.DOG, abs(lx0 + 11, 0, lz0 + 13), 0, "", none, false, 0));
                    }
                    default -> { }
                }
            }
        }

        children(out, housing);
        // a hidden killer among the residents?
        if (r.nextFloat() < Tuning.MANIAC_CITY_CHANCE && !residents.isEmpty()) {
            int idx = residents.get(r.nextInt(residents.size()));
            Spawn s = out.get(idx);
            out.set(idx, new Spawn(s.kind(), s.pos(), s.yaw(), s.professionId(), s.home(), true, 0, s.work()));
        }
        return out;
    }

    /** Free floor of the flat on a storey of a panel block (between the kitchen and the sleeping end). */
    public BlockPos flatSpot(House h, int floor) {
        if (floor==0 && Canteens.selected(h)) return abs(h.x()+3,4,h.z()+6);
        return abs(h.x() + 6, 4 * floor, h.z() + 6);
    }

    private void children(List<Spawn> out, List<House> housing) {
        Random r = new Random(info.seed() ^ 0x594F555448L);
        List<House> homes = new ArrayList<>(housing);
        homes.removeIf(h -> h.style() == Homes.ABANDONED);
        if (homes.isEmpty()) return;
        for (LotKind kind : List.of(LotKind.SCHOOL, LotKind.NURSERY)) {
            boolean nursery = kind == LotKind.NURSERY;
            var role = nursery ? Professions.PRESCHOOLER : Professions.PUPIL;
            List<int[]> campus = lotsOf(kind);
            if (!campus.isEmpty()) {
                int[] lot = campus.get(0);
                int x = rawX(lot[0]), z = rawZ(lot[1]);
                homes.sort(java.util.Comparator.comparingDouble(h -> Math.hypot(h.x() - x - 17, h.z() - z - 13)));
                citizen(out, Professions.EDUCATOR.id().toString(), x + 17, 0, z + 9);
                int[] seats = {9, 13, 23, 25};
                for (int i = 0; i < (nursery ? 5 : 8); i++) {
                    BlockPos day = abs(x + seats[i % seats.length], 0, z + 9 + 4 * (i / 4));
                    child(out, role, homes.get(i % homes.size()), day);
                }
            } else {
                House h = homes.get(r.nextInt(homes.size()));
                BlockPos home = h.style() == Homes.PANEL ? flatSpot(h, 0) : Homes.homeSpot(this, h);
                out.add(new Spawn(SpawnKind.CITIZEN, home, 180, role.id().toString(), home, false, 0));
            }
        }
        List<int[]> yards = lotsOf(LotKind.GHETTO);
        java.util.Collections.shuffle(yards, r);
        for (int i = 0; i < Math.min(yards.size(), CityProfile.of(info).tier == 0 ? 4 : 2); i++) {
            int x = rawX(yards.get(i)[0]), z = rawZ(yards.get(i)[1]);
            BlockPos day = abs(x + 13, 0, z + 18), shelter = abs(x + 6, 0, z + 7);
            out.add(new Spawn(SpawnKind.CITIZEN, day, 90, Professions.STREET_CHILD.id().toString(), shelter, false, 1, day));
        }
    }

    private void child(List<Spawn> out, com.maniaccity.api.Profession role, House house, BlockPos day) {
        BlockPos home = house.style() == Homes.PANEL ? flatSpot(house, 0) : Homes.homeSpot(this, house);
        out.add(new Spawn(SpawnKind.CITIZEN, day, 180, role.id().toString(), home, false,
            1 + CityProfile.of(info).lotWealth(house.x() / PITCH, house.z() / PITCH), day));
    }

    private void citizen(List<Spawn> out, String prof, int rx, int ry, int rz) {
        BlockPos p = abs(rx, ry, rz);
        out.add(new Spawn(SpawnKind.CITIZEN, p, 0, prof, p, false, 0));
    }

    private String getRandomCivilianProfession(Random random) {
        // Return a random civilian profession with some variety
        float chance = random.nextFloat();
        if (chance < 0.05f) { // 5% chance for elderly
            return Professions.ELDERLY.id().toString();
        } else if (chance < 0.10f) { // 5% chance for drug addict
            return Professions.DRUG_ADDICT.id().toString();
        } else if (chance < 0.15f) { // 5% chance for stoner
            return Professions.STONER.id().toString();
        } else if (chance < 0.30f) { // 15% chance for office worker
            return Professions.OFFICE_WORKER.id().toString();
        } else if (chance < 0.40f) { // 10% chance for other professions
            String[] otherProfs = {
                Professions.FARMER.id().toString(),
                Professions.BUTCHER.id().toString(),
                Professions.MECHANIC.id().toString(),
                Professions.BARTENDER.id().toString(),
                Professions.JOURNALIST.id().toString()
            };
            return otherProfs[random.nextInt(otherProfs.length)];
        } else {
            // 60% chance for regular civilian
            return Professions.CIVILIAN.id().toString();
        }
    }
}

package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Plots outside the original city, in up to four rings. Each ring has its own ring road; four spokes along the core streets
 * connect the rings. Plots are 16x16, the front always faces the road. Buildings are built in stages
 * (0 terrace, 1 foundation, 2 walls and roof, 3 doors, windows and furniture).
 */
public final class PlotBuilder {
    private PlotBuilder() {}

    public static final int PLOT = 24, RINGS = 4, SIDES = 4;
    public static final int COTTAGE = 0, BRICK = 1, FLATS = 2, SHOP = 3, FARM = 4, BARRACKS = 5, PARK = 6,
        BRICKWORKS = 7, SAWMILL = 8, STEELWORKS = 9, TOWN_HALL = 10,
        POLICE_POST = 11, FIRE_POST = 12, CLINIC = 13, CHAPEL = 14, SPORT = 15, MAST = 16,
        VILLA = 17, OFFICE = 18, HOTEL = 19, CAFE = 20, GARAGE = 21, CASINO = 22,
        FOUNTAIN = 23, MONUMENT = 24, ALLEY = 25, PARKING = 26,
        HOSPITAL = 27, SCHOOL = 28, MALL = 29, BANK = 30, CINEMA = 31, STADIUM = 32, GHETTO_BARRACK = 33;
    public static final String[] NAMES = {"cottage", "house", "flats", "shop", "farm", "barracks", "park",
        "brickworks", "sawmill", "steelworks", "townhall", "police_post", "fire_post", "clinic", "chapel", "sport", "mast",
        "villa", "office", "hotel", "cafe", "garage", "casino", "fountain", "monument", "alley", "parking",
        "hospital", "school", "mall", "bank", "cinema", "stadium", "ghetto_barrack"};
    /** Zones of a side: residential, commercial, industrial, military, park. */
    public static final int RES = 0, COM = 1, IND = 2, MIL = 3, GREEN = 4;
    public static final String[] ZONE_NAMES = {"residential", "commercial", "industrial", "military", "park"};
    private static final int[] STREETS = {0, 46, 92, 138, 184, 230, 276, 322, 368, 414};

    public static int typeByName(String s) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(s)) return i;
        return -1;
    }

    /** {bricks, planks, steel, money} */
    public static int[] cost(int type) {
        return switch (type) {
            case COTTAGE -> new int[]{0, 20, 0, 150};
            case BRICK -> new int[]{40, 10, 0, 300};
            case FLATS -> new int[]{80, 20, 10, 700};
            case SHOP -> new int[]{30, 10, 0, 400};
            case FARM -> new int[]{0, 15, 0, 150};
            case BARRACKS -> new int[]{40, 10, 0, 500};
            case PARK -> new int[]{0, 5, 0, 100};
            case BRICKWORKS -> new int[]{50, 20, 5, 600};
            case SAWMILL -> new int[]{30, 40, 5, 500};
            case STEELWORKS -> new int[]{60, 20, 10, 900};
            case POLICE_POST -> new int[]{40, 10, 5, 700};
            case FIRE_POST -> new int[]{50, 15, 10, 800};
            case CLINIC -> new int[]{40, 10, 5, 750};
            case CHAPEL -> new int[]{50, 20, 0, 500};
            case SPORT -> new int[]{10, 20, 0, 350};
            case MAST -> new int[]{10, 0, 25, 450};
            case VILLA -> new int[]{60, 30, 10, 950};
            case OFFICE -> new int[]{100, 20, 35, 1400};
            case HOTEL -> new int[]{90, 30, 25, 1200};
            case CAFE -> new int[]{25, 20, 0, 380};
            case GARAGE -> new int[]{40, 10, 15, 650};
            case CASINO -> new int[]{70, 20, 20, 1100};
            case FOUNTAIN -> new int[]{30, 5, 0, 260};
            case MONUMENT -> new int[]{35, 0, 5, 300};
            case ALLEY -> new int[]{10, 15, 0, 180};
            case PARKING -> new int[]{25, 0, 0, 220};
            case HOSPITAL -> new int[]{110, 25, 30, 1500};
            case SCHOOL -> new int[]{80, 30, 15, 1100};
            case MALL -> new int[]{120, 30, 40, 1800};
            case BANK -> new int[]{95, 20, 30, 1450};
            case CINEMA -> new int[]{85, 25, 20, 1250};
            case STADIUM -> new int[]{130, 20, 35, 2000};
            case GHETTO_BARRACK -> new int[]{15, 35, 5, 220};
            default -> new int[]{0, 0, 0, 0};
        };
    }

    public static int zoneOf(int type) {
        return switch (type) {
            case COTTAGE, BRICK, FLATS, VILLA, HOTEL, GHETTO_BARRACK -> RES;
            case SHOP, CAFE, OFFICE, GARAGE, CASINO, MALL, BANK, CINEMA -> COM;
            case FARM, BRICKWORKS, SAWMILL, STEELWORKS -> IND;
            case BARRACKS -> MIL;
            case PARK, SPORT, FOUNTAIN, MONUMENT, ALLEY, PARKING, STADIUM -> GREEN;
            default -> COM;
        };
    }

    // ---- geometry ----
    /** Outward distance (from the core edge) of the near edge of a plot of this ring; the ring road lies in d-5..d-1. */
    public static int dist(int ring) { return 6 + 34 * (ring - 1); }

    private static int clearStart(int a) {
        for (int s : STREETS) if (a <= s + 5 && a + PLOT - 1 >= s - 1) return s + 7;
        return a;
    }

    /** Plot start coordinates along a side (they never overlap a core street that continues outwards as a spoke). */
    public static int[] positions(int ring, int side) {
        int d = dist(ring), L = CityInfo.SIZE;
        List<Integer> l = new ArrayList<>();
        boolean ns = side == 0 || side == 2;
        int a = ns ? -d + 2 : 2, end = ns ? L + d - 1 : L - 1;
        while (a + PLOT - 1 <= end) {
            int c = clearStart(a);
            if (c != a) { a = c; continue; }
            l.add(a);
            a += PLOT + 4;
        }
        int[] r = new int[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = l.get(i);
        return r;
    }

    /** Absolute x, z of a plot corner, supporting both ring slots and freely placed custom plots. */
    public static int[] plotOrigin(CityInfo info, GrowthData.Plot p) {
        return p.custom ? new int[]{info.ox() + p.cx, info.oz() + p.cz} : origin(info, p.ring, p.side, p.k);
    }

    public static boolean plotLoaded(ServerLevel level, CityInfo info, GrowthData.Plot p) {
        int[] o = plotOrigin(info, p);
        int east = isCentralHall(p) ? CityLayout.LOT-1-14 : PLOT;
        for (int x=(o[0]-1)>>4; x<=(o[0]+east)>>4; x++) for (int z=(o[1]-1)>>4; z<=(o[1]+PLOT)>>4; z++)
            if (level.getChunkSource().getChunkNow(x,z) == null) return false;
        return true;
    }

    /** Absolute x, z of the plot corner. */
    public static int[] origin(CityInfo info, int ring, int side, int k) {
        int d = dist(ring), L = CityInfo.SIZE;
        int a = positions(ring, side)[k];
        return switch (side) {
            case 0 -> new int[]{info.ox() + a, info.oz() - (d + PLOT - 1)};
            case 1 -> new int[]{info.ox() + L + d - 1, info.oz() + a};
            case 2 -> new int[]{info.ox() + a, info.oz() + L + d - 1};
            default -> new int[]{info.ox() - (d + PLOT - 1), info.oz() + a};
        };
    }

    public static int[] footprint(int type) {
        return switch (type) {
            case COTTAGE -> new int[]{8, 7};
            case BRICK -> new int[]{11, 8};
            case FLATS -> new int[]{12, 10};
            case SHOP -> new int[]{11, 8};
            case FARM -> new int[]{9, 7};
            case PARK, SPORT -> new int[]{14, 14};
            case POLICE_POST -> new int[]{10, 8};
            case FIRE_POST -> new int[]{12, 9};
            case CLINIC -> new int[]{11, 8};
            case CHAPEL -> new int[]{8, 11};
            case MAST -> new int[]{6, 6};
            case BRICKWORKS, STEELWORKS -> new int[]{16, 12};
            case SAWMILL -> new int[]{14, 10};
            case TOWN_HALL -> new int[]{16, 12};
            case VILLA -> new int[]{18, 14};
            case OFFICE -> new int[]{16, 14};
            case HOTEL -> new int[]{18, 14};
            case CAFE -> new int[]{14, 12};
            case GARAGE -> new int[]{16, 12};
            case CASINO -> new int[]{16, 14};
            case FOUNTAIN -> new int[]{18, 18};
            case MONUMENT -> new int[]{16, 16};
            case ALLEY -> new int[]{20, 12};
            case PARKING -> new int[]{20, 16};
            case HOSPITAL -> new int[]{20, 16};
            case SCHOOL -> new int[]{20, 14};
            case MALL -> new int[]{22, 16};
            case BANK -> new int[]{18, 14};
            case CINEMA -> new int[]{20, 16};
            case STADIUM -> new int[]{22, 20};
            case GHETTO_BARRACK -> new int[]{20, 14};
            default -> new int[]{14, 8};
        };
    }

    /** Building box inside the plot, relative to its origin: x1, z1, x2, z2. */
    public static int[] box(int type, int side) {
        int[] f = footprint(type);
        boolean alongX = side == 0 || side == 2;
        int w = alongX ? f[0] : f[1], d = alongX ? f[1] : f[0];
        int x1 = (PLOT - w) / 2, z1 = (PLOT - d) / 2;
        return new int[]{x1, z1, x1 + w - 1, z1 + d - 1};
    }

    /** Where someone stands in front of the door (relative to the plot origin): x, z. */
    public static int[] front(int type, int side) {
        int[] b = box(type, side);
        return switch (side) {
            case 0 -> new int[]{(b[0] + b[2]) / 2, b[3] + 2};
            case 1 -> new int[]{b[0] - 2, (b[1] + b[3]) / 2};
            case 2 -> new int[]{(b[0] + b[2]) / 2, b[1] - 2};
            default -> new int[]{b[2] + 2, (b[1] + b[3]) / 2};
        };
    }

    public static int[] inside(int type, int side) {
        int[] b = box(type, side);
        return new int[]{(b[0] + b[2]) / 2, (b[1] + b[3]) / 2};
    }

    public static Direction toRoad(int side) {
        return switch (side) { case 0 -> Direction.SOUTH; case 1 -> Direction.WEST; case 2 -> Direction.NORTH; default -> Direction.EAST; };
    }

    private static BlockState bed(Block b, BedPart part) {
        return b.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, part);
    }

    private static Canvas canvas(ServerLevel level, CityInfo info, int ox, int oz, int radius) {
        CityInfo local = new CityInfo(info.dim(), ox, oz, info.gy(), info.seed());
        BoundingBox clip = new BoundingBox(ox - radius, info.gy() - 12, oz - radius, ox + radius, info.gy() + 40, oz + radius);
        Canvas c = new Canvas(level, clip, local);
        c.profile = CityProfile.of(info);
        c.wealthOverride = c.profile.policeState() ? Math.max(1, c.profile.tier) : c.profile.tier;
        return c;
    }

    // ---- roads ----
    /** Builds one side of the ring road of the given ring plus its four spokes back to the core. */
    public static void roadSide(ServerLevel level, CityInfo info, int ring, int side) {
        roadSide(level, info, ring, side, 2);
    }

    /**
     * The road around the city at the given ring, in the road class the mayor chose (0 destroyed, 1 cheap, 2 standard,
     * 3 premium). The standard class is the same road as the streets of the city: grey asphalt, dashed yellow line.
     */
    public static void roadSide(ServerLevel level, CityInfo info, int ring, int side, int quality) {
        roadSide(level, info, ring, side, quality, roadBounds(info,ring,side));
    }

    /** Includes the spokes back to the city. In the town hall's first ring these lie in the same five-block strip. */
    public static BoundingBox roadBounds(CityInfo info, int ring, int side) {
        int out=dist(ring)-1, lo=-out, hi=CityInfo.SIZE-1+out, x=info.ox(), z=info.oz();
        int x0=side==1?CityInfo.SIZE:lo, x1=side==3?-1:hi, z0=side==2?CityInfo.SIZE:lo, z1=side==0?-1:hi;
        return new BoundingBox(x+x0,info.gy()-12,z+z0,x+x1,info.gy()+40,z+z1);
    }

    public static void roadSide(ServerLevel level, CityInfo info, int ring, int side, int quality, BoundingBox clip) {
        Canvas c = new Canvas(level, clip, info);
        c.profile = CityProfile.of(info);
        c.wealthOverride = c.profile.policeState() ? Math.max(1, c.profile.tier) : c.profile.tier;
        int d = dist(ring), L = CityInfo.SIZE;
        int in = d - 5, out = d - 1;
        int lo = -out, hi = L - 1 + out;
        var highway = HighwayBuilder.pavedWithin(level, clip);
        switch (side) {
            case 0 -> { strip(c, lo, hi, -out, -in, quality, highway); for (int s : STREETS) strip(c, s, s + 4, -out, -1, quality, highway); }
            case 2 -> { strip(c, lo, hi, L - 1 + in, L - 1 + out, quality, highway); for (int s : STREETS) strip(c, s, s + 4, L, L - 1 + out, quality, highway); }
            case 1 -> { strip(c, L - 1 + in, L - 1 + out, lo, hi, quality, highway); for (int s : STREETS) strip(c, L, L - 1 + out, s, s + 4, quality, highway); }
            default -> { strip(c, -out, -in, lo, hi, quality, highway); for (int s : STREETS) strip(c, -out, -1, s, s + 4, quality, highway); }
        }
    }

    private static void strip(Canvas c, int x1, int x2, int z1, int z2, int quality, java.util.BitSet highway) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2), az = Math.min(z1, z2), bz = Math.max(z1, z2);
        boolean alongX = bx - ax >= bz - az;
        for (int x = Math.max(ax,c.clip.minX()-c.info.ox()); x <= Math.min(bx,c.clip.maxX()-c.info.ox()); x++) {
            for (int z = Math.max(az,c.clip.minZ()-c.info.oz()); z <= Math.min(bz,c.clip.maxZ()-c.info.oz()); z++) {
                if (highway.get((c.info.oz()+z-c.clip.minZ())*c.clip.getXSpan()+c.info.ox()+x-c.clip.minX())) continue;
                c.fill(x,-6,z,x,-2,z,Blocks.DIRT);
                c.fill(x,0,z,x,10,z,Canvas.air());
                int along = alongX ? x : z;
                int across = alongX ? z - az : x - ax;                       // 0..4 over the 5 blocks of the road
                c.set(x, -1, z, roadBlock(quality, x, z, along, across));
            }
        }
    }

    /** One block of a road by class; the same look as HighwayBuilder.surface. */
    private static net.minecraft.world.level.block.state.BlockState roadBlock(int q, int x, int z, int along, int across) {
        int r = (x * 73856093 ^ z * 19349663) & 255;
        boolean dash = across == 2 && Math.floorMod(along / 4, 2) == 0;
        switch (q) {
            case 0:
                if (r < 60) return Blocks.DIRT_PATH.defaultBlockState();
                if (r < 110) return Blocks.COARSE_DIRT.defaultBlockState();
                if (r < 170) return Blocks.GRAVEL.defaultBlockState();
                if (r < 215) return Blocks.ANDESITE.defaultBlockState();
                return Blocks.GRAY_CONCRETE.defaultBlockState();
            case 1:
                return r < 200 ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            case 3:
                if (dash) return Blocks.YELLOW_CONCRETE.defaultBlockState();
                if (across == 0 || across == 4) return Blocks.WHITE_CONCRETE.defaultBlockState();
                return Blocks.BLACK_CONCRETE.defaultBlockState();
            default:
                return dash ? Blocks.YELLOW_CONCRETE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState();
        }
    }

    // ---- buildings ----
    /** Records all four construction stages of a plot as an ordered bottom-to-top list of block edits. */
    public static List<Canvas.BlockEdit> planAll(ServerLevel level, CityInfo info, GrowthData.Plot p) {
        int[] o = plotOrigin(info, p);
        Canvas c = canvas(level, info, o[0], o[1], PLOT + 3);
        c.recordMode = true;
        int side = p.facing(), type = p.type;
        int[] b = box(type, side);
        int x1 = b[0], z1 = b[1], x2 = b[2], z2 = b[3];
        terrace(c, type, side);
        foundation(c, type, x1, z1, x2, z2);
        shell(c, type, side, x1, z1, x2, z2);
        finish(c, type, side, x1, z1, x2, z2, c.profile);
        return c.recordedEdits();
    }

    /** Clears an existing plot footprint back to flat grass so a building can be moved cleanly. */
    public static void clearPlot(ServerLevel level, CityInfo info, GrowthData.Plot p) {
        int[] o = plotOrigin(info, p);
        Canvas c = canvas(level, info, o[0], o[1], PLOT + 3);
        c.fill(0, 0, 0, PLOT - 1, 32, PLOT - 1, Canvas.air());
        c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.GRASS_BLOCK);
        c.fill(0, -4, 0, PLOT - 1, -2, PLOT - 1, Blocks.DIRT);
    }

    /** Draws a 5-block-wide custom road segment (coordinates relative to city origin) in the chosen road class. */
    public static void customRoad(ServerLevel level, CityInfo info, int x1, int z1, int x2, int z2, int quality) {
        double dx = x2 - x1, dz = z2 - z1;
        double len = Math.hypot(dx, dz);
        if (len < 1.0D) return;
        double ux = dx / len, uz = dz / len;
        double nx = -uz, nz = ux;
        int minX = Math.min(x1, x2) - 4, maxX = Math.max(x1, x2) + 4;
        int minZ = Math.min(z1, z2) - 4, maxZ = Math.max(z1, z2) + 4;
        BoundingBox clip = new BoundingBox(info.ox() + minX - 2, info.gy() - 12, info.oz() + minZ - 2,
            info.ox() + maxX + 2, info.gy() + 20, info.oz() + maxZ + 2);
        Canvas c = new Canvas(level, clip, info);
        c.profile = CityProfile.of(info);
        c.wealthOverride = c.profile.policeState() ? Math.max(1, c.profile.tier) : c.profile.tier;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double rx = x - x1, rz = z - z1;
                double along = rx * ux + rz * uz;
                if (along < -2.0D || along > len + 2.0D) continue;
                double across = rx * nx + rz * nz;
                double a = Math.abs(across);
                if (a > 2.5D) continue;
                int ac = Math.max(0, Math.min(4, (int) Math.round(across + 2.0D)));
                c.fill(x, -6, z, x, -2, z, Blocks.DIRT);
                c.fill(x, 0, z, x, 10, z, Canvas.air());
                c.set(x, -1, z, roadBlock(quality, x, z, (int) Math.floor(along), ac));
            }
        }
    }

    /** Face the east sidewalk between its tree and bench. */
    public static GrowthData.Plot centralHall() {
        GrowthData.Plot p = new GrowthData.Plot();
        p.type=TOWN_HALL; p.custom=true; p.side=3;
        p.cx=CityLayout.lotX(1)+14; p.cz=CityLayout.lotZ(1)+4;
        return p;
    }

    private static boolean isCentralHall(GrowthData.Plot p) {
        return p.type==TOWN_HALL && p.custom && p.cx==CityLayout.lotX(1)+14 && p.cz==CityLayout.lotZ(1)+4;
    }

    public static void stage(ServerLevel level, CityInfo info, GrowthData.Plot p, int stage) {
        int[] o = plotOrigin(info, p);
        Canvas c = canvas(level, info, o[0], o[1], PLOT + 3);
        int side = p.facing(), type = p.type;
        int[] b = box(type, side);
        int x1 = b[0], z1 = b[1], x2 = b[2], z2 = b[3];
        switch (stage) {
            case 0 -> {
                if (isCentralHall(p)) {
                    // The old prison tunnel and club are underneath/next to the park. Only grade the actual footprint.
                    c.fill(x1-1,-1,z1-1,x2+1,-1,z2+1,Blocks.STONE_BRICKS);
                    c.fill(x1-1,0,z1-1,x2+1,12,z2+1,Canvas.air());
                    int z=front(type,side)[1];
                    int sidewalk = CityLayout.LOT-2-14;
                    c.fill(x2+1,-1,z-1,sidewalk,-1,z+1,Blocks.POLISHED_ANDESITE);
                    c.fill(x2+1,0,z-1,sidewalk,2,z+1,Canvas.air());
                } else terrace(c, type, side);
            }
            case 1 -> foundation(c, type, x1, z1, x2, z2);
            case 2 -> shell(c, type, side, x1, z1, x2, z2);
            default -> finish(c, type, side, x1, z1, x2, z2, c.profile);
        }
        c.flush();
    }

    private static void terrace(Canvas c, int type, int side) {
        c.fill(0, -9, 0, PLOT - 1, -2, PLOT - 1, Blocks.DIRT);
        c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.GRASS_BLOCK);
        c.fill(0, 0, 0, PLOT - 1, 28, PLOT - 1, Canvas.air());
        int[] f = front(type, side);
        for (int i = 0; i < 8; i++) {                                   // a path from the door to the road
            int px = f[0] + (side == 1 ? -i : side == 3 ? i : 0), pz = f[1] + (side == 0 ? i : side == 2 ? -i : 0);
            if (px < 0 || pz < 0 || px >= PLOT || pz >= PLOT) break;
            c.set(px, -1, pz, Blocks.DIRT_PATH);
        }
        if (type == BARRACKS) {
            c.fill(1, -1, 1, PLOT - 2, -1, PLOT - 2, Blocks.GRAVEL);
            for (int i = 0; i < PLOT; i++) {
                for (int[] e : new int[][]{{i, 0}, {i, PLOT - 1}, {0, i}, {PLOT - 1, i}}) c.set(e[0], 0, e[1], Blocks.COBBLESTONE_WALL);
            }
            int gx = side == 1 ? 0 : side == 3 ? PLOT - 1 : f[0], gz = side == 0 ? PLOT - 1 : side == 2 ? 0 : f[1];
            c.set(gx, 0, gz, Blocks.AIR);
        }
    }

    private static void foundation(Canvas c, int type, int x1, int z1, int x2, int z2) {
        if (type == PARK) {
            c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.GRASS_BLOCK);
            int m = PLOT / 2;
            c.fill(m - 1, -1, 0, m, -1, PLOT - 1, Blocks.DIRT_PATH);
            c.fill(0, -1, m - 1, PLOT - 1, -1, m, Blocks.DIRT_PATH);
            c.fill(m + 3, -2, m + 3, m + 6, -1, m + 6, Blocks.WATER);
            return;
        }
        if (type == FOUNTAIN) {
            c.fill(1, -1, 1, PLOT - 2, -1, PLOT - 2, Blocks.STONE_BRICKS);
            c.fill(3, -1, 3, PLOT - 4, -1, PLOT - 4, Blocks.SMOOTH_STONE);
            int m = PLOT / 2;
            c.fill(m - 3, -1, m - 3, m + 2, -1, m + 2, Blocks.QUARTZ_BLOCK);
            c.fill(m - 2, -1, m - 2, m + 1, -1, m + 1, Blocks.WATER);
            return;
        }
        if (type == MONUMENT) {
            c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.GRASS_BLOCK);
            c.fill(4, -1, 4, PLOT - 5, -1, PLOT - 5, Blocks.POLISHED_ANDESITE);
            int m = PLOT / 2;
            c.fill(m - 1, -1, 0, m, -1, PLOT - 1, Blocks.SMOOTH_STONE);
            c.fill(0, -1, m - 1, PLOT - 1, -1, m, Blocks.SMOOTH_STONE);
            return;
        }
        if (type == ALLEY) {
            c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.GRASS_BLOCK);
            c.fill(x1, -1, z1 + 3, x2, -1, z2 - 3, Blocks.SMOOTH_STONE);
            return;
        }
        if (type == PARKING) {
            c.fill(x1, -1, z1, x2, -1, z2, Blocks.GRAY_CONCRETE);
            for (int x = x1 + 3; x <= x2 - 3; x += 4) {
                c.fill(x, -1, z1 + 1, x, -1, z1 + 5, Blocks.WHITE_CONCRETE);
                c.fill(x, -1, z2 - 5, x, -1, z2 - 1, Blocks.WHITE_CONCRETE);
            }
            return;
        }
        if (type == GHETTO_BARRACK) {
            c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.COARSE_DIRT);
            c.fill(x1, -1, z1, x2, -1, z2, Blocks.COBBLESTONE);
            return;
        }
        if (type == STADIUM) {
            c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.SMOOTH_STONE);
            c.fill(x1 + 2, -1, z1 + 2, x2 - 2, -1, z2 - 2, Blocks.GREEN_CONCRETE);
            int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
            c.fill(mx, -1, z1 + 2, mx, -1, z2 - 2, Blocks.WHITE_CONCRETE);
            c.walls(x1 + 2, -1, z1 + 2, x2 - 2, -1, z2 - 2, Blocks.WHITE_CONCRETE);
            return;
        }
        if (type == FLATS || type == OFFICE || type == HOTEL || type == HOSPITAL || type == SCHOOL || type == MALL || type == BANK || type == CINEMA) {
            c.fill(x1 - 1, -1, z1 - 1, x2 + 1, -1, z2 + 1, Blocks.SMOOTH_STONE);
            return;
        }
        if (type == SPORT) {                                            // a fenced court
            c.fill(0, -1, 0, PLOT - 1, -1, PLOT - 1, Blocks.GRASS_BLOCK);
            c.fill(1, -1, 2, PLOT - 2, -1, PLOT - 3, Blocks.GREEN_CONCRETE);
            c.fill(1, -1, PLOT / 2 - 1, PLOT - 2, -1, PLOT / 2, Blocks.WHITE_CONCRETE);
            return;
        }
        Block floor = switch (type) {
            case SHOP, TOWN_HALL, CLINIC, POLICE_POST -> Blocks.SMOOTH_STONE;
            case FIRE_POST, MAST -> Blocks.POLISHED_ANDESITE;
            case CHAPEL -> Blocks.STONE_BRICKS;
            case BARRACKS, BRICKWORKS, STEELWORKS -> Blocks.STONE_BRICKS;
            default -> Blocks.SPRUCE_PLANKS;
        };
        c.fill(x1, -1, z1, x2, -1, z2, floor);
        c.walls(x1, 0, z1, x2, 1, z2, wall(type));
    }

    private static Block wall(int type) {
        return switch (type) {
            case COTTAGE -> Blocks.OAK_PLANKS;
            case BRICK -> Blocks.BRICKS;
            case SHOP -> Blocks.STONE_BRICKS;
            case FARM -> Blocks.COBBLESTONE;
            case BARRACKS -> Blocks.GREEN_TERRACOTTA;
            case BRICKWORKS -> Blocks.BRICKS;
            case SAWMILL -> Blocks.OAK_PLANKS;
            case STEELWORKS -> Blocks.LIGHT_GRAY_CONCRETE;
            case TOWN_HALL -> Blocks.WHITE_CONCRETE;
            case POLICE_POST -> Blocks.LIGHT_GRAY_CONCRETE;
            case FIRE_POST -> Blocks.RED_CONCRETE;
            case CLINIC -> Blocks.WHITE_CONCRETE;
            case CHAPEL -> Blocks.STONE_BRICKS;
            case MAST -> Blocks.LIGHT_GRAY_CONCRETE;
            case VILLA -> Blocks.QUARTZ_BLOCK;
            case CAFE -> Blocks.TERRACOTTA;
            case GARAGE -> Blocks.GRAY_CONCRETE;
            case CASINO -> Blocks.BLACK_CONCRETE;
            case HOSPITAL -> Blocks.WHITE_CONCRETE;
            case SCHOOL -> Blocks.BRICKS;
            case MALL -> Blocks.LIGHT_GRAY_CONCRETE;
            case BANK -> Blocks.QUARTZ_BLOCK;
            case CINEMA -> Blocks.BLACK_CONCRETE;
            default -> Blocks.WHITE_CONCRETE;
        };
    }

    private static Block roof(int type) {
        return switch (type) {
            case COTTAGE -> Blocks.SPRUCE_PLANKS;
            case BRICK -> Blocks.DARK_OAK_PLANKS;
            case SHOP -> Blocks.SMOOTH_STONE_SLAB;
            case FARM -> Blocks.HAY_BLOCK;
            case TOWN_HALL -> Blocks.GRAY_CONCRETE;
            case SAWMILL -> Blocks.DARK_OAK_PLANKS;
            case POLICE_POST, FIRE_POST -> Blocks.STONE_BRICK_SLAB;
            case CLINIC -> Blocks.SMOOTH_QUARTZ_SLAB;
            case CHAPEL, VILLA -> Blocks.DARK_OAK_PLANKS;
            case CAFE -> Blocks.RED_TERRACOTTA;
            case GARAGE -> Blocks.SMOOTH_STONE_SLAB;
            case CASINO -> Blocks.PURPLE_CONCRETE;
            default -> Blocks.GRAY_CONCRETE;
        };
    }

    private static void tree(Canvas c, int x, int z) {
        c.fill(x, 0, z, x, 4, z, Blocks.OAK_LOG);
        BlockState lv = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        c.fill(x - 2, 3, z - 2, x + 2, 4, z + 2, lv);
        c.fill(x - 1, 5, z - 1, x + 1, 6, z + 1, lv);
        c.set(x, 4, z, Blocks.OAK_LOG);
    }

    private static void shell(Canvas c, int type, int side, int x1, int z1, int x2, int z2) {
        if (type == PARK) {
            tree(c, 4, 4); tree(c, PLOT - 5, 5); tree(c, 5, PLOT - 5); tree(c, PLOT - 5, PLOT - 5);
            return;
        }
        if (type == FOUNTAIN) {
            int m = PLOT / 2;
            c.walls(m - 3, 0, m - 3, m + 2, 0, m + 2, Blocks.QUARTZ_SLAB);
            c.fill(m - 2, 0, m - 2, m + 1, 0, m + 1, Blocks.WATER);
            c.fill(m - 1, 0, m - 1, m, 3, m, Blocks.QUARTZ_PILLAR);
            c.set(m - 1, 4, m - 1, Blocks.WATER);
            c.set(m, 4, m, Blocks.LANTERN);
            tree(c, 3, 3); tree(c, PLOT - 4, 3); tree(c, 3, PLOT - 4); tree(c, PLOT - 4, PLOT - 4);
            return;
        }
        if (type == MONUMENT) {
            int m = PLOT / 2;
            c.fill(m - 2, 0, m - 2, m + 1, 1, m + 1, Blocks.STONE_BRICKS);
            c.fill(m - 1, 2, m - 1, m, 6, m, Blocks.POLISHED_ANDESITE);
            c.fill(m - 1, 7, m - 1, m, 8, m, Blocks.GOLD_BLOCK);
            c.set(m, 9, m, Blocks.LANTERN);
            return;
        }
        if (type == ALLEY) {
            for (int x = x1 + 2; x <= x2 - 2; x += 5) {
                tree(c, x, z1 + 1);
                tree(c, x, z2 - 1);
            }
            return;
        }
        if (type == PARKING) {
            for (int[] lp : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
                c.fill(lp[0], 0, lp[1], lp[0], 4, lp[1], Blocks.IRON_BARS);
                c.set(lp[0], 5, lp[1], Blocks.LANTERN);
            }
            return;
        }
        if (type == SPORT) {
            for (int i = 0; i < PLOT; i++) {
                for (int[] e : new int[][]{{i, 1}, {i, PLOT - 2}, {1, i}, {PLOT - 2, i}}) c.set(e[0], 0, e[1], Blocks.IRON_BARS);
            }
            for (int gz : new int[]{3, PLOT - 4}) {                      // two hoops
                c.fill(PLOT / 2, 0, gz, PLOT / 2, 3, gz, Blocks.IRON_BARS);
                c.set(PLOT / 2, 4, gz, Blocks.WHITE_CONCRETE);
            }
            return;
        }
        if (type == FLATS) {
            Extras.block(c, x1, z1, x2 - x1 + 1, z2 - z1 + 1, 3, Blocks.WHITE_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.GLASS_PANE,
                false, (x1 + x2) / 2, false);
            return;
        }
        if (type == OFFICE) {
            Extras.block(c, x1, z1, x2 - x1 + 1, z2 - z1 + 1, 5, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE,
                false, (x1 + x2) / 2, false);
            return;
        }
        if (type == HOTEL) {
            Extras.block(c, x1, z1, x2 - x1 + 1, z2 - z1 + 1, 4, Blocks.WHITE_TERRACOTTA, Blocks.GOLD_BLOCK, Blocks.GLASS_PANE,
                false, (x1 + x2) / 2, false);
            return;
        }
        if (type == HOSPITAL || type == CLINIC) {
            buildHospitalShell(c, type == HOSPITAL ? 3 : 2, side, x1, z1, x2, z2);
            return;
        }
        if (type == SCHOOL) {
            buildSchoolShell(c, side, x1, z1, x2, z2);
            return;
        }
        if (type == MALL) {
            buildMallShell(c, side, x1, z1, x2, z2);
            return;
        }
        if (type == BANK) {
            buildBankShell(c, side, x1, z1, x2, z2);
            return;
        }
        if (type == CINEMA) {
            buildCinemaShell(c, side, x1, z1, x2, z2);
            return;
        }
        if (type == GHETTO_BARRACK) {
            YardHousing.plot(c,side,x1,z1,x2,z2).shell();
            return;
        }
        if (type == STADIUM) {
            buildStadiumShell(c, x1, z1, x2, z2);
            return;
        }
        if (type == VILLA) {
            buildVillaShell(c, side, x1, z1, x2, z2);
            return;
        }
        if (type == POLICE_POST || type == FIRE_POST) {
            buildServicePostShell(c, type, side, x1, z1, x2, z2);
            return;
        }
        int h = type == TOWN_HALL || type == STEELWORKS || type == BRICKWORKS ? 4 : 3;
        c.walls(x1, 2, z1, x2, h, z2, wall(type));
        if (type == COTTAGE || type == BRICK || type == CHAPEL) {
            // pitched stepped gable roof + brick chimney instead of a flat lid
            int layers = Math.min(4, Math.min(x2 - x1, z2 - z1) / 2);
            for (int l = 0; l <= layers; l++) {
                c.fill(x1 - 1 + l, h + 1 + l, z1 - 1 + l, x2 + 1 - l, h + 1 + l, z2 + 1 - l, roof(type));
            }
            if (type != CHAPEL) {
                c.fill(x2 - 1, h + 1, z1 + 1, x2 - 1, h + layers + 3, z1 + 1, Blocks.BRICKS);
                c.set(x2 - 1, h + layers + 4, z1 + 1, Blocks.CAMPFIRE);
            } else {
                // bell steeple with gold cross
                int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
                c.walls(cx - 1, h + 1, cz - 1, cx + 1, h + 7, cz + 1, Blocks.STONE_BRICKS);
                c.fill(cx - 1, h + 8, cz - 1, cx + 1, h + 8, cz + 1, Blocks.DARK_OAK_PLANKS);
                c.fill(cx, h + 9, cz, cx, h + 12, cz, Blocks.GOLD_BLOCK);
                c.set(cx - 1, h + 11, cz, Blocks.GOLD_BLOCK);
                c.set(cx + 1, h + 11, cz, Blocks.GOLD_BLOCK);
                c.set(cx, h + 6, cz, Blocks.BELL);
            }
        } else {
            c.fill(x1 - 1, h + 1, z1 - 1, x2 + 1, h + 1, z2 + 1, roof(type));
        }
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
            c.fill(pt[0], 0, pt[1], pt[0], h, pt[1], type == BRICK ? Blocks.STONE_BRICKS : type == TOWN_HALL ? Blocks.QUARTZ_PILLAR : Blocks.OAK_LOG);
        }
        // striped awning on shops & cafes
        if (type == SHOP || type == CAFE) {
            Block a1 = type == CAFE ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE;
            boolean alongX = side == 0 || side == 2;
            int az = side == 0 ? z2 + 1 : z1 - 1;
            int ax = side == 1 ? x1 - 1 : x2 + 1;
            if (alongX) {
                for (int x = x1 + 1; x <= x2 - 1; x++) c.set(x, 3, az, (x & 1) == 0 ? a1 : Blocks.WHITE_CONCRETE);
            } else {
                for (int z = z1 + 1; z <= z2 - 1; z++) c.set(ax, 3, z, (z & 1) == 0 ? a1 : Blocks.WHITE_CONCRETE);
            }
        }
        if (type == TOWN_HALL) {                                        // front columns and steps
            int[] f = front(type, side);
            boolean alongX = side == 0 || side == 2;
            for (int i = x1 + 1; i < x2; i += 3) {
                if (alongX && Math.abs(i-f[0]) > 1) c.fill(i, 0, side == 0 ? z2 + 1 : z1 - 1, i, h, side == 0 ? z2 + 1 : z1 - 1, Blocks.QUARTZ_PILLAR);
            }
            if (!alongX) for (int j = z1 + 1; j < z2; j += 3) if (Math.abs(j-f[1]) > 1)
                c.fill(side == 1 ? x1 - 1 : x2 + 1, 0, j, side == 1 ? x1 - 1 : x2 + 1, h, j, Blocks.QUARTZ_PILLAR);
            int mx=(x1+x2)/2, mz=(z1+z2)/2;
            CityProfile profile=c.profile;
            if (profile.policeState()) {
                c.walls(x1,h,z1,x2,h,z2,Blocks.POLISHED_DEEPSLATE);
                for (int x : new int[]{x1,x2}) for (int z : new int[]{z1,z2}) {
                    c.fill(x,h+1,z,x,h+3,z,Blocks.DEEPSLATE_BRICKS);
                    c.set(x,h+4,z,Blocks.REDSTONE_LAMP);
                }
                c.fill(mx,h+1,mz,mx,h+4,mz,Blocks.POLISHED_BLACKSTONE);
                c.set(mx,h+5,mz,Blocks.RED_BANNER);
            } else if (profile.tier==2 || profile.regime==CityProfile.Regime.MONARCHY) {
                for (int i=0;i<3;i++) c.fill(mx-3+i,h+2+i,mz-3+i,mx+3-i,h+2+i,mz+3-i,Blocks.WAXED_CUT_COPPER);
                c.set(mx,h+5,mz,Blocks.GOLD_BLOCK);
                c.walls(x1,h,z1,x2,h,z2,Blocks.CHISELED_QUARTZ_BLOCK);
            } else if (profile.tier==0 || profile.german()) {
                for (int i=0;i<4;i++) c.fill(x1-1,h+1+i,z1+i,x2+1,h+1+i,z2-i,Blocks.BRICKS);
                c.walls(x1,h,z1,x2,h,z2,Blocks.DARK_OAK_WOOD);
            } else {
                c.walls(x1,h,z1,x2,h,z2,Blocks.CUT_SANDSTONE);
                c.fill(mx,h+1,mz,mx,h+3,mz,Blocks.STONE_BRICKS);
                c.set(mx,h+4,mz,Blocks.BLUE_BANNER);
            }
        }
    }

    /** Only the generated pillar directly in front of the existing door is removed. */
    public static boolean repairHallEntry(ServerLevel level, CityInfo info, GrowthData.Plot hall) {
        int side = hall.facing();
        var outward = toRoad(side);
        var throat = com.maniaccity.mechanic.GrowthMechanic.pos(info,hall,front(TOWN_HALL,side)).relative(outward.getOpposite());
        var door = throat.relative(outward.getOpposite());
        if (!level.isLoaded(throat) || !level.isLoaded(door)) return false;
        if (level.getBlockState(door).is(Blocks.DARK_OAK_DOOR))
            for (int y=0;y<=4;y++) if (level.getBlockState(throat.above(y)).is(Blocks.QUARTZ_PILLAR))
                level.setBlock(throat.above(y),Canvas.air(),Canvas.WRITE_FLAGS);
        return true;
    }

    // ---- detailed architectural shells ----

    private static void buildHospitalShell(Canvas c, int floors, int side, int x1, int z1, int x2, int z2) {
        int h = floors * 4;
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        for (int f = 0; f < floors; f++) {
            int y0 = f * 4;
            c.fill(x1, y0, z1, x2, y0, z2, f == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.WHITE_CONCRETE);
            c.walls(x1, y0 + 1, z1, x2, y0 + 3, z2, Blocks.WHITE_CONCRETE);
            // cyan glass ribbon windows
            for (int x = x1 + 2; x <= x2 - 2; x++) {
                if ((x - x1) % 3 != 0) {
                    c.fill(x, y0 + 1, z1, x, y0 + 2, z1, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                    c.fill(x, y0 + 1, z2, x, y0 + 2, z2, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                }
            }
            for (int z = z1 + 2; z <= z2 - 2; z++) {
                if ((z - z1) % 3 != 0) {
                    c.fill(x1, y0 + 1, z, x1, y0 + 2, z, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                    c.fill(x2, y0 + 1, z, x2, y0 + 2, z, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                }
            }
            c.walls(x1, y0 + 3, z1, x2, y0 + 3, z2, Blocks.CYAN_TERRACOTTA);
        }
        // roof + parapet + helipad H marking
        c.fill(x1, h, z1, x2, h, z2, Blocks.GRAY_CONCRETE);
        c.walls(x1, h + 1, z1, x2, h + 1, z2, Blocks.WHITE_CONCRETE);
        c.fill(mx - 2, h, mz - 2, mx - 2, h, mz + 2, Blocks.YELLOW_CONCRETE);
        c.fill(mx + 2, h, mz - 2, mx + 2, h, mz + 2, Blocks.YELLOW_CONCRETE);
        c.fill(mx - 1, h, mz, mx + 1, h, mz, Blocks.YELLOW_CONCRETE);
        for (int[] lp : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.set(lp[0], h + 2, lp[1], Blocks.LANTERN);
        // iconic red cross emblem on the front wall + ambulance entrance canopy
        int cy = h - 2;
        if (side == 0 || side == 2) {
            int fz = side == 0 ? z2 : z1;
            int out = side == 0 ? z2 + 2 : z1 - 2;
            c.fill(mx - 2, cy - 1, fz, mx + 2, cy + 1, fz, Blocks.WHITE_CONCRETE);
            c.fill(mx, cy - 1, fz, mx, cy + 1, fz, Blocks.RED_CONCRETE);
            c.fill(mx - 1, cy, fz, mx + 1, cy, fz, Blocks.RED_CONCRETE);
            c.fill(mx - 3, 3, Math.min(fz, out), mx + 3, 3, Math.max(fz, out), Blocks.SMOOTH_QUARTZ);
            c.fill(mx - 3, 0, out, mx - 3, 2, out, Blocks.QUARTZ_PILLAR);
            c.fill(mx + 3, 0, out, mx + 3, 2, out, Blocks.QUARTZ_PILLAR);
        } else {
            int fx = side == 1 ? x1 : x2;
            int out = side == 1 ? x1 - 2 : x2 + 2;
            c.fill(fx, cy - 1, mz - 2, fx, cy + 1, mz + 2, Blocks.WHITE_CONCRETE);
            c.fill(fx, cy - 1, mz, fx, cy + 1, mz, Blocks.RED_CONCRETE);
            c.fill(fx, cy, mz - 1, fx, cy, mz + 1, Blocks.RED_CONCRETE);
            c.fill(Math.min(fx, out), 3, mz - 3, Math.max(fx, out), 3, mz + 3, Blocks.SMOOTH_QUARTZ);
            c.fill(out, 0, mz - 3, out, 2, mz - 3, Blocks.QUARTZ_PILLAR);
            c.fill(out, 0, mz + 3, out, 2, mz + 3, Blocks.QUARTZ_PILLAR);
        }
        // lobby & ward beds on ground floor
        for (int i = x1 + 2; i <= x2 - 2; i += 3) {
            c.set(i, 1, z1 + 2, bed(Blocks.WHITE_BED, BedPart.FOOT));
            c.set(i, 1, z1 + 1, bed(Blocks.WHITE_BED, BedPart.HEAD));
        }
        c.fill(mx-1,0,z1+2,mx+1,0,z2-2,Blocks.LIGHT_BLUE_TERRACOTTA);
        for(int f=0;f<floors;f++) {
            int y=f*4+1;
            if(f>0) {
                c.bed(x1+2,y,z1+3,Direction.NORTH,Blocks.WHITE_BED);
                c.set(x1+3,y,z1+3,Blocks.BARREL);
                c.set(x1+1,y,z2-2,Blocks.BREWING_STAND);
            }
            if(f+1<floors) {
                c.fill(x2-2,y+3,z2-5,x2-1,y+3,z2-1,Canvas.air());
                for(int i=0;i<4;i++) c.fill(x2-2,y+i,z2-5+i,x2-1,y+i,z2-5+i,Interiors.stairs(Blocks.QUARTZ_STAIRS,Direction.SOUTH));
            }
        }
        c.set(mx, 1, mz, Blocks.LECTERN.defaultBlockState());
        c.set(mx, 3, mz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void buildServicePostShell(Canvas c, int type, int side, int x1, int z1, int x2, int z2) {
        boolean fire = type == FIRE_POST;
        Block main = fire ? Blocks.BRICKS : Blocks.LIGHT_GRAY_CONCRETE;
        Block trim = fire ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE;
        c.fill(x1, 0, z1, x2, 0, z2, Blocks.POLISHED_ANDESITE);
        c.walls(x1, 0, z1, x2, 7, z2, main);
        c.walls(x1, 3, z1, x2, 3, z2, trim);
        c.walls(x1, 7, z1, x2, 7, z2, trim);
        c.fill(x1, 4, z1, x2, 4, z2, Blocks.SMOOTH_STONE);
        c.fill(x1 - 1, 8, z1 - 1, x2 + 1, 8, z2 + 1, Blocks.STONE_BRICK_SLAB);
        // Compact upper floor: crew rest area or patrol records, reached from the east wall.
        c.fill(x2-2,4,z1+1,x2-1,4,z1+4,Canvas.air());
        for (int i=0;i<5;i++) c.fill(x2-2,i,z1+5-i,x2-1,i,z1+5-i,Interiors.stairs(Blocks.STONE_BRICK_STAIRS,Direction.NORTH));
        c.set(x1+2,7,z2-2,Blocks.OCHRE_FROGLIGHT);
        if (fire) {
            c.bed(x1+2,5,z2-3,Direction.SOUTH,Blocks.RED_BED);
            c.set(x1+3,5,z2-2,Blocks.BARREL);
            c.set(x1+2,5,z1+2,Blocks.SMOKER);
        } else {
            c.fill(x1+1,5,z2-3,x1+1,6,z2-1,Blocks.BOOKSHELF);
            c.set(x1+3,5,z2-2,Blocks.CARTOGRAPHY_TABLE);
            c.set(x1+4,5,z2-2,Interiors.stairs(Blocks.SPRUCE_STAIRS,Direction.EAST));
        }
        // second floor windows
        for (int x = x1 + 2; x <= x2 - 2; x += 3) {
            c.fill(x, 5, z1, x + 1, 6, z1, Blocks.GLASS_PANE);
            c.fill(x, 5, z2, x + 1, 6, z2, Blocks.GLASS_PANE);
        }
        // roof tower (hose tower for fire, radio mast for police)
        if (fire) {
            c.walls(x1 + 1, 8, z1 + 1, x1 + 3, 12, z1 + 3, Blocks.BRICKS);
            c.fill(x1 + 1, 13, z1 + 1, x1 + 3, 13, z1 + 3, Blocks.RED_CONCRETE);
            c.set(x1 + 2, 14, z1 + 2, Blocks.LANTERN);
        } else {
            int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
            c.fill(mx, 9, mz, mx, 13, mz, Blocks.IRON_BARS);
            c.set(mx, 14, mz, Blocks.REDSTONE_LAMP);
        }
    }

    private static void buildVillaShell(Canvas c, int side, int x1, int z1, int x2, int z2) {
        c.fill(x1, 0, z1, x2, 0, z2, Blocks.SPRUCE_PLANKS);
        c.walls(x1, 0, z1, x2, 3, z2, Blocks.QUARTZ_BLOCK);
        c.fill(x1, 4, z1, x2, 4, z2, Blocks.DARK_OAK_PLANKS);
        // overhanging upper floor with glass balcony
        c.walls(x1 + 1, 5, z1 + 1, x2 - 1, 7, z2 - 1, Blocks.WHITE_CONCRETE);
        c.fill(x1, 8, z1, x2, 8, z2, Blocks.DARK_OAK_SLAB);
        c.walls(x1, 5, z1, x2, 5, z2, Blocks.GLASS_PANE);
        for (int x = x1 + 2; x <= x2 - 2; x += 3) {
            c.fill(x, 5, z1 + 1, x + 1, 6, z1 + 1, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            c.fill(x, 5, z2 - 1, x + 1, 6, z2 - 1, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        }
    }

    private static void buildSchoolShell(Canvas c, int side, int x1, int z1, int x2, int z2) {
        int mx = (x1 + x2) / 2;
        c.fill(x1, 0, z1, x2, 0, z2, Blocks.OAK_PLANKS);
        c.walls(x1, 0, z1, x2, 7, z2, Blocks.BRICKS);
        c.walls(x1, 4, z1, x2, 4, z2, Blocks.QUARTZ_BLOCK);
        c.fill(x1, 4, z1, x2, 4, z2, Blocks.OAK_PLANKS);
        for (int l = 0; l < 3; l++) c.fill(x1 - 1 + l, 8 + l, z1 - 1 + l, x2 + 1 - l, 8 + l, z2 + 1 - l, Blocks.DARK_OAK_PLANKS);
        // clock tower gable
        c.fill(mx - 1, 8, (z1 + z2) / 2 - 1, mx + 1, 13, (z1 + z2) / 2 + 1, Blocks.QUARTZ_BLOCK);
        c.set(mx, 12, (z1 + z2) / 2 + 1, Blocks.GOLD_BLOCK);
        c.set(mx, 14, (z1 + z2) / 2, Blocks.LANTERN);
        for (int x = x1 + 2; x <= x2 - 2; x += 3) {
            c.fill(x, 1, z1, x + 1, 2, z1, Blocks.GLASS_PANE);
            c.fill(x, 1, z2, x + 1, 2, z2, Blocks.GLASS_PANE);
            c.fill(x, 5, z1, x + 1, 6, z1, Blocks.GLASS_PANE);
            c.fill(x, 5, z2, x + 1, 6, z2, Blocks.GLASS_PANE);
        }
        for (int x = x1 + 2; x <= x2 - 2; x += 3) c.set(x, 1, z1 + 3, Blocks.LECTERN.defaultBlockState());
    }

    private static void buildMallShell(Canvas c, int side, int x1, int z1, int x2, int z2) {
        c.fill(x1, 0, z1, x2, 0, z2, Blocks.POLISHED_ANDESITE);
        c.walls(x1, 0, z1, x2, 7, z2, Blocks.LIGHT_GRAY_CONCRETE);
        c.walls(x1, 1, z1, x2, 2, z2, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        c.walls(x1, 5, z1, x2, 6, z2, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.fill(pt[0], 0, pt[1], pt[0], 8, pt[1], Blocks.QUARTZ_PILLAR);
        // glass atrium skylight roof
        c.fill(x1, 8, z1, x2, 8, z2, Blocks.WHITE_CONCRETE);
        c.fill(x1 + 3, 8, z1 + 3, x2 - 3, 8, z2 - 3, Blocks.GLASS);
        c.fill(x1 + 4, 9, z1 + 4, x2 - 4, 9, z2 - 4, Blocks.GLASS);
        // interior display cases
        int mz = (z1 + z2) / 2;
        for (int i = 0; i < 4; i++) {
            c.set(x1 + 3 + i * 4, 1, mz - 2, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(com.maniaccity.block.DisplayCaseBlock.KIND, i));
            c.set(x1 + 3 + i * 4, 1, mz + 2, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(com.maniaccity.block.DisplayCaseBlock.KIND, (i + 2) & 3));
        }
    }

    private static void buildBankShell(Canvas c, int side, int x1, int z1, int x2, int z2) {
        c.fill(x1, 0, z1, x2, 0, z2, Blocks.POLISHED_ANDESITE);
        c.walls(x1, 0, z1, x2, 6, z2, Blocks.QUARTZ_BLOCK);
        c.fill(x1 - 1, 7, z1 - 1, x2 + 1, 7, z2 + 1, Blocks.STONE_BRICKS);
        c.fill(x1, 8, z1, x2, 8, z2, Blocks.QUARTZ_BLOCK);
        // neoclassical colonnade along front & back
        for (int x = x1 + 1; x <= x2 - 1; x += 3) {
            c.fill(x, 0, z2 + 1, x, 6, z2 + 1, Blocks.QUARTZ_PILLAR);
            c.fill(x, 0, z1 - 1, x, 6, z1 - 1, Blocks.QUARTZ_PILLAR);
        }
        // vault room inside
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        c.walls(mx - 2, 1, z1 + 1, mx + 2, 3, z1 + 4, Blocks.IRON_BLOCK);
        c.set(mx, 1, z1 + 2, Blocks.GOLD_BLOCK);
        c.fill(x1 + 2, 1, mz + 1, x2 - 2, 1, mz + 1, Blocks.DARK_OAK_PLANKS);
        c.set(mx, 5, mz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void buildCinemaShell(Canvas c, int side, int x1, int z1, int x2, int z2) {
        c.fill(x1, 0, z1, x2, 0, z2, Blocks.RED_WOOL);
        c.walls(x1, 0, z1, x2, 7, z2, Blocks.BLACK_CONCRETE);
        c.walls(x1, 3, z1, x2, 3, z2, Blocks.GOLD_BLOCK);
        c.walls(x1, 7, z1, x2, 7, z2, Blocks.RED_CONCRETE);
        c.fill(x1, 8, z1, x2, 8, z2, Blocks.GRAY_CONCRETE);
        // wide cinema screen + tiered seats
        c.fill(x1 + 3, 2, z1 + 1, x2 - 3, 5, z1 + 1, Blocks.WHITE_CONCRETE);
        for (int row = 0; row < 4; row++) {
            int rz = z1 + 5 + row * 2;
            if (rz >= z2 - 1) break;
            for (int x = x1 + 3; x <= x2 - 3; x += 2) {
                c.set(x, 1 + row / 2, rz, Blocks.RED_CONCRETE);
            }
        }
        // lit gold marquee over front
        int mx = (x1 + x2) / 2;
        int fz = side == 0 ? z2 + 1 : z1 - 1;
        c.fill(mx - 4, 3, fz, mx + 4, 4, fz, Blocks.GOLD_BLOCK);
        c.set(mx - 3, 4, fz, Blocks.SEA_LANTERN);
        c.set(mx, 4, fz, Blocks.SEA_LANTERN);
        c.set(mx + 3, 4, fz, Blocks.SEA_LANTERN);
    }

    private static void buildStadiumShell(Canvas c, int x1, int z1, int x2, int z2) {
        // tiered seating stands around the pitch + 4 tall floodlight towers
        c.walls(x1, 0, z1, x2, 3, z2, Blocks.LIGHT_GRAY_CONCRETE);
        c.walls(x1 + 1, 0, z1 + 1, x2 - 1, 1, z2 - 1, Blocks.STONE_BRICK_STAIRS);
        for (int[] tower : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
            c.fill(tower[0], 0, tower[1], tower[0], 11, tower[1], Blocks.IRON_BARS);
            c.fill(tower[0] - 1, 12, tower[1], tower[0] + 1, 12, tower[1], Blocks.SEA_LANTERN);
        }
        // two goals
        int mz = (z1 + z2) / 2;
        c.fill(x1 + 2, 0, mz - 2, x1 + 2, 2, mz + 2, Blocks.IRON_BARS);
        c.fill(x2 - 2, 0, mz - 2, x2 - 2, 2, mz + 2, Blocks.IRON_BARS);
    }

    private static void finish(Canvas c, int type, int side, int x1, int z1, int x2, int z2, CityProfile prof) {
        Direction face = toRoad(side);
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        int dx = side == 1 ? x1 : side == 3 ? x2 : mx, dz = side == 0 ? z2 : side == 2 ? z1 : mz;
        if (type == PARK) {
            int m = PLOT / 2;
            for (int[] bench : new int[][]{{m - 3, m - 2}, {m + 2, m - 2}, {m - 2, m + 2}}) c.set(bench[0], 0, bench[1], Blocks.OAK_STAIRS.defaultBlockState());
            c.fill(m, 0, m, m, 3, m, Blocks.IRON_BARS);
            c.set(m, 4, m, Blocks.LANTERN);
            return;
        }
        if (type == FOUNTAIN || type == MONUMENT || type == ALLEY || type == PARKING) {
            if (type == FOUNTAIN || type == MONUMENT) {
                for (int[] f : new int[][]{{4, 6}, {6, 4}, {PLOT - 5, 6}, {6, PLOT - 5}, {PLOT - 5, PLOT - 7}}) {
                    c.set(f[0], 0, f[1], Blocks.POPPY);
                }
                for (int[] b : new int[][]{{5, PLOT / 2 - 2}, {PLOT - 6, PLOT / 2 + 1}}) {
                    c.set(b[0], 0, b[1], Blocks.OAK_STAIRS.defaultBlockState());
                }
            } else if (type == ALLEY) {
                for (int x = x1 + 3; x <= x2 - 3; x += 4) {
                    c.set(x, 0, z1 + 3, Blocks.OAK_STAIRS.defaultBlockState());
                    c.fill(x, 0, z2 - 3, x, 3, z2 - 3, Blocks.IRON_BARS);
                    c.set(x, 4, z2 - 3, Blocks.LANTERN);
                }
            }
            return;
        }
        if (type == SPORT) {
            for (int[] bench : new int[][]{{3, 7}, {12, 8}}) c.set(bench[0], 0, bench[1], Blocks.OAK_STAIRS.defaultBlockState());
            c.set(PLOT / 2, 1, 7, Blocks.LANTERN);
            return;
        }
        if (type == GHETTO_BARRACK) {
            YardHousing.plot(c,side,x1,z1,x2,z2).finish();
            return;
        }
        if (type == STADIUM) {
            c.fill(dx - 1, 0, dz, dx + 1, 2, dz, Canvas.air());
            return;
        }
        if (type == FLATS || type == OFFICE || type == HOTEL || type == HOSPITAL || type == CLINIC
            || type == SCHOOL || type == MALL || type == BANK || type == CINEMA) {
            c.fill(dx, 1, dz, dx, 2, dz, Canvas.air());
            if (type == FLATS || type == OFFICE || type == HOTEL) {
                if (side != 2) {
                    c.fill(dx, 0, dz, dx, 2, dz, Canvas.air());
                    c.door(dx, 0, dz, face, Blocks.SPRUCE_DOOR, false);
                }
            } else {
                c.fill(dx - 1, 0, dz, dx + 1, 2, dz, Canvas.air());
                c.door(dx, 0, dz, face, type == HOSPITAL || type == CLINIC || type == MALL ? Blocks.IRON_DOOR : Blocks.DARK_OAK_DOOR, true);
            }
            return;
        }
        int h = type == TOWN_HALL || type == STEELWORKS || type == BRICKWORKS ? 4 : 3;
        for (int x = x1 + 2; x <= x2 - 2; x += 3) {
            if (!(side == 0 && Math.abs(x - dx) < 2)) c.fill(x, 1, z2, x, 2, z2, Blocks.GLASS_PANE);
            if (!(side == 2 && Math.abs(x - dx) < 2)) c.fill(x, 1, z1, x, 2, z1, Blocks.GLASS_PANE);
        }
        for (int z = z1 + 2; z <= z2 - 2; z += 3) {
            if (!(side == 1 && Math.abs(z - dz) < 2)) c.fill(x1, 1, z, x1, 2, z, Blocks.GLASS_PANE);
            if (!(side == 3 && Math.abs(z - dz) < 2)) c.fill(x2, 1, z, x2, 2, z, Blocks.GLASS_PANE);
        }
        c.fill(dx, 0, dz, dx, 2, dz, Canvas.air());
        if (type == BARRACKS) {
            c.door(dx, 0, dz, face, Blocks.OAK_DOOR, false);
        } else {
            c.door(dx, 0, dz, face, type == TOWN_HALL ? Blocks.DARK_OAK_DOOR : Blocks.OAK_DOOR, false);
        }
        c.set(mx, h, mz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        switch (type) {
            case BARRACKS -> {
                for (int i = 0; i < 6; i++) {
                    int bx = x1 + 1 + i * 2;
                    if (bx > x2 - 1) break;
                    c.set(bx, 0, z1 + 2, bed(Blocks.GRAY_BED, BedPart.FOOT));
                    c.set(bx, 0, z1 + 1, bed(Blocks.GRAY_BED, BedPart.HEAD));
                }
                c.set(x2 - 1, 0, z2 - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
                c.set(x1 + 1, 0, z2 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
            case SHOP -> {
                for (int i = 0; i < 4; i++) {
                    c.set(x1 + 1 + i * 2, 0, side == 0 ? z1 + 1 : z2 - 1, ModBlocks.DISPLAY_CASE.get().defaultBlockState()
                        .setValue(com.maniaccity.block.DisplayCaseBlock.KIND, i));
                }
                c.fill(x1 + 1, 0, mz, x2 - 1, 0, mz, Blocks.OAK_PLANKS);
                c.set(dx, 0, mz, Blocks.AIR);
            }
            case VILLA -> {
                // pool in the yard + luxury interior
                int py = side == 0 ? z1 - 3 : z2 + 1;
                if (py >= 1 && py + 2 < PLOT - 1) {
                    c.fill(x1 + 2, -2, py, x2 - 2, -1, py + 2, Blocks.WATER);
                    c.walls(x1 + 1, -1, py - 1, x2 - 1, -1, py + 3, Blocks.QUARTZ_BLOCK);
                }
                c.set(x1 + 2, 0, z1 + 2, bed(Blocks.RED_BED, BedPart.FOOT));
                c.set(x1 + 2, 0, z1 + 1, bed(Blocks.RED_BED, BedPart.HEAD));
                c.set(x2 - 2, 0, z2 - 2, Blocks.BOOKSHELF);
                c.set(mx, 0, mz, Blocks.CRAFTING_TABLE);
            }
            case CAFE -> {
                c.fill(x1 + 1, 0, z1 + 2, x2 - 1, 0, z1 + 2, Blocks.SMOOTH_QUARTZ);
                for (int x = x1 + 2; x <= x2 - 2; x += 3) {
                    c.set(x, 0, z2 - 2, Blocks.OAK_FENCE);
                    c.set(x, 1, z2 - 2, Blocks.WHITE_CARPET);
                }
                c.set(x1 + 1, 0, z1 + 1, Blocks.SMOKER);
                c.set(x2 - 1, 0, z1 + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
            case GARAGE -> {
                c.fill(x1 + 2, 0, dz, x2 - 2, 2, dz, Canvas.air());
                c.set(mx, 0, mz, ModBlocks.GARAGE_BAY.get().defaultBlockState());
                c.set(x1 + 1, 0, z1 + 1, Blocks.ANVIL);
                c.set(x2 - 1, 0, z1 + 1, Blocks.BLAST_FURNACE);
            }
            case CASINO -> {
                c.fill(x1, 3, z1, x2, 3, z1, Blocks.GOLD_BLOCK);
                c.fill(x1, 3, z2, x2, 3, z2, Blocks.GOLD_BLOCK);
                c.set(mx - 2, 0, mz, ModBlocks.CASINO_TABLE.get().defaultBlockState());
                c.set(mx + 2, 0, mz, ModBlocks.CASINO_TABLE.get().defaultBlockState());
                c.set(mx, 0, z1 + 1, Blocks.JUKEBOX);
            }
            case FARM -> {
                c.set(x1 + 1, 0, z1 + 1, Blocks.HAY_BLOCK);
                c.set(x1 + 2, 0, z1 + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                c.set(x2 - 2, 0, z1 + 2, bed(Blocks.BROWN_BED, BedPart.FOOT));
                c.set(x2 - 2, 0, z1 + 1, bed(Blocks.BROWN_BED, BedPart.HEAD));
            }
            case BRICKWORKS, STEELWORKS, SAWMILL -> {
                // a tall chimney with a smoking fire, furnaces and cauldrons
                int cx = type == SAWMILL ? x1 + 1 : x2 - 1, cz = z1 + 1;
                if (type != SAWMILL) {
                    c.fill(cx, 0, cz, cx, 12, cz, Blocks.BRICKS);
                    c.set(cx, 13, cz, Blocks.CAMPFIRE);
                }
                for (int i = 0; i < 3; i++) {
                    c.set(x1 + 2 + i * 2, 0, z1 + 1, type == SAWMILL ? Blocks.CRAFTING_TABLE.defaultBlockState()
                        : Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.SOUTH));
                }
                c.set(x1 + 1, 0, z2 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                c.set(x2 - 1, 0, z2 - 1, Blocks.CAULDRON);
                if (type == SAWMILL) c.fill(x1 + 1, 0, mz, x2 - 3, 1, mz, Blocks.OAK_LOG);
            }
            case POLICE_POST -> {
                c.fill(x1, 3, z1, x2, 3, z1, Blocks.BLUE_CONCRETE);
                c.fill(x1, 3, z2, x2, 3, z2, Blocks.BLUE_CONCRETE);
                c.set(x1 + 2, 0, mz, Blocks.OAK_PLANKS);
                c.set(x1 + 3, 0, mz, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH));
                c.set(x2 - 1, 0, z2 - 1, Blocks.CHEST.defaultBlockState());
                c.set(x1 + 1, 0, z2 - 1, Blocks.SMITHING_TABLE);
            }
            case FIRE_POST -> {
                c.fill(x1, 5, z1, x2, 5, z1, Blocks.WHITE_CONCRETE);
                c.fill(x1, 5, z2, x2, 5, z2, Blocks.WHITE_CONCRETE);
                c.set(x2 - 1, 0, z2 - 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                c.set(x1 + 1, 0, z1 + 1, Blocks.CHEST.defaultBlockState());
                c.fill(x1 + 2, 0, z2, x2 - 2, 2, z2, Canvas.air());      // the engine bay
                c.fill(x1 + 2, 2, z2, x2 - 2, 2, z2, Blocks.IRON_BARS);
            }
            case CLINIC -> {
                for (int i = 0; i < 3; i++) {
                    c.set(x1 + 1 + i * 3, 0, z1 + 2, bed(Blocks.WHITE_BED, BedPart.FOOT));
                    c.set(x1 + 1 + i * 3, 0, z1 + 1, bed(Blocks.WHITE_BED, BedPart.HEAD));
                }
                c.fill(x1, 3, z1, x2, 3, z1, Blocks.RED_CONCRETE);
                c.set(x2 - 1, 0, z2 - 1, Blocks.CHEST.defaultBlockState());
                c.set(x1 + 1, 0, z2 - 1, Blocks.BREWING_STAND);
            }
            case CHAPEL -> {
                for (int row = 0; row < 3; row++) {
                    for (int dx2 : new int[]{x1 + 1, x2 - 2}) {
                        c.set(dx2, 0, z1 + 2 + row * 2, Blocks.OAK_STAIRS.defaultBlockState());
                        c.set(dx2 + 1, 0, z1 + 2 + row * 2, Blocks.OAK_STAIRS.defaultBlockState());
                    }
                }
                c.set(mx, 0, z2 - 1, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH));
                c.set(mx, 0, z2 - 2, Blocks.CANDLE);
                c.set(mx, h + 2, mz, Blocks.BELL.defaultBlockState());
            }
            case MAST -> {
                // a cell mast on the roof: a shaft of iron bars, the antenna (the block the phones connect to) and a red light
                int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
                c.fill(cx, h + 2, cz, cx, h + 12, cz, Blocks.IRON_BARS);
                c.set(cx, h + 13, cz, ModBlocks.CELL_TOWER.get().defaultBlockState());
                c.set(cx, h + 14, cz, Blocks.REDSTONE_LAMP.defaultBlockState());
                c.set(x1 + 1, 0, z1 + 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.SOUTH));
            }
            case TOWN_HALL -> {
                int[] in = inside(type, side);
                c.set(in[0], 0, in[1], ModBlocks.MAYOR_DESK.get().defaultBlockState());
                c.set(in[0] + 1, 0, in[1], Blocks.LECTERN.defaultBlockState());
                c.set(in[0] - 1, 0, in[1], Blocks.LECTERN.defaultBlockState());
                Block banner = switch (prof.regime) {
                    case DEMOCRACY -> Blocks.BLUE_BANNER;
                    case REPUBLIC -> Blocks.GREEN_BANNER;
                    case MONARCHY -> Blocks.PURPLE_BANNER;
            case ANARCHY -> Blocks.BLACK_BANNER;
                    default -> Blocks.GRAY_BANNER;
                };
                c.fill(x1+2,-1,z1+2,x2-2,-1,z2-2,Blocks.POLISHED_DIORITE);
                c.fill(mx-1,-1,z1+2,mx+1,-1,z2-2,Blocks.RED_TERRACOTTA);
                for (int x : new int[]{x1+2,x2-2}) for (int z : new int[]{z1+2,z2-2}) {
                    if (Math.abs(x-in[0])+Math.abs(z-in[1])<2) continue;
                    c.set(x,0,z,Interiors.stairs(Blocks.DARK_OAK_STAIRS,x==x1+2 ? Direction.WEST : Direction.EAST));
                    c.set(x,4,z,Blocks.OCHRE_FROGLIGHT);
                }
                c.set(x1+1,0,z1+1,Blocks.CHISELED_BOOKSHELF);
                c.set(x2-1,0,z2-1,Blocks.CHISELED_BOOKSHELF);
                int[][] poles = switch (side) {
                    case 0 -> new int[][]{{x1, z2 + 2}, {x2, z2 + 2}};
                    case 2 -> new int[][]{{x1, z1 - 2}, {x2, z1 - 2}};
                    case 1 -> new int[][]{{x1 - 2, z1}, {x1 - 2, z2}};
                    default -> new int[][]{{x2 + 2, z1}, {x2 + 2, z2}};
                };
                for (int[] pole : poles) {
                    c.fill(pole[0], 0, pole[1], pole[0], 6, pole[1], Blocks.IRON_BARS);
                    c.set(pole[0], 7, pole[1], banner);
                }
            }
            default -> {
                c.set(x1 + 2, 0, z1 + 2, bed(Blocks.RED_BED, BedPart.FOOT));
                c.set(x1 + 2, 0, z1 + 1, bed(Blocks.RED_BED, BedPart.HEAD));
                c.set(x2 - 1, 0, z1 + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
                c.set(x2 - 1, 0, z1 + 2, Blocks.CRAFTING_TABLE);
            }
        }
    }
}

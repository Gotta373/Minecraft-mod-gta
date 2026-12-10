package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Detached houses: a floor plan with rooms and doors, furniture in every room, windows into rooms only, a pitched roof with gable
 * ends, chimney and a front garden. Styles 0..3 are variations of an ordinary house, 6 is a half-timbered German house,
 * 7 a shack. Styles 4 (abandoned) and 5 (panel block) live in Extras.
 */
public final class Homes {
    private Homes() {}

    public static final int OAK = 0, PLASTER = 1, BRICK = 2, MODERN = 3, ABANDONED = 4, PANEL = 5, GERMAN = 6, SHACK = 7;

    /** Materials of a style. */
    private record Mat(Block wall, Block frame, Block floor, Block ceiling, Block roofStair, Block roofBlock, Block door,
                       int kmax, int period, int phase) {}

    private static Mat mat(int style) {
        return switch (style) {
            case PLASTER -> new Mat(Blocks.WHITE_TERRACOTTA, Blocks.SPRUCE_LOG, Blocks.BIRCH_PLANKS, Blocks.BIRCH_PLANKS,
                Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.BIRCH_DOOR, 4, 4, 2);
            case BRICK -> new Mat(Blocks.BRICKS, Blocks.POLISHED_ANDESITE, Blocks.OAK_PLANKS, Blocks.OAK_PLANKS,
                Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS, Blocks.SPRUCE_DOOR, 5, 4, 2);
            case MODERN -> new Mat(Blocks.WHITE_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.WHITE_CONCRETE,
                Blocks.STONE_BRICK_STAIRS, Blocks.GRAY_CONCRETE, Blocks.DARK_OAK_DOOR, 0, 5, 1);
            case GERMAN -> new Mat(Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS,
                Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICKS, Blocks.SPRUCE_DOOR, 7, 3, 1);
            case SHACK -> new Mat(Blocks.SPRUCE_PLANKS, Blocks.OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS,
                Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE, Blocks.OAK_DOOR, 0, 5, 2);
            default -> new Mat(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS,
                Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.OAK_DOOR, 4, 4, 2);
        };
    }

    // ---------------------------------------------------------------- plan
    public static HousePlan plan(CityInfo info, CityLayout.House h) {
        return new HousePlan(h.w(), h.d(), info.seed() * 31L + h.x() * 73856093L + h.z() * 19349663L);
    }

    public static int frontDoorX(CityInfo info, CityLayout.House h) {
        return h.x() + plan(info, h).frontX;
    }

    /** Where a resident's day starts and ends: the middle of the living room. */
    public static BlockPos homeSpot(CityLayout layout, CityLayout.House h) {
        HousePlan p = plan(layout.info(), h);
        HousePlan.Room liv = p.living();
        return layout.abs(h.x() + liv.cx(), 0, h.z() + liv.cz());
    }

    /** Free floor right inside the front door, where a resident appears. */
    public static BlockPos entrance(CityLayout layout, CityLayout.House h, int k) {
        HousePlan p = plan(layout.info(), h);
        return layout.abs(h.x() + p.frontX + (k % 3) - 1, 0, h.z() + 1);
    }

    // ---------------------------------------------------------------- the house
    public static void house(Canvas c, CityLayout.House h) {
        if (h.style() == ABANDONED) { Extras.abandoned(c, h); return; }
        if (h.style() == PANEL) { Extras.khrushchyovka(c, h); return; }
        int w = h.w(), d = h.d(), x0 = h.x(), z0 = h.z(), style = h.style();
        int wealth = c.wealthAt(x0, z0);
        Mat m = mat(style);
        HousePlan p = plan(c.info, h);

        // floor and ceiling
        c.fill(x0, -1, z0, x0 + w - 1, -1, z0 + d - 1, m.floor());
        // walls: the outer ring and the partitions, all from the plan
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            int cell = p.cell[x][z];
            if (cell >= 0) continue;
            boolean outer = x == 0 || z == 0 || x == w - 1 || z == d - 1;
            Block b = m.wall();
            if (style == SHACK) {
                double r = c.rnd(x0 + x, z0 + z, 3);
                b = r < 0.15 ? Blocks.COBBLESTONE : r < 0.4 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS;
            }
            if (!outer && style == GERMAN) b = Blocks.WHITE_TERRACOTTA;
            c.fill(x0 + x, 0, z0 + z, x0 + x, 3, z0 + z, b);
        }
        // frame: corner posts everywhere, a timber lattice on the German houses
        for (int[] k : new int[][]{{0, 0}, {w - 1, 0}, {0, d - 1}, {w - 1, d - 1}}) {
            c.fill(x0 + k[0], 0, z0 + k[1], x0 + k[0], 3, z0 + k[1], log(m.frame(), Direction.Axis.Y));
        }
        if (style == GERMAN) timber(c, m, x0, z0, w, d);
        if (style == BRICK) {
            c.fill(x0, 0, z0, x0 + w - 1, 0, z0, Blocks.STONE_BRICKS);               // a plinth
            c.fill(x0, 0, z0 + d - 1, x0 + w - 1, 0, z0 + d - 1, Blocks.STONE_BRICKS);
        }
        // windows, only where a room is behind them; the cells just inside get curtains once the rooms are furnished
        List<int[]> curtains = windows(c, p, m, style, x0, z0, w, d);
        // ceiling over everything, rooms are 4 high (y 0..3)
        if (style == SHACK) {
            c.fill(x0 - 1, 4, z0 - 1, x0 + w, 4, z0 + d, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB.defaultBlockState());
        } else {
            c.fill(x0, 4, z0, x0 + w - 1, 4, z0 + d - 1, m.ceiling());
            c.walls(x0, 4, z0, x0 + w - 1, 4, z0 + d - 1, style == GERMAN ? log(m.frame(), Direction.Axis.X) : m.wall().defaultBlockState());
        }
        if (style == MODERN) modernRoof(c, m, x0, z0, w, d); else if (style != SHACK) gable(c, m, x0, z0, w, d);

        // doors: the front door and the doors between rooms
        int fx = x0 + p.frontX;
        c.fill(fx, 0, z0, fx, 2, z0, Canvas.air());
        c.door(fx, 0, z0, Direction.NORTH, m.door(), false);
        for (int x = 1; x < w - 1; x++) for (int z = 1; z < d - 1; z++) {
            if (p.cell[x][z] != HousePlan.DOOR) continue;
            boolean acrossX = p.isRoom(x - 1, z) && p.isRoom(x + 1, z);
            c.fill(x0 + x, 0, z0 + z, x0 + x, 1, z0 + z, Canvas.air());
            HousePlan.Room a = p.rooms.get(p.cell[acrossX ? x - 1 : x][acrossX ? z : z - 1]);
            HousePlan.Room b = p.rooms.get(p.cell[acrossX ? x + 1 : x][acrossX ? z : z + 1]);
            boolean real = a.kind == Interiors.Kind.BEDROOM || b.kind == Interiors.Kind.BEDROOM
                || a.kind == Interiors.Kind.BATH || b.kind == Interiors.Kind.BATH;
            if (real) c.door(x0 + x, 0, z0 + z, acrossX ? Direction.WEST : Direction.NORTH, Blocks.BIRCH_DOOR, false);
        }

        // furniture room by room, never in the way of a door
        List<int[]> keep = new ArrayList<>();
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            if (p.cell[x][z] != HousePlan.DOOR) continue;
            for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
                keep.add(new int[]{x + dir.getStepX(), z + dir.getStepZ()});
            }
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = 1; dz <= 2; dz++) keep.add(new int[]{p.frontX + dx, dz});   // entrance
        keep.add(new int[]{1, 2});                                                  // cellar hatch (Extras.basement)
        keep.add(new int[]{1, 3});
        boolean curtained = wealth >= 1 && style != SHACK;
        if (curtained) for (int[] cu : curtains) keep.add(new int[]{cu[0], cu[1]});   // the floor behind a curtain stays free
        List<int[]> kw = new ArrayList<>();
        for (HousePlan.Room r : p.rooms) {
            kw.clear();
            for (int[] k : keep) kw.add(new int[]{x0 + k[0], z0 + k[1]});
            Interiors.furnish(c, r.kind, x0 + r.x1, z0 + r.z1, x0 + r.x2, z0 + r.z2, 0, 3, wealth, c.info.seed() + r.id * 131L + x0 * 7L + z0, kw);
        }

        if (curtained) {
            int h1 = 2;
            for (int[] cu : curtains) {
                Direction out = cu[2] == 0 ? Direction.NORTH : cu[2] == 1 ? Direction.SOUTH : cu[2] == 2 ? Direction.WEST : Direction.EAST;
                Direction along = cu[2] < 2 ? Direction.EAST : Direction.SOUTH;
                Interiors.curtain(c, x0 + cu[0], z0 + cu[1], 1, h1, out.getOpposite(), along, cu[3], cu[4], cu[5], cu[6] == 1);
            }
        }
        garden(c, m, style, wealth, x0, z0, w, d, fx);
        c.set(x0 + w / 2 + 2, 0, z0 - 1, ModBlocks.PROPERTY_SIGN.get());
        Extras.basement(c, h, false, 2);
    }

    private static BlockState log(Block b, Direction.Axis axis) {
        BlockState st = b.defaultBlockState();
        // not every frame material is a pillar (polished andesite, concrete): those have no axis
        return st.hasProperty(RotatedPillarBlock.AXIS) ? st.setValue(RotatedPillarBlock.AXIS, axis) : st;
    }

    /** Half-timbering: dark beams top and bottom, a post every few blocks. */
    private static void timber(Canvas c, Mat m, int x0, int z0, int w, int d) {
        for (int x = 3; x < w - 1; x += m.period()) {
            c.fill(x0 + x, 0, z0, x0 + x, 3, z0, log(m.frame(), Direction.Axis.Y));
            c.fill(x0 + x, 0, z0 + d - 1, x0 + x, 3, z0 + d - 1, log(m.frame(), Direction.Axis.Y));
        }
        for (int z = 3; z < d - 1; z += m.period()) {
            c.fill(x0, 0, z0 + z, x0, 3, z0 + z, log(m.frame(), Direction.Axis.Y));
            c.fill(x0 + w - 1, 0, z0 + z, x0 + w - 1, 3, z0 + z, log(m.frame(), Direction.Axis.Y));
        }
        for (int y : new int[]{0, 3}) {
            c.fill(x0 + 1, y, z0, x0 + w - 2, y, z0, log(m.frame(), Direction.Axis.X));
            c.fill(x0 + 1, y, z0 + d - 1, x0 + w - 2, y, z0 + d - 1, log(m.frame(), Direction.Axis.X));
            c.fill(x0, y, z0 + 1, x0, y, z0 + d - 2, log(m.frame(), Direction.Axis.Z));
            c.fill(x0 + w - 1, y, z0 + 1, x0 + w - 1, y, z0 + d - 2, log(m.frame(), Direction.Axis.Z));
        }
    }

    /**
     * Glass in the walls. Returns the curtain cells just inside each window as {x, z, side, index in the window, width,
     * colour, open} in house-local coordinates.
     */
    private static List<int[]> windows(Canvas c, HousePlan p, Mat m, int style, int x0, int z0, int w, int d) {
        List<int[]> curtains = new ArrayList<>();
        int wd = style == MODERN ? 3 : 2;
        int h1 = style == SHACK ? 1 : 2;
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        for (int side = 0; side < 4; side++) {
            int len = side < 2 ? w : d;
            for (int t = 2; t + wd <= len - 3; t++) {
                if ((t % m.period()) != m.phase() % m.period()) continue;
                boolean ok = true;
                for (int i = 0; i < wd && ok; i++) {
                    int tx = t + i;
                    ok = switch (side) {
                        case 0 -> p.isRoom(tx, 1) && Math.abs(tx - p.frontX) > 1;
                        case 1 -> p.isRoom(tx, d - 2);
                        case 2 -> p.isRoom(1, tx);
                        default -> p.isRoom(w - 2, tx);
                    };
                }
                if (!ok) continue;
                int color = (int) (c.rnd(x0 + t, z0 + side, 55) * 6);
                int open = c.rnd(x0 + t, z0 + side, 77) < 0.7 ? 1 : 0;
                for (int i = 0; i < wd; i++) {
                    int tx = t + i;
                    int x = side == 2 ? 0 : side == 3 ? w - 1 : tx, z = side == 0 ? 0 : side == 1 ? d - 1 : tx;
                    c.fill(x0 + x, 1, z0 + z, x0 + x, h1, z0 + z, pane);
                    int ix = side == 2 ? 1 : side == 3 ? w - 2 : tx, iz = side == 0 ? 1 : side == 1 ? d - 2 : tx;
                    curtains.add(new int[]{ix, iz, side, i, wd, color, open});
                    if (style == GERMAN || style == OAK) {                               // a flower box under the window
                        Direction out = side == 0 ? Direction.NORTH : side == 1 ? Direction.SOUTH : side == 2 ? Direction.WEST : Direction.EAST;
                        c.set(x0 + x + out.getStepX(), 0, z0 + z + out.getStepZ(), Blocks.POTTED_RED_TULIP);
                    }
                }
            }
        }
        return curtains;
    }

    /** Gable roof with the ridge along x: stairs climb one block per row, flat on top once the style's height is reached. */
    private static void gable(Canvas c, Mat m, int x0, int z0, int w, int d) {
        int kmax = Math.min(m.kmax(), (d + 1) / 2);
        for (int z = z0 - 1; z <= z0 + d; z++) {
            int kn = z - z0 + 1, ks = z0 + d - z;
            int k = Math.min(kn, ks);
            for (int x = x0 - 1; x <= x0 + w; x++) {
                if (k >= kmax) c.set(x, 4 + kmax - 1, z, m.roofBlock());
                else c.set(x, 4 + k, z, Interiors.stairs(m.roofStair(), kn <= ks ? Direction.SOUTH : Direction.NORTH));
            }
            // gable ends: wall up to the underside of the roof
            int top = 4 + Math.min(k, kmax - 1);
            for (int y = 5; y < top; y++) {
                if (z < z0 || z > z0 + d - 1) continue;
                c.set(x0, y, z, m.wall());
                c.set(x0 + w - 1, y, z, m.wall());
            }
        }
        // attic windows in the gables
        int mid = z0 + d / 2;
        if (4 + kmax - 1 >= 7) {
            c.fill(x0, 5, mid, x0, 6, mid, Blocks.GLASS_PANE);
            c.fill(x0 + w - 1, 5, mid, x0 + w - 1, 6, mid, Blocks.GLASS_PANE);
        } else if (kmax >= 3) {
            c.set(x0, 5, mid, Blocks.GLASS_PANE);
            c.set(x0 + w - 1, 5, mid, Blocks.GLASS_PANE);
        }
        // chimney with a smoking campfire
        int cx = x0 + w - 3, cz = z0 + 3;
        int k = Math.min(cz - z0 + 1, z0 + d - cz);
        int ry = 4 + Math.min(k, kmax - 1);
        c.fill(cx, 4, cz, cx, ry + 2, cz, Blocks.BRICKS);
        c.set(cx, ry + 3, cz, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
    }

    private static void modernRoof(Canvas c, Mat m, int x0, int z0, int w, int d) {
        c.walls(x0, 5, z0, x0 + w - 1, 5, z0 + d - 1, m.roofBlock());
        c.fill(x0 + w / 2 - 1, 5, z0 - 1, x0 + w / 2 + 1, 5, z0 - 1, Blocks.SMOOTH_STONE_SLAB);   // porch roof
        c.fill(x0 + w / 2 - 1, 4, z0 - 1, x0 + w / 2 + 1, 4, z0 - 1, Blocks.SMOOTH_STONE_SLAB);
    }

    private static void garden(Canvas c, Mat m, int style, int wealth, int x0, int z0, int w, int d, int fx) {
        // path to the street and lamps at the door
        c.fill(fx, -1, z0 - 3, fx, -1, z0 - 1, Blocks.DIRT_PATH);
        if (style != SHACK) {
            c.set(fx - 1, 0, z0 - 1, Blocks.OAK_FENCE);
            c.set(fx - 1, 1, z0 - 1, Blocks.LANTERN);
            c.set(fx + 1, 0, z0 - 1, Blocks.OAK_FENCE);
            c.set(fx + 1, 1, z0 - 1, Blocks.LANTERN);
        }
        if (wealth >= 1 && style != SHACK) {
            for (int x = x0 - 1; x <= x0 + w; x++) {                                // front fence with a gap at the path
                if (Math.abs(x - fx) <= 1) continue;
                c.set(x, 0, z0 - 3, Blocks.OAK_FENCE);
            }
            c.set(fx - 1, 0, z0 - 3, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
            c.set(fx + 1, 0, z0 - 3, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
        }
        // flowers along the front wall, a tree at the back corner
        Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.RED_TULIP};
        for (int x = x0; x < x0 + w; x += 2) {
            if (Math.abs(x - fx) <= 1) continue;
            double r = c.rnd(x, z0, 91);
            if (r < 0.7) c.set(x, 0, z0 - 1, flowers[(int) (r * 7) % flowers.length]);
        }
        if (wealth >= 1) tree(c, x0 - 2, z0 + d - 1, style == GERMAN);
        if (wealth >= 2) tree(c, x0 + w, z0 + d - 1, false);
        if (wealth == 0) {                                                          // junk in the yard
            // never on the path to the door (it stood right in front of it when the door was at x0 + 2)
            int bx = Math.abs(x0 + 2 - fx) > 1 ? x0 + 2 : x0 + w - 3;
            if (Math.abs(bx - fx) > 1) c.set(bx, 0, z0 - 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            c.set(x0 + w - 3, 0, z0 + d + 1, Blocks.CAULDRON);
        }
    }

    /** Small garden tree: trunk of four, a ball of leaves. */
    static void tree(Canvas c, int x, int z, boolean birch) {
        Block log = birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
        BlockState lv = (birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        c.fill(x, 0, z, x, 3, z, log);
        c.fill(x - 2, 3, z - 2, x + 2, 4, z + 2, lv);
        c.fill(x - 1, 5, z - 1, x + 1, 5, z + 1, lv);
        c.fill(x, 3, z, x, 4, z, log);
    }
}

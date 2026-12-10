package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Huge non-square city street network:
 * - Standard roads: 7 blocks wide (2 full 3-block lanes + dashed yellow centerline).
 * - Central East-West 4-Lane Boulevard (road index 4): 11 blocks wide with FOUR full 2-block-wide asphalt lanes
 *   (2 lanes westbound [p-2..p-1], [p+1..p+2] + central median [p+3] + 2 lanes eastbound [p+4..p+5], [p+7..p+8]),
 *   drawn in a dedicated final pass so vertical intersections never cut or narrow the boulevard lanes.
 * - Wide 2-block polished sidewalks around every lot with street lamps, trees, benches and trash cans!
 */
public final class Streets {
    private Streets() {}

    private static final int S = CityInfo.SIZE;
    public static final int ROADS = CityLayout.GRID + 1;
    private static final int PITCH = CityLayout.PITCH; // 46
    private static final int ROAD = CityLayout.ROAD;   // 7
    private static final int BOULEVARD = 5, BP = BOULEVARD * PITCH;

    public static void build(Canvas c) {
        CityLayout l = CityLayout.of(c.info);
        BlockState asphalt = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState line = Blocks.YELLOW_CONCRETE.defaultBlockState();
        BlockState white = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState walk = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState median = Blocks.STONE_BRICK_SLAB.defaultBlockState();

        // Pass 1: 2-block-wide polished sidewalks framing every active lot
        for (int row = 0; row < CityLayout.GRID; row++) {
            for (int col = 0; col < CityLayout.GRID; col++) {
                if (!l.hasLot(col, row)) continue;
                int x0 = ROAD + PITCH * col, z0 = ROAD + PITCH * row;
                int x1 = x0 + CityLayout.LOT - 1, z1 = z0 + CityLayout.LOT - 1;
                c.fill(x0, -1, z0, x1, -1, z0 + 1, walk);
                c.fill(x0, -1, z1 - 1, x1, -1, z1, walk);
                c.fill(x0, -1, z0, x0 + 1, -1, z1, walk);
                c.fill(x1 - 1, -1, z0, x1, -1, z1, walk);
            }
        }

        // Pass 2: Vertical 7-block-wide 2-lane streets
        for (int i = 0; i < ROADS; i++) {
            int p = PITCH * i;
            for (int k = 0; k < CityLayout.GRID; k++) {
                int u0 = PITCH * k + ROAD;
                int u1 = u0 + CityLayout.LOT - 1;
                boolean vActive = l.hasLot(i - 1, k) || l.hasLot(i, k);
                if (!vActive) continue;
                c.fill(p, -1, u0 - ROAD, p + ROAD - 1, -1, u1 + ROAD, asphalt);
                for (int t = u0 + 4; t <= u1 - 4; t += 4) c.fill(p + 3, -1, t, p + 3, -1, t + 1, line);
                for (int e : new int[]{u0 + 1, u1 - 3}) {
                    for (int d = 0; d < 3; d++) for (int off : new int[]{1, 3, 5}) c.set(p + off, -1, e + d, white);
                }
                int near = p - 1, far = p + ROAD;
                for (int off : new int[]{7, 19, 31}) {
                    if (l.hasLot(i - 1, k)) lamp(c, near, u0 + off);
                    if (l.hasLot(i, k)) lamp(c, far, u0 + off);
                }
                for (int off : new int[]{13, 25}) {
                    if (l.hasLot(i - 1, k)) tree(c, near, u0 + off);
                    if (l.hasLot(i, k)) tree(c, far, u0 + off);
                }
                if (l.hasLot(i - 1, k)) {
                    bench(c, near - 1, u0 + 17, Direction.EAST);
                    trash(c, near - 1, u0 + 19);
                    hydrant(c, near, u0 + 5);
                    planter(c, near - 1, u0 + 29, i + k);
                    trafficLight(c, near, k == BOULEVARD ? BP + 9 : u0);
                }
                if (l.hasLot(i, k)) {
                    bench(c, far + 1, u0 + 21, Direction.WEST);
                    trash(c, far + 1, u0 + 23);
                    planter(c, far + 1, u0 + 9, i + k + 2);
                    trafficLight(c, far, k == BOULEVARD - 1 ? BP - 3 : u1);
                }
                c.set(p + 1, -1, u0 + 20, Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(TrapDoorBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
            }
        }

        // Pass 3: Horizontal standard 7-block 2-lane streets (i != 4)
        for (int i = 0; i < ROADS; i++) {
            if (i == BOULEVARD) continue;
            int p = PITCH * i;
            for (int k = 0; k < CityLayout.GRID; k++) {
                int u0 = PITCH * k + ROAD;
                int u1 = u0 + CityLayout.LOT - 1;
                boolean hActive = l.hasLot(k, i - 1) || l.hasLot(k, i);
                if (!hActive) continue;
                c.fill(u0 - ROAD, -1, p, u1 + ROAD, -1, p + ROAD - 1, asphalt);
                for (int t = u0 + 4; t <= u1 - 4; t += 4) c.fill(t, -1, p + 3, t + 1, -1, p + 3, line);
                for (int e : new int[]{u0 + 1, u1 - 3}) {
                    for (int d = 0; d < 3; d++) for (int off : new int[]{1, 3, 5}) c.set(e + d, -1, p + off, white);
                }
                int near = p - 1, far = p + ROAD;
                for (int off : new int[]{7, 19, 31}) {
                    if (l.hasLot(k, i - 1)) lamp(c, u0 + off, near);
                    if (l.hasLot(k, i)) lamp(c, u0 + off, far);
                }
                for (int off : new int[]{13, 25}) {
                    if (l.hasLot(k, i - 1)) tree(c, u0 + off, near);
                    if (l.hasLot(k, i)) tree(c, u0 + off, far);
                }
                if (l.hasLot(k, i - 1)) { bench(c, u0 + 17, near - 1, Direction.SOUTH); trash(c, u0 + 19, near - 1); }
                if (l.hasLot(k, i)) { bench(c, u0 + 21, far + 1, Direction.NORTH); trash(c, u0 + 23, far + 1); }
            }
        }

        // Pass 4 (FINAL): Grand 4-Lane Central Boulevard at i == 4 (11 blocks wide: 2+1+2 + median + 2+1+2)
        // Drawn last and cleared above y=0..6 so every single one of the 4 lanes is unmistakably 2 full blocks wide!
        int bp = BP;
        for (int k = 0; k < CityLayout.GRID; k++) {
            int u0 = PITCH * k + ROAD;
            int u1 = u0 + CityLayout.LOT - 1;
            boolean hActive = l.hasLot(k, 4) || l.hasLot(k, 5);
            if (!hActive) continue;
            // Clear any overlapping vertical street furniture from the widened boulevard apron
            c.fill(u0 - ROAD, 0, bp - 2, u1 + ROAD, 6, bp + 8, Canvas.air());
            // Full 11-block asphalt deck:
            // Lane 1 (WB outer): bp-2, bp-1 (2 blocks)
            // Divider: bp (dashed white)
            // Lane 2 (WB inner): bp+1, bp+2 (2 blocks)
            // Median: bp+3 (yellow + low slab + central lamps)
            // Lane 3 (EB inner): bp+4, bp+5 (2 blocks)
            // Divider: bp+6 (dashed white)
            // Lane 4 (EB outer): bp+7, bp+8 (2 blocks)
            c.fill(u0 - ROAD, -1, bp - 2, u1 + ROAD, -1, bp + 8, asphalt);
            for (int t = u0 + 4; t <= u1 - 4; t += 5) {
                c.fill(t, -1, bp, t + 1, -1, bp, white);
                c.fill(t, -1, bp + 6, t + 1, -1, bp + 6, white);
            }
            c.fill(u0 + 4, -1, bp + 3, u1 - 4, -1, bp + 3, line);
            c.fill(u0 + 5, 0, bp + 3, u1 - 5, 0, bp + 3, median);
            for (int off : new int[]{10, 20, 30}) lamp(c, u0 + off, bp + 3);
            if (l.hasLot(k, 4)) busStop(c, u0 + 14, bp - 3, Direction.SOUTH);
            if (l.hasLot(k, 5)) busStop(c, u0 + 24, bp + 9, Direction.NORTH);
            for (int e : new int[]{u0 + 1, u1 - 3}) {
                for (int d = 0; d < 3; d++) {
                    for (int off : new int[]{-2, -1, 1, 2, 4, 5, 7, 8}) c.set(e + d, -1, bp + off, white);
                }
            }
        }
    }


    private static void trafficLight(Canvas c, int x, int z) {
        if (x < 0 || z < 0 || x >= S || z >= S) return;
        c.fill(x, 0, z, x, 4, z, Blocks.IRON_BARS);
        c.set(x, 5, z, Blocks.BLACK_CONCRETE);
        c.set(x, 6, z, Blocks.LIME_CONCRETE);
        c.set(x, 7, z, Blocks.RED_CONCRETE);
    }

    /** Move only the 0.12 generation remnant, leaving any player-built replacement alone. */
    public static void repairSignals(ServerLevel level, CityInfo city, BlockPos visitor) {
        if (Math.abs(visitor.getZ() - city.oz() - BP) > 150) return;
        CityLayout layout = CityLayout.of(city);
        for (int i = 0; i < ROADS; i++) {
            int px = i * PITCH;
            if (Math.abs(city.ox() + px - visitor.getX()) > 150) continue;
            if (layout.hasLot(i, BOULEVARD - 1)) repairSignal(level, city, px + ROAD, BP - 1, BP - 3);
            if (layout.hasLot(i - 1, BOULEVARD)) repairSignal(level, city, px - 1, BP + ROAD, BP + 9);
        }
    }

    private static void repairSignal(ServerLevel level, CityInfo city, int x, int oldZ, int newZ) {
        BlockPos old = new BlockPos(city.ox() + x, city.gy(), city.oz() + oldZ);
        BlockPos at = old.offset(0, 0, newZ - oldZ);
        if (!level.isLoaded(old) || !level.isLoaded(at) || !level.getBlockState(old.above(7)).is(Blocks.RED_CONCRETE)
            || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) return;
        for (int y = 0; y < 7; y++) if (!level.isEmptyBlock(old.above(y))) return;
        for (int y = 0; y <= 7; y++) if (!level.isEmptyBlock(at.above(y))) return;
        Canvas c = new Canvas(level, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(at, at.above(7)), city);
        trafficLight(c, x, newZ);
        level.removeBlock(old.above(7), false);
    }

    private static void hydrant(Canvas c, int x, int z) {
        if (x < 0 || z < 0 || x >= S || z >= S) return;
        c.set(x, 0, z, Blocks.RED_TERRACOTTA);
        c.set(x, 1, z, Blocks.IRON_TRAPDOOR);
    }

    private static void planter(Canvas c, int x, int z, int salt) {
        if (x < 1 || z < 1 || x >= S - 1 || z >= S - 1) return;
        c.set(x, 0, z, Blocks.GRASS_BLOCK);
        Block[] fl = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.BLUE_ORCHID, Blocks.AZURE_BLUET};
        c.set(x, 1, z, fl[Math.floorMod(salt, fl.length)]);
    }

    private static void busStop(Canvas c, int x, int z, Direction facingRoad) {
        if (x < 2 || z < 2 || x >= S - 6 || z >= S - 2) return;
        int backZ = facingRoad == Direction.SOUTH ? z - 1 : z + 1;
        c.fill(x, 0, backZ, x + 4, 2, backZ, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        c.fill(x, 0, backZ, x, 2, backZ, Blocks.IRON_BARS);
        c.fill(x + 4, 0, backZ, x + 4, 2, backZ, Blocks.IRON_BARS);
        c.fill(x, 3, Math.min(z, backZ), x + 4, 3, Math.max(z, backZ), Blocks.SMOOTH_STONE_SLAB);
        c.set(x + 1, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facingRoad.getOpposite()));
        c.set(x + 2, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facingRoad.getOpposite()));
        c.set(x + 3, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facingRoad.getOpposite()));
        c.set(x + 2, 2, z, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
    }

    private static void lamp(Canvas c, int x, int z) {
        if (x < 0 || z < 0 || x >= S || z >= S) return;
        c.fill(x, 0, z, x, 3, z, Blocks.COBBLESTONE_WALL);
        c.set(x, 4, z, Blocks.LANTERN);
    }

    private static void bench(Canvas c, int x, int z, Direction facingRoad) {
        if (x < 0 || z < 0 || x >= S || z >= S) return;
        c.set(x, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facingRoad.getOpposite()));
    }

    private static void trash(Canvas c, int x, int z) {
        if (x < 0 || z < 0 || x >= S || z >= S) return;
        c.set(x, 0, z, Blocks.CAULDRON);
    }

    private static void tree(Canvas c, int x, int z) {
        if (x < 0 || z < 0 || x >= S || z >= S) return;
        Block log = Blocks.OAK_LOG;
        BlockState lv = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        c.fill(x, 0, z, x, 3, z, log);
        c.fill(x - 1, 3, z - 1, x + 1, 4, z + 1, lv);
        c.fill(x, 5, z, x, 5, z, lv);
        c.set(x, 3, z, log);
        c.set(x, 4, z, log);
    }
}

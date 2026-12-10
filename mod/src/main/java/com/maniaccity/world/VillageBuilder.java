package com.maniaccity.world;

import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Builds an atmospheric 88x88 Maniac City rural village (NOT vanilla Minecraft villager houses):
 * - Cross-shaped gravel/dirt rural roads with wooden lamp posts on both sides.
 * - Central village square with stone well & benches (or campfire + gang flag + barricades in bandit villages!).
 * - Log & plank cottages with pitched roofs, porches, lanterns, village shop, barn, fenced gardens, and trees.
 */
public final class VillageBuilder {
    private VillageBuilder() {}

    private static final int S = VillageStructure.SIZE; // 88
    // The two beds in each cottage, including the one behind the outlaw lookout.
    private static final int[][] CABINS = {{10,10},{12,26},{68,25},{10,52},{26,64},{56,68}};
    public static int[] bedFor(int i) {
        int[] a = CABINS[Math.floorMod(i,12)/2];
        return new int[]{a[0]+2, a[1]+5+(i&1)*2};
    }

    public static void build(Canvas c, int kind, long seed) {
        boolean bandit = (kind == 2);

        // 1. Level clearing (gentle rounded-corner 88x88 footprint)
        c.fill(2, -8, 2, S - 3, -2, S - 3, Blocks.DIRT);
        c.fill(2, -1, 2, S - 3, -1, S - 3, Blocks.GRASS_BLOCK);
        c.fill(2, 0, 2, S - 3, 24, S - 3, Canvas.air());

        // 2. Cross-shaped rural road (x=41..46 and z=41..46, 6 blocks wide) + central square (36..51)
        for (int x = 2; x <= S - 3; x++) {
            for (int z = 41; z <= 46; z++) roadTile(c, x, z, bandit);
        }
        for (int z = 2; z <= S - 3; z++) {
            for (int x = 41; x <= 46; x++) roadTile(c, x, z, bandit);
        }
        c.fill(36, -1, 36, 51, -1, 51, bandit ? Blocks.COARSE_DIRT : Blocks.COBBLESTONE);
        c.fill(38, -1, 38, 49, -1, 49, bandit ? Blocks.GRAVEL : Blocks.STONE_BRICKS);

        // Street lamps along both sides of the rural roads
        for (int p : new int[]{10, 24, 62, 76}) {
            lamp(c, p, 40);
            lamp(c, p, 47);
            lamp(c, 40, p);
            lamp(c, 47, p);
        }

        // Add snack bars along the roads (only in peaceful villages)
        if (!bandit) {
            snackBar(c, 10, 38, Direction.SOUTH);
            snackBar(c, 76, 38, Direction.NORTH);
            snackBar(c, 38, 10, Direction.EAST);
            snackBar(c, 38, 76, Direction.WEST);
        }

        // 3. Central Square centerpiece
        if (bandit) {
            // Bandit village center: campfire, gang flag, wooden crates & barricades at entrances!
            c.fill(42, 0, 42, 45, 0, 45, Blocks.COBBLESTONE_SLAB);
            c.set(43, 0, 43, Blocks.CAMPFIRE);
            c.set(44, 0, 44, Blocks.CAMPFIRE);
            c.set(44, 0, 40, ModBlocks.GANG_FLAG.get());
            c.set(40, 0, 44, Blocks.BARREL);
            c.set(41, 0, 44, Blocks.BARREL);
            c.set(40, 1, 44, Blocks.BARREL);
            // Roadblock barricades at N, S, E, W entrances
            barricade(c, 41, 6, true);
            barricade(c, 41, S - 8, true);
            barricade(c, 6, 41, false);
            barricade(c, S - 8, 41, false);
            // Wooden watchtower in NE corner of square
            watchtower(c, 52, 28);
        } else {
            // Peaceful / craft village center: stone well + benches + village payphone + ATM
            c.fill(42, -2, 42, 45, -1, 45, Blocks.WATER);
            c.fill(42, -1, 42, 45, -1, 45, Blocks.IRON_TRAPDOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP)
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.WATERLOGGED, true));
            c.walls(41, 0, 41, 46, 0, 46, Blocks.COBBLESTONE);
            c.fill(41, 1, 41, 41, 3, 41, Blocks.OAK_FENCE);
            c.fill(46, 1, 41, 46, 3, 41, Blocks.OAK_FENCE);
            c.fill(41, 1, 46, 41, 3, 46, Blocks.OAK_FENCE);
            c.fill(46, 1, 46, 46, 3, 46, Blocks.OAK_FENCE);
            c.fill(41, 4, 41, 46, 4, 46, Blocks.SPRUCE_SLAB);
            c.set(43, 3, 43, Blocks.LANTERN);
            // Wooden benches facing the well
            bench(c, 38, 43, Direction.EAST);
            bench(c, 38, 44, Direction.EAST);
            bench(c, 49, 43, Direction.WEST);
            bench(c, 49, 44, Direction.WEST);
            c.set(49, 0, 38, ModBlocks.PAYPHONE.get());
            // Add ATM near the square
            c.atm(38, 0, 38, Direction.EAST);
        }

        // 4. Rural Buildings in the 4 quadrants
        // NW quadrant: Cozy Log Cabin + Fenced Garden
        cabin(c, 10, 10, 13, 11, Direction.SOUTH, Blocks.SPRUCE_LOG, Blocks.OAK_PLANKS, Blocks.SPRUCE_STAIRS, bandit);
        garden(c, 26, 12, 10, 12);
        cabin(c, 12, 26, 11, 10, Direction.EAST, Blocks.OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, bandit);

        // NE quadrant: Village General Store (Магазин) + Cottage
        shop(c, 54, 10, 14, 11, bandit);
        cabin(c, 68, 25, 11, 11, Direction.WEST, Blocks.SPRUCE_LOG, Blocks.BIRCH_PLANKS, Blocks.SPRUCE_STAIRS, bandit);

        // SW quadrant: Two Rural Cottages
        cabin(c, 10, 52, 13, 11, Direction.NORTH, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.SPRUCE_STAIRS, bandit);
        cabin(c, 26, 64, 11, 11, Direction.NORTH, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, bandit);

        // SE quadrant: Wooden Barn / Garage + Cottage
        barn(c, 54, 52, 16, 12);
        cabin(c, 56, 68, 13, 10, Direction.NORTH, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.SPRUCE_STAIRS, bandit);

        // Walkways from porches to the crossroads. Workshop faces the southern lane.
        c.fill(15,-1,21,17,-1,24, Blocks.GRAVEL);
        c.fill(15,-1,23,43,-1,24, Blocks.GRAVEL);
        c.fill(23,-1,30,41,-1,32, Blocks.GRAVEL);
        c.fill(59,-1,21,61,-1,41, Blocks.GRAVEL);
        c.fill(61,-1,29,67,-1,31, Blocks.GRAVEL);
        c.fill(15,-1,47,17,-1,51, Blocks.GRAVEL);
        c.fill(30,-1,47,32,-1,63, Blocks.GRAVEL);
        c.fill(60,-1,47,62,-1,51, Blocks.GRAVEL);
        c.fill(50,-1,48,51,-1,66, Blocks.GRAVEL);
        c.fill(50,-1,66,63,-1,67, Blocks.GRAVEL);
        c.set(56,0,56, Blocks.ANVIL);
        c.set(56,0,57, Blocks.SMITHING_TABLE);
        c.set(66,0,54, Blocks.BLAST_FURNACE);
        if (kind == 0) {
            garden(c, 10,65,10,9);
            c.fill(22,0,67,24,0,69, Blocks.HAY_BLOCK);
            c.set(23,1,68, Blocks.HAY_BLOCK);
            for (int x=28;x<35;x+=2) c.set(x,0,37, (seed & 1)==0 ? Blocks.CORNFLOWER : Blocks.POPPY);
        } else if (kind == 1) {
            c.fill(8,0,67,17,0,70, Blocks.STRIPPED_SPRUCE_LOG);
            c.fill(9,1,68,16,1,69, Blocks.SPRUCE_LOG);
            c.set(18,0,67, Blocks.STONECUTTER);
            c.set(17,0,73, Blocks.GRINDSTONE);
        } else {
            watchtower(c,10,68);
            c.walls(22,0,68,25,1,72, Blocks.SPRUCE_FENCE);
            c.set(24,0,68, Blocks.SPRUCE_FENCE_GATE);
        }

        // 5. Perimeter trees framing the village naturally
        int[][] trees = {{5, 5}, {34, 6}, {78, 8}, {80, 34}, {6, 78}, {34, 80}, {78, 78}, {6, 36}, {80, 54}};
        for (int i = 0; i < trees.length; i++) {
            tree(c, trees[i][0], trees[i][1], (i + (int) seed) % 2 == 0);
        }
    }

    private static void roadTile(Canvas c, int x, int z, boolean bandit) {
        double r = c.rnd(x, z, 19);
        Block b = bandit
            ? (r < 0.45 ? Blocks.COARSE_DIRT : (r < 0.80 ? Blocks.GRAVEL : Blocks.DIRT_PATH))
            : (r < 0.55 ? Blocks.DIRT_PATH : (r < 0.85 ? Blocks.GRAVEL : Blocks.COARSE_DIRT));
        c.set(x, -1, z, b);
    }

    private static void lamp(Canvas c, int x, int z) {
        c.fill(x, 0, z, x, 2, z, Blocks.OAK_FENCE);
        c.set(x, 3, z, Blocks.LANTERN);
    }

    private static void bench(Canvas c, int x, int z, Direction facing) {
        c.set(x, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing.getOpposite()));
    }

    private static void barricade(Canvas c, int x, int z, boolean horiz) {
        if (horiz) {
            c.fill(x, 0, z, x + 1, 0, z, Blocks.OAK_LOG);
            c.fill(x + 4, 0, z, x + 5, 0, z, Blocks.OAK_LOG);
            c.set(x, 1, z, Blocks.OAK_FENCE);
            c.set(x + 5, 1, z, Blocks.OAK_FENCE);
            c.set(x + 1, 1, z, Blocks.TORCH);
        } else {
            c.fill(x, 0, z, x, 0, z + 1, Blocks.OAK_LOG);
            c.fill(x, 0, z + 4, x, 0, z + 5, Blocks.OAK_LOG);
            c.set(x, 1, z, Blocks.OAK_FENCE);
            c.set(x, 1, z + 5, Blocks.OAK_FENCE);
            c.set(x, 1, z + 1, Blocks.TORCH);
        }
    }

    private static void watchtower(Canvas c, int x, int z) {
        c.fill(x, 0, z, x, 6, z, Blocks.SPRUCE_LOG);
        c.fill(x + 4, 0, z, x + 4, 6, z, Blocks.SPRUCE_LOG);
        c.fill(x, 0, z + 4, x, 6, z + 4, Blocks.SPRUCE_LOG);
        c.fill(x + 4, 0, z + 4, x + 4, 6, z + 4, Blocks.SPRUCE_LOG);
        c.fill(x, 4, z, x + 4, 4, z + 4, Blocks.SPRUCE_PLANKS);
        c.walls(x, 5, z, x + 4, 5, z + 4, Blocks.OAK_FENCE);
        c.fill(x - 1, 7, z - 1, x + 5, 7, z + 5, Blocks.SPRUCE_SLAB);
        c.set(x + 2, 6, z + 2, Blocks.LANTERN);
    }

    private static void cabin(Canvas c, int x, int z, int w, int d, Direction doorDir, Block log, Block wall, Block roofStair, boolean bandit) {
        int x2 = x + w - 1, z2 = z + d - 1;
        // Stone foundation & wooden floor
        c.fill(x, -1, z, x2, -1, z2, Blocks.COBBLESTONE);
        c.fill(x + 1, -1, z + 1, x2 - 1, -1, z2 - 1, Blocks.SPRUCE_PLANKS);
        // Walls & corner logs
        c.walls(x, 0, z, x2, 3, z2, wall);
        for (int[] co : new int[][]{{x, z}, {x2, z}, {x, z2}, {x2, z2}}) c.fill(co[0], 0, co[1], co[0], 4, co[1], log);
        // Windows
        Block win = bandit ? Blocks.IRON_BARS : Blocks.GLASS_PANE;
        for (int wx = x + 2; wx <= x2 - 2; wx += 3) {
            c.set(wx, 1, z, win); c.set(wx, 2, z, win);
            c.set(wx, 1, z2, win); c.set(wx, 2, z2, win);
        }
        for (int wz = z + 2; wz <= z2 - 2; wz += 3) {
            c.set(x, 1, wz, win); c.set(x, 2, wz, win);
            c.set(x2, 1, wz, win); c.set(x2, 2, wz, win);
        }
        // Pitched gable roof
        int steps = Math.min(w, d) / 2;
        for (int r = 0; r <= steps; r++) {
            c.fill(x - 1, 4 + r, z - 1 + r, x2 + 1, 4 + r, z - 1 + r,
                roofStair.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
            c.fill(x - 1, 4 + r, z2 + 1 - r, x2 + 1, 4 + r, z2 + 1 - r,
                roofStair.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            if (z + r <= z2 - r) {
                c.fill(x, 4 + r, z + r, x, 4 + r, z2 - r, wall);
                c.fill(x2, 4 + r, z + r, x2, 4 + r, z2 - r, wall);
            }
        }
        // Door & porch lantern
        int mx = (x + x2) / 2, mz = (z + z2) / 2;
        int dx = doorDir == Direction.WEST ? x : (doorDir == Direction.EAST ? x2 : mx);
        int dz = doorDir == Direction.NORTH ? z : (doorDir == Direction.SOUTH ? z2 : mz);
        c.fill(dx, 0, dz, dx, 1, dz, Canvas.air());
        c.door(dx, 0, dz, doorDir, Blocks.SPRUCE_DOOR, false);
        c.set(mx, 3, mz, Blocks.LANTERN);
        // Detailed warm interior
        c.set(x + 2, 0, z + 2, Blocks.CRAFTING_TABLE);
        c.set(x + 3, 0, z + 2, Blocks.FURNACE);
        c.cashChest(x2 - 2, 0, z2 - 2, Blocks.CHEST.defaultBlockState());

        // Add more furniture and details
        c.set(x + 1, 0, z + 3, Blocks.BOOKSHELF);
        c.set(x + 2, 0, z + 4, Blocks.LECTERN);
        c.set(x2 - 1, 0, z + 1, bandit ? Blocks.POTTED_DEAD_BUSH : Blocks.POTTED_POPPY);

        // Add a small table with chairs
        c.set(mx, 0, mz - 1, Blocks.OAK_PLANKS);
        c.set(mx - 1, 0, mz - 2, Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, Direction.EAST));
        c.set(mx + 1, 0, mz - 2, Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, Direction.WEST));

        // Add carpet or rug
        c.set(mx - 1, 0, mz + 1, Blocks.RED_CARPET);
        c.set(mx, 0, mz + 1, Blocks.RED_CARPET);
        c.set(mx + 1, 0, mz + 1, Blocks.RED_CARPET);

        // Beds with more variety
        for (int row : new int[]{5,7}) {
            Block bedType;
            if (bandit) {
                bedType = Blocks.GRAY_BED;
            } else {
                double rnd = c.rnd(x, z, row);
                if (rnd < 0.25) bedType = Blocks.BLUE_BED;
                else if (rnd < 0.5) bedType = Blocks.GREEN_BED;
                else if (rnd < 0.75) bedType = Blocks.RED_BED;
                else bedType = Blocks.YELLOW_BED;
            }
            c.bed(x+3, 0, z+row, Direction.WEST, bedType);
        }
        // Nightstand between the two bed heads (bedFor() puts sleeping residents at x+2)
        c.set(x+2, 0, z+6, Blocks.OAK_PLANKS);
        c.set(x+2, 1, z+6, Blocks.LANTERN);
    }

    private static void shop(Canvas c, int x, int z, int w, int d, boolean bandit) {
        int x2 = x + w - 1, z2 = z + d - 1;
        c.fill(x, -1, z, x2, -1, z2, Blocks.POLISHED_ANDESITE);
        c.walls(x, 0, z, x2, 4, z2, bandit ? Blocks.SPRUCE_PLANKS : Blocks.BRICKS);
        c.fill(x, 5, z, x2, 5, z2, Blocks.DARK_OAK_SLAB);
        // Front windows & striped awning facing south
        c.fill(x + 2, 1, z2, x + 5, 2, z2, Blocks.GLASS_PANE);
        c.fill(x2 - 5, 1, z2, x2 - 2, 2, z2, Blocks.GLASS_PANE);
        for (int ax = x; ax <= x2; ax++) {
            c.set(ax, 3, z2 + 1, (ax % 2 == 0) ? Blocks.RED_WOOL : Blocks.WHITE_WOOL);
        }
        int mx = (x + x2) / 2;
        c.fill(mx, 0, z2, mx, 1, z2, Canvas.air());
        c.door(mx, 0, z2, Direction.SOUTH, Blocks.OAK_DOOR, false);
        c.fill(x + 2, 0, z + 2, x2 - 2, 0, z + 2, Blocks.OAK_SLAB);
        c.set(mx, 4, (z + z2) / 2, Blocks.LANTERN);

        // Add ATM in the corner of the shop (double height)
        if (!bandit) { // Only in peaceful villages
            c.atm(x + 1, 0, z + 1, Direction.SOUTH);
        }
    }

    private static void barn(Canvas c, int x, int z, int w, int d) {
        int x2 = x + w - 1, z2 = z + d - 1;
        c.fill(x, -1, z, x2, -1, z2, Blocks.COARSE_DIRT);
        c.walls(x, 0, z, x2, 4, z2, Blocks.RED_TERRACOTTA);
        for (int[] co : new int[][]{{x, z}, {x2, z}, {x, z2}, {x2, z2}}) c.fill(co[0], 0, co[1], co[0], 4, co[1], Blocks.SPRUCE_LOG);
        c.fill(x - 1, 5, z - 1, x2 + 1, 5, z2 + 1, Blocks.SPRUCE_SLAB);
        int mx = (x + x2) / 2;
        c.fill(mx - 1, 0, z, mx + 1, 2, z, Canvas.air()); // wide barn entrance facing north road
        c.fill(x + 2, 0, z2 - 3, x + 4, 1, z2 - 2, Blocks.HAY_BLOCK);
        c.set(mx, 4, (z + z2) / 2, Blocks.LANTERN);
    }

    private static void garden(Canvas c, int x, int z, int w, int d) {
        int x2 = x + w - 1, z2 = z + d - 1;
        c.walls(x, 0, z, x2, 0, z2, Blocks.OAK_FENCE);
        c.set((x + x2) / 2, 0, z2, Blocks.OAK_FENCE_GATE);
        c.fill(x + 1, -1, z + 1, x2 - 1, -1, z2 - 1, Blocks.FARMLAND);
        c.fill((x + x2) / 2, -1, z + 1, (x + x2) / 2, -1, z2 - 1, Blocks.WATER);
        for (int gx = x + 1; gx <= x2 - 1; gx++) {
            if (gx == (x + x2) / 2) continue;
            for (int gz = z + 1; gz <= z2 - 1; gz++) c.set(gx, 0, gz, Blocks.WHEAT);
        }
    }

    private static void tree(Canvas c, int x, int z, boolean spruce) {
        Block log = spruce ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG;
        BlockState lv = (spruce ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        c.fill(x, 0, z, x, 4, z, log);
        c.fill(x - 2, 3, z - 2, x + 2, 4, z + 2, lv);
        c.fill(x - 1, 5, z - 1, x + 1, 6, z + 1, lv);
        c.set(x, 4, z, log);
    }

    /** Roadside snack stall: the canteen counter sells hot food for the city wallet. */
    private static void snackBar(Canvas c, int x, int z, Direction facing) {
        Direction side = facing.getClockWise();
        c.set(x, 0, z, ModBlocks.CANTEEN_COUNTER.get());
        c.set(x + side.getStepX(), 0, z + side.getStepZ(), Blocks.SMOKER.defaultBlockState()
            .setValue(net.minecraft.world.level.block.SmokerBlock.FACING, facing));
        bench(c, x + facing.getStepX(), z + facing.getStepZ(), facing.getOpposite());
        lamp(c, x - side.getStepX(), z - side.getStepZ());
    }
}

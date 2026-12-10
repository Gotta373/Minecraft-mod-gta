package com.maniaccity.world;

import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Terrain, roads, park, houses, shops, farm and the escape tunnel. Services live in ServiceBuilder. */
public final class CityBuilder {
    private CityBuilder() {}

    private static final int S = com.maniaccity.data.CityInfo.SIZE;

    /** Leveling only the active non-square city footprint (lots + adjacent streets) so carved corners stay natural terrain. */
    public static void terrain(Canvas c) {
        CityLayout l = CityLayout.of(c.info);
        for (int row = 0; row < CityLayout.GRID; row++) {
            for (int col = 0; col < CityLayout.GRID; col++) {
                if (!l.hasLot(col, row)) continue;
                int x1 = col * CityLayout.PITCH;
                int z1 = row * CityLayout.PITCH;
                int x2 = x1 + CityLayout.PITCH + CityLayout.ROAD - 1;
                int z2 = z1 + CityLayout.PITCH + CityLayout.ROAD - 1;
                c.fill(x1, -10, z1, x2, -2, z2, Blocks.DIRT);
                c.fill(x1, -1, z1, x2, -1, z2, Blocks.GRASS_BLOCK);
                c.fill(x1, 0, z1, x2, c.level.getMaxBuildHeight()-c.info.gy()-1, z2, Canvas.air());
            }
        }
    }

    public static void roads(Canvas c) {
        Streets.build(c);
    }

    // ---- park ----
    public static void park(Canvas c) {
        int lx = CityLayout.lotX(1), lz = CityLayout.lotZ(1);
        c.fill(lx, -1, lz, lx + 34, -1, lz + 34, Blocks.GRASS_BLOCK);
        // paths
        c.fill(lx + 17, -1, lz, lx + 17, -1, lz + 34, Blocks.DIRT_PATH);
        c.fill(lx, -1, lz + 17, lx + 34, -1, lz + 17, Blocks.DIRT_PATH);
        // pond
        c.fill(lx + 22, -2, lz + 22, lx + 29, -1, lz + 28, Blocks.WATER);
        // trees and benches
        int[][] trees = {{4, 4}, {10, 25}, {28, 6}, {6, 30}, {30, 12}, {12, 10}, {24, 31}};
        for (int[] t : trees) tree(c, lx + t[0], lz + t[1], c.rnd(t[0], t[1], 7) < 0.5);
        for (int i = 0; i < 4; i++) {
            c.set(lx + 15, 0, lz + 6 + i * 6, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
            c.set(lx + 19, 0, lz + 8 + i * 6, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        }
        c.set(lx + 17, 0, lz + 16, ModBlocks.PAYPHONE.get());
        c.atm(lx + 18, 0, lz + 15, Direction.WEST);
        // secret exit of the prison tunnel: ladder shaft closed with a grass block, hidden in bushes
        int ex = lx + 15, ez = lz + 2;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx != 0 || dz != 0) c.set(ex + dx, 0, ez + dz, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
    }

    private static void tree(Canvas c, int x, int z, boolean birch) {
        Block log = birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
        Block leaves = birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES;
        c.fill(x, 0, z, x, 4, z, log);
        BlockState lv = leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        c.fill(x - 2, 3, z - 2, x + 2, 4, z + 2, lv);
        c.fill(x - 1, 5, z - 1, x + 1, 6, z + 1, lv);
        c.set(x, 4, z, log);
    }

    // ---- houses: rooms, furniture and roofs live in Homes ----
    public static void house(Canvas c, CityLayout.House h) {
        Homes.house(c, h);
    }

    // ---- office block with car park ----
    public static void office(Canvas c) {
        CityLayout layout = CityLayout.of(c.info);
        int[] o = layout.office();
        int x1 = o[0], z1 = o[1], x2 = x1 + o[2] - 1, z2 = z1 + o[3] - 1;
        int lx = CityLayout.lotX(2), lz = CityLayout.lotZ(2);
        // car park and aisle
        c.fill(lx + 2, -1, lz + 14, lx + 34, -1, lz + 18, Blocks.GRAY_CONCRETE);
        for (int k = 0; k < 4; k++) c.fill(lx + 21 + 3 * k, -1, lz + 14, lx + 21 + 3 * k, -1, lz + 15, Blocks.WHITE_CONCRETE);
        // shell
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.SMOOTH_STONE);
        c.fill(x1, 0, z1, x2, 10, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, 8, z2, Blocks.LIGHT_GRAY_CONCRETE);
        c.fill(x1 + 1, 4, z1 + 1, x2 - 1, 4, z2 - 1, Blocks.POLISHED_ANDESITE);           // second floor
        c.fill(x1, 9, z1, x2, 9, z2, Blocks.GRAY_CONCRETE);                                 // roof + glass parapet
        c.walls(x1, 10, z1, x2, 10, z2, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.fill(pt[0], 0, pt[1], pt[0], 10, pt[1], Blocks.QUARTZ_PILLAR);
        c.walls(x1, 3, z1, x2, 3, z2, Blocks.CYAN_CONCRETE);                                // sign band all around
        // glass bands every four blocks, two storeys
        for (int x = x1 + 1; x < x2; x++) {
            if ((x - x1) % 4 == 0) continue;
            c.fill(x, 1, z1, x, 2, z1, Blocks.GLASS_PANE);
            c.fill(x, 5, z1, x, 7, z1, Blocks.GLASS_PANE);
            c.fill(x, 1, z2, x, 2, z2, Blocks.GLASS_PANE);
            c.fill(x, 5, z2, x, 7, z2, Blocks.GLASS_PANE);
        }
        for (int z = z1 + 2; z < z2 - 1; z += 3) {
            c.fill(x1, 1, z, x1, 2, z + 1, Blocks.GLASS_PANE);
            c.fill(x2, 1, z, x2, 2, z + 1, Blocks.GLASS_PANE);
            c.fill(x1, 5, z, x1, 7, z + 1, Blocks.GLASS_PANE);
            c.fill(x2, 5, z, x2, 7, z + 1, Blocks.GLASS_PANE);
        }
        // entrance
        int dx = (x1 + x2) / 2;
        c.fill(dx, 0, z1, dx + 1, 2, z1, Canvas.air());
        c.door(dx, 0, z1, Direction.NORTH, Blocks.OAK_DOOR, false);
        c.door(dx + 1, 0, z1, Direction.NORTH, Blocks.OAK_DOOR, false);
        c.fill(dx - 1, 0, z1 - 1, dx + 2, 0, z1 - 1, Blocks.STONE_BRICK_SLAB);
        // staircase up along the west wall (rises toward +z), two blocks wide
        int zs = z1 + 3;
        for (int xs = x1 + 2; xs <= x1 + 3; xs++) {
            for (int k = 0; k < 4; k++) {
                c.set(xs, 4, zs + k, Canvas.air());
                c.fill(xs, 0, zs + k, xs, k - 1, zs + k, Blocks.STONE_BRICKS);
                c.set(xs, k, zs + k, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
            }
            c.fill(xs, 0, zs + 4, xs, 3, zs + 4, Blocks.STONE_BRICKS);
            c.set(xs, 4, zs + 4, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        }
        // desks: downstairs the real workplaces, upstairs an open-plan copy
        for (BlockPos d : layout.officeDesks()) {
            int rx = d.getX() - c.info.ox(), rz = d.getZ() - c.info.oz();
            desk(c, rx, 0, rz);
            desk(c, rx, 5, rz);
        }
        c.cashChest(x2 - 2, 0, z2 - 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        c.set(x2 - 3, 0, z2 - 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        for (int x = x1 + 6; x < x2; x += 8) for (int z = z1 + 4; z < z2; z += 5) {
            c.set(x, 3, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            c.set(x, 8, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    private static void desk(Canvas c, int x, int y, int z) {
        c.set(x, y, z, Blocks.OAK_PLANKS);
        c.set(x + 1, y, z, Blocks.OAK_PLANKS);
        c.set(x, y + 1, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH));
        c.set(x, y, z + 2, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
    }

    // ---- shops: 2-story storefronts with striped awnings & business terminal behind a counter ----
    public static void shops(Canvas c) {
        Block[] colors = {Blocks.RED_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.LIGHT_BLUE_TERRACOTTA};
        Block[] upper = {Blocks.WHITE_TERRACOTTA, Blocks.SANDSTONE, Blocks.BRICKS};
        int i = 0;
        for (int[] s : shopList(c)) {
            int x1 = s[0], z1 = s[1], x2 = x1 + s[2] - 1, z2 = z1 + s[3] - 1;
            c.fill(x1, -1, z1, x2, -1, z2, Blocks.SMOOTH_STONE);
            c.fill(x1, 0, z1, x2, 9, z2, Canvas.air());
            c.walls(x1, 0, z1, x2, 3, z2, Blocks.STONE_BRICKS);
            c.fill(x1, 4, z1, x2, 4, z2, Blocks.OAK_PLANKS);
            c.walls(x1, 4, z1, x2, 7, z2, upper[i % 3]);
            c.fill(x1, 8, z1, x2, 8, z2, Blocks.DARK_OAK_PLANKS);
            c.walls(x1, 9, z1, x2, 9, z2, Blocks.STONE_BRICK_SLAB);
            c.walls(x1, 3, z1, x2, 3, z2, colors[i % 3]);
            // striped front awning + 2nd floor windows
            for (int x = x1 + 1; x <= x2 - 1; x++) c.set(x, 3, z1 - 1, (x & 1) == 0 ? colors[i % 3] : Blocks.WHITE_CONCRETE);
            c.fill(x1 + 2, 1, z1, x2 - 2, 2, z1, Blocks.GLASS_PANE);
            for (int x = x1 + 2; x <= x2 - 2; x += 3) c.fill(x, 5, z1, x + 1, 6, z1, Blocks.GLASS_PANE);
            c.door((x1 + x2) / 2, 0, z1, Direction.NORTH, Blocks.OAK_DOOR, false);
            c.set((x1 + x2) / 2, 2, z1 - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            if (i == 1) {
                // Detailed Gun Shop ("Оружейный магазин"): dark tactical facade, iron security bars, weapon display stands & target!
                c.walls(x1, 0, z1, x2, 3, z2, Blocks.POLISHED_BLACKSTONE_BRICKS);
                c.walls(x1, 3, z1, x2, 3, z2, Blocks.RED_CONCRETE);
                c.fill(x1 + 2, 1, z1, x2 - 2, 2, z1, Blocks.IRON_BARS);
                c.door((x1 + x2) / 2, 0, z1, Direction.NORTH, Blocks.IRON_DOOR, false);
                c.fill(x1 + 1, 0, z1 + 5, x2 - 1, 0, z1 + 5, Blocks.POLISHED_BLACKSTONE);
                c.fill(x1 + 1, 1, z1 + 5, x2 - 1, 1, z1 + 5, Blocks.BLACK_STAINED_GLASS_PANE);
                // Weapon display stands along the side walls (pedestals + illuminated cases + lanterns)
                c.set(x1 + 1, 0, z1 + 2, Blocks.POLISHED_BLACKSTONE);
                c.set(x1 + 1, 1, z1 + 2, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(com.maniaccity.block.DisplayCaseBlock.KIND, 2));
                c.set(x2 - 1, 0, z1 + 2, Blocks.POLISHED_BLACKSTONE);
                c.set(x2 - 1, 1, z1 + 2, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(com.maniaccity.block.DisplayCaseBlock.KIND, 2));
                c.set((x1 + x2) / 2, 0, z2 - 1, Blocks.TARGET);
                c.set(x1 + 1, 0, z2 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                c.set(x2 - 1, 0, z2 - 1, Blocks.ANVIL);
                c.set((x1 + x2) / 2, 3, z1 + 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            } else {
                c.fill(x1 + 1, 0, z1 + 5, x2 - 1, 0, z1 + 5, Blocks.OAK_PLANKS);
                c.set((x1 + x2) / 2, 0, z1 + 7, ModBlocks.BUSINESS_TERMINAL.get());
                c.set(x1 + 1, 0, z2 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                c.cashChest(x2 - 1, 0, z2 - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
            }
            i++;
        }
    }

    private static int[][] shopList(Canvas c) {
        return CityLayout.of(c.info).shops();
    }

    public static void garage(Canvas c) {
        int[] g = CityLayout.of(c.info).garage();
        c.fill(g[0], -1, g[1], g[0] + g[2] - 1, -1, g[1] + g[3] - 1, Blocks.GRAY_CONCRETE);
        int x = g[0], z = g[1];
        c.fill(x, -1, z, x + 27, -1, z + 11, Blocks.POLISHED_DEEPSLATE);
        c.fill(x, 5, z, x + 27, 5, z + 11, Blocks.SMOOTH_QUARTZ);
        c.fill(x, 5, z, x + 27, 5, z, Blocks.CYAN_CONCRETE);
        for (int i = 0; i < 4; i++) {
            int bay = x + 4 + 7 * i;
            c.fill(bay - 2, -1, z + 3, bay + 2, -1, z + 9, Blocks.POLISHED_DIORITE);
            c.fill(bay - 2, 5, z + 1, bay + 2, 5, z + 1, Blocks.SEA_LANTERN);
            c.fill(bay - 1, 5, z + 4, bay + 1, 5, z + 8, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.set(bay, 5, z + 6, Blocks.SEA_LANTERN);
        }
        for (int px : new int[]{x, x + 13, x + 27}) for (int pz : new int[]{z, z + 11})
            c.fill(px, 0, pz, px, 4, pz, Blocks.QUARTZ_PILLAR);
        c.fill(x, 0, z + 1, x, 3, z + 10, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        c.fill(x + 1, 0, z + 11, x + 10, 2, z + 11, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        c.fill(x + 14, 0, z + 1, x + 18, 0, z + 1, Blocks.STRIPPED_OAK_WOOD);
        c.set(x + 18, 1, z + 1, Blocks.FLOWER_POT);
        c.set(x + 2, 0, z + 10, Blocks.DARK_OAK_STAIRS);
        c.set(x + 3, 0, z + 10, Blocks.DARK_OAK_STAIRS);
    }

    // ---- petrol station: two pump islands with canopies, a kiosk between them ----
    public static void fuelStation(Canvas c) {
        CityLayout layout = CityLayout.of(c.info);
        int[] g = layout.garage();
        int z0 = g[1] + 13, z1 = g[1] + 17;
        for (int ox : new int[]{g[0] + 1, g[0] + 26}) {
            c.fill(ox + 1, -1, z0 + 1, ox + 5, -1, z1 - 1, Blocks.SMOOTH_STONE);                // island base (3 deep)
            c.fill(ox + 1, -1, z0 + 2, ox + 5, -1, z0 + 2, Blocks.YELLOW_CONCRETE);
            c.set(ox + 2, 0, z0 + 2, ModBlocks.FUEL_PUMP.get());
            c.set(ox + 4, 0, z0 + 2, ModBlocks.FUEL_PUMP.get());
            for (int px : new int[]{ox, ox + 6}) for (int pz : new int[]{z0, z1}) c.fill(px, 0, pz, px, 2, pz, Blocks.IRON_BARS);
            c.fill(ox, 3, z0, ox + 6, 3, z1, Blocks.RED_CONCRETE);
            c.fill(ox, 3, z0, ox + 6, 3, z0, Blocks.WHITE_CONCRETE);
            c.set(ox + 3, 2, z0 + 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        int[] k = layout.kiosk();
        FuelCafe.build((x,y,z,state) -> c.set(k[0] + 7 + x, y, k[1] + z, state), Direction.NORTH, 7, 4);
    }

    // ---- garage bay: a lift pad with the workshop desk ----
    public static void garageBay(Canvas c) {
        CityLayout layout = CityLayout.of(c.info);
        int[] g = layout.garage();
        int bx = g[0] + 30, bz = g[1] + 8;
        c.fill(bx - 2, -1, bz - 2, bx + 2, -1, bz + 2, Blocks.YELLOW_CONCRETE);
        c.fill(bx - 1, -1, bz - 1, bx + 1, -1, bz + 1, Blocks.GRAY_CONCRETE);
        c.set(bx, 0, bz, ModBlocks.GARAGE_BAY.get());
        c.set(bx - 2, 0, bz - 2, Blocks.IRON_BARS);
        c.set(bx + 2, 0, bz - 2, Blocks.IRON_BARS);
    }

    // ---- night club in the park: 2-story neon club with marquee & rooftop lounge ----
    public static void club(Canvas c) {
        CityLayout layout = CityLayout.of(c.info);
        int[] a = layout.club();
        int x1 = a[0], z1 = a[1], x2 = x1 + a[2] - 1, z2 = z1 + a[3] - 1, mx = (x1 + x2) / 2;
        c.fill(x1 - 2, 0, z1 - 2, x2 + 2, 12, z2 + 2, Canvas.air());                            // clear park trees
        c.fill(x1 - 1, -1, z1 - 1, x2 + 1, -1, z2 + 1, Blocks.POLISHED_BLACKSTONE);
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.BLACK_CONCRETE);
        c.fill(x1, 0, z1, x2, 9, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, 7, z2, Blocks.BLACK_CONCRETE);
        c.fill(x1 + 1, 5, z1 + 1, x2 - 1, 5, z2 - 1, Blocks.BLACK_CONCRETE);                    // upper mezzanine ceiling
        c.fill(x1, 8, z1, x2, 8, z2, Blocks.POLISHED_BLACKSTONE);                               // roof deck
        c.walls(x1, 9, z1, x2, 9, z2, Blocks.PURPLE_STAINED_GLASS_PANE);                        // rooftop glass parapet
        c.walls(x1, 4, z1, x2, 4, z2, Blocks.MAGENTA_CONCRETE);                                 // lower neon band
        c.walls(x1, 7, z1, x2, 7, z2, Blocks.CYAN_CONCRETE);                                    // upper neon band
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.fill(pt[0], 0, pt[1], pt[0], 9, pt[1], Blocks.POLISHED_BLACKSTONE_BRICKS);
        c.fill(x1 + 2, 1, z1, x2 - 2, 3, z1, Blocks.PURPLE_STAINED_GLASS_PANE);
        c.fill(x1 + 2, 5, z1, x2 - 2, 6, z1, Blocks.MAGENTA_STAINED_GLASS_PANE);
        // entrance marquee canopy with hanging lanterns
        c.fill(mx - 2, 3, z1 - 2, mx + 2, 3, z1 - 1, Blocks.MAGENTA_CONCRETE);
        c.set(mx - 2, 2, z1 - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.set(mx + 2, 2, z1 - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.door(mx, 0, z1, Direction.NORTH, Blocks.OAK_DOOR, false);
        // dance floor: coloured tiles
        Block[] tiles = {Blocks.MAGENTA_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.BLUE_CONCRETE};
        for (int x = x1 + 2; x <= x2 - 2; x++) {
            for (int z = z1 + 2; z <= z1 + 8; z++) c.set(x, -1, z, tiles[(x + z) & 3]);
        }
        // lights above the floor
        for (int x = x1 + 3; x <= x2 - 3; x += 3) for (int z = z1 + 3; z <= z1 + 7; z += 2) c.set(x, 4, z, Blocks.SEA_LANTERN);
        // bar at the back, DJ jukebox in the corner
        c.fill(x1 + 2, 0, z2 - 3, x2 - 2, 0, z2 - 3, Blocks.DARK_OAK_PLANKS);
        c.fill(x1 + 2, 1, z2 - 3, x2 - 2, 1, z2 - 3, Blocks.DARK_OAK_SLAB);
        c.set(x2 - 1, 0, z1 + 2, Blocks.JUKEBOX);
        c.set(x1 + 1, 0, z1 + 2, Blocks.NOTE_BLOCK);
        c.set(x1 + 1, 0, z2 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        c.set(x2 - 1, 0, z2 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
    }

    // ---- casino: 2-story grand casino with gold trim, columns & marquee ----
    public static void casino(Canvas c) {
        CityLayout layout = CityLayout.of(c.info);
        int[] a = layout.casino();
        int x1 = a[0], z1 = a[1], x2 = x1 + a[2] - 1, z2 = z1 + a[3] - 1, mx = (x1 + x2) / 2;
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.BLACK_CONCRETE);
        c.fill(x1, 0, z1, x2, 10, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, 8, z2, Blocks.POLISHED_BLACKSTONE_BRICKS);
        c.fill(x1 + 1, 5, z1 + 1, x2 - 1, 5, z2 - 1, Blocks.POLISHED_BLACKSTONE);
        c.fill(x1, 9, z1, x2, 9, z2, Blocks.POLISHED_BLACKSTONE);
        c.walls(x1, 4, z1, x2, 4, z2, Blocks.GOLD_BLOCK);                                       // gold cornice
        c.walls(x1, 8, z1, x2, 8, z2, Blocks.RED_CONCRETE);                                     // crimson upper frieze
        c.walls(x1, 10, z1, x2, 10, z2, Blocks.GOLD_BLOCK);                                     // rooftop gold crown
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.fill(pt[0], 0, pt[1], pt[0], 10, pt[1], Blocks.QUARTZ_PILLAR);
        c.fill(x1 + 2, 1, z1, x2 - 2, 3, z1, Blocks.RED_STAINED_GLASS_PANE);
        for (int x = x1 + 2; x <= x2 - 2; x += 3) c.fill(x, 6, z1, x + 1, 7, z1, Blocks.YELLOW_STAINED_GLASS_PANE);
        // grand golden entrance canopy
        c.fill(mx - 3, 3, z1 - 1, mx + 3, 3, z1 - 1, Blocks.GOLD_BLOCK);
        c.set(mx - 2, 2, z1 - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.set(mx + 2, 2, z1 - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.door(mx, 0, z1, Direction.NORTH, Blocks.OAK_DOOR, false);
        c.fill(mx - 1, 0, z1 + 1, mx + 1, 0, z2 - 1, Blocks.RED_CARPET);
        for (int x = x1 + 3; x < x2; x += 5) for (int z = z1 + 3; z < z2; z += 4) c.set(x, 4, z, Blocks.SEA_LANTERN);
        for (int k = 0; k < 4; k++) {
            int[] t = layout.casinoTable(k);
            c.set(t[0], 0, t[1], ModBlocks.CASINO_TABLE.get());
        }
        c.set(x1 + 2, 0, z1 + 2, ModBlocks.CASINO_DEED.get());
    }

    // ---- pig farm ----
    public static void farm(Canvas c) {
        int[] f = CityLayout.of(c.info).farmPen();
        int x1 = f[0], z1 = f[1], x2 = x1 + f[2] - 1, z2 = z1 + f[3] - 1;
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.DIRT);
        c.fill(x1, 0, z1, x2, 0, z1, Blocks.OAK_FENCE);
        c.fill(x1, 0, z2, x2, 0, z2, Blocks.OAK_FENCE);
        c.fill(x1, 0, z1, x1, 0, z2, Blocks.OAK_FENCE);
        c.fill(x2, 0, z1, x2, 0, z2, Blocks.OAK_FENCE);
        c.set(x1 + f[2] / 2, 0, z2, Blocks.OAK_FENCE_GATE.defaultBlockState());
        c.fill(x2 - 4, 0, z1 + 2, x2 - 2, 0, z1 + 2, Blocks.HAY_BLOCK);
        c.fill(x1 + 2, -1, z1 + 2, x1 + 4, -1, z1 + 3, Blocks.WATER);
        c.set(x1 + 8, 0, z1 + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
    }

    // ---- the secret way out of the middle cell ----
    public static void tunnel(Canvas c) {
        int lx = CityLayout.lotX(1), lz = CityLayout.lotZ(0);
        int x = lx + 15, zStart = lz + 28, zEnd = lz + 42;
        c.fill(x, -4, zStart, x, -3, zEnd, Canvas.air());                      // tunnel, 2 high, below the cell
        c.fill(x, -2, zStart, x, -1, zStart, Blocks.GRAVEL);                   // gravel plug: dig down from the cell
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        c.fill(x, -2, zEnd, x, -2, zEnd, ladder);                              // shaft up to the park
        c.fill(x, -1, zEnd, x, -1, zEnd, Blocks.GRASS_BLOCK);                  // closed by a grass block
        c.set(x, -2, zEnd, ladder);
        c.set(x, -3, zEnd, ladder);
    }
}

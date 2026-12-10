package com.maniaccity.world;

import com.maniaccity.block.DisplayCaseBlock;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The 16 lots of the outer ring: suburbs, panel-block yards, downtown with towers and shops, industry,
 * the market square with church, a green park and a sports ground. All coordinates are relative to the lot corner.
 */
public final class Districts {
    private Districts() {}

    /** Market stalls on the square: x, z of the corner (4 wide, 3 deep). The sellers stand behind the first three. */
    public static final int[][] STALLS = {{3, 21}, {3, 28}, {28, 21}, {28, 28}};

    public static void build(Canvas c) {
        CityLayout l = CityLayout.of(c.info);
        CityProfile prof = CityProfile.of(c.info);
        for (int row = 0; row < CityLayout.GRID; row++) {
            for (int col = 0; col < CityLayout.GRID; col++) {
                int lx = CityLayout.rawX(col), lz = CityLayout.rawZ(row), w = prof.lotWealth(col, row);
                if (!c.clip.intersects(c.info.ox() + lx - 4, c.info.oz() + lz - 4, c.info.ox() + lx + 39, c.info.oz() + lz + 39)) continue;
                switch (l.lot(col, row)) {
                    case SUBURB, HOUSES -> suburb(c, lx, lz, w);
                    case FLATS -> flats(c, lx, lz, w);
                    case DOWNTOWN -> downtown(c, l, lx, lz, w, col * 7 + row);
                    case INDUSTRY -> industry(c, lx, lz);
                    case PLAZA -> plaza(c, lx, lz, prof.german());
                    case GREEN -> green(c, lx, lz);
                    case SPORT -> sport(c, lx, lz);
                    case GHETTO -> ghetto(c, lx, lz);
                    case SCHOOL, NURSERY -> Campus.build(c, lx, lz, l.lot(col, row) == CityLayout.LotKind.NURSERY);
                    case MALL -> Mall.build(c, lx, lz);
                    default -> { }
                }
            }
        }
    }

    // ---------------------------------------------------------------- helpers
    private static BlockState stair(Block b, Direction backrest) {
        return Interiors.stairs(b, backrest);
    }

    /** Only reads blocks of the chunk being drawn, where the terrain pass just wrote them. */
    private static boolean grass(Canvas c, int x, int z) {
        return c.inClip(x, -1, z) && c.get(x, -1, z).is(Blocks.GRASS_BLOCK);
    }

    private static void lamp(Canvas c, int x, int z) {
        c.fill(x, 0, z, x, 3, z, Blocks.COBBLESTONE_WALL);
        c.set(x, 4, z, Blocks.LANTERN);
    }

    private static void bench(Canvas c, int x, int z, Direction backrest) {
        c.set(x, 0, z, stair(Blocks.SPRUCE_STAIRS, backrest));
    }

    /** Taller park tree. */
    private static void bigTree(Canvas c, int x, int z, boolean birch) {
        Block log = birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
        BlockState lv = (birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        c.fill(x, 0, z, x, 5, z, log);
        c.fill(x - 2, 4, z - 2, x + 2, 5, z + 2, lv);
        c.fill(x - 1, 6, z - 1, x + 1, 7, z + 1, lv);
        c.fill(x, 4, z, x, 6, z, log);
    }

    // ---------------------------------------------------------------- ghetto: two different rows sharing a yard
    private static void ghetto(Canvas c, int lx, int lz) {
        // muddy cracked courtyard with coarse dirt, gravel & weeds
        for (int x = lx + 1; x < lx + 34; x++) for (int z = lz + 1; z < lz + 34; z++) {
            double r = c.rnd(x, z, 91);
            c.set(x, -1, z, r < 0.40 ? Blocks.COARSE_DIRT : r < 0.72 ? Blocks.GRAVEL : r < 0.88 ? Blocks.DIRT_PATH : Blocks.COBBLESTONE);
            if (r > 0.94) c.set(x, 0, z, Blocks.DEAD_BUSH);
        }
        YardHousing.row(c,lx+3,lz+2,true,YardHousing.rowStyle(c,lx,lz,true));
        YardHousing.row(c,lx+3,lz+22,false,YardHousing.rowStyle(c,lx,lz,false));
        // Gritty courtyard details: burn-barrel campfire, trash barrels, chain-link iron bars & flickering lamp
        c.set(lx + 17, 0, lz + 16, Blocks.CAMPFIRE);
        c.set(lx + 15, 0, lz + 16, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        c.set(lx + 19, 0, lz + 17, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        c.fill(lx + 1, 0, lz + 13, lx + 1, 2, lz + 21, Blocks.IRON_BARS);
        c.fill(lx + 33, 0, lz + 13, lx + 33, 2, lz + 21, Blocks.IRON_BARS);
        for (int gate : new int[]{1,33}) c.fill(lx+gate,0,lz+17,lx+gate,2,lz+19,Canvas.air());
        lamp(c, lx + 8, lz + 16);
        lamp(c, lx + 24, lz + 15);
        // Stacked old tires & weathered crates in courtyard
        c.fill(lx + 6, 0, lz + 15, lx + 6, 1, lz + 15, Blocks.BLACK_CONCRETE);
        c.set(lx + 7, 0, lz + 15, Blocks.BLACK_CONCRETE);
        c.set(lx + 28, 0, lz + 17, Blocks.BARREL);
        c.set(lx + 29, 0, lz + 17, Blocks.CHEST);
    }

    /** Paints one of 6 diverse colorful street graffiti murals onto a wall in poor/ghetto/industrial districts. */
    public static void paintGraffiti(Canvas c, int x0, int y0, int z0, int len, boolean alongX, int seed) {
        if (len < 5) return;
        Block[][] palettes = {
            {Blocks.MAGENTA_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.WHITE_CONCRETE},
            {Blocks.LIME_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.BLACK_CONCRETE},
            {Blocks.ORANGE_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.YELLOW_CONCRETE},
            {Blocks.RED_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE},
            {Blocks.LIGHT_BLUE_CONCRETE, Blocks.PINK_CONCRETE, Blocks.YELLOW_CONCRETE}
        };
        int pal = Math.floorMod(seed, palettes.length);
        int pat = Math.floorMod(seed / 3, 6);
        Block c1 = palettes[pal][0], c2 = palettes[pal][1], c3 = palettes[pal][2];
        for (int i = 0; i < len; i++) {
            for (int dy = 0; dy < 3; dy++) {
                Block paint = null;
                switch (pat) {
                    case 0 -> { // Neon wave tag
                        int wy = (int) Math.round(1.0 + Math.sin(i * 0.9));
                        if (dy == wy) paint = c1;
                        else if (dy == wy + 1 && i % 2 == 0) paint = c2;
                    }
                    case 1 -> { // Street crown
                        if (dy == 0) paint = c1;
                        else if (dy == 1 && (i == 0 || i == len - 1 || i == len / 2)) paint = c1;
                        else if (dy == 2 && (i == 0 || i == len - 1 || i == len / 2)) paint = c2;
                        else if (dy == 1 && i > 0 && i < len - 1) paint = c3;
                    }
                    case 2 -> { // Watching eye / stencil
                        int mid = len / 2;
                        if (dy == 1 && i == mid) paint = c3;
                        else if (dy == 1 && Math.abs(i - mid) <= 2) paint = c2;
                        else if ((dy == 0 || dy == 2) && Math.abs(i - mid) <= 1) paint = c1;
                    }
                    case 3 -> { // Diagonal spray slashes
                        int m = (i + dy) % 3;
                        paint = m == 0 ? c1 : (m == 1 ? c2 : null);
                    }
                    case 4 -> { // Bold bubble letters
                        if (i % 3 != 2) paint = (dy == 1) ? c2 : c1;
                        else if (dy == 0) paint = c3;
                    }
                    default -> { // Street splatter & drip
                        if ((i * 7 + dy * 13 + seed) % 3 == 0) paint = c1;
                        else if ((i * 5 + dy * 11 + seed) % 4 == 0) paint = c2;
                        else if (dy == 2 && i % 2 == 0) paint = c3;
                    }
                }
                if (paint != null) {
                    int x = alongX ? x0 + i : x0;
                    int z = alongX ? z0 : z0 + i;
                    c.set(x, y0 + dy, z, paint);
                }
            }
        }
    }

    // ---------------------------------------------------------------- suburb / the old house lot
    private static void suburb(Canvas c, int lx, int lz, int wealth) {
        c.fill(lx + 16, -1, lz, lx + 17, -1, lz + 34, Blocks.DIRT_PATH);
        c.fill(lx, -1, lz + 16, lx + 34, -1, lz + 16, Blocks.DIRT_PATH);
        lamp(c, lx + 15, lz + 15);
        lamp(c, lx + 18, lz + 18);
        for (int x = lx + 1; x < lx + 34; x++) for (int z = lz + 1; z < lz + 34; z++) {
            double r = c.rnd(x, z, 61);
            if (wealth == 0) {
                if (r < 0.06) c.set(x, -1, z, Blocks.COARSE_DIRT);
                else if (r < 0.09) c.set(x, 0, z, Blocks.DEAD_BUSH);
            } else if (r < 0.04 && grass(c, x, z)) {
                c.set(x, 0, z, Blocks.GRASS);
            }
        }
    }

    // ---------------------------------------------------------------- panel block yard
    private static void flats(Canvas c, int lx, int lz, int wealth) {
        // parking strip and playground in the south half
        c.fill(lx + 1, -1, lz + 30, lx + 33, -1, lz + 33, Blocks.GRAY_CONCRETE);
        for (int x = lx + 3; x <= lx + 31; x += 4) c.fill(x, -1, lz + 30, x, -1, lz + 32, Blocks.WHITE_CONCRETE);
        // sandbox
        c.fill(lx + 4, -1, lz + 21, lx + 8, -1, lz + 25, Blocks.SAND);
        for (int i = 0; i < 5; i++) {
            c.set(lx + 4 + i, 0, lz + 20, Blocks.OAK_SLAB);
            c.set(lx + 4 + i, 0, lz + 26, Blocks.OAK_SLAB);
            c.set(lx + 3, 0, lz + 21 + i, Blocks.OAK_SLAB);
            c.set(lx + 9, 0, lz + 21 + i, Blocks.OAK_SLAB);
        }
        // swing set
        for (int x : new int[]{lx + 14, lx + 20}) {
            c.fill(x, 0, lz + 22, x, 3, lz + 22, Blocks.OAK_FENCE);
        }
        c.fill(lx + 14, 3, lz + 22, lx + 20, 3, lz + 22, Blocks.OAK_FENCE);
        for (int x : new int[]{lx + 16, lx + 18}) {
            c.fill(x, 2, lz + 22, x, 2, lz + 22, Blocks.CHAIN);
            c.set(x, 1, lz + 22, Blocks.CHAIN);
            c.set(x, 0, lz + 22, Blocks.SPRUCE_SLAB);
        }
        // seesaw and a spring rider
        c.set(lx + 26, 0, lz + 22, Blocks.OAK_SLAB.defaultBlockState());
        c.set(lx + 28, 0, lz + 22, Blocks.OAK_SLAB.defaultBlockState());
        c.set(lx + 27, 0, lz + 22, Blocks.OAK_FENCE.defaultBlockState());
        // benches, lamps, trees
        bench(c, lx + 12, lz + 28, Direction.SOUTH);
        bench(c, lx + 22, lz + 28, Direction.SOUTH);
        lamp(c, lx + 11, lz + 24);
        lamp(c, lx + 24, lz + 24);
        // Courtyard wooden gazebo pavilion & metal pull-up bars
        c.fill(lx + 2, 0, lz + 16, lx + 2, 2, lz + 16, Blocks.OAK_FENCE);
        c.fill(lx + 6, 0, lz + 16, lx + 6, 2, lz + 16, Blocks.OAK_FENCE);
        c.fill(lx + 2, 0, lz + 19, lx + 2, 2, lz + 19, Blocks.OAK_FENCE);
        c.fill(lx + 6, 0, lz + 19, lx + 6, 2, lz + 19, Blocks.OAK_FENCE);
        c.fill(lx + 2, 3, lz + 16, lx + 6, 3, lz + 19, Blocks.SPRUCE_SLAB);
        c.set(lx + 4, 2, lz + 17, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.fill(lx + 29, 0, lz + 21, lx + 29, 2, lz + 21, Blocks.IRON_BARS);
        c.fill(lx + 32, 0, lz + 21, lx + 32, 2, lz + 21, Blocks.IRON_BARS);
        c.fill(lx + 29, 2, lz + 21, lx + 32, 2, lz + 21, Blocks.IRON_BARS);
        Homes.tree(c, lx + 10, lz + 18, true);
        Homes.tree(c, lx + 28, lz + 17, false);
        Homes.tree(c, lx + 32, lz + 25, wealth > 0);
        for (int x = lx + 1; x < lx + 34; x++) for (int z = lz + 17; z < lz + 30; z++) {
            if (c.rnd(x, z, 62) < 0.05 && grass(c, x, z)) c.set(x, 0, z, Blocks.GRASS);
        }
    }

    // ---------------------------------------------------------------- downtown: towers, shops, pavement
    private static void downtown(Canvas c, CityLayout l, int lx, int lz, int wealth, int salt) {
        for (int x = lx; x < lx + 35; x++) for (int z = lz; z < lz + 35; z++) {
            double r = c.rnd(x, z, 63);
            c.set(x, -1, z, r < 0.3 ? Blocks.ANDESITE : r < 0.6 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
        }
        // the tower blocks of this lot
        for (int[] t : l.downtownTowers()) {
            if (t[0] >= lx && t[0] < lx + 35 && t[1] >= lz && t[1] < lz + 35) {
                if (Skyscrapers.isSkyscraper(t)) Skyscrapers.build(c, t);
                else Extras.towerAt(c, t[0], t[1], t[2], t[3], t[4]);
            }
        }
        int[][] shops = CityLayout.downtownShops(lx, lz);
        Block[] colors = {Blocks.RED_TERRACOTTA, Blocks.CYAN_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.BLUE_TERRACOTTA,
            Blocks.GREEN_TERRACOTTA, Blocks.PURPLE_TERRACOTTA};
        for (int i = 0; i < shops.length; i++) shop(c, shops[i][0], shops[i][1], shops[i][2], shops[i][3], colors[(salt + i) % colors.length], salt + i);
        // street trees and benches on the square between towers and shops
        for (int x = lx + 4; x < lx + 34; x += 8) {
            Homes.tree(c, x, lz + 18, (x / 8 + salt) % 2 == 0);
            bench(c, x + 2, lz + 18, Direction.NORTH);
        }
        // Illuminated quartz plaza fountain + outdoor cafe tables with sun umbrellas
        c.fill(lx + 15, 0, lz + 17, lx + 19, 0, lz + 21, Blocks.QUARTZ_SLAB);
        c.fill(lx + 16, 0, lz + 18, lx + 18, 0, lz + 20, Blocks.WATER);
        c.set(lx + 17, 0, lz + 19, Blocks.SEA_LANTERN);
        c.set(lx + 17, 1, lz + 19, Blocks.QUARTZ_PILLAR);
        c.set(lx + 17, 2, lz + 19, Blocks.WATER);
        for (int cx : new int[]{lx + 6, lx + 27}) {
            c.set(cx, 0, lz + 19, Blocks.OAK_FENCE);
            c.set(cx, 1, lz + 19, Blocks.WHITE_CARPET);
            c.fill(cx - 1, 2, lz + 18, cx + 1, 2, lz + 20, (salt % 2 == 0) ? Blocks.RED_CARPET : Blocks.CYAN_CARPET);
            c.set(cx - 1, 0, lz + 19, stair(Blocks.SPRUCE_STAIRS, Direction.WEST));
            c.set(cx + 1, 0, lz + 19, stair(Blocks.SPRUCE_STAIRS, Direction.EAST));
        }
        lamp(c, lx + 1, lz + 20);
        lamp(c, lx + 33, lz + 20);
    }

    /** A shop with a glass front, an awning, shelves and counters inside and two display cases in the window. */
    static void shop(Canvas c, int x1, int z1, int w, int d, Block wall, int idx) {
        int x2 = x1 + w - 1, z2 = z1 + d - 1, mx = (x1 + x2) / 2;
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.POLISHED_ANDESITE);
        c.fill(x1, 0, z1, x2, 4, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, 3, z2, Blocks.WHITE_TERRACOTTA);
        c.fill(x1, 4, z1, x2, 4, z2, Blocks.SMOOTH_STONE);
        c.fill(x1, 3, z1, x2, 3, z1, wall);                                          // sign band
        c.fill(x1 + 1, 1, z1, x2 - 1, 2, z1, Blocks.GLASS_PANE);                     // show window
        c.fill(mx, 0, z1, mx, 2, z1, Canvas.air());
        c.door(mx, 0, z1, Direction.NORTH, Blocks.OAK_DOOR, false);
        for (int x = x1 + 1; x <= x2 - 1; x++) c.set(x, 3, z1 - 1, (x + idx) % 2 == 0 ? Blocks.WHITE_WOOL : wallWool(wall));
        Interiors.shopFloor(c, x1 + 1, z1 + 1, x2 - 1, z2 - 1, 0, 3, c.info.seed() + idx * 977L);
        // the working display cases (right-click opens the shop menu of that kind)
        int[] cx = {x1 + 2, x1 + 3, x2 - 3, x2 - 2};
        for (int i = 0; i < cx.length; i++) {
            c.set(cx[i], 0, z1 + 1, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, (idx + i) & 3));
        }
        c.set(x2 - 1, 0, z2 - 1, ModBlocks.BUSINESS_TERMINAL.get());
    }

    private static Block wallWool(Block terracotta) {
        if (terracotta == Blocks.RED_TERRACOTTA) return Blocks.RED_WOOL;
        if (terracotta == Blocks.CYAN_TERRACOTTA) return Blocks.CYAN_WOOL;
        if (terracotta == Blocks.ORANGE_TERRACOTTA) return Blocks.ORANGE_WOOL;
        if (terracotta == Blocks.BLUE_TERRACOTTA) return Blocks.BLUE_WOOL;
        if (terracotta == Blocks.GREEN_TERRACOTTA) return Blocks.GREEN_WOOL;
        return Blocks.PURPLE_WOOL;
    }

    // ---------------------------------------------------------------- industry
    private static void industry(Canvas c, int lx, int lz) {
        for (int x = lx + 1; x < lx + 34; x++) for (int z = lz + 1; z < lz + 34; z++) {
            c.set(x, -1, z, c.rnd(x, z, 64) < 0.15 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE);
        }
        // warehouse
        int x1 = lx + 2, z1 = lz + 2, x2 = lx + 21, z2 = lz + 15;
        c.fill(x1, 0, z1, x2, 6, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, 5, z2, Blocks.LIGHT_GRAY_CONCRETE);
        c.walls(x1, 5, z1, x2, 5, z2, Blocks.BLUE_CONCRETE);
        c.fill(x1, 6, z1, x2, 6, z2, Blocks.SMOOTH_STONE_SLAB);
        for (int x = x1 + 2; x < x2 - 1; x += 4) {
            c.fill(x, 4, z1, x + 1, 4, z1, Blocks.GLASS_PANE);
            c.fill(x, 4, z2, x + 1, 4, z2, Blocks.GLASS_PANE);
        }
        c.fill(x2, 0, lz + 7, x2, 3, lz + 10, Canvas.air());                          // big gate to the yard
        c.fill(x1, 0, lz + 7, x1, 3, lz + 10, Canvas.air());

        for (int x = x1 + 2; x < x2 - 1; x += 3) {                                   // racks of crates and barrels
            for (int z = z1 + 2; z <= z2 - 2; z++) {
                if (z >= lz + 7 && z <= lz + 10) continue;
                c.set(x, 0, z, (x + z) % 3 == 0 ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP) : Blocks.OAK_PLANKS.defaultBlockState());
                if ((x + z) % 2 == 0) c.set(x, 1, z, Blocks.OAK_PLANKS);
            }
        }
        for (int x = x1 + 3; x < x2; x += 5) for (int z = z1 + 3; z < z2; z += 5) c.set(x, 5, z, Interiors.hangingLantern());
        // factory with two smokestacks
        int fx1 = lx + 2, fz1 = lz + 19, fx2 = lx + 19, fz2 = lz + 31;
        c.fill(fx1, 0, fz1, fx2, 8, fz2, Canvas.air());
        c.walls(fx1, 0, fz1, fx2, 7, fz2, Blocks.BRICKS);
        c.fill(fx1, 8, fz1, fx2, 8, fz2, Blocks.STONE_BRICK_SLAB);
        for (int x = fx1 + 2; x < fx2 - 1; x += 4) {
            c.fill(x, 3, fz1, x + 1, 5, fz1, Blocks.GLASS_PANE);
            c.fill(x, 3, fz2, x + 1, 5, fz2, Blocks.GLASS_PANE);
        }
        c.fill(fx2, 0, lz + 24, fx2, 3, lz + 26, Canvas.air());
        for (int x = fx1 + 2; x < fx2 - 1; x += 3) {
            c.set(x, 0, fz2 - 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH));
            c.set(x, 0, fz1 + 2, x % 2 == 0 ? Blocks.ANVIL.defaultBlockState() : Blocks.GRINDSTONE.defaultBlockState());
            c.set(x, 1, fz2 - 1, Blocks.IRON_BLOCK);
        }
        for (int x = fx1 + 1; x < fx2; x++) c.set(x, -1, lz + 25, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());    // conveyor
        for (int x = fx1 + 3; x < fx2; x += 5) for (int z = fz1 + 3; z < fz2; z += 5) c.set(x, 7, z, Interiors.hangingLantern());
        for (int sx : new int[]{lx + 5, lx + 11}) {
            c.fill(sx, 9, lz + 21, sx + 1, 20, lz + 22, Blocks.BRICKS);
            c.set(sx, 21, lz + 21, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
        }
        // containers in the yard
        Block[] cc = {Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.ORANGE_CONCRETE};
        for (int i = 0; i < 4; i++) {
            int cx = lx + 24 + (i % 2) * 5, cz = lz + 26 + (i / 2) * 3;
            c.fill(cx, 0, cz, cx + 4, 1, cz + 1, cc[i]);
        }
        c.fill(lx + 24, 2, lz + 26, lx + 28, 3, lz + 27, cc[2]);
        // floodlights
        for (int[] p : new int[][]{{lx + 23, lz + 3}, {lx + 33, lz + 3}, {lx + 23, lz + 33}, {lx + 33, lz + 33}}) {
            c.fill(p[0], 0, p[1], p[0], 7, p[1], Blocks.COBBLESTONE_WALL);
            c.fill(p[0], 8, p[1], p[0], 8, p[1], Blocks.SEA_LANTERN);
        }
    }

    // ---------------------------------------------------------------- market square with church
    private static void plaza(Canvas c, int lx, int lz, boolean german) {
        for (int x = lx; x < lx + 35; x++) for (int z = lz; z < lz + 35; z++) {
            double r = c.rnd(x, z, 65);
            c.set(x, -1, z, r < 0.3 ? Blocks.COBBLESTONE : r < 0.55 ? Blocks.ANDESITE : Blocks.STONE_BRICKS);
        }
        church(c, lx, lz);
        // fountain
        int fx = lx + 17, fz = lz + 26;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == 3;
            c.set(fx + dx, -1, fz + dz, ring ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.WATER.defaultBlockState());
            if (ring) c.set(fx + dx, 0, fz + dz, Blocks.STONE_BRICK_SLAB);
        }
        c.fill(fx, -1, fz, fx, 2, fz, Blocks.STONE_BRICK_WALL);
        c.set(fx, 3, fz, Blocks.SEA_LANTERN);
        // market stalls
        Block a = german ? Blocks.RED_WOOL : Blocks.ORANGE_WOOL, b = Blocks.WHITE_WOOL;
        Block[] goods = {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.CAKE, Blocks.COMPOSTER, Blocks.BARREL};
        for (int i = 0; i < STALLS.length; i++) {
            int sx = lx + STALLS[i][0], sz = lz + STALLS[i][1];
            for (int dx = 0; dx < 4; dx++) {
                for (int dz = 0; dz < 3; dz++) c.set(sx + dx, 3, sz + dz, (dx + i) % 2 == 0 ? a : b);
                c.set(sx + dx, 0, sz + 2, Blocks.OAK_PLANKS);
                Block g = goods[(i + dx) % goods.length];
                c.set(sx + dx, 1, sz + 2, g == Blocks.BARREL ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP) : g.defaultBlockState());
            }
            for (int dx : new int[]{0, 3}) for (int dz : new int[]{0, 2}) c.fill(sx + dx, 0, sz + dz, sx + dx, 2, sz + dz, Blocks.OAK_FENCE);
            c.set(sx + 1, 2, sz + 1, Interiors.hangingLantern());
        }
        // trees, benches, lamps
        for (int[] t : new int[][]{{10, 20}, {24, 20}, {10, 32}, {24, 32}, {32, 16}, {2, 16}}) Homes.tree(c, lx + t[0], lz + t[1], german);
        for (int[] bch : new int[][]{{14, 21, 0}, {20, 21, 0}, {13, 31, 1}, {21, 31, 1}}) {
            bench(c, lx + bch[0], lz + bch[1], bch[2] == 0 ? Direction.NORTH : Direction.SOUTH);
        }
        for (int[] p : new int[][]{{8, 24}, {26, 24}, {8, 30}, {26, 30}, {1, 19}, {33, 19}}) lamp(c, lx + p[0], lz + p[1]);
    }

    private static void church(Canvas c, int lx, int lz) {
        int x1 = lx + 13, x2 = lx + 21, z1 = lz + 2, z2 = lz + 13;
        // nave
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.POLISHED_ANDESITE);
        c.fill(x1, 0, z1, x2, 11, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, 6, z2, Blocks.STONE_BRICKS);
        c.walls(x1, 0, z1, x2, 0, z2, Blocks.COBBLESTONE);
        for (int z = z1 + 3; z < z2 - 1; z += 3) {                                   // stained glass
            for (int x : new int[]{x1, x2}) {
                Block g = ((z / 3) & 1) == 0 ? Blocks.RED_STAINED_GLASS_PANE : Blocks.BLUE_STAINED_GLASS_PANE;
                c.fill(x, 1, z, x, 5, z + 1, g);
                c.fill(x, 6, z, x, 6, z + 1, Blocks.YELLOW_STAINED_GLASS_PANE);
            }
        }
        c.fill(lx + 16, 0, z2, lx + 18, 3, z2, Canvas.air());                        // passage to the tower
        roofZ(c, x1, z1, 9, 12, 7, 5, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES);
        // interior: aisle, pews, altar, light
        c.fill(lx + 17, 0, z1 + 1, lx + 17, 0, z2 - 1, Blocks.RED_CARPET);
        for (int z = z1 + 4; z <= z2 - 1; z += 2) {
            for (int dx = 1; dx <= 3; dx++) {
                c.set(lx + 17 - dx, 0, z, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
                c.set(lx + 17 + dx, 0, z, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
            }
        }
        c.fill(lx + 16, 0, z1 + 1, lx + 18, 0, z1 + 1, Blocks.QUARTZ_BLOCK);
        c.set(lx + 16, 1, z1 + 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
        c.set(lx + 18, 1, z1 + 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
        c.set(lx + 17, 1, z1 + 1, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH));
        for (int[] p : new int[][]{{14, 3}, {20, 3}, {14, 9}, {20, 9}, {14, 12}, {20, 12}}) {
            c.set(lx + p[0], 0, lz + p[1], Blocks.OAK_FENCE);
            c.set(lx + p[0], 1, lz + p[1], Blocks.LANTERN);
        }
        for (int z = z1 + 3; z < z2; z += 4) {                                       // chandeliers on chains
            c.fill(lx + 17, 8, z, lx + 17, 10, z, Blocks.CHAIN);
            c.set(lx + 17, 7, z, Interiors.hangingLantern());
        }
        // tower with bell and spire
        int tx1 = lx + 15, tx2 = lx + 19, tz1 = lz + 13, tz2 = lz + 17;
        c.fill(tx1, -1, tz1, tx2, -1, tz2, Blocks.POLISHED_ANDESITE);
        c.fill(tx1, 0, tz1 + 1, tx2, 14, tz2, Canvas.air());
        c.walls(tx1, 0, tz1, tx2, 11, tz2, Blocks.STONE_BRICKS);
        c.walls(tx1, 0, tz1, tx2, 0, tz2, Blocks.COBBLESTONE);
        c.fill(lx + 16, 0, tz1, lx + 18, 3, tz1, Canvas.air());                      // keep the passage open
        c.fill(tx1, 11, tz1, tx2, 11, tz2, Blocks.STONE_BRICKS);
        c.fill(lx + 17, 0, tz2, lx + 17, 2, tz2, Canvas.air());
        c.door(lx + 17, 0, tz2, Direction.SOUTH, Blocks.DARK_OAK_DOOR, false);
        c.fill(lx + 16, 3, tz2, lx + 18, 3, tz2, Blocks.STONE_BRICK_SLAB);
        c.fill(lx + 17, 9, tz1, lx + 17, 10, tz1, Canvas.air());                     // belfry arches
        c.fill(lx + 17, 9, tz2, lx + 17, 10, tz2, Canvas.air());
        c.fill(tx1, 9, lz + 15, tx1, 10, lz + 15, Canvas.air());
        c.fill(tx2, 9, lz + 15, tx2, 10, lz + 15, Canvas.air());
        c.fill(lx + 16, 0, lz + 15, lx + 16, 10, lz + 15, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        c.set(lx + 17, 10, lz + 15, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING)
            .setValue(BellBlock.FACING, Direction.NORTH));
        c.set(lx + 18, 0, lz + 15, Blocks.LANTERN);
        c.fill(tx1, 12, tz1, tx2, 12, tz2, Blocks.DEEPSLATE_TILES);
        c.fill(tx1 + 1, 13, tz1 + 1, tx2 - 1, 13, tz2 - 1, Blocks.DEEPSLATE_TILES);
        c.fill(lx + 17, 14, lz + 15, lx + 17, 16, lz + 15, Blocks.DEEPSLATE_TILES);
        c.fill(lx + 17, 17, lz + 15, lx + 17, 18, lz + 15, Blocks.IRON_BARS);
        c.set(lx + 17, 19, lz + 15, Blocks.GOLD_BLOCK);
        c.set(lx + 16, 18, lz + 15, Blocks.GOLD_BLOCK);
        c.set(lx + 18, 18, lz + 15, Blocks.GOLD_BLOCK);
        // path to the door
        c.fill(lx + 16, -1, lz + 18, lx + 18, -1, lz + 22, Blocks.POLISHED_ANDESITE);
    }

    /** Gable roof with the ridge along z (spans x0-1..x0+w, z0-1..z0+d), gables filled in. */
    private static void roofZ(Canvas c, int x0, int z0, int w, int d, int base, int kmax, Block stairs, Block full) {
        for (int x = x0 - 1; x <= x0 + w; x++) {
            int kw = x - x0 + 1, ke = x0 + w - x, k = Math.min(kw, ke);
            for (int z = z0 - 1; z <= z0 + d; z++) {
                if (k >= kmax) c.set(x, base + kmax - 1, z, full);
                else c.set(x, base + k, z, stair(stairs, kw <= ke ? Direction.EAST : Direction.WEST));
            }
            if (x >= x0 && x <= x0 + w - 1) {
                for (int y = base; y < base + Math.min(k, kmax - 1); y++) {
                    c.set(x, y, z0, Blocks.STONE_BRICKS);
                    c.set(x, y, z0 + d - 1, Blocks.STONE_BRICKS);
                }
            }
        }
        c.fill(x0, base - 1, z0, x0 + w - 1, base - 1, z0, Blocks.STONE_BRICKS);
        c.fill(x0, base - 1, z0 + d - 1, x0 + w - 1, base - 1, z0 + d - 1, Blocks.STONE_BRICKS);
    }

    // ---------------------------------------------------------------- green park
    private static void green(Canvas c, int lx, int lz) {
        c.fill(lx + 16, -1, lz, lx + 17, -1, lz + 34, Blocks.DIRT_PATH);
        c.fill(lx, -1, lz + 16, lx + 34, -1, lz + 17, Blocks.DIRT_PATH);
        c.fill(lx + 21, -2, lz + 5, lx + 29, -1, lz + 11, Blocks.WATER);               // pond
        c.set(lx + 22, 0, lz + 6, Blocks.LILY_PAD);
        c.set(lx + 27, 0, lz + 10, Blocks.LILY_PAD);
        // Arched wooden footbridge across the pond
        c.fill(lx + 24, 0, lz + 5, lx + 26, 0, lz + 11, Blocks.SPRUCE_SLAB);
        c.fill(lx + 24, 1, lz + 6, lx + 24, 1, lz + 10, Blocks.OAK_FENCE);
        c.fill(lx + 26, 1, lz + 6, lx + 26, 1, lz + 10, Blocks.OAK_FENCE);
        for (int gx = 3; gx < 34; gx += 5) {
            for (int gz = 3; gz < 34; gz += 5) {
                if (Math.abs(gx - 16.5) < 3 || Math.abs(gz - 16.5) < 3) continue;
                if (gx >= 19 && gx <= 31 && gz >= 3 && gz <= 13) continue;
                double r = c.rnd(lx + gx, lz + gz, 66);
                if (r < 0.65) bigTree(c, lx + gx + (int) (r * 7) % 3 - 1, lz + gz, r < 0.25);
            }
        }
        for (int i = 0; i < 4; i++) {
            bench(c, lx + 15, lz + 6 + i * 7, Direction.WEST);
            bench(c, lx + 18, lz + 9 + i * 7, Direction.EAST);
        }
        for (int[] p : new int[][]{{15, 4}, {18, 18}, {15, 28}, {4, 15}, {30, 18}}) lamp(c, lx + p[0], lz + p[1]);
        for (int x = lx + 1; x < lx + 34; x++) for (int z = lz + 1; z < lz + 34; z++) {
            double r = c.rnd(x, z, 67);
            if (r < 0.04 && grass(c, x, z)) {
                Block[] f = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.GRASS};
                c.set(x, 0, z, f[(int) (r * 100) % f.length]);
            }
        }
    }

    // ---------------------------------------------------------------- sports ground
    private static void sport(Canvas c, int lx, int lz) {
        for (int x = lx + 1; x < lx + 34; x++) for (int z = lz + 1; z < lz + 34; z++) c.set(x, -1, z, Blocks.GRAY_CONCRETE);
        int px1 = lx + 4, px2 = lx + 30, pz1 = lz + 9, pz2 = lz + 29, mx = (px1 + px2) / 2, mz = (pz1 + pz2) / 2;
        for (int x = px1; x <= px2; x++) for (int z = pz1; z <= pz2; z++) {
            c.set(x, -1, z, ((x - px1) / 3) % 2 == 0 ? Blocks.GREEN_CONCRETE : Blocks.LIME_CONCRETE);
        }
        c.fill(px1, -1, pz1, px2, -1, pz1, Blocks.WHITE_CONCRETE);
        c.fill(px1, -1, pz2, px2, -1, pz2, Blocks.WHITE_CONCRETE);
        c.fill(px1, -1, pz1, px1, -1, pz2, Blocks.WHITE_CONCRETE);
        c.fill(px2, -1, pz1, px2, -1, pz2, Blocks.WHITE_CONCRETE);
        c.fill(mx, -1, pz1, mx, -1, pz2, Blocks.WHITE_CONCRETE);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 2.4 && dist < 3.4) c.set(mx + dx, -1, mz + dz, Blocks.WHITE_CONCRETE);
        }
        for (int gx : new int[]{px1 - 1, px2 + 1}) {                                  // goals
            c.fill(gx, 0, mz - 2, gx, 2, mz - 2, Blocks.IRON_BARS);
            c.fill(gx, 0, mz + 2, gx, 2, mz + 2, Blocks.IRON_BARS);
            c.fill(gx, 2, mz - 2, gx, 2, mz + 2, Blocks.IRON_BARS);
        }
        // stands on the north side, rising away from the pitch
        for (int k = 0; k < 4; k++) {
            for (int x = lx + 6; x <= lx + 28; x++) {
                c.fill(x, 0, lz + 5 - k, x, k - 1, lz + 5 - k, Blocks.SMOOTH_STONE);
                c.set(x, k, lz + 5 - k, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
            }
        }
        for (int[] p : new int[][]{{3, 6}, {32, 6}, {3, 32}, {32, 32}}) {              // floodlights
            c.fill(lx + p[0], 0, lz + p[1], lx + p[0], 9, lz + p[1], Blocks.COBBLESTONE_WALL);
            c.fill(lx + p[0] - 1, 10, lz + p[1], lx + p[0] + 1, 10, lz + p[1], Blocks.SEA_LANTERN);
        }
    }
}

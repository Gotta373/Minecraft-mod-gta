package com.maniaccity.world;

import com.maniaccity.block.DisplayCaseBlock;
import com.maniaccity.furniture.ModFurniture;
import com.maniaccity.furniture.TvBlock;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

/**
 * The shopping mall "Galaktika": one outer lot, two floors around a glass atrium with a fountain and stairs.
 * Ground floor: hypermarket, electronics, jewellery, toys, sweets. First floor: food court (pizza, chicken and burgers,
 * shawarma, cola and coffee), cheap clothes, sports wear, a boutique and a cinema. All coordinates are relative to the
 * lot corner; y = 0 is the ground floor, y = 6 the upper floor. The service ({@code MallService}) staffs and fills it.
 */
public final class Mall {
    private Mall() {}

    /** Opening hours in day ticks: 8:00 to 22:00. */
    public static final int OPEN = 2000, CLOSE = 16000;

    public static boolean isOpen(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= OPEN && t < CLOSE;
    }

    /** A counter: who sells there, where the seller stands and faces, where a customer stands and faces. */
    public record Shop(String profession, int x, int y, int z, float yaw, int cx, int cy, int cz, float cyaw, boolean food) {}

    /** A place to sit: a bottom slab the NPC stands on, the yaw it faces, the table it belongs to (-1 = bench). */
    public record Seat(int x, int y, int z, float yaw, int table) {}

    public static final List<Shop> SHOPS = List.of(
        new Shop("mall_grocer", 6, 0, 30, 270, 8, 0, 30, 90, false),
        new Shop("mall_electronics", 30, 0, 10, 90, 28, 0, 10, 270, false),
        new Shop("mall_jeweller", 30, 0, 16, 90, 28, 0, 16, 270, false),
        new Shop("mall_toys", 30, 0, 22, 90, 28, 0, 22, 270, false),
        new Shop("mall_sweets", 30, 0, 29, 90, 28, 0, 29, 270, true),
        new Shop("mall_pizza", 4, 6, 10, 270, 6, 6, 10, 90, true),
        new Shop("mall_chicken", 4, 6, 16, 270, 6, 6, 16, 90, true),
        new Shop("mall_shawarma", 4, 6, 22, 270, 6, 6, 22, 90, true),
        new Shop("mall_coffee", 4, 6, 29, 270, 6, 6, 29, 90, true),
        new Shop("mall_cheap_clothes", 30, 6, 10, 90, 28, 6, 10, 270, false),
        new Shop("mall_sports", 30, 6, 16, 90, 28, 6, 16, 270, false),
        new Shop("mall_boutique", 30, 6, 22, 90, 28, 6, 22, 270, false),
        new Shop("mall_cinema", 24, 6, 31, 180, 24, 6, 29, 0, true));

    public static final int[] TABLE_Z = {10, 14, 18, 22, 26, 30};
    public static final List<Seat> SEATS = seats();

    private static List<Seat> seats() {
        java.util.ArrayList<Seat> out = new java.util.ArrayList<>();
        for (int t = 0; t < TABLE_Z.length; t++) {
            int z = TABLE_Z[t];
            out.add(new Seat(9, 6, z - 1, 0, t));
            out.add(new Seat(9, 6, z + 1, 180, t));
            out.add(new Seat(8, 6, z, 270, t));
            out.add(new Seat(10, 6, z, 90, t));
        }
        for (int z : new int[]{14, 16, 18}) {
            out.add(new Seat(13, 0, z, 270, -1));
            out.add(new Seat(21, 0, z, 90, -1));
        }
        for (int x : new int[]{13, 14, 20, 21}) out.add(new Seat(x, 6, 31, 180, -1));
        return List.copyOf(out);
    }

    /** Places to stroll to between purchases: corridors, aisles and the balcony. */
    public static final int[][] STROLL = {
        {13, 0, 10}, {21, 0, 12}, {13, 0, 21}, {21, 0, 21}, {14, 0, 31}, {20, 0, 31},
        {5, 0, 15}, {5, 0, 18}, {5, 0, 21}, {5, 0, 24}, {9, 0, 20}, {9, 0, 13},
        {26, 0, 9}, {26, 0, 17}, {26, 0, 21}, {26, 0, 30},
        {13, 6, 10}, {21, 6, 10}, {13, 6, 18}, {21, 6, 18}, {13, 6, 27}, {21, 6, 27}, {17, 6, 31}, {17, 6, 9},
        {7, 6, 12}, {7, 6, 24}, {26, 6, 9}, {26, 6, 15}, {26, 6, 21}, {27, 6, 31}};

    /** The guards walk these rounds. */
    public static final int[][] PATROL = {
        {17, 0, 9}, {13, 0, 20}, {21, 0, 20}, {17, 0, 31}, {9, 0, 12}, {9, 0, 26},
        {13, 6, 10}, {21, 6, 10}, {13, 6, 28}, {21, 6, 28}, {7, 6, 20}, {17, 6, 31}};
    public static final int[][] GUARD_POSTS = {{14, 0, 9}, {20, 0, 30}, {17, 6, 9}};
    /** Two police officers with batons: the ground-floor entrance hall and the upper gallery. */
    public static final int[][] POLICE_POSTS = {{17, 0, 13}, {17, 6, 25}};

    /** Hypermarket aisles: where shoppers with a cart fill it up. */
    public static final int[][] AISLES = {{5, 0, 15}, {5, 0, 18}, {5, 0, 21}, {5, 0, 24}, {9, 0, 16}, {9, 0, 22}, {4, 0, 29}};

    public static final int[] OUTSIDE = {17, 0, 2}, STREET = {17, 0, -2}, FAR = {17, 0, -12};
    /** Two blocks under the atrium floor: proves the mall was really built on this lot. */
    public static final int[] MARKER = {17, -2, 20};

    public static BlockPos at(CityLayout l, int[] lot, int x, int y, int z) {
        return l.abs(lot[0] + x, y, lot[1] + z);
    }

    public static BlockPos at(CityLayout l, int[] lot, int[] p) {
        return at(l, lot, p[0], p[1], p[2]);
    }

    // ------------------------------------------------------------------ building

    private record W(Canvas c, int lx, int lz) {
        void f(int x1, int y1, int z1, int x2, int y2, int z2, Block b) { c.fill(lx + x1, y1, lz + z1, lx + x2, y2, lz + z2, b); }
        void f(int x1, int y1, int z1, int x2, int y2, int z2, BlockState b) { c.fill(lx + x1, y1, lz + z1, lx + x2, y2, lz + z2, b); }
        void s(int x, int y, int z, Block b) { c.set(lx + x, y, lz + z, b); }
        void s(int x, int y, int z, BlockState b) { c.set(lx + x, y, lz + z, b); }
        void w(int x1, int y1, int z1, int x2, int y2, int z2, Block b) { c.walls(lx + x1, y1, lz + z1, lx + x2, y2, lz + z2, b); }
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
    }

    private static BlockState furniture(net.minecraftforge.registries.RegistryObject<Block> b, Direction d) {
        return facing(b.get(), d);
    }

    public static void build(Canvas c, int lx, int lz) {
        int keep = c.wealthOverride;
        c.wealthOverride = 2; // a mall is kept up even in a poor district: no decay palette
        try {
            W w = new W(c, lx, lz);
            shell(w);
            atrium(w);
            hypermarket(w);
            eastUnits(w, 0);
            eastUnits(w, 6);
            foodCourt(w);
            cinema(w);
            forecourt(w);
            for (int x = 4; x <= 28; x += 4)
                for (int z = 10; z <= 30; z += 4) {
                    boolean open = x >= 15 && x <= 19 && z >= 12 && z <= 28;
                    if (!open) w.s(x, 5, z, Blocks.SEA_LANTERN);
                }
        } finally {
            c.wealthOverride = keep;
        }
    }

    private static void shell(W w) {
        w.f(0, 0, 0, 34, 16, 34, Canvas.air());
        w.f(0, -1, 0, 34, -1, 34, Blocks.SMOOTH_STONE);
        w.s(MARKER[0], MARKER[1], MARKER[2], Blocks.CHISELED_QUARTZ_BLOCK);
        // floors and ceilings
        w.f(2, -1, 8, 32, -1, 32, Blocks.POLISHED_DIORITE);
        w.f(2, 5, 8, 32, 5, 32, Blocks.SMOOTH_QUARTZ);
        w.f(1, 11, 7, 33, 11, 33, Blocks.SMOOTH_QUARTZ);
        // outer walls
        w.w(1, 0, 7, 33, 10, 33, Blocks.WHITE_CONCRETE);
        w.f(1, 5, 7, 33, 5, 7, Blocks.BLACK_CONCRETE);
        for (int x = 2; x <= 32; x += 2) w.s(x, 5, 7, Blocks.SEA_LANTERN);
        // glass front with pillars
        for (int y : new int[]{0, 6}) {
            w.f(2, y, 7, 32, y + 4, 7, Blocks.LIGHT_BLUE_STAINED_GLASS);
            for (int x = 1; x <= 33; x += 4) w.f(x, y, 7, x, y + 4, 7, Blocks.WHITE_CONCRETE);
        }
        // side and back windows on the upper floor, a lit band under the roof
        for (int z = 9; z <= 31; z += 4) {
            w.f(1, 7, z, 1, 9, z + 1, Blocks.LIGHT_BLUE_STAINED_GLASS);
            w.f(33, 7, z, 33, 9, z + 1, Blocks.LIGHT_BLUE_STAINED_GLASS);
        }
        w.f(1, 10, 7, 33, 10, 33, Blocks.CYAN_TERRACOTTA);
        w.f(2, 10, 8, 32, 10, 32, Canvas.air());
        // parapet: neon edge
        for (int x = 1; x <= 33; x++) {
            Block b = (x & 1) == 0 ? Blocks.SEA_LANTERN : Blocks.WHITE_CONCRETE;
            w.s(x, 12, 7, b);
            w.s(x, 12, 33, b);
        }
        for (int z = 8; z <= 32; z++) {
            Block b = (z & 1) == 0 ? Blocks.SEA_LANTERN : Blocks.WHITE_CONCRETE;
            w.s(1, 12, z, b);
            w.s(33, 12, z, b);
        }
        // rooftop sign frame
        for (int x : new int[]{9, 25}) w.f(x, 12, 9, x, 15, 9, Blocks.IRON_BARS);
        w.f(9, 16, 9, 25, 16, 9, Blocks.SMOOTH_QUARTZ_SLAB);
        // the main entrance: a five block gap, a canopy and a red carpet
        w.f(15, 0, 7, 19, 3, 7, Canvas.air());
        w.f(14, 4, 3, 20, 4, 6, Blocks.SMOOTH_QUARTZ_SLAB);
        for (int x : new int[]{14, 20}) w.f(x, 0, 3, x, 3, 3, Blocks.QUARTZ_PILLAR);
        for (int x = 15; x <= 19; x += 2) w.s(x, 4, 5, Blocks.SEA_LANTERN);
        // ceiling lights: inside the floor of the upper level and under the roof
        for (int x = 4; x <= 30; x += 4)
            for (int z = 10; z <= 30; z += 4) {
                w.s(x, 5, z, Blocks.SEA_LANTERN);
                w.s(x, 11, z, Blocks.SEA_LANTERN);
            }
    }

    private static void atrium(W w) {
        // corridor floor: checkered stone with a quartz border
        for (int x = 12; x <= 22; x++)
            for (int z = 8; z <= 32; z++)
                w.s(x, -1, z, ((x + z) & 1) == 0 ? Blocks.POLISHED_DIORITE : Blocks.SMOOTH_QUARTZ);
        w.f(15, -1, 8, 19, -1, 12, Blocks.RED_WOOL);
        // the open atrium and the stair opening, a glass skylight above
        w.f(15, 5, 12, 19, 5, 23, Canvas.air());
        w.f(16, 5, 24, 18, 5, 28, Canvas.air());
        w.f(15, 11, 12, 19, 11, 23, Blocks.GLASS);
        // railings
        for (int z = 12; z <= 23; z++) { w.s(14, 6, z, Blocks.GLASS_PANE); w.s(20, 6, z, Blocks.GLASS_PANE); }
        for (int z = 23; z <= 28; z++) { w.s(15, 6, z, Blocks.GLASS_PANE); w.s(19, 6, z, Blocks.GLASS_PANE); }
        for (int x = 15; x <= 19; x++) w.s(x, 6, 11, Blocks.GLASS_PANE);
        // the stairs ("escalator") from the fountain hall to the upper floor
        for (int i = 0; i <= 5; i++) {
            w.f(16, i, 24 + i, 18, i, 24 + i, Interiors.stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH));
            if (i > 0) w.f(16, 0, 24 + i, 18, i - 1, 24 + i, Blocks.SMOOTH_QUARTZ);
        }
        w.f(15, 0, 24, 15, 4, 29, Blocks.GLASS);
        w.f(19, 0, 24, 19, 4, 29, Blocks.GLASS);
        // fountain
        w.f(15, 0, 13, 19, 0, 19, Blocks.SMOOTH_QUARTZ_SLAB);
        w.f(16, -2, 14, 18, -2, 18, Blocks.DARK_PRISMARINE);
        w.f(16, -1, 14, 18, -1, 18, Blocks.WATER);
        w.f(16, 0, 14, 18, 0, 18, Canvas.air());
        w.f(17, -1, 16, 17, 1, 16, Blocks.PRISMARINE_BRICKS);
        w.s(17, 2, 16, Blocks.SEA_LANTERN);
        // benches around it
        for (int z : new int[]{14, 16, 18}) { w.s(13, 0, z, Blocks.BIRCH_SLAB); w.s(21, 0, z, Blocks.BIRCH_SLAB); }
        // plants, ATMs, the guard desk at the door
        for (int[] p : new int[][]{{12, 0, 9}, {22, 0, 9}, {12, 0, 23}, {22, 0, 23}, {12, 6, 9}, {22, 6, 9}})
            w.s(p[0], p[1], p[2], furniture(ModFurniture.PLANT, Direction.SOUTH));
        w.c().atm(w.lx() + 22, 0, w.lz() + 11, Direction.WEST);
        w.c().atm(w.lx() + 22, 0, w.lz() + 31, Direction.WEST);
        w.s(13, 0, 10, Blocks.POLISHED_ANDESITE);
        w.s(13, 1, 10, furniture(ModFurniture.COMPUTER, Direction.EAST).setValue(TvBlock.LIT, true));
        // upper balcony over the entrance and the south lounge
        for (int x : new int[]{13, 14, 20, 21}) w.s(x, 6, 31, Blocks.BIRCH_SLAB);
        w.s(17, 6, 32, furniture(ModFurniture.PLANT, Direction.NORTH));
    }

    private static void hypermarket(W w) {
        w.f(11, 0, 8, 11, 4, 32, Blocks.GLASS);
        w.f(11, 4, 8, 11, 4, 32, Blocks.WHITE_CONCRETE);
        w.f(11, 0, 9, 11, 2, 11, Canvas.air());
        w.f(11, 0, 29, 11, 2, 31, Canvas.air());
        w.f(2, -1, 8, 10, -1, 32, Blocks.WHITE_CONCRETE);
        // shelves: barrels below, goods on top, a lit end cap
        Block[][] goods = {
            {Blocks.MELON, Blocks.PUMPKIN, Blocks.MELON, Blocks.HAY_BLOCK, Blocks.PUMPKIN},
            {Blocks.CHISELED_BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.CHISELED_BOOKSHELF},
            {Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS},
            {Blocks.WHITE_WOOL, Blocks.PINK_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.LIME_WOOL, Blocks.YELLOW_WOOL},
            {Blocks.HONEY_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.HONEYCOMB_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.HONEY_BLOCK}};
        int[] rows = {14, 17, 20, 23, 26};
        for (int r = 0; r < rows.length; r++) {
            for (int x = 3; x <= 7; x++) {
                w.s(x, 0, rows[r], Blocks.BARREL);
                w.s(x, 1, rows[r], goods[r][x - 3]);
            }
            w.s(8, 0, rows[r], Blocks.SMOOTH_QUARTZ);
            w.s(8, 1, rows[r], Blocks.CAKE);
        }
        // fridges along the back wall
        for (int z = 9; z <= 31; z++) {
            w.s(2, 0, z, Blocks.IRON_BLOCK);
            w.s(2, 1, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
            w.s(2, 2, z, Blocks.WHITE_CONCRETE);
        }
        // checkout
        w.f(7, 0, 29, 7, 0, 31, Blocks.SMOOTH_QUARTZ);
        w.s(7, 1, 30, furniture(ModFurniture.COMPUTER, Direction.WEST).setValue(TvBlock.LIT, true));
    }

    private static void unitWalls(W w, int y, int z0, int z1) {
        int mid = (z0 + z1) / 2;
        w.f(23, y, z0, 23, y + 4, z1, Blocks.GLASS);
        w.f(23, y + 4, z0, 23, y + 4, z1, Blocks.WHITE_CONCRETE);
        w.f(23, y, mid, 23, y + 2, mid + 1, Canvas.air());
        if (z1 < 32) w.f(23, y, z1 + 1, 32, y + 4, z1 + 1, Blocks.WHITE_CONCRETE);
    }

    private static void counter(W w, int y, int mid, Block top) {
        w.f(29, y, mid - 1, 29, y, mid + 1, Blocks.SMOOTH_QUARTZ);
        w.s(29, y + 1, mid - 1, top);
    }

    /** Four shops on the east side of a floor (y = 0 or 6). */
    private static void eastUnits(W w, int y) {
        int[][] units = {{8, 12}, {14, 18}, {20, 24}, {26, 32}};
        for (int u = 0; u < units.length; u++) {
            int z0 = units[u][0], z1 = units[u][1], mid = (z0 + z1) / 2;
            if (y == 6 && u == 3) continue; // the cinema
            unitWalls(w, y, z0, z1);
            int kind = (y == 0 ? 0 : 4) + u;
            switch (kind) {
                case 0 -> { // electronics
                    w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.GRAY_CONCRETE);
                    for (int z = z0; z <= z1; z++) w.s(32, y + 1, z, furniture(ModFurniture.TV_WALL, Direction.WEST).setValue(TvBlock.LIT, true));
                    for (int x : new int[]{25, 27}) {
                        w.s(x, y, z0, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, 0));
                        w.s(x, y, z1, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, 0));
                    }
                    counter(w, y, mid, Blocks.AIR);
                    w.s(29, y + 1, mid, furniture(ModFurniture.COMPUTER, Direction.WEST).setValue(TvBlock.LIT, true));
                }
                case 1 -> { // jewellery
                    w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.BLACK_CONCRETE);
                    w.f(24, y - 1, mid, 28, y - 1, mid, Blocks.GOLD_BLOCK);
                    for (int x : new int[]{25, 27}) {
                        w.s(x, y, z0, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, 3));
                        w.s(x, y, z1, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, 3));
                    }
                    counter(w, y, mid, Blocks.AIR);
                    w.s(26, y + 4, mid, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    w.s(26, y + 3, mid, Blocks.CHAIN);
                }
                case 2 -> { // toys
                    for (int x = 24; x <= 32; x++) for (int z = z0; z <= z1; z++)
                        w.s(x, y - 1, z, new Block[]{Blocks.RED_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.LIME_CONCRETE}[(x + z) & 3]);
                    w.f(32, y, z0, 32, y + 1, z1, Blocks.TARGET);
                    w.s(25, y, z0, Blocks.SLIME_BLOCK);
                    w.s(25, y, z1, Blocks.JUKEBOX);
                    w.s(27, y, z0, Blocks.PINK_WOOL);
                    w.s(27, y, z1, Blocks.LIGHT_BLUE_WOOL);
                    counter(w, y, mid, Blocks.AIR);
                }
                case 3 -> { // sweets
                    w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.PINK_TERRACOTTA);
                    w.f(32, y, z0, 32, y, z1, Blocks.SMOOTH_QUARTZ);
                    for (int z = z0; z <= z1; z += 2) w.s(32, y + 1, z, Blocks.CAKE);
                    counter(w, y, mid, Blocks.CAKE);
                    w.s(25, y, z0, Blocks.SMOOTH_QUARTZ);
                    w.s(25, y + 1, z0, Blocks.CAKE);
                }
                case 4 -> { // cheap clothes
                    w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.LIGHT_GRAY_CONCRETE);
                    for (int x = 24; x <= 26; x += 2) {
                        w.s(x, y + 1, z0, Blocks.ORANGE_WOOL);
                        w.s(x, y + 1, z1, Blocks.YELLOW_WOOL);
                    }
                    w.s(26, y, mid, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, 1));
                    counter(w, y, mid, Blocks.AIR);
                }
                case 5 -> { // sports
                    w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.GREEN_TERRACOTTA);
                    w.f(24, y - 1, mid, 28, y - 1, mid, Blocks.WHITE_TERRACOTTA);
                    for (int x = 24; x <= 26; x += 2) {
                        w.s(x, y + 1, z0, Blocks.BLUE_WOOL);
                        w.s(x, y + 1, z1, Blocks.RED_WOOL);
                    }
                    w.s(25, y, z0, Blocks.TARGET);
                    counter(w, y, mid, Blocks.AIR);
                }
                case 6 -> { // boutique
                    w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.DARK_OAK_PLANKS);
                    w.f(25, y - 1, z0 + 1, 27, y - 1, z1 - 1, Blocks.RED_WOOL);
                    w.s(24, y + 1, z0, furniture(ModFurniture.WALL_MIRROR, Direction.SOUTH));
                    w.s(24, y + 1, z1, furniture(ModFurniture.WALL_MIRROR, Direction.NORTH));
                    w.s(32, y, z0, furniture(ModFurniture.ARMCHAIR_RED, Direction.WEST));
                    w.s(26, y, z0, ModBlocks.DISPLAY_CASE.get().defaultBlockState().setValue(DisplayCaseBlock.KIND, 1));
                    for (int z : new int[]{z0, z1}) w.s(32, y + 1, z, Blocks.GOLD_BLOCK);
                    w.s(26, y + 4, mid, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    w.s(26, y + 3, mid, Blocks.CHAIN);
                    counter(w, y, mid, Blocks.AIR);
                }
                default -> { }
            }
        }
    }

    private static void foodCourt(W w) {
        int y = 6;
        w.f(2, y - 1, 8, 13, y - 1, 32, Blocks.SMOOTH_QUARTZ);
        int[][] stalls = {{8, 12}, {14, 18}, {20, 24}, {26, 32}};
        Block[] tiles = {Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.CYAN_TERRACOTTA};
        for (int s = 0; s < stalls.length; s++) {
            int z0 = stalls[s][0], z1 = stalls[s][1], mid = (z0 + z1) / 2;
            w.f(2, y - 1, z0, 4, y - 1, z1, tiles[s]);
            if (z1 < 32) w.f(2, y, z1 + 1, 4, y + 4, z1 + 1, Blocks.WHITE_CONCRETE);
            w.f(5, y, mid - 1, 5, y, mid + 1, Blocks.SMOOTH_QUARTZ);
            w.f(2, y + 3, z0, 5, y + 3, z1, tiles[s]);
            w.f(2, y + 3, z0, 4, y + 3, z1, Canvas.air());
            w.s(2, y, z0, facing(s == 0 ? Blocks.SMOKER : Blocks.FURNACE, Direction.EAST));
            w.s(2, y, z1, furniture(ModFurniture.STOVE_STEEL, Direction.EAST));
            w.s(3, y, z0, Blocks.BARREL);
            switch (s) {
                case 0 -> w.s(5, y + 1, mid - 1, Blocks.CAKE);
                case 1 -> w.s(2, y, mid, Blocks.CAULDRON);
                case 2 -> w.s(2, y, mid, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
                default -> w.s(5, y + 1, mid + 1, Blocks.BREWING_STAND);
            }
        }
        for (int t = 0; t < TABLE_Z.length; t++) w.s(9, y, TABLE_Z[t], furniture(ModFurniture.DINING_TABLE_WHITE, Direction.NORTH));
        for (Seat s : SEATS) if (s.table() >= 0) w.s(s.x(), s.y(), s.z(), Blocks.BIRCH_SLAB);
        // armchairs for the player along the balcony edge
        for (int z : new int[]{12, 20, 28}) w.s(11, y, z, furniture(ModFurniture.ARMCHAIR_RED, Direction.WEST));
    }

    private static void cinema(W w) {
        int y = 6, z0 = 26, z1 = 32;
        w.f(23, y, z0, 23, y + 4, z1, Blocks.BLACK_CONCRETE);
        w.f(23, y, 28, 23, y + 2, 29, Canvas.air());
        w.f(24, y - 1, z0, 32, y - 1, z1, Blocks.BLACK_CONCRETE);
        w.f(24, y, z0 - 1, 32, y + 4, z0 - 1, Blocks.BLACK_CONCRETE);
        w.f(24, y + 5, z0, 32, y + 5, z1, Blocks.BLACK_CONCRETE);
        w.f(33, y, z0, 33, y + 4, z1, Blocks.BLACK_CONCRETE);
        w.f(33, y + 1, z0 + 1, 33, y + 3, z1 - 1, Blocks.WHITE_CONCRETE);
        w.f(24, y, 30, 24, y, 30, Blocks.SMOOTH_QUARTZ);
        w.s(24, y + 1, 30, Blocks.CAKE);
        for (int x : new int[]{26, 28, 30}) for (int z = 27; z <= 31; z++)
            w.s(x, y, z, furniture(x == 30 ? ModFurniture.SOFA_RED : ModFurniture.SOFA_BLACK_LEATHER, Direction.EAST));
        for (int z = z0; z <= z1; z += 2) w.s(24, y + 4, z, Blocks.SHROOMLIGHT);
    }

    private static void forecourt(W w) {
        w.f(0, -1, 0, 34, -1, 6, Blocks.GRAY_CONCRETE);
        w.f(14, -1, 0, 20, -1, 6, Blocks.POLISHED_DIORITE);
        for (int x : new int[]{2, 5, 8, 11, 23, 26, 29, 32}) w.f(x, -1, 1, x, -1, 5, Blocks.WHITE_CONCRETE);
        for (int x : new int[]{12, 22}) {
            w.f(x, 0, 2, x, 0, 5, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
            w.s(x, 0, 3, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
        }
        for (int x : new int[]{0, 34}) for (int z : new int[]{0, 6}) {
            w.f(x, 0, z, x, 3, z, Blocks.IRON_BARS);
            w.s(x, 4, z, Blocks.SEA_LANTERN);
        }
        // a few planters along the sides and back
        for (int z = 10; z <= 30; z += 5) { w.s(0, 0, z, Blocks.POTTED_AZALEA); w.s(34, 0, z, Blocks.POTTED_AZALEA); }
        for (int x = 4; x <= 30; x += 6) w.s(x, 0, 34, Blocks.POTTED_AZALEA);
    }
}

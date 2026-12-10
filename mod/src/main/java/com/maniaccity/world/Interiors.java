package com.maniaccity.world;

import com.maniaccity.furniture.CurtainBlock;
import com.maniaccity.furniture.LongFurnitureBlock;
import com.maniaccity.furniture.ModFurniture;
import com.maniaccity.furniture.SofaBlock;
import com.maniaccity.furniture.TallFurnitureBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.Random;

/**
 * Furniture for rooms: beds, sofas, tables with chairs, kitchens, bathrooms, desks, shelves, plants and lights.
 * Every room is furnished from a plan only (no reading of the world), so neighbouring chunks agree.
 * Furniture of the pack (ModFurniture): FACING is the side the front looks at, i.e. away from the wall the piece stands against.
 * Canvas sets blocks without neighbour updates, so the connected states (sofa shape, curtain shape/top, tall halves, long parts)
 * are written out here by hand.
 */
public final class Interiors {
    private Interiors() {}

    public enum Kind { LIVING, BEDROOM, KITCHEN, BATH, STUDY, STORAGE }

    // ---------------------------------------------------------------- block helpers
    public static BlockState stairs(Block b, Direction backrest) {
        return b.defaultBlockState().setValue(StairBlock.FACING, backrest);
    }

    public static BlockState topSlab(Block b) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    public static BlockState bedPart(Block bed, Direction towardsHead, BedPart part) {
        return bed.defaultBlockState().setValue(BedBlock.FACING, towardsHead).setValue(BedBlock.PART, part);
    }

    public static BlockState hangingLantern() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    public static BlockState chest(Direction front) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front);
    }

    public static BlockState barrel() {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
    }

    public static BlockState furnace(Block b, Direction front) {
        return b.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, front);
    }

    // ---- furniture-pack blocks ----
    /** A piece of the pack whose front looks at {@code facing}. */
    public static BlockState fn(Block b, Direction facing) {
        BlockState st = b.defaultBlockState();
        return st.hasProperty(HorizontalDirectionalBlock.FACING) ? st.setValue(HorizontalDirectionalBlock.FACING, facing) : st;
    }

    /**
     * Shape of a piece in a row of connecting pieces (sofa, curtain). along is the direction the row index grows,
     * prev/next tell whether the neighbours at index-1 / index+1 exist.
     */
    public static SofaBlock.Shape shape(Direction facing, Direction along, boolean prev, boolean next) {
        Direction ccw = facing.getCounterClockWise(), cw = facing.getClockWise();
        boolean minus = (along == ccw && next) || (along.getOpposite() == ccw && prev);
        boolean plus = (along == cw && next) || (along.getOpposite() == cw && prev);
        if (minus && plus) return SofaBlock.Shape.MIDDLE;
        if (plus) return SofaBlock.Shape.LEFT;
        if (minus) return SofaBlock.Shape.RIGHT;
        return SofaBlock.Shape.SINGLE;
    }

    /** Curtains over a window: a column of rows y1..y2 at (x,z); i is the index of the column in a window n wide. */
    public static void curtain(Canvas c, int x, int z, int y1, int y2, Direction facing, Direction along, int i, int n,
                               int color, boolean open) {
        Block b = CURTAINS.get(Math.floorMod(color, CURTAINS.size())).get();
        SofaBlock.Shape sh = shape(facing, along, i > 0, i < n - 1);
        for (int y = y1; y <= y2; y++) {
            BlockState st = fn(b, facing);
            if (st.hasProperty(CurtainBlock.SHAPE)) st = st.setValue(CurtainBlock.SHAPE, sh);
            if (st.hasProperty(CurtainBlock.TOP)) st = st.setValue(CurtainBlock.TOP, y == y2);
            if (st.hasProperty(CurtainBlock.OPEN)) st = st.setValue(CurtainBlock.OPEN, open);
            c.set(x, y, z, st);
        }
    }

    private static final Block[] CARPETS = {Blocks.RED_CARPET, Blocks.BLUE_CARPET, Blocks.GREEN_CARPET, Blocks.BROWN_CARPET,
        Blocks.GRAY_CARPET, Blocks.CYAN_CARPET, Blocks.PURPLE_CARPET, Blocks.LIGHT_GRAY_CARPET};
    private static final Block[] BEDS = {Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GREEN_BED, Blocks.YELLOW_BED, Blocks.CYAN_BED,
        Blocks.PURPLE_BED, Blocks.ORANGE_BED, Blocks.WHITE_BED};

    // sofas and armchairs share the order: gray, beige, navy, red, green, black leather, brown leather
    private static final List<RegistryObject<Block>> SOFAS = List.of(ModFurniture.SOFA_GRAY, ModFurniture.SOFA_BEIGE, ModFurniture.SOFA_NAVY,
        ModFurniture.SOFA_RED, ModFurniture.SOFA_GREEN, ModFurniture.SOFA_BLACK_LEATHER, ModFurniture.SOFA_BROWN_LEATHER);
    private static final List<RegistryObject<Block>> ARMCHAIRS = List.of(ModFurniture.ARMCHAIR_GRAY, ModFurniture.ARMCHAIR_BEIGE,
        ModFurniture.ARMCHAIR_NAVY, ModFurniture.ARMCHAIR_RED, ModFurniture.ARMCHAIR_GREEN, ModFurniture.ARMCHAIR_BLACK_LEATHER,
        ModFurniture.ARMCHAIR_BROWN_LEATHER);
    private static final int[] SOFA_POOR = {0, 1, 4}, SOFA_MID = {0, 1, 2, 3, 4}, SOFA_RICH = {5, 6, 2, 1};

    // wood tones: oak, walnut, white
    private static final List<RegistryObject<Block>> COFFEE_TABLES = List.of(ModFurniture.COFFEE_TABLE_OAK, ModFurniture.COFFEE_TABLE_WALNUT, ModFurniture.COFFEE_TABLE_WHITE);
    private static final List<RegistryObject<Block>> TV_STANDS = List.of(ModFurniture.TV_STAND_OAK, ModFurniture.TV_STAND_WALNUT, ModFurniture.TV_STAND_WHITE);
    private static final List<RegistryObject<Block>> BOOKSHELVES = List.of(ModFurniture.BOOKSHELF_OAK, ModFurniture.BOOKSHELF_WALNUT, ModFurniture.BOOKSHELF_WHITE);
    private static final List<RegistryObject<Block>> NIGHTSTANDS = List.of(ModFurniture.NIGHTSTAND_OAK, ModFurniture.NIGHTSTAND_WALNUT, ModFurniture.NIGHTSTAND_WHITE);
    private static final List<RegistryObject<Block>> WARDROBES = List.of(ModFurniture.WARDROBE_OAK, ModFurniture.WARDROBE_WALNUT, ModFurniture.WARDROBE_WHITE);
    private static final List<RegistryObject<Block>> DESKS = List.of(ModFurniture.DESK_OAK, ModFurniture.DESK_WALNUT, ModFurniture.DESK_WHITE);
    private static final List<RegistryObject<Block>> DINING_TABLES = List.of(ModFurniture.DINING_TABLE_OAK, ModFurniture.DINING_TABLE_WALNUT, ModFurniture.DINING_TABLE_WHITE);
    private static final List<RegistryObject<Block>> DINING_CHAIRS = List.of(ModFurniture.DINING_CHAIR_OAK, ModFurniture.DINING_CHAIR_WALNUT, ModFurniture.DINING_CHAIR_WHITE);
    private static final List<RegistryObject<Block>> OFFICE_CHAIRS = List.of(ModFurniture.OFFICE_CHAIR_GRAY, ModFurniture.OFFICE_CHAIR_NAVY,
        ModFurniture.OFFICE_CHAIR_RED, ModFurniture.OFFICE_CHAIR_BLACK_LEATHER);
    private static final List<RegistryObject<Block>> FLOOR_LAMPS = List.of(ModFurniture.FLOOR_LAMP_CHROME, ModFurniture.FLOOR_LAMP_BLACK);
    private static final List<RegistryObject<Block>> CURTAINS = List.of(ModFurniture.CURTAIN_WHITE, ModFurniture.CURTAIN_BEIGE,
        ModFurniture.CURTAIN_GRAY, ModFurniture.CURTAIN_NAVY, ModFurniture.CURTAIN_RED, ModFurniture.CURTAIN_GREEN);

    // kitchen sets: white, wood, graphite (appliances: white, steel, black)
    private static final List<RegistryObject<Block>> COUNTERS = List.of(ModFurniture.KITCHEN_COUNTER_WHITE, ModFurniture.KITCHEN_COUNTER_WOOD, ModFurniture.KITCHEN_COUNTER_GRAPHITE);
    private static final List<RegistryObject<Block>> SINKS = List.of(ModFurniture.KITCHEN_SINK_WHITE, ModFurniture.KITCHEN_SINK_WOOD, ModFurniture.KITCHEN_SINK_GRAPHITE);
    private static final List<RegistryObject<Block>> UPPERS = List.of(ModFurniture.UPPER_CABINET_WHITE, ModFurniture.UPPER_CABINET_WOOD, ModFurniture.UPPER_CABINET_GRAPHITE);
    private static final List<RegistryObject<Block>> STOVES = List.of(ModFurniture.STOVE_WHITE, ModFurniture.STOVE_STEEL, ModFurniture.STOVE_BLACK);
    private static final List<RegistryObject<Block>> FRIDGES = List.of(ModFurniture.FRIDGE_WHITE, ModFurniture.FRIDGE_STEEL, ModFurniture.FRIDGE_BLACK);
    private static final List<RegistryObject<Block>> MICROWAVES = List.of(ModFurniture.MICROWAVE_WHITE, ModFurniture.MICROWAVE_STEEL, ModFurniture.MICROWAVE_BLACK);

    private static Block of(List<RegistryObject<Block>> list, int i) {
        return list.get(Math.floorMod(i, list.size())).get();
    }

    // ---------------------------------------------------------------- a room being furnished
    /** Free floor of one room on one level. y is the standing level, top the highest free block of the room. */
    public static final class Furn {
        final Canvas c;
        public final int x1, z1, x2, z2, y, top, wealth;
        final Random r;
        final boolean[][] used;
        final boolean[][] bedAt;
        /** True when the north edge of this region is not a real wall (a part of an open-plan flat). */
        boolean openNorth;
        /** Wood tone 0 oak, 1 walnut, 2 white; kitchen set 0 white, 1 wood, 2 graphite: one per room so a room matches. */
        final int tone, kit;
        /** Head cell and wall side of the first bed (for the night stands). */
        int[] bedHead;
        Direction bedWall;

        public Furn(Canvas c, int x1, int z1, int x2, int z2, int y, int top, int wealth, long seed) {
            this.c = c;
            this.x1 = x1; this.z1 = z1; this.x2 = x2; this.z2 = z2;
            this.y = y; this.top = top; this.wealth = wealth;
            this.r = new Random(seed);
            this.used = new boolean[x2 - x1 + 1][z2 - z1 + 1];
            this.bedAt = new boolean[x2 - x1 + 1][z2 - z1 + 1];
            this.tone = wealth == 0 ? (r.nextBoolean() ? 0 : 2) : wealth >= 2 ? (r.nextBoolean() ? 1 : 0) : r.nextInt(3);
            this.kit = wealth >= 2 ? (r.nextBoolean() ? 2 : 1) : r.nextInt(3);
        }

        boolean in(int x, int z) { return x >= x1 && x <= x2 && z >= z1 && z <= z2; }
        boolean free(int x, int z) { return in(x, z) && !used[x - x1][z - z1]; }
        public void reserve(int x, int z) { if (in(x, z)) used[x - x1][z - z1] = true; }
        boolean place(int x, int z, BlockState s) {
            if (!free(x, z)) return false;
            used[x - x1][z - z1] = true;
            if (s.is(Blocks.CHEST) && c.rnd(x+y,z,137) < .65) c.cashChest(x,y,z,s);
            else c.set(x, y, z, s);
            return true;
        }
        boolean place(int x, int z, Block b) { return place(x, z, b.defaultBlockState()); }
        int w() { return x2 - x1 + 1; }
        int d() { return z2 - z1 + 1; }
        int pick(int n) { return r.nextInt(n); }
        boolean fits(int rows) { return top >= y + rows - 1; }
    }

    /** Light: ordinary rooms and rich ones have a ceiling lamp, slums a bare hanging lantern. */
    private static void light(Furn f, int x, int z) {
        if (f.wealth >= 1) f.c.set(x, f.top, z, fn(ModFurniture.CEILING_LAMP.get(), Direction.NORTH));
        else f.c.set(x, f.top, z, hangingLantern());
    }

    private static void lights(Furn f) {
        int cx = (f.x1 + f.x2) / 2, cz = (f.z1 + f.z2) / 2;
        if (f.w() * f.d() <= 20) {
            light(f, cx, cz);
        } else {
            light(f, f.x1 + f.w() / 4, f.z1 + f.d() / 4 + (f.d() > 4 ? 0 : 1));
            light(f, f.x2 - f.w() / 4, f.z2 - f.d() / 4);
        }
        // a lamp in a corner too, so no room is dark even if a ceiling light is lost to decay
        if (f.free(f.x1, f.z1)) {
            if (f.wealth >= 1 && f.fits(2)) tall(f, f.x1, f.z1, of(FLOOR_LAMPS, f.tone), Direction.SOUTH);
            else { f.place(f.x1, f.z1, Blocks.OAK_FENCE); f.c.set(f.x1, f.y + 1, f.z1, Blocks.LANTERN); }
        }
    }

    // ---------------------------------------------------------------- furniture pieces
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** Bed with its head at (hx,hz) against the wall in direction towardsHead. */
    private static boolean bed(Furn f, int hx, int hz, Direction towardsHead, Block color) {
        int fx = hx - towardsHead.getStepX(), fz = hz - towardsHead.getStepZ();
        if (!f.free(hx, hz) || !f.free(fx, fz)) return false;
        f.place(hx, hz, bedPart(color, towardsHead, BedPart.HEAD));
        f.place(fx, fz, bedPart(color, towardsHead, BedPart.FOOT));
        f.bedAt[hx - f.x1][hz - f.z1] = true;
        f.bedAt[fx - f.x1][fz - f.z1] = true;
        if (f.bedHead == null) { f.bedHead = new int[]{hx, hz}; f.bedWall = towardsHead; }
        return true;
    }

    /** First free bed spot against any wall; tries the walls in a seeded order. */
    private static boolean bedAnywhere(Furn f, Block color) {
        int start = f.pick(4);
        for (int i = 0; i < 4; i++) {
            Direction wall = SIDES[(start + i) % 4];
            if (wall == Direction.NORTH && f.openNorth) continue;
            for (int t = 0; t < 12; t++) {
                int x, z;
                if (wall == Direction.NORTH || wall == Direction.SOUTH) {
                    x = f.x1 + 1 + t % Math.max(1, f.w() - 2); z = wall == Direction.NORTH ? f.z1 : f.z2;
                } else {
                    z = f.z1 + 1 + t % Math.max(1, f.d() - 2); x = wall == Direction.WEST ? f.x1 : f.x2;
                }
                if (bed(f, x, z, wall, color)) return true;
            }
        }
        return false;
    }

    /** Two-block-high piece (fridge, wardrobe, floor lamp, bookshelf): lower and upper half written out. */
    private static boolean tall(Furn f, int x, int z, Block b, Direction facing) {
        if (!f.fits(2) || !f.free(x, z)) return false;
        BlockState low = fn(b, facing);
        if (low.hasProperty(TallFurnitureBlock.HALF)) {
            f.place(x, z, low.setValue(TallFurnitureBlock.HALF, DoubleBlockHalf.LOWER));
            f.c.set(x, f.y + 1, z, low.setValue(TallFurnitureBlock.HALF, DoubleBlockHalf.UPPER));
        } else {
            f.place(x, z, low);
        }
        return true;
    }

    /** Piece of the pack standing on the floor. */
    private static boolean piece(Furn f, int x, int z, Block b, Direction facing) {
        return f.place(x, z, fn(b, facing));
    }

    /** Piece standing on top of something at height dy above the floor (microwave on a counter, cabinet on the wall). */
    private static void raised(Furn f, int x, int z, int dy, Block b, Direction facing) {
        if (f.top >= f.y + dy) f.c.set(x, f.y + dy, z, fn(b, facing));
    }

    /** Two-block-long piece (bath): foot at (fx,fz), the head block lies behind it (opposite of facing). */
    private static boolean longPiece(Furn f, int fx, int fz, Direction facing, Block b) {
        int hx = fx - facing.getStepX(), hz = fz - facing.getStepZ();
        if (!f.free(fx, fz) || !f.free(hx, hz)) return false;
        BlockState st = fn(b, facing);
        if (st.hasProperty(LongFurnitureBlock.PART)) {
            f.place(fx, fz, st.setValue(LongFurnitureBlock.PART, BedPart.FOOT));
            f.place(hx, hz, st.setValue(LongFurnitureBlock.PART, BedPart.HEAD));
        } else {
            f.place(fx, fz, st);
        }
        return true;
    }

    /** A row of sofas: the backs are against backWall, so the front looks the other way. */
    private static void sofaRow(Furn f, int x, int z, int len, Direction along, Direction backWall, Block sofa) {
        Direction facing = backWall.getOpposite();
        boolean[] ok = new boolean[len];
        for (int i = 0; i < len; i++) ok[i] = f.free(x + along.getStepX() * i, z + along.getStepZ() * i);
        for (int i = 0; i < len; i++) {
            if (!ok[i]) continue;
            BlockState st = fn(sofa, facing);
            if (st.hasProperty(SofaBlock.SHAPE)) st = st.setValue(SofaBlock.SHAPE, shape(facing, along, i > 0 && ok[i - 1], i + 1 < len && ok[i + 1]));
            f.place(x + along.getStepX() * i, z + along.getStepZ() * i, st);
        }
    }

    /** Carpet on the free floor only: a rug laid after the furniture must not replace a bed half, a fridge or a desk. */
    private static void rug(Furn f, int x1, int z1, int x2, int z2, Block carpet) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            if (f.free(x, z)) f.c.set(x, f.y, z, carpet);
        }
    }

    private static void plant(Furn f, int x, int z) {
        piece(f, x, z, ModFurniture.PLANT.get(), Direction.SOUTH);
    }

    private static int[] sofaPool(Furn f) {
        return f.wealth == 0 ? SOFA_POOR : f.wealth >= 2 ? SOFA_RICH : SOFA_MID;
    }

    // ---------------------------------------------------------------- the rooms
    public static void furnish(Canvas c, Kind kind, int x1, int z1, int x2, int z2, int y, int top, int wealth, long seed,
                               List<int[]> keepFree) {
        Furn f = new Furn(c, x1, z1, x2, z2, y, top, wealth, seed);
        if (keepFree != null) for (int[] k : keepFree) f.reserve(k[0], k[1]);
        Block carpet = CARPETS[f.pick(CARPETS.length)];
        switch (kind) {
            case BEDROOM -> bedroom(f, carpet);
            case LIVING -> living(f, carpet);
            case KITCHEN -> kitchen(f);
            case BATH -> bath(f);
            case STUDY -> study(f);
            case STORAGE -> storage(f);
        }
        lights(f);
    }

    private static void bedroom(Furn f, Block carpet) {
        Block bedColor = BEDS[f.pick(BEDS.length)];
        bedAnywhere(f, bedColor);
        int[] head = f.bedHead;
        Direction wall = f.bedWall;
        if (f.w() * f.d() >= 20) bedAnywhere(f, BEDS[f.pick(BEDS.length)]);         // a roommate
        // night stand beside the head of the first bed
        if (head != null && f.wealth > 0) {
            Direction side = wall.getClockWise();
            if (!piece(f, head[0] + side.getStepX(), head[1] + side.getStepZ(), of(NIGHTSTANDS, f.tone), wall.getOpposite())) {
                piece(f, head[0] - side.getStepX(), head[1] - side.getStepZ(), of(NIGHTSTANDS, f.tone), wall.getOpposite());
            }
        }
        wardrobe(f);
        if (f.wealth > 0) {
            int cx = (f.x1 + f.x2) / 2, cz = (f.z1 + f.z2) / 2;
            rug(f, cx - 1, cz - 1, cx, cz, carpet);
            plant(f, f.x2, f.z2);
        }
        if (f.wealth >= 2 && f.w() * f.d() >= 16) {                                 // a desk with a computer by the window
            int x = f.x1 + 1, z = f.z2;
            if (f.free(x, z)) {
                piece(f, x, z, of(DESKS, f.tone), Direction.NORTH);
                raised(f, x, z, 1, ModFurniture.COMPUTER.get(), Direction.NORTH);
                piece(f, x, z - 1, of(OFFICE_CHAIRS, f.pick(OFFICE_CHAIRS.size())), Direction.SOUTH);
            }
        }
    }

    private static void wardrobe(Furn f) {
        for (Direction wall : SIDES) {
            int x = wall == Direction.WEST ? f.x1 : wall == Direction.EAST ? f.x2 : f.x1 + 1;
            int z = wall == Direction.NORTH ? f.z1 : wall == Direction.SOUTH ? f.z2 : f.z1 + 1;
            if (tall(f, x, z, of(WARDROBES, f.tone), wall.getOpposite())) return;
        }
        // no room for a wardrobe: a chest
        for (Direction wall : SIDES) {
            int x = wall == Direction.WEST ? f.x1 : wall == Direction.EAST ? f.x2 : f.x1 + 1;
            int z = wall == Direction.NORTH ? f.z1 : wall == Direction.SOUTH ? f.z2 : f.z1 + 1;
            if (f.place(x, z, chest(wall.getOpposite()))) return;
        }
    }

    private static void living(Furn f, Block carpet) {
        int w = f.w(), d = f.d();
        boolean horizontal = w >= d;
        int[] pool = sofaPool(f);
        int col = pool[f.pick(pool.length)];
        Block sofa = of(SOFAS, col), chair = of(ARMCHAIRS, col);
        // sofa against the north (or west) wall, facing a coffee table and a TV on the opposite wall
        if (horizontal) {
            int sx = f.x1 + Math.max(1, (w - 3) / 2);
            sofaRow(f, sx, f.z1, Math.min(3, w - 1), Direction.EAST, Direction.NORTH, sofa);
            int tz = f.z1 + 2;
            if (tz <= f.z2) {
                rug(f, sx - 1, f.z1 + 1, sx + 3, Math.min(f.z2, f.z1 + 3), carpet);
                piece(f, sx + 1, tz, of(COFFEE_TABLES, f.tone), Direction.SOUTH);
                piece(f, sx + 3, tz, chair, Direction.WEST);
                piece(f, sx - 1, tz, chair, Direction.EAST);
            }
            tv(f, sx + 1, f.z2, Direction.NORTH);
            tall(f, sx - 1, f.z2, of(BOOKSHELVES, f.tone), Direction.NORTH);
            tall(f, sx + 3, f.z2, of(BOOKSHELVES, f.tone), Direction.NORTH);
        } else {
            int sz = f.z1 + Math.max(1, (d - 3) / 2);
            sofaRow(f, f.x1, sz, Math.min(3, d - 1), Direction.SOUTH, Direction.WEST, sofa);
            int tx = f.x1 + 2;
            if (tx <= f.x2) {
                rug(f, f.x1 + 1, sz - 1, Math.min(f.x2, f.x1 + 3), sz + 3, carpet);
                piece(f, tx, sz + 1, of(COFFEE_TABLES, f.tone), Direction.EAST);
                piece(f, tx, sz + 3, chair, Direction.NORTH);
                piece(f, tx, sz - 1, chair, Direction.SOUTH);
            }
            tv(f, f.x2, sz + 1, Direction.WEST);
            tall(f, f.x2, sz - 1, of(BOOKSHELVES, f.tone), Direction.WEST);
            tall(f, f.x2, sz + 3, of(BOOKSHELVES, f.tone), Direction.WEST);
        }
        if (f.wealth > 0) {
            plant(f, f.x1, f.z2);
            plant(f, f.x2, f.z1);
        }
        if (f.wealth >= 1 && f.free(f.x2, f.z2)) {
            if (!tall(f, f.x2, f.z2, of(BOOKSHELVES, f.tone), Direction.NORTH)) f.place(f.x2, f.z2, chest(Direction.NORTH));
        }
        // sofa bed for guests (the house must always have enough beds)
        if (f.wealth == 0 && w * d >= 12) bedAnywhere(f, Blocks.GRAY_BED);
        // a dining corner when the room is big
        if (w * d >= 30) {
            int tx = f.x2 - 2, tz = f.z1 + 1;
            if (f.free(tx, tz) && f.free(tx + 1, tz)) {
                piece(f, tx, tz, of(DINING_TABLES, f.tone), Direction.NORTH);
                piece(f, tx + 1, tz, of(DINING_TABLES, f.tone), Direction.NORTH);
                piece(f, tx, tz + 1, of(DINING_CHAIRS, f.tone), Direction.NORTH);
                piece(f, tx + 1, tz + 1, of(DINING_CHAIRS, f.tone), Direction.NORTH);
                piece(f, tx, tz - 1, of(DINING_CHAIRS, f.tone), Direction.SOUTH);
                piece(f, tx + 1, tz - 1, of(DINING_CHAIRS, f.tone), Direction.SOUTH);
            }
        }
    }

    /** A TV against a wall: rich homes hang a flat screen over a console, others have a standing set. */
    private static void tv(Furn f, int x, int z, Direction facing) {
        if (!f.free(x, z)) return;
        if (f.wealth >= 2 && f.fits(2)) {
            piece(f, x, z, of(TV_STANDS, f.tone), facing);
            raised(f, x, z, 1, ModFurniture.TV_WALL.get(), facing);
        } else {
            piece(f, x, z, ModFurniture.TV.get(), facing);
        }
    }

    private static void kitchen(Furn f) {
        // counter run along the north wall: counter, stove, counter, sink, counter, counter ...
        int i = 0;
        for (int x = f.x1; x <= f.x2; x++) {
            if (!f.free(x, f.z1)) { i++; continue; }
            int step = i % 6;
            boolean stove = step == 1, sink = step == 3;
            Block b = stove ? of(STOVES, f.kit) : sink ? of(SINKS, f.kit) : of(COUNTERS, f.kit);
            piece(f, x, f.z1, b, Direction.SOUTH);
            if (!stove) raised(f, x, f.z1, 2, of(UPPERS, f.kit), Direction.SOUTH);
            if (!stove && !sink && f.wealth > 0 && step == 4) raised(f, x, f.z1, 1, of(MICROWAVES, f.kit), Direction.SOUTH);
            i++;
        }
        // fridge in a corner and a washing machine in the other
        boolean fridge = false;
        for (int[] corner : new int[][]{{f.x2, f.z2}, {f.x1, f.z2}}) {
            if (!fridge && tall(f, corner[0], corner[1], of(FRIDGES, f.kit), Direction.NORTH)) { fridge = true; continue; }
            if (f.wealth > 0) piece(f, corner[0], corner[1], ModFurniture.WASHING_MACHINE.get(), Direction.NORTH);
        }
        // table with chairs
        int cx = (f.x1 + f.x2) / 2, cz = Math.min(f.z2 - 1, f.z1 + 2);
        if (f.w() >= 3 && cz > f.z1 + 1 && f.free(cx, cz)) {
            piece(f, cx, cz, of(DINING_TABLES, f.tone), Direction.NORTH);
            piece(f, cx - 1, cz, of(DINING_CHAIRS, f.tone), Direction.EAST);
            piece(f, cx + 1, cz, of(DINING_CHAIRS, f.tone), Direction.WEST);
            piece(f, cx, cz + 1, of(DINING_CHAIRS, f.tone), Direction.NORTH);
        }
        if (f.free(f.x1, f.z2)) {
            if (f.wealth > 0) plant(f, f.x1, f.z2); else f.place(f.x1, f.z2, barrel());
        }
    }

    private static void bath(Furn f) {
        // tiled floor
        for (int x = f.x1; x <= f.x2; x++) for (int z = f.z1; z <= f.z2; z++) f.c.set(x, f.y - 1, z, Blocks.WHITE_TERRACOTTA);
        // toilet and sink against the north wall, a mirror over the sink
        piece(f, f.x1, f.z1, ModFurniture.TOILET.get(), Direction.SOUTH);
        if (f.x2 > f.x1 && piece(f, f.x2, f.z1, ModFurniture.BATHROOM_SINK.get(), Direction.SOUTH)) {
            raised(f, f.x2, f.z1, 1, ModFurniture.WALL_MIRROR.get(), Direction.SOUTH);
        }
        // the bath along the west wall: foot to the north, head against the south wall
        if (f.d() >= 3) longPiece(f, f.x1, f.z2 - 1, Direction.NORTH, ModFurniture.BATHTUB.get());
        if (f.wealth > 0) piece(f, f.x2, f.z2, ModFurniture.WASHING_MACHINE.get(), Direction.NORTH);
        else if (f.free(f.x2, f.z2)) f.place(f.x2, f.z2, Blocks.CAULDRON);
    }

    private static void study(Furn f) {
        for (int x = f.x1; x <= f.x2; x++) tall(f, x, f.z1, of(BOOKSHELVES, f.tone), Direction.SOUTH);
        int dz = f.z2 - 1;
        int dx = (f.x1 + f.x2) / 2;
        if (dz > f.z1 + 1 && f.free(dx, dz) && f.free(dx + 1, dz)) {
            piece(f, dx, dz, of(DESKS, f.tone), Direction.SOUTH);
            piece(f, dx + 1, dz, of(DESKS, f.tone), Direction.SOUTH);
            raised(f, dx, dz, 1, ModFurniture.COMPUTER.get(), Direction.SOUTH);
            piece(f, dx, dz + 1 <= f.z2 ? dz + 1 : dz, of(OFFICE_CHAIRS, f.pick(OFFICE_CHAIRS.size())), Direction.NORTH);
        }
        if (f.free(f.x2, f.z2)) plant(f, f.x2, f.z2);
        if (f.wealth > 0 && f.w() * f.d() >= 12) rug(f, dx, f.z1 + 1, dx + 1, f.z1 + 2, Blocks.RED_CARPET);
        bedAnywhere(f, Blocks.WHITE_BED);                                           // doubles as a guest room
    }

    private static void storage(Furn f) {
        for (int x = f.x1; x <= f.x2; x++) {
            if (f.free(x, f.z1)) f.place(x, f.z1, x % 2 == 0 ? barrel() : chest(Direction.SOUTH));
        }
        for (int z = f.z1 + 1; z <= f.z2; z++) {
            if (f.free(f.x1, z)) f.place(f.x1, z, z % 2 == 0 ? barrel() : Blocks.HAY_BLOCK.defaultBlockState());
        }
        bedAnywhere(f, Blocks.GRAY_BED);
    }

    // ---------------------------------------------------------------- non-residential
    /** Office floor: rows of desks with computers and office chairs, plants, a water cooler. */
    public static void office(Canvas c, int x1, int z1, int x2, int z2, int y, int top, long seed) {
        Furn f = new Furn(c, x1, z1, x2, z2, y, top, 1, seed);
        for (int z = z1 + 2; z <= z2 - 2; z += 4) {
            for (int x = x1 + 2; x <= x2 - 2; x += 4) {
                if (!f.free(x, z) || !f.free(x + 1, z)) continue;
                piece(f, x, z, of(DESKS, f.tone), Direction.SOUTH);
                piece(f, x + 1, z, of(DESKS, f.tone), Direction.SOUTH);
                raised(f, x, z, 1, ModFurniture.COMPUTER.get(), Direction.SOUTH);
                raised(f, x + 1, z, 1, ModFurniture.COMPUTER.get(), Direction.SOUTH);
                piece(f, x, z + 1, of(OFFICE_CHAIRS, f.pick(OFFICE_CHAIRS.size())), Direction.NORTH);
                f.reserve(x + 1, z + 1);
            }
        }
        for (int x = x1; x <= x2; x += 5) if (f.free(x, z1)) plant(f, x, z1);
        if (f.free(x2, z2)) f.place(x2, z2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        for (int x = x1 + 3; x <= x2 - 3; x += 6) for (int z = z1 + 3; z <= z2 - 3; z += 6) light(f, x, z);
    }

    /** Shop floor: shelf rows along the walls, a counter, lamps. */
    public static void shopFloor(Canvas c, int x1, int z1, int x2, int z2, int y, int top, long seed) {
        Furn f = new Furn(c, x1, z1, x2, z2, y, top, 1, seed);
        for (int x = x1; x <= x2; x++) {
            shelf(f, x, z2, 2);
        }
        for (int z = z1 + 2; z < z2; z++) {
            shelf(f, x1, z, 2);
            shelf(f, x2, z, 2);
        }
        int mid = (x1 + x2) / 2;
        for (int z = z1 + 3; z < z2 - 1; z += 3) {
            for (int x = mid - 1; x <= mid + 1; x++) f.place(x, z, topSlab(Blocks.OAK_SLAB));
        }
        for (int x = x1 + 2; x <= x2 - 2; x += 4) for (int z = z1 + 2; z <= z2 - 2; z += 4) light(f, x, z);
    }

    private static void shelf(Furn f, int x, int z, int height) {
        if (!f.free(x, z)) return;
        f.place(x, z, Blocks.BOOKSHELF);
        if (height > 1) f.c.set(x, f.y + 1, z, Blocks.BOOKSHELF);
    }

    /** A flat inside a multi-storey block: bedroom, kitchen corner, living corner in one open space. */
    public static void flat(Canvas c, int x1, int z1, int x2, int z2, int y, int top, int wealth, long seed) {
        flat(c, x1, z1, x2, z2, y, top, wealth, seed, java.util.List.of());
    }

    /**
     * Same, and the doorways stay free. A door is {x, z, ix, iz}: the cell just inside the wall and the direction into the
     * flat. Three blocks across and three deep behind each door are kept empty in every room of the flat. Before, the
     * kitchen counter run sat right behind the street door and the wardrobe or bed of the sleeping end behind a door in
     * the south wall: the entrance was walled in by a white block.
     */
    public static void flat(Canvas c, int x1, int z1, int x2, int z2, int y, int top, int wealth, long seed, List<int[]> doors) {
        int midZ = (z1 + z2) / 2;
        List<int[]> clear = new java.util.ArrayList<>();
        for (int[] d : doors) {
            for (int i = 0; i <= 2; i++) for (int k = -1; k <= 1; k++) {
                // along the direction into the flat i blocks, sideways k blocks
                int px = d[0] + d[2] * i + (d[2] == 0 ? k : 0), pz = d[1] + d[3] * i + (d[3] == 0 ? k : 0);
                clear.add(new int[]{px, pz});
            }
        }
        Furn f = new Furn(c, x1, z1, x2, z2, y, top, wealth, seed);
        Block carpet = CARPETS[f.pick(CARPETS.length)];
        // sleeping end at the south wall
        Furn sleep = new Furn(c, x1, midZ + 1, x2, z2, y, top, wealth, seed + 1);
        sleep.openNorth = true;
        for (int[] k : clear) sleep.reserve(k[0], k[1]);
        bedAnywhere(sleep, BEDS[f.pick(BEDS.length)]);
        Furn kit = new Furn(c, x1, z1, x2, midZ - 1, y, top, wealth, seed + 2);
        for (int[] k : clear) kit.reserve(k[0], k[1]);
        kitchen(kit);
        if (x2 - x1 >= 6) {
            Furn liv = new Furn(c, x2 - 3, z1 + 2, x2, midZ, y, top, wealth, seed + 3);
            for (int[] k : clear) liv.reserve(k[0], k[1]);
            // the living corner overlaps the kitchen region: its rug must not cover the fridge, table or chairs
            for (int x = kit.x1; x <= kit.x2; x++) for (int z = kit.z1; z <= kit.z2; z++) {
                if (kit.used[x - kit.x1][z - kit.z1]) liv.reserve(x, z);
            }
            int[] pool = sofaPool(liv);
            sofaRow(liv, x2 - 3, midZ, 3, Direction.EAST, Direction.SOUTH, of(SOFAS, pool[liv.pick(pool.length)]));
            rug(liv, x2 - 3, midZ - 2, x2, midZ - 1, carpet);
        }
        light(f, (x1 + x2) / 2, midZ);
        light(f, (x1 + x2) / 2, z1 + 1);
    }
}

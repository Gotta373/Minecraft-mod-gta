package com.maniaccity.world;

import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Glass skyscrapers of the downtown lots. Only "skyline" cities get them (see {@link CityProfile#skyline}); the other
 * cities keep the classic concrete tower blocks of {@link Extras#towerAt}.
 *
 * Every skyscraper has a tinted-glass curtain wall. Six facade styles, three colour variants each, five crowns and
 * stepped setbacks make the towers of one city look different from each other:
 *   0 Monolith  - black fins every 4 columns, black floor bands
 *   1 Sapphire  - white corners, blue glass mullions and floor bands, setback in the upper third
 *   2 Diagrid   - white diagonal grid over the tinted glass
 *   3 Bronze    - copper mullions and corners
 *   4 Graphite  - glowing sea-lantern edges, grey glass stripes, two setbacks
 *   5 Neon      - coloured glass floor bands lit from the slab behind them
 *
 * Layout of every storey (4 blocks high, like the classic towers, so residents' homes use the same y = 4 * floor):
 * stairs in column x1+1 running south, corridor x1+2..x1+3, a furnished flat from x1+4 to the east wall.
 * The ground floor is a lobby with a reception desk, mailboxes, sofas and plants. The last flight ends in a small
 * stair house on the roof. The antenna stands at the centre of the footprint, as {@link com.maniaccity.phone.Coverage}
 * expects (head at 4 * floors + 12).
 */
public final class Skyscrapers {
    private Skyscrapers() {}

    public static final int STYLES = 6;
    public static final int VARIANTS = 3;

    /** Encoded tower: x, z, width, depth, floors, style + 1 (0 = classic tower), variant. */
    public static boolean isSkyscraper(int[] t) {
        return t.length > 6 && t[5] > 0;
    }

    public static final int FLAT_DOOR_X = 4;
    public static final int FLAT_DOOR_Z = 5;
    public static final int FLAT_SIGN_Y = 2;

    public static boolean residentFloor(int floor) {
        return floor > 0 && floor % 3 == 1;
    }

    public static int apartmentPrice(int floor) {
        return 1400 + 100 * floor;
    }

    public static net.minecraft.core.BlockPos flatInteriorMax(CityLayout layout, int[] t, int floor) {
        return layout.abs(t[0] + t[2] - 2 - insetE(t[5] - 1, t[2], t[4], floor), 4 * floor + 3,
            t[1] + t[3] - 2 - insetS(t[5] - 1, t[4], floor));
    }

    public static void build(Canvas c, int[] t) {
        build(c, t[0], t[1], t[2], t[3], t[4], t[5] - 1, t[6]);
    }

    // ------------------------------------------------------------------ palettes

    private static Block pick(int v, Block a, Block b, Block d) {
        return switch (Math.floorMod(v, 3)) { case 0 -> a; case 1 -> b; default -> d; };
    }

    private static Block frame(int style, int v) {
        return switch (style) {
            case 0 -> pick(v, Blocks.BLACK_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.POLISHED_BLACKSTONE);
            case 1 -> pick(v, Blocks.WHITE_CONCRETE, Blocks.SMOOTH_QUARTZ, Blocks.LIGHT_GRAY_CONCRETE);
            case 2 -> pick(v, Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_QUARTZ);
            case 3 -> pick(v, Blocks.WAXED_CUT_COPPER, Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.WAXED_WEATHERED_CUT_COPPER);
            case 4 -> pick(v, Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE);
            default -> pick(v, Blocks.BLACK_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE);
        };
    }

    private static Block accent(int style, int v) {
        return switch (style) {
            case 0 -> pick(v, Blocks.GRAY_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS);
            case 1 -> pick(v, Blocks.BLUE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS);
            case 2 -> pick(v, Blocks.CYAN_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS);
            case 3 -> pick(v, Blocks.ORANGE_STAINED_GLASS, Blocks.BROWN_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS);
            case 4 -> pick(v, Blocks.GRAY_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS, Blocks.LIGHT_GRAY_STAINED_GLASS);
            default -> pick(v, Blocks.MAGENTA_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.PINK_STAINED_GLASS);
        };
    }

    private static Block lobbyFloor(int style, int v) {
        return switch (style) {
            case 0, 5 -> Blocks.POLISHED_BLACKSTONE;
            case 1, 2 -> Blocks.SMOOTH_QUARTZ;
            case 3 -> Blocks.POLISHED_GRANITE;
            default -> pick(v, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DIORITE);
        };
    }

    private static Block stairBlock(int style) {
        return switch (style) {
            case 0, 5 -> Blocks.POLISHED_BLACKSTONE_STAIRS;
            case 1, 2 -> Blocks.QUARTZ_STAIRS;
            case 3 -> Blocks.POLISHED_GRANITE_STAIRS;
            default -> Blocks.POLISHED_DEEPSLATE_STAIRS;
        };
    }

    private static BlockState stairs(Block b, Direction d) {
        return b.defaultBlockState().setValue(StairBlock.FACING, d);
    }

    // ------------------------------------------------------------------ shape

    /** How far the east wall of storey k steps back (setbacks). */
    private static int insetE(int style, int w, int floors, int k) {
        return switch (style) {
            case 1 -> k >= floors * 2 / 3 ? (w >= 16 ? 4 : 2) : 0;
            case 4 -> k >= floors * 3 / 4 ? (w >= 16 ? 5 : 3) : k >= floors / 2 ? (w >= 16 ? 2 : 1) : 0;
            case 3 -> k >= floors - 3 && w >= 16 ? 3 : 0;
            default -> 0;
        };
    }

    /** How far the south wall of storey k steps back. */
    private static int insetS(int style, int floors, int k) {
        return switch (style) {
            case 1 -> k >= floors * 2 / 3 ? 2 : 0;
            case 4 -> k >= floors * 3 / 4 ? 2 : k >= floors / 2 ? 1 : 0;
            default -> 0;
        };
    }

    /** Facade block of one wall cell. row 0..3 inside the storey (3 = floor slab line), along = position on the face. */
    private static Block facade(int style, int v, int along, int row, int k, boolean corner) {
        Block f = frame(style, v), a = accent(style, v), g = Blocks.TINTED_GLASS;
        int y = 4 * k + row;
        return switch (style) {
            case 0 -> corner || row == 3 || along % 4 == 0 ? f : g;
            case 1 -> corner ? f : row == 3 ? a : along % 3 == 0 ? a : g;
            case 2 -> {
                if (corner) yield f;
                boolean diag = Math.floorMod(along + y, 8) == 0 || Math.floorMod(along - y, 8) == 0;
                yield diag ? f : g;
            }
            case 3 -> corner || along % 3 == 0 ? f : row == 3 ? (k % 2 == 0 ? f : a) : g;
            case 4 -> corner ? Blocks.SEA_LANTERN : row == 3 ? f : (along / 2) % 2 == 0 ? g : a;
            default -> corner ? f : row == 3 ? (along % 2 == 0 ? a : pick(v + 1, Blocks.PURPLE_STAINED_GLASS,
                Blocks.BLUE_STAINED_GLASS, Blocks.RED_STAINED_GLASS)) : g;
        };
    }

    // ------------------------------------------------------------------ building

    public static void build(Canvas c, int x1, int z1, int w, int d, int floors, int style, int v) {
        style = Math.floorMod(style, STYLES);
        int x2 = x1 + w - 1, z2 = z1 + d - 1;
        int roof = 4 * floors;                         // first block above the roof slab
        Block f = frame(style, v);

        // plaza, then a clean volume (crown and antenna included)
        c.fill(x1 - 1, -1, z1 - 1, x2 + 1, -1, z2 + 1, Blocks.SMOOTH_STONE);
        c.fill(x1, -1, z1, x2, -1, z2, lobbyFloor(style, v));
        c.fill(x1 - 1, 0, z1 - 1, x2 + 1, roof + 16, z2 + 1, Canvas.air());

        int wealth = Math.max(2, c.wealthAt(x1, z1));
        Block stair = stairBlock(style);
        for (int k = 0; k < floors; k++) {
            int y = 4 * k;
            int fx2 = x2 - insetE(style, w, floors, k), fz2 = z2 - insetS(style, floors, k);
            // curtain wall
            for (int row = 0; row < 4; row++) {
                for (int x = x1; x <= fx2; x++) {
                    boolean corner = x == x1 || x == fx2;
                    c.set(x, y + row, z1, facade(style, v, x - x1, row, k, corner));
                    c.set(x, y + row, fz2, facade(style, v, x - x1, row, k, corner));
                }
                for (int z = z1 + 1; z < fz2; z++) {
                    c.set(x1, y + row, z, facade(style, v, z - z1, row, k, false));
                    c.set(fx2, y + row, z, facade(style, v, z - z1, row, k, false));
                }
            }
            // floor slab above this storey
            c.fill(x1 + 1, y + 3, z1 + 1, fx2 - 1, y + 3, fz2 - 1, k == floors - 1 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE);
            // a terrace railing where the next storey steps back
            if (k < floors - 1) {
                int nx2 = x2 - insetE(style, w, floors, k + 1), nz2 = z2 - insetS(style, floors, k + 1);
                if (fx2 > nx2) for (int z = z1; z <= fz2; z++) c.set(fx2, y + 4, z, Blocks.GLASS);
                if (fz2 > nz2) for (int x = x1; x <= fx2; x++) c.set(x, y + 4, fz2, Blocks.GLASS);
            }
            // stairs: one flight per storey in column x1+1, open slab above the whole flight
            int xs = x1 + 1;
            for (int i = 0; i < 4; i++) c.set(xs, y + i, z1 + 1 + i, stairs(stair, Direction.SOUTH));
            c.set(xs, y + 3, z1 + 1, Canvas.air());
            c.set(xs, y + 3, z1 + 2, Canvas.air());
            c.set(xs, y + 3, z1 + 3, Canvas.air());
            c.set(xs, y + 3, z1 + 4, stairs(stair, Direction.SOUTH));

            if (k == 0) lobby(c, x1, z1, fx2, fz2, style, v);
            else {
                int doorX = x1 + FLAT_DOOR_X, doorZ = z1 + FLAT_DOOR_Z;
                if (residentFloor(k)) {
                    // Keep the existing open layout and home coordinates for NPC residents.
                    var doors = java.util.List.of(new int[]{doorX, doorZ, 1, 0}, new int[]{doorX, z1 + 2, 1, 0});
                    Interiors.flat(c, doorX, z1 + 1, fx2 - 1, fz2 - 1, y, y + 2, wealth,
                        c.info.seed() + 7919L * k + x1 * 3L + z1 * 5L, doors);
                } else {
                    var doors = java.util.List.of(new int[]{doorX + 1, doorZ, 1, 0});
                    Interiors.flat(c, doorX + 1, z1 + 1, fx2 - 1, fz2 - 1, y, y + 2, wealth,
                        c.info.seed() + 7919L * k + x1 * 3L + z1 * 5L, doors);
                    c.fill(doorX, y, z1 + 1, doorX, y + 2, fz2 - 1, f);
                    c.door(doorX, y, doorZ, Direction.WEST, Blocks.DARK_OAK_DOOR, false);
                    c.set(doorX, y + FLAT_SIGN_Y, doorZ, ModBlocks.PROPERTY_SIGN.get());
                }
            }
            // ceiling lights (the tinted glass lets no daylight in)
            for (int x = x1 + 5; x < fx2; x += 4) for (int z = z1 + 3; z < fz2; z += 4) c.set(x, y + 3, z, Blocks.OCHRE_FROGLIGHT);
            if (z1 + 8 < fz2) c.set(x1 + 2, y + 3, z1 + 8, Blocks.OCHRE_FROGLIGHT);
            // Neon: the coloured floor band is lit from the slab edge behind it
            if (style == 5 && k < floors - 1) {
                for (int x = x1 + 2; x < fx2; x += 2) { c.set(x, y + 3, z1 + 1, Blocks.SEA_LANTERN); c.set(x, y + 3, fz2 - 1, Blocks.SEA_LANTERN); }
            }
        }

        int fx2 = x2 - insetE(style, w, floors, floors - 1), fz2 = z2 - insetS(style, floors, floors - 1);
        // roof parapet
        for (int x = x1; x <= fx2; x++) { c.set(x, roof, z1, f); c.set(x, roof, fz2, f); }
        for (int z = z1; z <= fz2; z++) { c.set(x1, roof, z, f); c.set(fx2, roof, z, f); }
        // stair house over the last flight
        c.walls(x1, roof, z1, x1 + 2, roof + 2, z1 + 5, f);
        c.fill(x1 + 1, roof, z1 + 1, x1 + 1, roof + 2, z1 + 4, Canvas.air());
        c.fill(x1, roof + 3, z1, x1 + 2, roof + 3, z1 + 5, Blocks.SMOOTH_STONE_SLAB);
        c.set(x1 + 1, roof + 2, z1 + 2, Blocks.OCHRE_FROGLIGHT);
        c.door(x1 + 1, roof, z1 + 5, Direction.SOUTH, Blocks.DARK_OAK_DOOR, false);

        crown(c, x1, z1, fx2, fz2, roof, style, v);
        // antenna at the centre of the footprint, head at 4 * floors + 12 (phone coverage)
        int ax = x1 + w / 2, az = z1 + d / 2;
        // the mast starts on the roof slab: some crowns leave the centre column open and the mast used to float there
        c.fill(ax, roof, az, ax, roof + 13, az, ModBlocks.CELL_TOWER.get().defaultBlockState());
        c.set(ax, roof + 14, az, Blocks.RED_CONCRETE.defaultBlockState());
        c.set(ax, roof + 15, az, Blocks.REDSTONE_LAMP.defaultBlockState());
    }

    /** Ground floor: entrance, reception, mailboxes, sofas, plants. */
    private static void lobby(Canvas c, int x1, int z1, int x2, int z2, int style, int v) {
        int doorX = x1 + (x2 - x1 + 1) / 2;
        // glazed entrance: clear glass beside the door, dark oak door, canopy with two lanterns
        c.fill(doorX - 1, 0, z1, doorX + 1, 2, z1, Blocks.GLASS);
        c.fill(doorX, 0, z1, doorX, 1, z1, Canvas.air());
        c.door(doorX, 0, z1, Direction.NORTH, Blocks.DARK_OAK_DOOR, false);
        c.fill(doorX - 2, 3, z1 - 1, doorX + 2, 3, z1 - 1, Blocks.SMOOTH_STONE_SLAB);
        BlockState hanging = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        c.set(doorX - 2, 2, z1 - 1, hanging);
        c.set(doorX + 2, 2, z1 - 1, hanging);
        // reception desk to the east of the entrance path
        for (int x = doorX + 2; x <= Math.min(doorX + 4, x2 - 2); x++) c.set(x, 0, z1 + 4, Blocks.SMOOTH_QUARTZ);
        c.set(Math.min(doorX + 3, x2 - 2), 0, z1 + 6, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
        // mailboxes along the south wall, sofas facing them
        for (int x = x1 + 5; x <= Math.min(x1 + 8, x2 - 1); x++) c.set(x, 0, z2 - 1, Blocks.BARREL);
        if (doorX + 1 < x2 - 1) {
            c.set(x2 - 1, 0, z2 - 3, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST));
            c.set(x2 - 1, 0, z2 - 4, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST));
            c.set(x2 - 2, 0, z2 - 3, accentCarpet(style, v));
            c.set(x2 - 2, 0, z2 - 4, accentCarpet(style, v));
        }
        // plants in the corners
        c.set(x2 - 1, 0, z1 + 1, Blocks.POTTED_BAMBOO);
        c.set(x2 - 1, 0, z2 - 1, Blocks.POTTED_FERN);
        c.set(x1 + 4, 0, z2 - 1, Blocks.POTTED_BAMBOO);
        c.set(doorX - 2, 0, z1 + 1, Blocks.POTTED_FERN);
    }

    private static Block accentCarpet(int style, int v) {
        return switch (style) {
            case 1, 2 -> Blocks.LIGHT_BLUE_CARPET;
            case 3 -> Blocks.ORANGE_CARPET;
            case 5 -> pick(v, Blocks.MAGENTA_CARPET, Blocks.CYAN_CARPET, Blocks.PINK_CARPET);
            default -> Blocks.GRAY_CARPET;
        };
    }

    /** Crown on the roof; returns the highest y it uses. Kept below roof + 9 so the antenna head stays at roof + 12. */
    private static int crown(Canvas c, int x1, int z1, int x2, int z2, int roof, int style, int v) {
        int cx1 = x1 + 4, cz1 = z1 + 2, cx2 = x2 - 2, cz2 = z2 - 2;
        Block f = frame(style, v), a = accent(style, v), g = Blocks.TINTED_GLASS;
        if (cx2 - cx1 < 2 || cz2 - cz1 < 2) return roof;
        int kind = Math.floorMod(style * 2 + v, 5);
        return switch (kind) {
            case 0 -> { // glass lantern: a tinted box with a glowing cap
                c.walls(cx1, roof, cz1, cx2, roof + 3, cz2, g);
                c.fill(cx1, roof, cz1, cx1, roof + 3, cz1, f); c.fill(cx2, roof, cz1, cx2, roof + 3, cz1, f);
                c.fill(cx1, roof, cz2, cx1, roof + 3, cz2, f); c.fill(cx2, roof, cz2, cx2, roof + 3, cz2, f);
                c.fill(cx1, roof + 4, cz1, cx2, roof + 4, cz2, f);
                c.walls(cx1, roof + 4, cz1, cx2, roof + 4, cz2, Blocks.SEA_LANTERN);
                yield roof + 4;
            }
            case 1 -> { // stepped pyramid of coloured glass
                int s = 0;
                while (cx1 + s <= cx2 - s && cz1 + s <= cz2 - s && s < 5) {
                    c.walls(cx1 + s, roof + s, cz1 + s, cx2 - s, roof + s, cz2 - s, s % 2 == 0 ? a : g);
                    s++;
                }
                c.fill(cx1 + s, roof + s, cz1 + s, cx2 - s, roof + s, cz2 - s, Blocks.SEA_LANTERN);
                yield roof + s;
            }
            case 2 -> { // tapering spire base: three shrinking boxes
                int y = roof, i = 0;
                while (i < 3 && cx1 + i * 2 <= cx2 - i * 2 && cz1 + i * 2 <= cz2 - i * 2) {
                    int bx1 = cx1 + i * 2, bz1 = cz1 + i * 2, bx2 = cx2 - i * 2, bz2 = cz2 - i * 2;
                    c.walls(bx1, y, bz1, bx2, y + 1, bz2, i % 2 == 0 ? g : a);
                    c.fill(bx1, y + 2, bz1, bx2, y + 2, bz2, f);
                    y += 3; i++;
                }
                yield y - 1;
            }
            case 3 -> { // fins: the frame rises above the roof in ribs with lit tips
                for (int x = x1 + 3; x <= x2; x += 3) {
                    c.fill(x, roof + 1, z1, x, roof + 4, z1, f); c.set(x, roof + 5, z1, Blocks.SEA_LANTERN);
                    c.fill(x, roof + 1, z2, x, roof + 4, z2, f); c.set(x, roof + 5, z2, Blocks.SEA_LANTERN);
                }
                for (int z = z1 + 3; z < z2; z += 3) {
                    c.fill(x2, roof + 1, z, x2, roof + 4, z, f); c.set(x2, roof + 5, z, Blocks.SEA_LANTERN);
                }
                c.walls(cx1, roof, cz1, cx2, roof + 2, cz2, a);
                c.fill(cx1, roof + 3, cz1, cx2, roof + 3, cz2, f);
                yield roof + 5;
            }
            default -> { // two glass pavilions at the ends of the roof
                int mid = (cx1 + cx2) / 2;
                if (mid - 1 - cx1 >= 1) {
                    c.walls(cx1, roof, cz1, mid - 1, roof + 2, cz2, g);
                    c.fill(cx1, roof + 3, cz1, mid - 1, roof + 3, cz2, Blocks.SEA_LANTERN);
                }
                if (cx2 - (mid + 1) >= 1) {
                    c.walls(mid + 1, roof, cz1, cx2, roof + 4, cz2, g);
                    c.walls(mid + 1, roof + 2, cz1, cx2, roof + 2, cz2, a);
                    c.fill(mid + 1, roof + 5, cz1, cx2, roof + 5, cz2, Blocks.SEA_LANTERN);
                }
                yield roof + 5;
            }
        };
    }
}

package com.maniaccity.world;

import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;

/** Phase 9 buildings: basements, the abandoned house, khrushchyovka panel block and the residential tower. */
public final class Extras {
    private Extras() {}

    private static BlockState bed(Block bed, Direction f, BedPart part) {
        return bed.defaultBlockState().setValue(BedBlock.FACING, f).setValue(BedBlock.PART, part);
    }

    private static BlockState stairs(Block b, Direction f) {
        return b.defaultBlockState().setValue(StairBlock.FACING, f);
    }

    // ---- basement under a house (ladder + hatch next to the west wall, hideout with a hostage cell) ----
    public static void basement(Canvas c, CityLayout.House h, boolean ruined, int hz) {
        int x1 = h.x(), z1 = h.z();
        int x2 = x1 + 10, z2 = z1 + 10;
        Block wall = ruined ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE_BRICKS;
        Block floor = ruined ? Blocks.COBBLESTONE : Blocks.SMOOTH_STONE;
        c.fill(x1, -8, z1, x2, -2, z2, wall);
        c.fill(x1 + 1, -7, z1 + 1, x2 - 1, -2, z2 - 1, Canvas.air());
        c.fill(x1 + 1, -8, z1 + 1, x2 - 1, -8, z2 - 1, floor);
        // ladder from the house floor, open hatch on top
        c.fill(x1 + 1, -7, z1 + hz, x1 + 1, -2, z1 + hz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        c.set(x1 + 1, -1, z1 + hz, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST)
            .setValue(TrapDoorBlock.OPEN, false).setValue(TrapDoorBlock.HALF, Half.TOP));
        // supplies and a bunk
        c.set(x2 - 1, -7, z1 + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        c.cashChest(x2 - 2, -7, z1 + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        c.set(x2 - 1, -7, z1 + 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        c.set(x1 + 3, -7, z1 + 1, Blocks.CRAFTING_TABLE);
        c.set(x1 + 4, -7, z1 + 1, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.SOUTH));
        c.set(x1 + 3, -7, z2 - 1, bed(Blocks.GRAY_BED, Direction.NORTH, BedPart.FOOT));
        c.set(x1 + 3, -7, z2 - 2, bed(Blocks.GRAY_BED, Direction.NORTH, BedPart.HEAD));
        // hostage cell in the south-east corner: iron bars and an iron door
        c.fill(x2 - 4, -7, z2 - 4, x2 - 1, -5, z2 - 4, Blocks.IRON_BARS);
        c.fill(x2 - 4, -7, z2 - 4, x2 - 4, -5, z2 - 1, Blocks.IRON_BARS);
        c.fill(x2 - 4, -7, z2 - 2, x2 - 4, -6, z2 - 2, Canvas.air());
        c.door(x2 - 4, -7, z2 - 2, Direction.EAST, Blocks.IRON_DOOR, false);
        c.set(x2 - 1, -7, z2 - 1, Blocks.HAY_BLOCK);
        // light
        c.set(x1 + 5, -3, z1 + 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        if (ruined) {
            for (int x = x1 + 1; x < x2; x++) for (int z = z1 + 1; z < z2; z++) {
                double r = c.rnd(x, z, 77);
                if (r < 0.08) c.set(x, -7, z, Blocks.COBWEB);
                else if (r < 0.14) c.set(x, -8, z, Blocks.MOSSY_COBBLESTONE);
            }
            c.set(x1 + 5, -3, z1 + 5, Blocks.AIR);
        }
    }

    // ---- the abandoned house: mossy shell with holes, boarded rooms, cobwebs, a locked cellar ----
    public static void abandoned(Canvas c, CityLayout.House h) {
        int x1 = h.x(), z1 = h.z(), x2 = x1 + h.w() - 1, z2 = z1 + h.d() - 1;
        c.fill(x1 - 1, -1, z1 - 1, x2 + 1, -1, z2 + 1, Blocks.COARSE_DIRT);
        c.fill(x1, -1, z1, x2, -1, z2, Blocks.SPRUCE_PLANKS);
        c.fill(x1, 0, z1, x2, 5, z2, Canvas.air());
        for (int x = x1 - 1; x <= x2 + 1; x++) for (int z = z1 - 1; z <= z2 + 1; z++) {
            double r = c.rnd(x, z, 11);
            if (r < 0.35) c.set(x, -1, z, r < 0.12 ? Blocks.MOSS_BLOCK : Blocks.COARSE_DIRT);
            else if (r > 0.93 && (x < x1 || x > x2 || z < z1 || z > z2)) c.set(x, 0, z, Blocks.GRASS.defaultBlockState());
            if (x >= x1 && x <= x2 && z >= z1 && z <= z2 && r > 0.88) c.set(x, -1, z, Blocks.COBBLESTONE);
        }
        // broken walls: every block has a chance to be a mossy or cracked variant, or missing
        for (int y = 0; y <= 3; y++) {
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                if (x != x1 && x != x2 && z != z1 && z != z2) continue;
                double r = c.rnd(x * 7 + y, z, 21 + y);
                if (r < 0.10 + 0.04 * y) continue;                    // hole
                c.set(x, y, z, r < 0.35 ? Blocks.MOSSY_STONE_BRICKS : r < 0.55 ? Blocks.CRACKED_STONE_BRICKS : r < 0.65 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
            }
        }
        // roof: half collapsed
        for (int x = x1 - 1; x <= x2 + 1; x++) for (int z = z1 - 1; z <= z2 + 1; z++) {
            if (c.rnd(x, z, 31) > 0.45) c.set(x, 4, z, Blocks.DARK_OAK_PLANKS);
        }
        c.fill(x1 + 3, 1, z1, x1 + 4, 2, z1, Blocks.AIR);
        c.fill(x2 - 4, 1, z1, x2 - 3, 2, z1, Blocks.AIR);
        // boarded front door: iron door, needs a lockpick
        int mx = (x1 + x2) / 2;
        c.fill(mx, 0, z1, mx, 2, z1, Canvas.air());
        c.door(mx, 0, z1, Direction.NORTH, Blocks.IRON_DOOR, false);
        c.set(mx - 1, 1, z1, Blocks.OAK_PLANKS);
        c.set(mx + 1, 2, z1, Blocks.OAK_PLANKS);
        // wrecked furniture, cobwebs, a squatter's mattress
        for (int x = x1 + 1; x < x2; x++) for (int z = z1 + 1; z < z2; z++) {
            double r = c.rnd(x, z, 41);
            if (r < 0.07) c.set(x, 0, z, Blocks.COBWEB);
            else if (r < 0.10) c.set(x, 0, z, Blocks.CAULDRON);
            else if (r < 0.13) c.set(x, 0, z, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true));
            else if (r < 0.15) c.set(x, 0, z, Blocks.BROWN_MUSHROOM);
        }
        c.set(x1 + 2, 0, z2 - 2, bed(Blocks.GRAY_BED, Direction.NORTH, BedPart.FOOT));
        c.set(x1 + 2, 0, z2 - 3, bed(Blocks.GRAY_BED, Direction.NORTH, BedPart.HEAD));
        c.cashChest(x2 - 2, 0, z2 - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        c.set(x2 - 1, 0, z1 + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));   // in the corner, not behind the door

        c.set(h.x() + h.w() / 2 + 2, 0, h.z() - 1, ModBlocks.PROPERTY_SIGN.get());
        basement(c, h, true, 2);
    }

    // ---- multi-storey buildings with a switchback-free stair flight at the west wall ----
    /**
     * @param partition true: a wall separates the stairwell from the flats (khrushchyovka)
     * @param doorX     x of the street door in the north wall
     */
    public static void block(Canvas c, int x1, int z1, int w, int d, int floors, Block wall, Block band, Block glass,
                             boolean partition, int doorX, boolean panels) {
        int x2 = x1 + w - 1, z2 = z1 + d - 1, top = 4 * floors - 1;
        c.fill(x1 - 1, -1, z1 - 1, x2 + 1, -1, z2 + 1, Blocks.SMOOTH_STONE);
        c.fill(x1, 0, z1, x2, top + 2, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, top, z2, wall);
        if (panels) {
            for (int x = x1; x <= x2; x += 4) {
                c.fill(x, 0, z1, x, top, z1, Blocks.GRAY_CONCRETE);
                c.fill(x, 0, z2, x, top, z2, Blocks.GRAY_CONCRETE);
            }
        }
        for (int k = 1; k <= floors; k++) {
            c.fill(x1 + 1, 4 * k - 1, z1 + 1, x2 - 1, 4 * k - 1, z2 - 1, k == floors ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE);
        }
        c.walls(x1, top + 1, z1, x2, top + 1, z2, wall);                       // roof parapet
        for (int k = 0; k < floors; k++) c.walls(x1, 4 * k + 3, z1, x2, 4 * k + 3, z2, band);
        for (int k = 0; k < floors; k++) {
            int y = 4 * k;
            for (int x = x1 + 2; x <= x2 - 2; x += 3) {
                c.fill(x, y + 1, z1, x + 1, y + 2, z1, glass);
                c.fill(x, y + 1, z2, x + 1, y + 2, z2, glass);
            }
            for (int z = z1 + 2; z <= z2 - 2; z += 3) {
                c.fill(x1, y + 1, z, x1, y + 2, z + 1, glass);
                c.fill(x2, y + 1, z, x2, y + 2, z + 1, glass);
            }
        }
        // stair flights: one per storey, x1+1, rising towards +z. The slab above the flight is open over the WHOLE flight
        // (z1+1 .. z1+3; z1+4 is the top step). With the hole starting one block later the player's head (1.8 tall,
        // 0.6 wide) hit the slab edge as soon as he stepped onto the second stair: that was the bumping head.
        int xs = x1 + 1;
        for (int k = 0; k < floors; k++) {
            for (int i = 0; i < 4; i++) c.set(xs, 4 * k + i, z1 + 1 + i, stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
            c.set(xs, 4 * k + 3, z1 + 1, Canvas.air());
            c.set(xs, 4 * k + 3, z1 + 2, Canvas.air());
            c.set(xs, 4 * k + 3, z1 + 3, Canvas.air());
            c.set(xs, 4 * k + 3, z1 + 4, stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
        }
        // street door and a small canopy
        c.fill(doorX, 0, z1, doorX, 2, z1, Canvas.air());
        c.door(doorX, 0, z1, Direction.NORTH, Blocks.SPRUCE_DOOR, false);
        c.fill(doorX - 1, 3, z1 - 1, doorX + 1, 3, z1 - 1, Blocks.SMOOTH_STONE_SLAB);
        if (partition) {
            for (int k = 0; k < floors; k++) {
                int y = 4 * k;
                c.fill(x1 + 4, y, z1 + 1, x1 + 4, y + 2, z2 - 1, Blocks.WHITE_CONCRETE);
                c.fill(x1 + 4, y, z1 + 5, x1 + 4, y + 1, z1 + 5, Canvas.air());
                c.door(x1 + 4, y, z1 + 5, Direction.EAST, Blocks.SPRUCE_DOOR, false);
            }
        }
        // flats: bedroom end, kitchen, living corner on every storey
        int fx = partition ? x1 + 5 : x1 + 4;
        int wealth = c.wealthAt(x1, z1);
        for (int k = 0; k < floors; k++) {
            int y = 4 * k;
            // every place a street door can be: north wall (the block's own door), south wall and east wall middles
            // (a growth-built block puts its door on the side that faces the ring road, see PlotBuilder.finish)
            java.util.List<int[]> doors = java.util.List.of(
                new int[]{doorX, z1 + 1, 0, 1}, new int[]{(x1 + x2) / 2, z2 - 1, 0, -1}, new int[]{x2 - 1, (z1 + z2) / 2, -1, 0},
                new int[]{x1 + 5, z1 + 5, 1, 0}, new int[]{x1 + 1, (z1 + z2) / 2, 1, 0});
            Interiors.flat(c, fx, z1 + 1, x2 - 1, z2 - 1, y, y + 2, wealth, c.info.seed() + 1000L * k + x1 * 3L + z1, doors);
            c.set(x1 + 3, y + 3, z2 - 3, Blocks.OCHRE_FROGLIGHT);
            c.set(x2 - 4, y + 3, z1 + 4, Blocks.OCHRE_FROGLIGHT);
        }
    }

    /** Khrushchyovka: five-storey grey panel block with balconies on the south side and a basement. */
    public static void khrushchyovka(Canvas c, CityLayout.House h) {
        panelShell(c,h);
        if (Canteens.selected(h)) Canteens.furnish(c,h);
    }

    static void panelShell(Canvas c, CityLayout.House h) {
        int x1 = h.x(), z1 = h.z(), x2 = x1 + h.w() - 1, z2 = z1 + h.d() - 1;
        block(c, x1, z1, h.w(), h.d(), 5, Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.GLASS_PANE, true, x1 + 2, true);
        for (int k = 1; k < 5; k++) {
            for (int bx : new int[]{x1 + 6, x2 - 5}) {
                int y = 4 * k;
                c.fill(bx, y - 1, z2 + 1, bx + 2, y - 1, z2 + 1, Blocks.SMOOTH_STONE_SLAB);
                c.fill(bx, y, z2 + 1, bx + 2, y, z2 + 1, Blocks.IRON_BARS);
                c.fill(bx, y, z2 + 1, bx, y, z2, Blocks.IRON_BARS);
                c.fill(bx + 2, y, z2 + 1, bx + 2, y, z2, Blocks.IRON_BARS);
                c.fill(bx + 1, y, z2, bx + 1, y + 1, z2, Canvas.air());          // balcony door
            }
        }
        c.set(h.x() + h.w() / 2 + 2, 0, h.z() - 1, ModBlocks.PROPERTY_SIGN.get());
        basement(c, h, false, 8);
    }

    /** The residential tower in the farm lot. */
    public static void tower(Canvas c) {
        int[] t = CityLayout.of(c.info).tower();
        towerAt(c, t[0], t[1], t[2], t[3], t[4]);
    }

    /** A skyscraper or tower block with sleek glass palettes, stepped crown, aviation spire & illuminated facade billboards! */
    public static void towerAt(Canvas c, int x1, int z1, int w, int d, int floors) {
        int theme = Math.floorMod(x1 * 17 + z1 * 31, 4);
        Block wall = switch (theme) {
            case 0 -> Blocks.LIGHT_BLUE_CONCRETE;
            case 1 -> Blocks.GRAY_CONCRETE;
            case 2 -> Blocks.WHITE_CONCRETE;
            default -> Blocks.BLUE_CONCRETE;
        };
        Block band = switch (theme) {
            case 0 -> Blocks.CYAN_CONCRETE;
            case 1 -> Blocks.BLACK_CONCRETE;
            case 2 -> Blocks.LIGHT_GRAY_CONCRETE;
            default -> Blocks.LIGHT_BLUE_CONCRETE;
        };
        Block glass = switch (theme) {
            case 1 -> Blocks.CYAN_STAINED_GLASS_PANE;
            case 3 -> Blocks.LIGHT_BLUE_STAINED_GLASS_PANE;
            default -> Blocks.GLASS_PANE;
        };
        int doorX = x1 + (w >= 14 ? 8 : 5);
        block(c, x1, z1, w, d, floors, wall, band, glass, false, doorX, false);
        int x2 = x1 + w - 1, z2 = z1 + d - 1;
        boolean blue = theme == 0 || theme == 3;
        if (blue) blueFacade(c, x1, z1, x2, z2, floors);
        c.fill(doorX - 1, 0, z1, doorX + 1, 2, z1, Canvas.air());
        c.door(doorX, 0, z1, Direction.NORTH, Blocks.SPRUCE_DOOR, false);
        c.fill(x1 + 2, 3, z1 - 1, x2 - 2, 3, z1 - 1, Blocks.SMOOTH_STONE_SLAB);
        if (blue) c.set(doorX, 2, z1, Blocks.SEA_LANTERN);

        int top = 4 * floors;
        // Stepped architectural penthouse crown & illuminated cornice on skyscrapers
        if (floors >= 10) {
            c.walls(x1, top + 1, z1, x2, top + 2, z2, band);
            c.fill(x1 + 2, top, z1 + 2, x2 - 2, top + 5, z2 - 2, wall);
            c.walls(x1 + 2, top + 2, z1 + 2, x2 - 2, top + 4, z2 - 2, glass);
            c.fill(x1 + 2, top + 6, z1 + 2, x2 - 2, top + 6, z2 - 2, Blocks.SEA_LANTERN);

            top += 7;
        }
        // Tall spire + red aviation beacon
        c.fill(x1 + w / 2, top, z1 + d / 2, x1 + w / 2, top + 13, z1 + d / 2, ModBlocks.CELL_TOWER.get().defaultBlockState());
        c.set(x1 + w / 2, top + 14, z1 + d / 2, Blocks.RED_CONCRETE.defaultBlockState());
        c.set(x1 + w / 2, top + 15, z1 + d / 2, Blocks.REDSTONE_LAMP.defaultBlockState());
    }

    /** Light piers, a stone plinth and shallow south-facing balcony screens break up the blue shell.
     * Keep the footprint, window rhythm, stairs, floor levels and antenna coordinates unchanged.
     */
    private static void blueFacade(Canvas c, int x1, int z1, int x2, int z2, int floors) {
        int roof = 4 * floors;
        c.walls(x1, 0, z1, x2, 0, z2, Blocks.SMOOTH_STONE);
        for (int x : new int[]{x1, x2}) for (int z : new int[]{z1, z2})
            c.fill(x, 0, z, x, roof, z, Blocks.WHITE_CONCRETE);
        c.walls(x1, roof + 1, z1, x2, roof + 1, z2, Blocks.SMOOTH_STONE_SLAB);
        var ledge = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
            .setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        // One block of relief only on the rear facade, away from the street entrance and stairwell.
        for (int k = 1; k < floors; k++) for (int x = x1 + 5; x + 1 <= x2 - 2; x += 6) {
            int y = 4 * k;
            c.fill(x, y, z2 + 1, x + 1, y, z2 + 1, ledge);
            c.fill(x, y + 1, z2 + 1, x + 1, y + 1, z2 + 1, Blocks.IRON_BARS);
        }
    }

    /** Draws a glowing neon advertisement billboard mounted directly onto a skyscraper facade. */
    private static void facadeBillboard(Canvas c, int x0, int y0, int z0, int len, int h, boolean alongX, int salt) {
        if (len < 6) return;
        Block[] bgs = {Blocks.CYAN_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.RED_CONCRETE, Blocks.LIME_CONCRETE, Blocks.ORANGE_CONCRETE};
        Block[] fgs = {Blocks.WHITE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.WHITE_CONCRETE};
        int idx = Math.floorMod(salt, bgs.length);
        Block bg = bgs[idx], fg = fgs[idx];
        for (int i = 0; i < len; i++) {
            for (int dy = 0; dy < h; dy++) {
                boolean border = (i == 0 || i == len - 1 || dy == 0 || dy == h - 1);
                boolean lit = border && ((i + dy) % 2 == 0);
                // Bold geometric pixel-art logo / ad lettering inside the billboard
                boolean glyph = !border && (
                    (idx % 3 == 0 && ((dy == 2) || (i % 3 == 1))) ||
                    (idx % 3 == 1 && ((i + dy) % 3 == 0 || dy == h / 2)) ||
                    (idx % 3 == 2 && (i == 2 || i == len - 3 || dy == 1 || dy == h - 2))
                );
                Block blk = lit ? Blocks.SEA_LANTERN : (border ? Blocks.BLACK_CONCRETE : (glyph ? fg : bg));
                int x = alongX ? x0 + i : x0;
                int z = alongX ? z0 : z0 + i;
                c.set(x, y0 + dy, z, blk);
            }
        }
    }

    /** Shop windows inside the food shop and the kiosk: one case per kind. */
    public static void displayCases(Canvas c) {
        CityLayout l = CityLayout.of(c.info);
        int[][] shops = l.shops();
        int x1 = shops[0][0], z1 = shops[0][1], x2 = x1 + shops[0][2] - 1;
        for (int i = 0; i < 4; i++) {
            int x = x1 + 1 + i * 2;
            c.set(x, 0, z1 + 2, ModBlocks.DISPLAY_CASE.get().defaultBlockState()
                .setValue(com.maniaccity.block.DisplayCaseBlock.KIND, i));
        }
        int[] k = l.kiosk();
        for (int i = 0; i < 4; i++) {
            c.set(k[0] + 2 + i * 3, 0, k[1] + k[3] - 2, ModBlocks.DISPLAY_CASE.get().defaultBlockState()
                .setValue(com.maniaccity.block.DisplayCaseBlock.KIND, i));
        }
    }

    /** A lot where a service used to be: rubble, broken wall stubs, weeds. */
    public static void ruinLot(Canvas c, int lx, int lz) {
        c.fill(lx, -1, lz, lx + 34, -1, lz + 34, Blocks.COARSE_DIRT);
        for (int x = lx; x < lx + 35; x++) for (int z = lz; z < lz + 35; z++) {
            double r = c.rnd(x, z, 51);
            if (r < 0.10) c.set(x, -1, z, Blocks.GRAVEL);
            else if (r < 0.16) c.set(x, 0, z, Blocks.GRASS);
            else if (r < 0.18) c.set(x, 0, z, Blocks.COBWEB);
        }
        for (int i = 0; i < 24; i++) {
            int x = lx + 3 + (int) (c.rnd(i, 1, 52) * 28), z = lz + 3 + (int) (c.rnd(i, 2, 52) * 28);
            int h = 1 + (int) (c.rnd(i, 3, 52) * 3);
            c.fill(x, 0, z, x + (i % 2) * 3, h - 1, z + ((i + 1) % 2) * 3, i % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CRACKED_STONE_BRICKS);
        }
        c.set(lx + 17, 0, lz + 17, Blocks.CAMPFIRE);                       // someone camps here
    }
}

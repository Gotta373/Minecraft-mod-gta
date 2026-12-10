package com.maniaccity.world;

import com.maniaccity.registry.ModBlocks;
import com.maniaccity.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Police station, prison, fire station, hospital and courthouse. */
public final class ServiceBuilder {
    private ServiceBuilder() {}

    private static void shell(Canvas c, int x1, int z1, int x2, int z2, int h, Block wall, Block floor, Block roof) {
        c.fill(x1, -1, z1, x2, -1, z2, floor);
        c.fill(x1, 0, z1, x2, h, z2, Canvas.air());
        c.walls(x1, 0, z1, x2, h - 1, z2, wall);
        c.fill(x1, h, z1, x2, h, z2, roof);
    }

    private static void stash(Canvas c, int x, int y, int z, ItemStack... items) {
        c.set(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        if (!c.inClip(x, y, z)) return;
        BlockEntity be = c.level.getBlockEntity(new BlockPos(c.info.ox() + x, c.info.gy() + y, c.info.oz() + z));
        if (be instanceof RandomizableContainerBlockEntity box) {
            for (int i = 0; i < items.length && i < box.getContainerSize(); i++) box.setItem(i, items[i]);
        }
    }

    // ---- police ----
    public static void police(Canvas c) {
        int lx = CityLayout.lotX(0), lz = CityLayout.lotZ(0);
        int x1 = lx + 4, x2 = lx + 30, z1 = lz + 10, z2 = lz + 28;
        c.fill(lx, -1, lz, lx + 34, -1, lz + 9, Blocks.GRAY_CONCRETE);
        shell(c, x1, z1, x2, z2, 10, Blocks.LIGHT_GRAY_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.GRAY_CONCRETE);
        c.fill(x1 + 1, 5, z1 + 1, x2 - 1, 5, z2 - 1, Blocks.SMOOTH_STONE);
        // architectural stone plinth, blue trim bands, corner pilasters & roof parapet
        c.walls(x1, 0, z1, x2, 0, z2, Blocks.STONE_BRICKS);
        c.walls(x1, 4, z1, x2, 4, z2, Blocks.BLUE_CONCRETE);
        c.walls(x1, 9, z1, x2, 9, z2, Blocks.BLUE_CONCRETE);
        c.walls(x1, 11, z1, x2, 11, z2, Blocks.STONE_BRICKS);
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.fill(pt[0], 0, pt[1], pt[0], 11, pt[1], Blocks.STONE_BRICKS);
        // windows on both floors, all 4 walls
        for (int x = x1 + 2; x <= x2 - 2; x++) {
            if ((x - x1) % 4 == 0) continue;
            if (x < lx + 14 || x > lx + 19) c.fill(x, 1, z1, x, 2, z1, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            c.fill(x, 6, z1, x, 8, z1, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            c.fill(x, 1, z2, x, 2, z2, Blocks.GLASS_PANE);
            c.fill(x, 6, z2, x, 8, z2, Blocks.GLASS_PANE);
        }
        for (int z = z1 + 2; z <= z2 - 2; z += 3) {
            c.fill(x1, 1, z, x1, 2, z + 1, Blocks.GLASS_PANE);
            c.fill(x2, 1, z, x2, 2, z + 1, Blocks.GLASS_PANE);
            c.fill(x1, 6, z, x1, 8, z + 1, Blocks.GLASS_PANE);
            c.fill(x2, 6, z, x2, 8, z + 1, Blocks.GLASS_PANE);
        }
        // grand entrance portico with pillars & lanterns
        c.fill(lx + 13, 4, z1 - 3, lx + 20, 4, z1 - 1, Blocks.BLUE_CONCRETE);
        c.fill(lx + 13, 0, z1 - 3, lx + 13, 3, z1 - 3, Blocks.QUARTZ_PILLAR);
        c.fill(lx + 20, 0, z1 - 3, lx + 20, 3, z1 - 3, Blocks.QUARTZ_PILLAR);
        c.set(lx + 14, 3, z1 - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.set(lx + 19, 3, z1 - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.fill(lx + 16, 0, z1, lx + 17, 2, z1, Canvas.air());
        // The vanilla NPC door goal can operate wooden doors but not iron ones.
        c.door(lx + 16, 0, z1, Direction.NORTH, Blocks.DARK_OAK_DOOR, false);
        c.door(lx + 17, 0, z1, Direction.NORTH, Blocks.DARK_OAK_DOOR, false);
        c.fill(lx + 15, 0, z1 - 1, lx + 18, 0, z1 - 1, Blocks.STONE_BRICK_STAIRS);
        // rooftop radio tower
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        c.walls(mx - 2, 11, mz - 2, mx + 2, 12, mz + 2, Blocks.LIGHT_GRAY_CONCRETE);
        c.fill(mx, 11, mz, mx, 18, mz, Blocks.IRON_BARS);
        c.set(mx, 19, mz, Blocks.REDSTONE_LAMP);
        for (int x = x1 + 3; x < x2 - 2; x += 6) {
            c.set(x, 0, z1 + 4, Blocks.OAK_PLANKS);
            c.set(x + 1, 0, z1 + 4, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH));
        }
        c.set(x2 - 2, 0, z2 - 2, Blocks.CHEST.defaultBlockState());
        c.set(x1 + 2, 0, z2 - 2, Blocks.SMITHING_TABLE);
        for (int x = x1 + 4; x < x2; x += 8) c.set(x, 4, (z1 + z2) / 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // Public desk, evidence lockers and an upstairs briefing room.
        c.fill(x1+2,-1,z1+2,x2-2,-1,z1+5,Blocks.BLUE_TERRACOTTA);
        c.fill(x1+2,0,z2-1,x1+8,1,z2-1,Blocks.BARREL);
        c.fill(x2-8,0,z2-1,x2-4,1,z2-1,Blocks.CHISELED_BOOKSHELF);
        c.fill(x2-8,5,z2-3,x2-2,5,z2-2,Canvas.air());
        for (int i=0;i<6;i++) c.fill(x2-8+i,i,z2-3,x2-8+i,i,z2-2,Interiors.stairs(Blocks.STONE_BRICK_STAIRS,Direction.EAST));
        c.fill(x1+6,6,z1+6,x1+11,6,z1+7,Blocks.DARK_OAK_PLANKS);
        c.set(x1+8,7,z1+6,Blocks.CARTOGRAPHY_TABLE);
        for (int x=x1+6;x<=x1+11;x+=2) c.set(x,6,z1+8,Interiors.stairs(Blocks.SPRUCE_STAIRS,Direction.SOUTH));
        c.fill(x1+3,6,z2-1,x1+12,7,z2-1,Blocks.BOOKSHELF);
        for (int x : new int[]{x1+6,x1+14,x2-5}) c.set(x,10,z1+7,Blocks.SEA_LANTERN);
    }

    // ---- prison ----
    public static void prison(Canvas c) {
        int lx = CityLayout.lotX(1), lz = CityLayout.lotZ(0);
        int xe = lx + 34, ze = lz + 34;
        c.fill(lx, -1, lz, xe, -1, ze, Blocks.COARSE_DIRT);
        c.fill(lx, 0, lz, xe, 12, ze, Canvas.air());
        c.walls(lx, 0, lz, xe, 6, ze, Blocks.STONE_BRICKS);
        c.fill(lx, 7, lz, xe, 7, lz, Blocks.IRON_BARS);
        c.fill(lx, 7, ze, xe, 7, ze, Blocks.IRON_BARS);
        c.fill(lx, 7, lz, lx, 7, ze, Blocks.IRON_BARS);
        c.fill(xe, 7, lz, xe, 7, ze, Blocks.IRON_BARS);
        // four corner guard watchtowers
        for (int[] wt : new int[][]{{lx, lz}, {xe - 3, lz}, {lx, ze - 3}, {xe - 3, ze - 3}}) {
            c.walls(wt[0], 7, wt[1], wt[0] + 3, 10, wt[1] + 3, Blocks.STONE_BRICKS);
            c.walls(wt[0], 9, wt[1], wt[0] + 3, 9, wt[1] + 3, Blocks.IRON_BARS);
            c.fill(wt[0] - 1, 11, wt[1] - 1, wt[0] + 4, 11, wt[1] + 4, Blocks.STONE_BRICK_SLAB);
            c.set(wt[0] + 1, 10, wt[1] + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // gate
        c.fill(lx + 16, 2, lz, lx + 18, 3, lz, Blocks.IRON_BARS);
        c.door(lx + 17, 0, lz, Direction.NORTH, Blocks.IRON_DOOR, false);
        c.fill(lx + 16, 3, lz, lx + 18, 3, lz, Blocks.IRON_BARS);
        // Yard: lit path, benches, water and sheltered meal tables. The perimeter gate remains locked.
        c.fill(lx + 16, -1, lz + 1, lx + 18, -1, lz + 19, Blocks.POLISHED_ANDESITE);
        c.set(lx + 10, 0, lz + 8, ModBlocks.PAYPHONE.get());
        for (int x : new int[]{lx + 12, lx + 22}) {
            for (int z : new int[]{lz + 5, lz + 15}) {
                c.fill(x, 0, z, x, 2, z, Blocks.STONE_BRICK_WALL);
                c.set(x, 3, z, Blocks.LANTERN);
            }
        }
        c.fill(lx + 23, -1, lz + 8, lx + 30, -1, lz + 16, Blocks.POLISHED_ANDESITE);
        for (int x : new int[]{lx + 23, lx + 30}) for (int z : new int[]{lz + 8, lz + 16}) {
            c.fill(x, 0, z, x, 3, z, Blocks.STONE_BRICK_WALL);
        }
        c.fill(lx + 23, 4, lz + 8, lx + 30, 4, lz + 16, Blocks.STONE_BRICK_SLAB);
        for (int z : new int[]{lz + 11, lz + 14}) {
            c.fill(lx + 24, 0, z, lx + 29, 0, z, Blocks.SMOOTH_STONE_SLAB);
            c.fill(lx + 24, 0, z - 1, lx + 29, 0, z - 1, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        }
        c.set(lx + 28, 0, lz + 15, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        // cell block
        int bx1 = lx + 3, bx2 = lx + 31, bz1 = lz + 20, bz2 = lz + 32;
        c.fill(bx1, -1, bz1, bx2, -1, bz2, Blocks.STONE_BRICKS);
        c.fill(bx1, 0, bz1, bx2, 5, bz2, Canvas.air());
        c.walls(bx1, 0, bz1, bx2, 4, bz2, Blocks.STONE_BRICKS);
        c.fill(bx1, 5, bz1, bx2, 5, bz2, Blocks.STONE_BRICKS);
        c.door(lx + 17, 0, bz1, Direction.NORTH, Blocks.IRON_DOOR, false);
        prisonDoorButtons(c, lx + 17, bz1);
        c.fill(lx + 4, 0, lz + 24, lx + 30, 4, lz + 31, Blocks.STONE_BRICKS);
        for (int k = 0; k < 3; k++) {
            int cx = lx + 6 + 7 * k;
            c.fill(cx, 0, lz + 25, cx + 4, 3, lz + 31, Canvas.air());
            c.fill(cx, -1, lz + 25, cx + 4, -1, lz + 31, Blocks.POLISHED_ANDESITE);
            c.fill(cx, 2, lz + 24, cx + 4, 2, lz + 24, Blocks.IRON_BARS);
            c.door(cx + 2, 0, lz + 24, Direction.NORTH, Blocks.IRON_DOOR, false);
            prisonDoorButtons(c, cx + 2, lz + 24);
            c.set(cx + 2, 2, bz2, Blocks.IRON_BARS);                         // tiny barred window
            c.set(cx, 0, lz + 30, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH)
                .setValue(BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
            c.set(cx, 0, lz + 31, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH)
                .setValue(BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            c.set(cx + 4, 0, lz + 31, Blocks.CAULDRON);
            c.set(cx + 3, 0, lz + 31, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            c.set(cx + 4, 1, lz + 30, Blocks.SMOOTH_STONE_SLAB);
            c.set(cx + 2, 3, lz + 28, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (int x = lx + 6; x < lx + 30; x += 6) c.set(x, 4, lz + 22, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // Check-in and storage in the side alcoves; leave the cell corridor clear.
        c.fill(bx1+1,-1,bz1+1,bx2-1,-1,bz1+3,Blocks.POLISHED_DEEPSLATE);
        c.fill(bx1+1,0,bz1+1,bx1+3,0,bz1+1,Blocks.SMOOTH_STONE);
        c.set(bx1+2,1,bz1+1,Blocks.LECTERN);
        c.fill(bx2-2,0,bz1+1,bx2-1,1,bz1+1,Blocks.BARREL);
    }

    private static void prisonDoorButtons(Canvas c, int x, int z) {
        BlockState button = Blocks.STONE_BUTTON.defaultBlockState()
            .setValue(ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
        c.set(x, 0, z - 1, button);
        c.set(x, 0, z + 1, button);
    }

    // ---- fire station ----
    public static void fire(Canvas c) {
        int lx = CityLayout.lotX(0), lz = CityLayout.lotZ(1);
        int x1 = lx + 4, x2 = lx + 30, z1 = lz + 3, z2 = lz + 31;
        c.fill(lx, -1, lz, lx + 3, -1, lz + 34, Blocks.GRAY_CONCRETE);
        shell(c, x1, z1, x2, z2, 11, Blocks.BRICKS, Blocks.SMOOTH_STONE, Blocks.GRAY_CONCRETE);
        c.fill(x1 + 1, 6, z1 + 1, x2 - 1, 6, z2 - 1, Blocks.OAK_PLANKS);
        c.walls(x1, 0, z1, x2, 0, z2, Blocks.STONE_BRICKS);
        c.walls(x1, 5, z1, x2, 5, z2, Blocks.WHITE_CONCRETE);
        c.walls(x1, 10, z1, x2, 10, z2, Blocks.RED_CONCRETE);
        c.walls(x1, 12, z1, x2, 12, z2, Blocks.STONE_BRICK_SLAB);
        // second floor crew-quarters windows
        for (int z = z1 + 3; z <= z2 - 3; z += 4) {
            c.fill(x1, 7, z, x1, 9, z + 1, Blocks.GLASS_PANE);
            c.fill(x2, 7, z, x2, 9, z + 1, Blocks.GLASS_PANE);
        }
        for (int x = x1 + 3; x <= x2 - 3; x += 4) {
            c.fill(x, 7, z1, x + 1, 9, z1, Blocks.GLASS_PANE);
            c.fill(x, 7, z2, x + 1, 9, z2, Blocks.GLASS_PANE);
        }
        // arched apparatus bays with white stone framing
        for (int bay = 0; bay < 2; bay++) {
            int z = lz + 6 + bay * 13;
            c.fill(x1, 0, z - 1, x1, 4, z - 1, Blocks.QUARTZ_PILLAR);
            c.fill(x1, 0, z + 5, x1, 4, z + 5, Blocks.QUARTZ_PILLAR);
            c.fill(x1, 0, z, x1, 3, z + 4, Canvas.air());
            c.fill(x1, 4, z, x1, 4, z + 4, Blocks.IRON_BARS);
            c.set(x1 - 1, 4, z + 2, Blocks.LANTERN);
        }
        // classic brick hose-drying & watch tower
        c.walls(x2 - 5, 11, z1, x2, 17, z1 + 5, Blocks.BRICKS);
        c.walls(x2 - 5, 15, z1, x2, 16, z1 + 5, Blocks.GLASS_PANE);
        c.fill(x2 - 6, 18, z1 - 1, x2 + 1, 18, z1 + 6, Blocks.RED_CONCRETE);
        c.fill(x2 - 5, 19, z1, x2, 19, z1 + 5, Blocks.RED_CONCRETE);
        c.set(x2 - 2, 15, z1 + 2, Blocks.BELL);
        c.set(x2 - 2, 20, z1 + 2, Blocks.LANTERN);
        c.door(x1, 0, lz + 15, Direction.WEST, Blocks.IRON_DOOR, false);
        c.set(x2 - 2, 0, z2 - 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        c.set(x2 - 2, 0, z1 + 2, Blocks.CHEST.defaultBlockState());
        for (int z = z1 + 5; z < z2; z += 7) c.set(x1 + 12, 5, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // Ground-floor lockers and equipment bench, with an accessible crew lounge upstairs.
        c.fill(x2-1,0,z1+4,x2-1,1,z1+12,Blocks.BARREL);
        c.set(x2-3,0,z1+5,Blocks.GRINDSTONE);
        c.set(x2-3,0,z1+7,Blocks.SMITHING_TABLE);
        c.fill(x2-8,6,z2-5,x2-2,6,z2-4,Canvas.air());
        for (int i=0;i<7;i++) c.fill(x2-8+i,i,z2-5,x2-8+i,i,z2-4,Interiors.stairs(Blocks.BRICK_STAIRS,Direction.EAST));
        c.fill(x1+3,6,z1+3,x2-4,6,z1+10,Blocks.SPRUCE_PLANKS);
        for (int x=x1+4;x<x1+13;x+=3) {
            c.bed(x,7,z1+8,Direction.NORTH,Blocks.RED_BED);
            c.set(x+1,7,z1+8,Blocks.BARREL);
        }
        c.fill(x1+5,7,z2-8,x1+8,7,z2-8,Blocks.SPRUCE_PLANKS);
        c.fill(x1+5,7,z2-7,x1+8,7,z2-7,Interiors.stairs(Blocks.DARK_OAK_STAIRS,Direction.SOUTH));
        c.set(x1+5,7,z2-4,Blocks.SMOKER);
        for (int x : new int[]{x1+6,x1+15,x2-3}) c.set(x,11,z2-8,Blocks.OCHRE_FROGLIGHT);
    }

    // ---- hospital: 3-story modern medical center with red cross facade, ambulance canopy & helipad ----
    public static void hospital(Canvas c) {
        int lx = CityLayout.lotX(2), lz = CityLayout.lotZ(1);
        int x1 = lx + 3, x2 = lx + 28, z1 = lz + 3, z2 = lz + 31;
        c.fill(lx + 29, -1, lz, lx + 34, -1, lz + 34, Blocks.GRAY_CONCRETE);
        // 3 full storeys (y = 0..12)
        shell(c, x1, z1, x2, z2, 13, Blocks.WHITE_CONCRETE, Blocks.QUARTZ_BLOCK, Blocks.GRAY_CONCRETE);
        c.fill(x1 + 1, 4, z1 + 1, x2 - 1, 4, z2 - 1, Blocks.WHITE_CONCRETE);
        c.fill(x1 + 1, 8, z1 + 1, x2 - 1, 8, z2 - 1, Blocks.WHITE_CONCRETE);
        c.walls(x1, 0, z1, x2, 0, z2, Blocks.POLISHED_ANDESITE);
        // cyan glass ribbon bands & white quartz pilasters on every floor
        for (int fl = 0; fl < 3; fl++) {
            int y0 = fl * 4;
            c.walls(x1, y0 + 3, z1, x2, y0 + 3, z2, Blocks.CYAN_TERRACOTTA);
            for (int z = z1 + 2; z <= z2 - 2; z++) {
                if ((z - z1) % 4 == 0) continue;
                if (fl > 0 || z < lz + 13 || z > lz + 20) c.fill(x2, y0 + 1, z, x2, y0 + 2, z, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                c.fill(x1, y0 + 1, z, x1, y0 + 2, z, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            }
            for (int x = x1 + 2; x <= x2 - 2; x++) {
                if ((x - x1) % 4 == 0) continue;
                c.fill(x, y0 + 1, z1, x, y0 + 2, z1, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                c.fill(x, y0 + 1, z2, x, y0 + 2, z2, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            }
        }
        for (int[] pt : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.fill(pt[0], 0, pt[1], pt[0], 14, pt[1], Blocks.QUARTZ_PILLAR);
        // rooftop safety parapet + yellow helipad H + corner lanterns
        c.walls(x1, 14, z1, x2, 14, z2, Blocks.WHITE_CONCRETE);
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        c.walls(mx - 5, 13, mz - 5, mx + 5, 13, mz + 5, Blocks.WHITE_CONCRETE);
        c.fill(mx - 2, 13, mz - 3, mx - 2, 13, mz + 3, Blocks.YELLOW_CONCRETE);
        c.fill(mx + 2, 13, mz - 3, mx + 2, 13, mz + 3, Blocks.YELLOW_CONCRETE);
        c.fill(mx - 1, 13, mz, mx + 1, 13, mz, Blocks.YELLOW_CONCRETE);
        for (int[] lp : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) c.set(lp[0], 15, lp[1], Blocks.LANTERN);
        // large red cross emblem on the upper front facade (y = 6..10)
        c.fill(x2, 5, lz + 13, x2, 11, lz + 19, Blocks.WHITE_CONCRETE);
        c.fill(x2, 6, lz + 16, x2, 10, lz + 16, Blocks.RED_CONCRETE);
        c.fill(x2, 8, lz + 14, x2, 8, lz + 18, Blocks.RED_CONCRETE);
        // protruding ambulance entrance canopy on quartz columns
        c.fill(x2 + 1, 3, lz + 12, x2 + 4, 3, lz + 20, Blocks.SMOOTH_QUARTZ);
        c.fill(x2 + 1, 4, lz + 12, x2 + 4, 4, lz + 20, Blocks.CYAN_TERRACOTTA);
        c.fill(x2 + 4, 0, lz + 12, x2 + 4, 2, lz + 12, Blocks.QUARTZ_PILLAR);
        c.fill(x2 + 4, 0, lz + 20, x2 + 4, 2, lz + 20, Blocks.QUARTZ_PILLAR);
        c.set(x2 + 2, 2, lz + 14, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        c.set(x2 + 2, 2, lz + 18, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // entrance doors & ground-floor ward + reception
        c.fill(x2, 0, lz + 15, x2, 2, lz + 17, Canvas.air());
        c.door(x2, 0, lz + 16, Direction.EAST, Blocks.IRON_DOOR, false);
        c.fill(x2 - 5, 0, lz + 14, x2 - 5, 0, lz + 18, Blocks.SMOOTH_QUARTZ);
        c.set(x2 - 5, 1, lz + 16, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST));
        for (int i = 0; i < 4; i++) {
            int z = lz + 6 + i * 6;
            c.fill(x1 + 1, 0, z - 2, x1 + 4, 2, z - 2, Blocks.WHITE_CONCRETE); // privacy partition
            c.set(x1 + 2, 0, z, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST)
                .setValue(BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
            c.set(x1 + 1, 0, z, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST)
                .setValue(BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        }
        c.set(x2 - 3, 0, z1 + 2, Blocks.BREWING_STAND);
        for (int z = z1 + 5; z < z2; z += 7) {
            c.set(lx + 14, 3, z, Blocks.SEA_LANTERN);
            c.set(lx + 14, 7, z, Blocks.SEA_LANTERN);
        }
        // Wards and consultation rooms on the formerly closed upper floors. Two parallel stair flights
        // have separate openings and share a full-width landing.
        for (int floor = 0; floor < 2; floor++) {
            int y = floor == 0 ? 0 : 5, upper = floor == 0 ? 4 : 8, sx = x2 - 5 - 3 * floor;
            c.fill(sx, upper, z2 - 8, sx + 1, upper, z2 - 8 + upper - y, Canvas.air());
            for (int i = 0; i <= upper - y; i++)
                c.fill(sx, y + i, z2 - 8 + i, sx + 1, y + i, z2 - 8 + i, Interiors.stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH));
        }
        for (int y : new int[]{5, 9}) {
            for (int z = z1 + 4; z < z2 - 2; z += 6) {
                c.fill(x1 + 1, y, z - 2, x1 + 6, y + 1, z - 2, Blocks.WHITE_TERRACOTTA);
                c.bed(x1 + 3, y, z, Direction.WEST, y == 5 ? Blocks.WHITE_BED : Blocks.LIGHT_BLUE_BED);
                c.set(x1 + 2, y, z + 1, Blocks.BARREL);
                c.set(x1 + 2, y + 1, z + 1, Blocks.POTTED_AZURE_BLUET);
                if (z < z2 - 11) {
                    c.set(x2 - 3, y, z, Interiors.stairs(Blocks.BIRCH_STAIRS, Direction.EAST));
                    c.set(x2 - 5, y, z, y == 5 ? Blocks.CARTOGRAPHY_TABLE : Blocks.BOOKSHELF);
                }
            }
        }
        for (int ceiling : new int[]{4, 8, 13}) for (int x : new int[]{x1 + 5, x1 + 13, x2 - 3})
            for (int z = z1 + 4; z < z2 - 2; z += 8) c.set(x, ceiling, z, Blocks.PEARLESCENT_FROGLIGHT);
        // Triage seating and colour-coded floor strips.
        c.fill(x2-4,-1,lz+13,x2-1,-1,lz+19,Blocks.CYAN_TERRACOTTA);
        for (int z : new int[]{z1+4,z1+5,z2-5,z2-4}) c.set(x2-2,0,z,Interiors.stairs(Blocks.BIRCH_STAIRS,Direction.EAST));
        c.fill(x2-4,0,z1+2,x2-4,0,z1+4,Blocks.WHITE_CONCRETE);
        c.set(x2-4,1,z1+2,Blocks.BREWING_STAND);
        c.set(x2-4,1,z1+4,Blocks.FLOWER_POT);
    }

    // ---- courthouse ----
    public static void court(Canvas c) {
        int lx = CityLayout.lotX(2), lz = CityLayout.lotZ(0);
        int x1 = lx + 4, x2 = lx + 30, z1 = lz + 8, z2 = lz + 30;
        c.fill(lx, -1, lz, lx + 34, -1, lz + 7, Blocks.STONE);
        shell(c, x1, z1, x2, z2, 8, Blocks.STONE_BRICKS, Blocks.POLISHED_DIORITE, Blocks.STONE_BRICK_SLAB);
        c.fill(x1 - 1, 8, lz + 4, x2 + 1, 8, z1, Blocks.QUARTZ_BLOCK);           // classical pediment & porch roof
        for (int s = 0; s < 4; s++) c.fill(x1 + 1 + s * 2, 9 + s, lz + 5, x2 - 1 - s * 2, 9 + s, z1, Blocks.QUARTZ_BLOCK);
        // central classical dome cupola on the roof
        int dmx = (x1 + x2) / 2, dmz = (z1 + z2) / 2;
        c.walls(dmx - 4, 9, dmz - 4, dmx + 4, 11, dmz + 4, Blocks.QUARTZ_BLOCK);
        c.walls(dmx - 3, 12, dmz - 3, dmx + 3, 13, dmz + 3, Blocks.GOLD_BLOCK);
        c.fill(dmx - 2, 14, dmz - 2, dmx + 2, 14, dmz + 2, Blocks.GOLD_BLOCK);
        c.set(dmx, 15, dmz, Blocks.LANTERN);
        for (int x : new int[]{lx + 6, lx + 10, lx + 14, lx + 20, lx + 24, lx + 28}) c.fill(x, 0, lz + 5, x, 7, lz + 5, Blocks.QUARTZ_PILLAR);
        c.fill(lx + 16, -1, lz, lx + 18, -1, z1 + 4, Blocks.POLISHED_DIORITE);
        c.fill(lx + 16, 0, z1, lx + 18, 3, z1, Canvas.air());
        c.door(lx + 16, 0, z1, Direction.NORTH, Blocks.DARK_OAK_DOOR, false);
        c.door(lx + 18, 0, z1, Direction.NORTH, Blocks.DARK_OAK_DOOR, false);
        c.fill(x1 + 2, 1, z1, x1 + 8, 3, z1, Blocks.GLASS_PANE);
        c.fill(x2 - 8, 1, z1, x2 - 2, 3, z1, Blocks.GLASS_PANE);
        // judge bench
        c.fill(lx + 14, 0, lz + 27, lx + 20, 0, lz + 27, Blocks.DARK_OAK_PLANKS);
        c.fill(lx + 14, 1, lz + 27, lx + 20, 1, lz + 27, Blocks.DARK_OAK_SLAB);
        c.set(lx + 17, 0, lz + 29, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        // dock and rails
        c.fill(lx + 15, 0, lz + 25, lx + 19, 0, lz + 25, Blocks.DARK_OAK_FENCE);
        c.fill(lx + 15, 0, lz + 23, lx + 15, 0, lz + 24, Blocks.DARK_OAK_FENCE);
        c.fill(lx + 19, 0, lz + 23, lx + 19, 0, lz + 24, Blocks.DARK_OAK_FENCE);
        // gallery benches
        for (int row = 0; row < 3; row++) {
            for (int side = 0; side < 2; side++) {
                int bx = side == 0 ? lx + 8 : lx + 22;
                c.fill(bx, 0, lz + 13 + row * 2, bx + 4, 0, lz + 13 + row * 2,
                    Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
            }
        }
        c.set(lx + 12, 0, lz + 22, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH));
        c.set(lx + 22, 0, lz + 22, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH));
        c.fill(lx + 17,-1,z1+2,lx + 17,-1,lz+22,Blocks.BLUE_TERRACOTTA);
        for (int side : new int[]{x1+1,x2-1}) {
            c.fill(side,0,z2-6,side,2,z2-2,Blocks.BOOKSHELF);
            for (int z=z1+4;z<z2;z+=6) c.set(side,3,z,Blocks.OCHRE_FROGLIGHT);
        }
        c.fill(x1+1,0,z1+4,x1+1,1,z1+8,Blocks.CHISELED_BOOKSHELF);
        c.fill(x1+3,0,z1+4,x1+3,0,z1+6,Blocks.DARK_OAK_PLANKS);
        c.set(x1+3,1,z1+5,Blocks.LANTERN);
        c.set(x2-2,0,z1+5,Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.WEST));
        c.set(lx+17,4,z2-1,Blocks.YELLOW_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING,Direction.NORTH));
        for (int z = lz + 12; z < z2; z += 6) for (int x = lx + 9; x < lx + 30; x += 8)
            c.set(x, 7, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }
}

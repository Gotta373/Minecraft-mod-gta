package com.maniaccity.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

/** A school with two classrooms, library and gym yard, or a nursery with a nap room and enclosed play yard. */
public final class Campus {
    private Campus() {}

    static void label(SignBlockEntity sign, boolean nursery) {
        var text = sign.getFrontText().setMessage(1, Component.translatable(nursery ? "place.maniaccity.nursery" : "place.maniaccity.school"));
        if (sign.hasLevel()) {
            sign.setText(text, true);
        } else {
            // A protochunk sign has no level to notify. Load its text just as it will be read from disk.
            var tag = sign.saveWithoutMetadata();
            SignText.DIRECT_CODEC.encodeStart(NbtOps.INSTANCE, text).result().ifPresent(front -> {
                tag.put("front_text", front);
                sign.load(tag);
            });
        }
    }

    static void build(Canvas c, int x, int z, boolean nursery) {
        int roof = nursery ? 4 : 9;
        Block trim = nursery ? Blocks.YELLOW_TERRACOTTA : c.profile.german() ? Blocks.DARK_OAK_PLANKS : Blocks.CYAN_TERRACOTTA;
        c.fill(x + 3, -1, z + 4, x + 31, -1, z + 21, Blocks.BIRCH_PLANKS);
        c.fill(x + 3, 0, z + 4, x + 31, roof, z + 21, Canvas.air());
        c.walls(x + 3, 0, z + 4, x + 31, roof - 1, z + 21, nursery ? Blocks.WHITE_TERRACOTTA : Blocks.BRICKS);
        c.fill(x + 2, roof, z + 3, x + 32, roof, z + 22, Blocks.SMOOTH_STONE);
        if (!nursery) c.fill(x + 4, 4, z + 5, x + 30, 4, z + 20, Blocks.BIRCH_PLANKS);
        for (int y = 0; y < roof; y += 5) {
            c.walls(x + 3, y + 3, z + 4, x + 31, y + 3, z + 21, trim);
            for (int wx = 5; wx < 30; wx += 5) for (int wz : new int[]{4, 21})
                c.fill(x + wx, y + 1, z + wz, x + wx + 2, y + 2, z + wz, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            for (int wz : new int[]{7, 13, 17}) for (int wx : new int[]{3, 31})
                c.fill(x + wx, y + 1, z + wz, x + wx, y + 2, z + wz + 2, Blocks.GLASS_PANE);
            c.fill(x + 17, y, z + 11, x + 17, y + 3, z + 20, Blocks.WHITE_TERRACOTTA);
            c.fill(x + 17, y, z + 13, x + 17, y + 2, z + 15, Canvas.air());
            for (int wx : new int[]{8, 16, 24, 29}) for (int wz : new int[]{8, 16})
                c.set(x + wx, y + 4, z + wz, Blocks.OCHRE_FROGLIGHT);
            for (int dx : new int[]{6, 21}) {
                c.fill(x + dx, y + 1, z + 5, x + dx + 5, y + 2, z + 5, nursery ? Blocks.LIME_TERRACOTTA : Blocks.GREEN_TERRACOTTA);
                for (int dz : new int[]{11, 15, 18}) {
                    if (nursery && dx == 21) {
                        c.bed(x + 28, y, z + dz, Direction.EAST, dz == 15 ? Blocks.YELLOW_BED : Blocks.LIGHT_BLUE_BED);
                        c.set(x + 23, y, z + dz, Blocks.CYAN_CARPET);
                    } else if (y == 5 && dx == 21) {
                        c.fill(x + 26, y, z + dz, x + 29, y + 1, z + dz, Blocks.BOOKSHELF);
                        c.set(x + 22, y, z + dz, Blocks.LECTERN);
                    } else {
                        for (int seat : new int[]{dx, dx + 5}) {
                            c.set(x + seat, y, z + dz, nursery ? Blocks.YELLOW_CONCRETE : Blocks.SMOOTH_STONE_SLAB);
                            c.set(x + seat, y, z + dz + 1, Interiors.stairs(Blocks.BIRCH_STAIRS, Direction.SOUTH));
                        }
                    }
                }
            }
            c.set(x + 14, y, z + 6, Blocks.LECTERN);
            if (nursery) {
                c.fill(x+15,y,z+16,x+15,y,z+19,Blocks.ORANGE_CARPET);
                c.set(x+14,y,z+19,Blocks.CHISELED_BOOKSHELF);
                c.set(x+16,y,z+19,Blocks.POTTED_DANDELION);
            } else {
                c.fill(x+6,y+1,z+20,x+10,y+2,z+20,Blocks.GREEN_CONCRETE);
                c.set(x+12,y,z+19,Blocks.BOOKSHELF);
                c.set(x+13,y,z+19,Blocks.CHISELED_BOOKSHELF);
            }
        }
        if (!nursery) {
            c.fill(x + 4, 4, z + 8, x + 5, 4, z + 12, Canvas.air());
            for (int i = 0; i < 5; i++) c.fill(x + 4, i, z + 8 + i, x + 5, i, z + 8 + i, Interiors.stairs(Blocks.BRICK_STAIRS, Direction.SOUTH));
        }
        for (int wz : new int[]{4, 21}) {
            int a = wz == 4 ? 17 : 15;
            c.door(x + a, 0, z + wz, wz == 4 ? Direction.NORTH : Direction.SOUTH, Blocks.BIRCH_DOOR, false);
        }
        c.fill(x + 15, -1, z - 2, x + 19, -1, z + 3, Blocks.POLISHED_ANDESITE);
        c.fill(x + 14, 3, z + 1, x + 20, 3, z + 3, trim);
        for (int wx : new int[]{14, 20}) c.fill(x + wx, 0, z + 1, x + wx, 2, z + 1, Blocks.STRIPPED_OAK_LOG);
        int sx = x + 18, sz = z + 3;
        c.set(sx, 2, sz, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH));
        if (c.inClip(sx, 2, sz) && c.level.getBlockEntity(new BlockPos(c.info.ox() + sx, c.info.gy() + 2, c.info.oz() + sz)) instanceof SignBlockEntity sign)
            label(sign, nursery);
        c.walls(x + 3, 0, z + 23, x + 31, 0, z + 33, Blocks.BIRCH_FENCE);
        c.fill(x + 14, 0, z + 23, x + 16, 0, z + 23, Canvas.air());
        if (nursery) {
            c.fill(x + 6, -1, z + 26, x + 12, -1, z + 30, Blocks.SAND);
            for (int dx : new int[]{20, 26}) c.fill(x + dx, 0, z + 28, x + dx, 3, z + 28, Blocks.OAK_FENCE);
            c.fill(x + 20, 4, z + 28, x + 26, 4, z + 28, Blocks.STRIPPED_OAK_WOOD);
            for (int dx : new int[]{22, 24}) {
                c.fill(x + dx, 2, z + 28, x + dx, 3, z + 28, Blocks.CHAIN);
                c.set(x + dx, 1, z + 28, Blocks.BIRCH_SLAB);
            }
        } else {
            c.fill(x + 7, -1, z + 25, x + 27, -1, z + 31, Blocks.GREEN_TERRACOTTA);
            c.walls(x + 7, -1, z + 25, x + 27, -1, z + 31, Blocks.WHITE_TERRACOTTA);
            c.fill(x + 17, -1, z + 25, x + 17, -1, z + 31, Blocks.WHITE_TERRACOTTA);
            for (int dx : new int[]{7, 27}) {
                for (int dz : new int[]{27, 29}) c.fill(x + dx, 0, z + dz, x + dx, 2, z + dz, Blocks.IRON_BARS);
                c.set(x + dx, 2, z + 28, Blocks.IRON_BARS);
            }
        }
    }
}

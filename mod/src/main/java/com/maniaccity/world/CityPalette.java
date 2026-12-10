package com.maniaccity.world;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.HashMap;
import java.util.Map;

/** Era materials and slum decay, applied to every block written through a Canvas. */
public final class CityPalette {
    private CityPalette() {}

    private static final Map<CityProfile.Era, Map<Block, Block>> ERA = new HashMap<>();

    private static Map<Block, Block> m(Object... kv) {
        Map<Block, Block> map = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) map.put((Block) kv[i], (Block) kv[i + 1]);
        return map;
    }

    static {
        ERA.put(CityProfile.Era.MEDIEVAL, m(
            Blocks.WHITE_CONCRETE, Blocks.CALCITE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.STONE, Blocks.GRAY_CONCRETE, Blocks.COBBLESTONE,
            Blocks.BLACK_CONCRETE, Blocks.COBBLESTONE, Blocks.YELLOW_CONCRETE, Blocks.COBBLESTONE, Blocks.SMOOTH_STONE, Blocks.STONE_BRICKS,
            Blocks.POLISHED_ANDESITE, Blocks.STONE, Blocks.SMOOTH_STONE_SLAB, Blocks.STONE_BRICK_SLAB,
            Blocks.CYAN_CONCRETE, Blocks.STONE_BRICKS, Blocks.LIGHT_BLUE_CONCRETE, Blocks.CALCITE, Blocks.BLUE_CONCRETE, Blocks.STONE_BRICKS));
        ERA.put(CityProfile.Era.EARLY_1900, m(
            Blocks.WHITE_CONCRETE, Blocks.BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.STONE_BRICKS, Blocks.GRAY_CONCRETE, Blocks.COBBLESTONE,
            Blocks.BLACK_CONCRETE, Blocks.STONE, Blocks.YELLOW_CONCRETE, Blocks.COBBLESTONE, Blocks.SMOOTH_STONE, Blocks.STONE_BRICKS,
            Blocks.CYAN_CONCRETE, Blocks.BRICKS, Blocks.LIGHT_BLUE_CONCRETE, Blocks.BRICKS, Blocks.SMOOTH_STONE_SLAB, Blocks.STONE_BRICK_SLAB));
        ERA.put(CityProfile.Era.STEAMPUNK, m(
            Blocks.WHITE_CONCRETE, Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.LIGHT_GRAY_CONCRETE, Blocks.WAXED_WEATHERED_CUT_COPPER,
            Blocks.GRAY_CONCRETE, Blocks.DEEPSLATE_TILES, Blocks.BLACK_CONCRETE, Blocks.DEEPSLATE_BRICKS, Blocks.YELLOW_CONCRETE, Blocks.WAXED_COPPER_BLOCK,
            Blocks.SMOOTH_STONE, Blocks.POLISHED_DEEPSLATE, Blocks.CYAN_CONCRETE, Blocks.WAXED_OXIDIZED_CUT_COPPER,
            Blocks.LIGHT_BLUE_CONCRETE, Blocks.WAXED_OXIDIZED_CUT_COPPER));
        ERA.put(CityProfile.Era.FUTURE, m(
            Blocks.WHITE_CONCRETE, Blocks.SMOOTH_QUARTZ, Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.CYAN_CONCRETE,
            Blocks.SMOOTH_STONE, Blocks.SMOOTH_QUARTZ, Blocks.GLASS_PANE, Blocks.CYAN_STAINED_GLASS_PANE, Blocks.LANTERN, Blocks.SEA_LANTERN,
            Blocks.POLISHED_ANDESITE, Blocks.QUARTZ_BLOCK));
    }

    private static final Map<Block, Block> DECAY = m(
        Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE,
        Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.COARSE_DIRT, Blocks.BRICKS, Blocks.COBBLESTONE,
        Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.SMOOTH_STONE, Blocks.CRACKED_STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS,
        Blocks.CALCITE, Blocks.STONE, Blocks.POLISHED_ANDESITE, Blocks.STONE);

    private static BlockState copy(BlockState from, Block to) {
        BlockState n = to.defaultBlockState();
        for (Property<?> p : from.getProperties()) n = cp(n, from, p);
        return n;
    }

    private static <T extends Comparable<T>> BlockState cp(BlockState n, BlockState from, Property<T> p) {
        return n.hasProperty(p) ? n.setValue(p, from.getValue(p)) : n;
    }

    /** The block to really place at (x,y,z) of the canvas. */
    public static BlockState apply(Canvas c, int x, int y, int z, BlockState s) {
        CityProfile prof = c.profile;
        if (prof == null || s.isAir()) return s;
        Block b = s.getBlock();
        if (prof.era != CityProfile.Era.MODERN) {
            Block to = ERA.get(prof.era).get(b);
            if (to != null) {
                s = copy(s, to);
                b = to;
            }
        }
        if (c.wealthAt(x, z) == 0) {
            if (b == Blocks.GLASS_PANE || b == Blocks.CYAN_STAINED_GLASS_PANE) {
                if (c.rnd(x + y * 7919, z, 17) < 0.2) return Blocks.AIR.defaultBlockState();
            } else if (b == Blocks.LANTERN || b == Blocks.SEA_LANTERN) {
                if (c.rnd(x, z + y * 104729, 19) < 0.08) return Blocks.AIR.defaultBlockState();
            } else {
                Block d = DECAY.get(b);
                if (d != null && c.rnd(x + y * 31, z + y * 17, 23) < 0.16) return copy(s, d);
            }
        }
        return s;
    }
}

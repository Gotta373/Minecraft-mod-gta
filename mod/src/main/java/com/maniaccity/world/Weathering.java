package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.mechanic.GrowthMechanic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * The condition of a finished plot building, chosen in the construction menu: 0 ruin (roof and walls broken through,
 * doors and glass gone, cobwebs), 1 cheap (cracked and mossy stone, some broken panes), 2 standard (untouched),
 * 3 renovated (stone path, lanterns by the door, flowers on the lawn).
 */
public final class Weathering {
    private Weathering() {}

    /** Price factor by condition: a ruin is cheap, a renovated house dear. */
    public static final double[] PRICE = {0.35D, 0.65D, 1.0D, 1.8D};

    public static void apply(ServerLevel level, CityInfo info, GrowthData.Plot p) {
        if (p.quality == 2) return;
        Random r = new Random(info.seed() * 31L + p.ring * 977L + p.side * 131L + p.k * 17L + p.cx * 4099L + p.cz * 8191L + 5L);
        int[] box = PlotBuilder.box(p.type, p.facing());
        int[] o = PlotBuilder.plotOrigin(info, p);
        int gy = info.gy();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        if (p.quality <= 1) {
            for (int x = box[0] - 1; x <= box[2] + 1; x++) {
                for (int z = box[1] - 1; z <= box[3] + 1; z++) {
                    for (int y = 0; y <= 26; y++) {
                        mp.set(o[0] + x, gy + y, o[1] + z);
                        BlockState s = level.getBlockState(mp);
                        if (s.isAir()) {
                            if (y >= 1 && r.nextDouble() < (p.quality == 0 ? 0.02D : 0.004D) && !level.getBlockState(mp.below()).isAir()) {
                                level.setBlock(mp, Blocks.COBWEB.defaultBlockState(), Canvas.WRITE_FLAGS);
                            }
                            continue;
                        }
                        age(level, mp, s, r, p.quality, y);
                    }
                }
            }
        } else {
            renovate(level, info, p, o, gy, r);
        }
    }

    private static void age(ServerLevel level, BlockPos.MutableBlockPos mp, BlockState s, Random r, int quality, int y) {
        Block b = s.getBlock();
        boolean glass = b instanceof IronBarsBlock || s.is(Blocks.GLASS);
        if (quality == 0) {
            if (s.is(BlockTags.DOORS)) { level.setBlock(mp, Blocks.AIR.defaultBlockState(), Canvas.WRITE_FLAGS); return; }
            if (glass && r.nextDouble() < 0.75D) { level.setBlock(mp, Blocks.AIR.defaultBlockState(), Canvas.WRITE_FLAGS); return; }
            double gone = 0.10D + 0.040D * y;                     // the higher, the more is missing: roofs go first
            if (r.nextDouble() < Math.min(0.7D, gone) && (s.isSolid() || glass)) { level.setBlock(mp, Blocks.AIR.defaultBlockState(), Canvas.WRITE_FLAGS); return; }
        } else if (glass && r.nextDouble() < 0.12D) {
            level.setBlock(mp, Blocks.AIR.defaultBlockState(), Canvas.WRITE_FLAGS);
            return;
        }
        double wear = quality == 0 ? 0.40D : 0.18D;
        if (r.nextDouble() >= wear) return;
        if (b == Blocks.STONE_BRICKS) level.setBlock(mp, (r.nextBoolean() ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).defaultBlockState(), Canvas.WRITE_FLAGS);
        else if (b == Blocks.COBBLESTONE) level.setBlock(mp, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Canvas.WRITE_FLAGS);
        else if (b == Blocks.SMOOTH_STONE) level.setBlock(mp, Blocks.STONE.defaultBlockState(), Canvas.WRITE_FLAGS);
    }

    private static void renovate(ServerLevel level, CityInfo info, GrowthData.Plot p, int[] o, int gy, Random r) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int[] f = PlotBuilder.front(p.type, p.facing());
        // a stone path instead of the dirt one
        for (int x = 0; x < PlotBuilder.PLOT; x++) {
            for (int z = 0; z < PlotBuilder.PLOT; z++) {
                mp.set(o[0] + x, gy - 1, o[1] + z);
                BlockState s = level.getBlockState(mp);
                if (s.is(Blocks.DIRT_PATH)) level.setBlock(mp, Blocks.STONE_BRICKS.defaultBlockState(), Canvas.WRITE_FLAGS);
                else if (s.is(Blocks.GRASS_BLOCK) && r.nextDouble() < 0.07D && level.getBlockState(mp.above()).isAir()) {
                    Block flower = switch (r.nextInt(4)) { case 0 -> Blocks.POPPY; case 1 -> Blocks.DANDELION; case 2 -> Blocks.AZURE_BLUET; default -> Blocks.CORNFLOWER; };
                    level.setBlock(mp.above(), flower.defaultBlockState(), Canvas.WRITE_FLAGS);
                }
            }
        }
        // lanterns on both sides of the door
        boolean alongX = p.facing() == 1 || p.facing() == 3;               // the door looks along x: neighbours differ in z
        for (int d : new int[]{-2, 2}) {
            mp.set(o[0] + f[0] + (alongX ? 0 : d), gy, o[1] + f[1] + (alongX ? d : 0));
            if (level.getBlockState(mp).isAir() && !level.getBlockState(mp.below()).isAir()) level.setBlock(mp, Blocks.LANTERN.defaultBlockState(), Canvas.WRITE_FLAGS);
        }
    }
}

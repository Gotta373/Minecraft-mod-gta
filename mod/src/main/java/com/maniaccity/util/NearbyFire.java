package com.maniaccity.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.function.Predicate;

public final class NearbyFire {
    private NearbyFire() {}
    private static final Predicate<BlockState> FIRE = state -> state.is(BlockTags.FIRE);

    /** Skip unloaded chunks and entire 16³ sections whose block palette contains no fire. */
    @Nullable
    public static BlockPos find(ServerLevel level, BlockPos o, int radius) {
        int x0=o.getX()-radius, x1=o.getX()+radius, z0=o.getZ()-radius, z1=o.getZ()+radius;
        int y0=Math.max(level.getMinBuildHeight(),o.getY()-3), y1=Math.min(level.getMaxBuildHeight()-1,o.getY()+3);
        int best=Integer.MAX_VALUE;
        BlockPos found=null;
        for (int cx=x0>>4; cx<=x1>>4; cx++) for (int cz=z0>>4; cz<=z1>>4; cz++) {
            var chunk=level.getChunkSource().getChunkNow(cx,cz);
            if (chunk==null) continue;
            for (int sy=y0>>4; sy<=y1>>4; sy++) {
                var section=chunk.getSection(level.getSectionIndexFromSectionY(sy));
                if (section.hasOnlyAir() || !section.maybeHas(FIRE)) continue;
                for (int y=Math.max(y0,sy<<4); y<=Math.min(y1,(sy<<4)+15); y++)
                    for (int z=Math.max(z0,cz<<4); z<=Math.min(z1,(cz<<4)+15); z++)
                        for (int x=Math.max(x0,cx<<4); x<=Math.min(x1,(cx<<4)+15); x++) {
                            if (!FIRE.test(section.getBlockState(x&15,y&15,z&15))) continue;
                            int dx=x-o.getX(), dy=y-o.getY(), dz=z-o.getZ(), d=dx*dx+dy*dy+dz*dz;
                            if (d<best) { found=new BlockPos(x,y,z); best=d; }
                        }
            }
        }
        return found;
    }
}

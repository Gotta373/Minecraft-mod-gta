package com.maniaccity.world;

import com.maniaccity.registry.ModStructures;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Custom Maniac City rural village (88x88 blocks): replaces vanilla villager villages with atmospheric
 * log cabins, dirt/gravel streets, street lamps, village shop, gardens, well, and bandit-ruled outlaw villages.
 */
public class VillageStructure extends Structure {
    public static final int SIZE = 88;
    public static final Codec<VillageStructure> CODEC = simpleCodec(VillageStructure::new);

    public VillageStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        int half = SIZE / 2;
        int ox = cx - half, oz = cz - half;
        int sea = ctx.chunkGenerator().getSeaLevel();
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, wet = 0;
        int[][] pts = {{0, 0}, {half, 0}, {SIZE - 1, 0}, {0, half}, {half, half}, {SIZE - 1, half}, {0, SIZE - 1}, {half, SIZE - 1}, {SIZE - 1, SIZE - 1}};
        for (int[] s : pts) {
            int h = ctx.chunkGenerator().getFirstOccupiedHeight(ox + s[0], oz + s[1], Heightmap.Types.WORLD_SURFACE_WG,
                ctx.heightAccessor(), ctx.randomState());
            min = Math.min(min, h);
            max = Math.max(max, h);
            sum += h;
            if (h <= sea) wet++;
        }
        if (max - min > 14 || wet > 1) return Optional.empty();
        int gy = Math.max(sea + 1, 1 + Math.round(sum / (float) pts.length));
        long seed = ctx.seed() ^ ((long) ox * 9128734121L) ^ ((long) oz * 4519823711L);
        return Optional.of(new GenerationStub(new BlockPos(cx, gy, cz),
            builder -> builder.addPiece(new VillagePiece(ox, gy, oz, seed))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.VILLAGE_TYPE.get();
    }
}

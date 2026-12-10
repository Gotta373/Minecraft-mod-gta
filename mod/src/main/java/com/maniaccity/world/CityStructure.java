package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.registry.ModStructures;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** A regional city on dry, buildable land; the street grid can cut into a hillside. */
public class CityStructure extends Structure {
    public static final Codec<CityStructure> CODEC = simpleCodec(CityStructure::new);

    public CityStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        int half = CityInfo.SIZE / 2;
        int ox = cx - half, oz = cz - half;
        // nine points over the site: the city levels its own ground (dirt fill 10 deep, everything above is cut away),
        // so a few metres of slope are fine; only real hills and open water are not
        int[][] samples = new int[9][];
        int n = 0;
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) samples[n++] = new int[]{i * (CityInfo.SIZE - 1) / 2, j * (CityInfo.SIZE - 1) / 2};
        int sea = ctx.chunkGenerator().getSeaLevel();
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, wet = 0;
        for (int[] s : samples) {
            int h = ctx.chunkGenerator().getFirstOccupiedHeight(ox + s[0], oz + s[1], Heightmap.Types.WORLD_SURFACE_WG,
                ctx.heightAccessor(), ctx.randomState());
            min = Math.min(min, h);
            max = Math.max(max, h);
            sum += h;
            if (h <= sea) wet++;
        }
        if (max - min > 38 || wet > 2) return Optional.empty();
        int gy = Math.max(sea + 1, Math.min(min + 10, 1 + Math.round(sum / (float) samples.length)));
        long seed = ctx.seed() ^ ((long) ox * 341873128712L) ^ ((long) oz * 132897987541L);
        return Optional.of(new GenerationStub(new BlockPos(cx, gy, cz),
            builder -> builder.addPiece(new CityPiece(ox, gy, oz, seed))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.CITY_TYPE.get();
    }
}

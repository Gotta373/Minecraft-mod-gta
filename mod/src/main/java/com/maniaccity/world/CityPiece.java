package com.maniaccity.world;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.CityInfo;
import com.maniaccity.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The whole 439x439 city is deterministic per chunk slice:
 * - Chunks within MC's 8-chunk structure reference radius are drawn here during worldgen.
 * - Outer chunks (beyond 8 chunks from center) are drawn seamlessly by CityRegistryMechanic using buildChunkSlice(),
 *   allowing massive 439x439 (9x9 lot) cities with ZERO chunk clipping!
 */
public class CityPiece extends StructurePiece {
    private static final Queue<String> WORLDGEN_CHUNKS = new ConcurrentLinkedQueue<>();

    public static String pollBuiltChunk() { return WORLDGEN_CHUNKS.poll(); }

    private final int ox, oz, gy;
    private final long seed;

    public CityInfo info(String dim) {return new CityInfo(dim,ox,oz,gy,seed);}

    public CityPiece(int ox, int gy, int oz, long seed) {
        super(ModStructures.CITY_PIECE.get(), 0,
            new BoundingBox(ox, gy - 12, oz, ox + CityInfo.SIZE - 1, gy + 132, oz + CityInfo.SIZE - 1));
        this.ox = ox;
        this.oz = oz;
        this.gy = gy;
        this.seed = seed;
    }

    public CityPiece(CompoundTag tag) {
        super(ModStructures.CITY_PIECE.get(), tag);
        this.ox = tag.getInt("Ox");
        this.oz = tag.getInt("Oz");
        this.gy = tag.getInt("Gy");
        this.seed = tag.getLong("Seed");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("Ox", ox);
        tag.putInt("Oz", oz);
        tag.putInt("Gy", gy);
        tag.putLong("Seed", seed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator gen, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        String dim = level.getLevel().dimension().location().toString();
        CityInfo info = new CityInfo(dim, ox, oz, gy, seed);
        CityRegistry.announce(info);
        // Worldgen and the deferred city builder must clear the same vertical column.
        var fullColumn = new BoundingBox(chunkBox.minX(), level.getMinBuildHeight(), chunkBox.minZ(),
            chunkBox.maxX(), level.getMaxBuildHeight() - 1, chunkBox.maxZ());
        buildChunkSlice(level, fullColumn, info);
        WORLDGEN_CHUNKS.add(dim + "|" + chunkPos.x + "|" + chunkPos.z);
    }

    /** Builds one chunk slice of a city deterministically (called both from worldgen and outer-chunk seamless expansion). */
    public static void buildChunkSlice(WorldGenLevel level, BoundingBox chunkBox, CityInfo info) {
        Canvas c = new Canvas(level, chunkBox, info);
        step("terrain", () -> CityBuilder.terrain(c));
        buildings(c);
        step("flush", c::flush);
        step("populate", () -> CityPopulator.populate(level, chunkBox, info));
    }

    /** Also used as a read-only plan when repairing a ruined portal in an already populated city. */
    static void buildings(Canvas c) {
        var info=c.info;var chunkBox=c.clip;
        CityLayout layout = CityLayout.of(info);
        CityProfile prof = CityProfile.of(info);
        step("roads", () -> CityBuilder.roads(c));
        step("districts", () -> Districts.build(c));
        step("park", () -> CityBuilder.park(c));
        step("club", () -> CityBuilder.club(c));
        step("garage", () -> CityBuilder.garage(c));
        step("garageBay", () -> CityBuilder.garageBay(c));
        step("fuelStation", () -> CityBuilder.fuelStation(c));
        step("farm", () -> CityBuilder.farm(c));
        for (CityLayout.House h : layout.houses()) {
            int x=info.ox()+h.x(), z=info.oz()+h.z();
            // Includes gardens, wide tree crowns, roof overhangs, balconies and basement entrances.
            if (chunkBox.intersects(x-6,z-6,x+h.w()+6,z+h.d()+6)) step("house", () -> CityBuilder.house(c, h));
        }
        step("shops", () -> CityBuilder.shops(c));
        step("casino", () -> CityBuilder.casino(c));
        step("tower", () -> Extras.tower(c));
        step("displayCases", () -> Extras.displayCases(c));
        step("office", () -> CityBuilder.office(c));
        step("police", () -> {
            if (!prof.lawless()) ServiceBuilder.police(c); else Extras.ruinLot(c, CityLayout.lotX(0), CityLayout.lotZ(0));
        });
        step("prison", () -> {
            if (!prof.lawless()) ServiceBuilder.prison(c); else Extras.ruinLot(c, CityLayout.lotX(1), CityLayout.lotZ(0));
        });
        step("fire", () -> {
            if (prof.hasFire()) ServiceBuilder.fire(c); else Extras.ruinLot(c, CityLayout.lotX(0), CityLayout.lotZ(1));
        });
        step("hospital", () -> {
            if (prof.hasHospital()) ServiceBuilder.hospital(c); else Extras.ruinLot(c, CityLayout.lotX(2), CityLayout.lotZ(1));
        });
        step("court", () -> {
            if (!prof.lawless()) ServiceBuilder.court(c); else Extras.ruinLot(c, CityLayout.lotX(2), CityLayout.lotZ(0));
        });
        step("tunnel", () -> CityBuilder.tunnel(c));
        step("market", () -> MarketHall.build(c));
    }

    private static final java.util.Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void clearCache() {
        REPORTED.clear();
        WORLDGEN_CHUNKS.clear();
    }

    private static void step(String name, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            if (REPORTED.add(name)) {
                ManiacCity.LOGGER.error("[ManiacCity] city step '{}' failed, the rest of the city is still built (this step is not reported again)", name, e);
            }
        }
    }
}

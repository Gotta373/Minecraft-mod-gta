package com.maniaccity.world;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.mechanic.VillageConversionMechanic;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.registry.ModItems;
import com.maniaccity.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Single-piece deterministic generator for a custom 88x88 Maniac City village (farming, craft, or bandit-ruled). */
public class VillagePiece extends StructurePiece {
    private final int ox, oz, gy;
    private final long seed;

    public BlockPos square() { return new BlockPos(ox+44, gy, oz+44); }

    public VillagePiece(int ox, int gy, int oz, long seed) {
        super(ModStructures.VILLAGE_PIECE.get(), 0,
            new BoundingBox(ox, gy - 10, oz, ox + VillageStructure.SIZE - 1, gy + 28, oz + VillageStructure.SIZE - 1));
        this.ox = ox;
        this.oz = oz;
        this.gy = gy;
        this.seed = seed;
    }

    public VillagePiece(CompoundTag tag) {
        super(ModStructures.VILLAGE_PIECE.get(), tag);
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
        ServerLevel sl = level.getLevel();
        String dim = sl.dimension().location().toString();
        int cx = ox + VillageStructure.SIZE / 2;
        int cz = oz + VillageStructure.SIZE / 2;
        int kind = VillageConversionMechanic.villageKind(sl, cx, cz);
        String name = VillageConversionMechanic.villageName(sl, cx, cz, kind);

        sl.getServer().execute(() -> HighwayData.get(sl.getServer()).registerVillage(dim, cx, gy, cz, kind, name));

        CityInfo dummy = new CityInfo(dim, ox, oz, gy, seed);
        Canvas c = new Canvas(level, chunkBox, dummy);
        c.profile = null; // Keep crisp authentic rural wood/stone materials without city era recoloring
        try {
            VillageBuilder.build(c, kind, seed);
            c.flush();
        } catch (RuntimeException e) {
            ManiacCity.LOGGER.error("[ManiacCity] village build failed", e);
        }

        // Populate custom residents / armed bandits inside this chunk slice
        int[][] spots = {
            {44, 37}, {37, 44}, {51, 44}, {44, 51},
            {20, 43}, {68, 43}, {43, 20}, {43, 68},
            {16, 24}, {60, 23}, {16, 49}, {61, 54}
        };
        for (int i = 0; i < spots.length; i++) {
            int wx = ox + spots[i][0], wz = oz + spots[i][1];
            if (!chunkBox.isInside(wx, gy, wz)) continue;
            CitizenEntity cit = ModEntities.CITIZEN.get().create(sl);
            if (cit == null) continue;
            cit.moveTo(wx + 0.5D, gy, wz + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            cit.finalizeSpawn(level, level.getCurrentDifficultyAt(new BlockPos(wx, gy, wz)), MobSpawnType.STRUCTURE, null, null);
            int[] home = VillageBuilder.bedFor(i);
            cit.setHome(new BlockPos(ox+home[0], gy, oz+home[1]));
            if (kind == 2) {
                // Bandit-ruled village: armed bandits + a few local hostages/civilians
                if (i < 8) {
                    cit.setProfession(Professions.BANDIT);
                    cit.setGang(1 + (int) Math.floorMod(seed, 3L));
                    ItemStack gun = i == 0
                        ? new ItemStack(ModItems.SUBMACHINE_GUN.get())
                        : (i % 3 == 0 ? new ItemStack(ModItems.SAWED_OFF.get()) : new ItemStack(ModItems.MAKAROV_PISTOL.get()));
                    cit.setItemInHand(InteractionHand.MAIN_HAND, gun);
                } else {
                    cit.setProfession(Professions.CIVILIAN);
                }
            } else if (kind == 1) {
                cit.setProfession(i == 0 ? Professions.POLICE : (i == 1 ? Professions.SHOPKEEPER : (i % 2 == 0 ? Professions.BUILDER : Professions.CIVILIAN)));
            } else {
                cit.setProfession(i == 0 ? Professions.POLICE : (i == 1 ? Professions.SHOPKEEPER : (i % 2 == 0 ? Professions.FARMER : Professions.CIVILIAN)));
            }
            if (i == 8 || i == 9 || i == 10) {
                cit.setProfession(i == 8 ? Professions.ELDERLY : i == 9 ? Professions.DRUG_ADDICT : Professions.STONER);
            }
            if (i == 11) {
                cit.setProfession(Professions.MECHANIC);
                cit.getPersistentData().putBoolean("VillageMechanic", true);
                cit.setCustomName(net.minecraft.network.chat.Component.translatable("npc.maniaccity.grandpa"));
                cit.setWork(new BlockPos(ox+61,gy,oz+54));
            }
            cit.setPersistenceRequired();
            level.addFreshEntity(cit);
        }
    }
}

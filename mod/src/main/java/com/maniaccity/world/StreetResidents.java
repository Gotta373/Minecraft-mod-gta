package com.maniaccity.world;

import com.maniaccity.api.Profession;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;

/** One-time sidewalk residents, also available in previously generated city chunks. */
public final class StreetResidents {
    private StreetResidents() {}

    public static void visit(ServerLevel level, CityInfo city, BlockPos visitor) {
        if (visitor.getX() < city.ox() - 64 || visitor.getX() >= city.ox() + city.sizeX() + 64
            || visitor.getZ() < city.oz() - 64 || visitor.getZ() >= city.oz() + city.sizeX() + 64) return;
        var data = CityData.get(level.getServer());
        var layout = CityLayout.of(city);
        var profile = CityProfile.of(city);
        int made = 0;
        for (int row = 0; row < CityLayout.GRID; row++) for (int col = 0; col < CityLayout.GRID; col++) {
            var kind = layout.lot(col, row);
            if (kind == CityLayout.LotKind.EMPTY) continue;
            int x = CityLayout.ROAD + CityLayout.PITCH * col, z = CityLayout.ROAD + CityLayout.PITCH * row;
            var first = layout.abs(x + 13, 0, z + 1);
            if (Math.abs(first.getX() - visitor.getX()) > 72 || Math.abs(first.getZ() - visitor.getZ()) > 72) continue;
            int hash = (int)(city.seed() ^ (long)col * 7349 ^ (long)row * 9151);
            int wealth = profile.lotWealth(col, row);
            boolean poor = !profile.policeState() && (wealth == 0 || kind == CityLayout.LotKind.GHETTO);
            Profession common = (hash & 3) == 0 ? Professions.ELDERLY : Professions.CIVILIAN;
            if (spawn(level, data, city, first, common, wealth) && ++made >= 3) return;
            if (poor || (hash & 1) == 0) {
                var second = layout.abs(x + 26, 0, z + CityLayout.LOT - 2);
                Profession extra = poor ? (((col + row) & 1) == 0 ? Professions.DRUG_ADDICT : Professions.STONER)
                    : Professions.ELDERLY;
                if (spawn(level, data, city, second, extra, wealth) && ++made >= 3) return;
            }
        }
    }

    private static boolean spawn(ServerLevel level, CityData data, CityInfo city, BlockPos pos, Profession role, int wealth) {
        String chunkKey = city.dim() + "|" + (pos.getX() >> 4) + "|" + (pos.getZ() >> 4);
        String key = city.dim() + "|" + pos.asLong();
        if (data.streetResidents.contains(key) || !data.isChunkBuilt(chunkKey) || !level.isLoaded(pos)
            || !level.getBlockState(pos.below()).is(Blocks.POLISHED_ANDESITE)
            || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return false;
        var resident = ModEntities.CITIZEN.get().create(level);
        if (resident == null) return false;
        resident.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 90F, 0F);
        resident.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
        resident.setSocialClass(wealth);
        resident.setProfession(role);
        resident.setHome(pos);
        if (role == Professions.CIVILIAN) resident.setLeisure(pos);
        resident.setPersistenceRequired();
        if (!level.addFreshEntity(resident)) return false;
        data.streetResidents.add(key);
        data.setDirty();
        return true;
    }
}

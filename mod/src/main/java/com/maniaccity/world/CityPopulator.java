package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.WallArtEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * Spawns citizens, cars, animals per chunk, and spawns transparent wall decals (neon skyscraper/downtown ads
 * + street graffiti) directly into the live {@link ServerLevel} so non-Mob decals are NEVER dropped by WorldGenRegion.
 */
public final class CityPopulator {
    private CityPopulator() {}

    public static void populate(WorldGenLevel level, BoundingBox clip, CityInfo info) {
        CityLayout layout = CityLayout.of(info);
        for (CityLayout.Spawn s : layout.spawns()) {
            BlockPos p = s.pos();
            if (!clip.isInside(p)) continue;
            Mob mob = create(level, s);
            if (mob == null) continue;
            mob.moveTo(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, s.yaw(), 0.0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null, null);
            mob.setPersistenceRequired();
            if (mob instanceof CitizenEntity c) {
                ResourceLocation prof = ResourceLocation.tryParse(s.professionId());
                c.setSocialClass(s.variant() > 0 ? s.variant() - 1 : -1);
                c.setProfession(prof == null ? Professions.CIVILIAN : Professions.REGISTRY.getOrDefault(prof, Professions.CIVILIAN));
                if (s.home() != null) c.setHome(s.home());
                if (s.work() != null) c.setWork(s.work());
                if (s.maniac()) c.setManiac(true);
            } else if (mob instanceof CarEntity car) {
                car.setModel(com.maniaccity.car.Cars.byIndex(s.variant()));
                if (s.kind() == CityLayout.SpawnKind.SHOWROOM_CAR) car.setShowroomTier(CityProfile.of(info).tier);
                car.setColor(Math.floorMod(p.getX() * 31 + p.getZ() * 17, car.getModel().palette.length));
                car.setHomePos(p);
            }
            level.addFreshEntityWithPassengers(mob);
        }
    }

    /**
     * Spawns all neon ads & street graffiti for a city chunk on the live ServerLevel main thread
     * (never inside WorldGenRegion, which drops non-Mob entities!).
     */
    public static void populateWallArtForChunk(ServerLevel sl, CityInfo info, int cx, int cz) {
        BoundingBox clip = new BoundingBox(cx << 4, info.gy() - 12, cz << 4, (cx << 4) + 15, info.gy() + 132, (cz << 4) + 15);
        CityLayout layout = CityLayout.of(info);
        CityProfile prof = CityProfile.of(info);
        int ox = info.ox(), gy = info.gy(), oz = info.oz();

        // 1. Glowing neon advertisements on ALL downtown towers & central office/club/casino facades
        for (int[] tw : layout.downtownTowers()) {
            int x1 = tw[0], z1 = tw[1], w = tw[2], d = tw[3], floors = tw[4];
            int hash = Math.abs(x1 * 31 + z1 * 17 + floors);
            // Every downtown tower gets neon ads on its lower/mid facades
            addArt(sl, clip, ox + x1 + w / 2.0D, gy + 10.5D, oz + z1 - 0.08D, 6 + (hash % 6), 7.5F, 3.75F, 0);
            addArt(sl, clip, ox + x1 + w / 2.0D, gy + 13.5D, oz + z1 + d + 0.08D, 6 + ((hash + 2) % 6), 7.5F, 3.75F, 1);
            if (floors >= 10 && !Skyscrapers.isSkyscraper(tw)) {
                addArt(sl, clip, ox + x1 + w / 2.0D, gy + 26.0D, oz + z1 - 0.08D, 6 + ((hash + 4) % 6), 9.0F, 4.5F, 0);
                addArt(sl, clip, ox + x1 - 0.08D, gy + 22.0D, oz + z1 + d / 2.0D, 6 + ((hash + 1) % 6), 8.0F, 4.0F, 2);
                addArt(sl, clip, ox + x1 + w + 0.08D, gy + 28.0D, oz + z1 + d / 2.0D, 6 + ((hash + 3) % 6), 8.0F, 4.0F, 3);
            }
        }
        // Central Office & Casino neon signs (always present in every city!)
        int[] off = layout.office();
        addArt(sl, clip, ox + off[0] + off[2] / 2.0D, gy + 6.5D, oz + off[1] - 0.08D, 11, 8.0F, 4.0F, 0); // CITY BANK ad
        int[] cas = layout.casino();
        addArt(sl, clip, ox + cas[0] + cas[2] / 2.0D, gy + 5.5D, oz + cas[1] - 0.08D, 8, 6.5F, 3.25F, 0); // CASINO 777 ad

        // 1b. The shopping mall: facade, rooftop and shop signs, the cinema screen
        int[] mall = layout.mallLot();
        if (mall != null) {
            double mx = ox + mall[0], mz = oz + mall[1];
            addArt(sl, clip, mx + 17.5D, gy + 8.5D, mz + 7.0D - 0.08D, 12, 14.0F, 3.5F, 0);
            addArt(sl, clip, mx + 17.5D, gy + 14.0D, mz + 9.0D - 0.1D, 12, 14.0F, 3.5F, 0);
            addArt(sl, clip, mx + 1.0D - 0.08D, gy + 8.5D, mz + 20.5D, 12, 10.0F, 2.5F, 2);
            addArt(sl, clip, mx + 34.0D + 0.08D, gy + 8.5D, mz + 20.5D, 12, 10.0F, 2.5F, 3);
            addArt(sl, clip, mx + 7.5D, gy + 3.0D, mz + 7.0D - 0.08D, 26, 6.0F, 1.5F, 0);
            addArt(sl, clip, mx + 27.5D, gy + 3.0D, mz + 7.0D - 0.08D, 27, 6.0F, 1.5F, 0);
            addArt(sl, clip, mx + 12.0D + 0.08D, gy + 4.5D, mz + 20.5D, 13, 4.0F, 1.0F, 3);
            int[] mids = {10, 16, 22, 29};
            for (int i = 0; i < 4; i++) {
                addArt(sl, clip, mx + 23.0D - 0.08D, gy + 4.5D, mz + mids[i] + 1.0D, 14 + i, 4.0F, 1.0F, 2);
                addArt(sl, clip, mx + 23.0D - 0.08D, gy + 10.5D, mz + mids[i] + 1.0D, 22 + i, 4.0F, 1.0F, 2);
                addArt(sl, clip, mx + 6.0D + 0.08D, gy + 9.5D, mz + mids[i] + 0.5D, 18 + i, 3.6F, 0.9F, 3);
            }
            addArt(sl, clip, mx + 9.5D, gy + 9.0D, mz + 8.0D + 0.08D, 27, 4.0F, 1.0F, 1);
            addArt(sl, clip, mx + 17.5D, gy + 9.0D, mz + 33.0D - 0.08D, 26, 4.0F, 1.0F, 0);
            addArt(sl, clip, mx + 33.0D - 0.08D, gy + 8.5D, mz + 29.5D, 28, 5.0F, 2.5F, 2);
        }

        // 2. Varied transparent street graffiti murals in ghetto, industrial, and poor districts
        for (int row = 0; row < CityLayout.GRID; row++) {
            for (int col = 0; col < CityLayout.GRID; col++) {
                CityLayout.LotKind lk = layout.lot(col, row);
                int lx = CityLayout.rawX(col), lz = CityLayout.rawZ(row);
                int h = Math.abs(col * 37 + row * 53 + (int) info.seed());
                if (lk == CityLayout.LotKind.GHETTO) {
                    // The first storey of every variant backs onto these lines, including both split cottages.
                    addArt(sl, clip, ox + lx + 10.0D, gy + 2.3D, oz + lz + 2.0D - 0.08D, h % 6, 5.2F, 2.6F, 0);
                    addArt(sl, clip, ox + lx + 23.0D, gy + 2.3D, oz + lz + 2.0D - 0.08D, (h + 2) % 6, 5.2F, 2.6F, 0);
                    addArt(sl, clip, ox + lx + 12.0D, gy + 2.3D, oz + lz + 32.0D + 0.08D, (h + 4) % 6, 5.2F, 2.6F, 1);
                    addArt(sl, clip, ox + lx + 24.0D, gy + 2.3D, oz + lz + 32.0D + 0.08D, (h + 1) % 6, 5.2F, 2.6F, 1);
                } else if (lk == CityLayout.LotKind.INDUSTRY) {
                    addArt(sl, clip, ox + lx + 11.0D, gy + 2.5D, oz + lz + 2.0D - 0.08D, (h + 3) % 6, 5.5F, 2.75F, 0);
                    addArt(sl, clip, ox + lx + 11.0D, gy + 2.5D, oz + lz + 16.0D + 0.08D, (h + 5) % 6, 5.5F, 2.75F, 1);
                } else if (lk == CityLayout.LotKind.FLATS && prof.lotWealth(col, row) == 0) {
                    addArt(sl, clip, ox + lx + 10.0D, gy + 2.2D, oz + lz + 2.0D - 0.08D, (h + 1) % 6, 5.0F, 2.5F, 0);
                }
            }
        }
    }

    private static void addArt(ServerLevel sl, BoundingBox clip, double x, double y, double z, int variant, float w, float h, int facing) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        if (!clip.isInside(bx, by, bz)) return;
        if (!sl.getEntitiesOfClass(WallArtEntity.class, new AABB(bx - 1, by - 1, bz - 1, bx + 2, by + 2, bz + 2)).isEmpty()) return;
        WallArtEntity art = WallArtEntity.create(sl, x, y, z, variant, w, h, facing);
        sl.addFreshEntity(art);
    }

    private static Mob create(WorldGenLevel level, CityLayout.Spawn s) {
        EntityType<? extends Mob> type = switch (s.kind()) {
            case CITIZEN -> ModEntities.CITIZEN.get();
            case CAR, SHOWROOM_CAR -> ModEntities.CAR.get();
            case PIG -> EntityType.PIG;
            case DOG -> ModEntities.POLICE_DOG.get();
        };
        return type.create(level.getLevel());
    }
}

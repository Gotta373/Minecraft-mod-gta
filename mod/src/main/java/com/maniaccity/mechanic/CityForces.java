package com.maniaccity.mechanic;

import com.maniaccity.api.Profession;
import com.maniaccity.data.*;
import com.maniaccity.dispatch.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.CityProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Losses, recovery and departures use game time and survive save/reload. */
public final class CityForces {
    private CityForces() {}
    static final int POLICE = 0, GANG = 1, MEDIC = 2, FIRE = 3;
    private static final int[] LIMIT = {6, 6, 3, 3};
    static final int RECOVERY = 3600, RECRUIT_INTERVAL = 1200;

    public static int side(Profession p) {
        return p == Professions.POLICE || p == Professions.SWAT ? POLICE : p == Professions.BANDIT ? GANG :
            p == Professions.MEDIC ? MEDIC : p == Professions.FIREFIGHTER ? FIRE : -1;
    }
    static AABB bounds(ServerLevel sl, CityInfo city) {
        return new AABB(city.ox()-8, sl.getMinBuildHeight(), city.oz()-8,
            city.ox()+CityInfo.SIZE+8, sl.getMaxBuildHeight(), city.oz()+CityInfo.SIZE+8);
    }
    static boolean belongs(CityInfo city, CitizenEntity c) {
        BlockPos h = c.getHome() == null ? c.blockPosition() : c.getHome();
        return h.getX() >= city.ox()-8 && h.getX() < city.ox()+CityInfo.SIZE+8
            && h.getZ() >= city.oz()-8 && h.getZ() < city.oz()+CityInfo.SIZE+8;
    }
    static boolean available(CitizenEntity c) {
        return c.isAlive() && !c.isResponding() && !c.isBound() && !c.isPassenger() && c.getBoss() == null && !regrouping(c);
    }
    public static void loss(ServerLevel sl, CitizenEntity c) {
        if (c.getPersistentData().contains(DispatchMechanic.BACKUP_UNTIL)) return;
        CityInfo city = detain(sl,c);
        if (city != null) confirmLoss(GrowthData.get(sl.getServer()),city,c.getProfession());
    }
    /** Being taken off the street pauses operations. Only a permanent departure opens a vacancy. */
    static CityInfo detain(ServerLevel sl, CitizenEntity c) {
        int s = side(c.getProfession());
        CityInfo city = s < 0 ? null : c.homeCity();
        if (city == null || c.getBoss() != null) return null;
        GrowthData data = GrowthData.get(sl.getServer());
        var g = data.of(city);
        long now = sl.getGameTime();
        g.recruitAt[s] = now + RECOVERY;
        if (s <= GANG) g.nextRaid = Math.max(g.nextRaid, now + RECOVERY + RECRUIT_INTERVAL);
        data.setDirty();
        return city;
    }
    static void confirmLoss(GrowthData data, CityInfo city, Profession profession) {
        int s = side(profession);
        if (s < 0) return;
        var g = data.of(city);
        g.vacancies[s] = Math.min(LIMIT[s], g.vacancies[s]+1);
        data.setDirty();
    }
    public static boolean regrouping(CitizenEntity c) {
        if (!(c.level() instanceof ServerLevel sl)) return false;
        int side = side(c.getProfession());
        CityInfo city = side == POLICE || side == GANG ? c.homeCity() : null;
        if (city == null) return false;
        var g = GrowthData.get(sl.getServer()).cities.get(GrowthData.key(city));
        return g != null && sl.getGameTime() < g.recruitAt[side];
    }
    static void muster(ServerLevel sl, CityInfo city) {
        var gd = GrowthData.get(sl.getServer());
        var g = gd.of(city);
        long now = sl.getGameTime();
        var people = sl.getEntitiesOfClass(CitizenEntity.class, bounds(sl, city),
            c -> c.isAlive() && belongs(city,c) && side(c.getProfession()) >= 0
                && !c.getPersistentData().contains(DispatchMechanic.BACKUP_UNTIL));
        int[] count = new int[4];
        for (var c : people) count[side(c.getProfession())]++;
        // Pre-beta event extras were never marked structure-persistent. Quietly retire spare idle officers.
        if (count[POLICE] > LIMIT[POLICE]) {
            for (var c : people) {
                if (side(c.getProfession()) != POLICE || c.isPersistenceRequired() || c.hasCustomName() || c.isManiac()
                    || !available(c) || c.isAggressive() || sl.players().stream().anyMatch(p -> p.distanceToSqr(c) < 48*48)) continue;
                c.discard();
                if (--count[POLICE] <= LIMIT[POLICE]) break;
            }
        }
        var layout = CityLayout.of(city);
        var prof = CityProfile.of(city);
        for (int s = 0; s < 4; s++) {
            if (g.vacancies[s] <= 0 || now < g.recruitAt[s] || count[s] >= LIMIT[s]) continue;
            BlockPos base;
            if (s == GANG) {
                if (prof.policeState()) continue;
                base = null;
                for (var spawn : layout.spawns()) {
                    if (Professions.BANDIT.id().toString().equals(spawn.professionId()) && clearBase(sl,spawn.pos())) {
                        base = spawn.pos(); break;
                    }
                }
            } else {
                if ((s == POLICE && prof.lawless()) || (s == MEDIC && !prof.hasHospital()) || (s == FIRE && !prof.hasFire())) continue;
                base = layout.serviceSpot(s == POLICE ? DispatchType.POLICE : s == MEDIC ? DispatchType.MEDIC : DispatchType.FIRE);
            }
            if (base == null || !clearBase(sl,base)) continue;
            var recruit = ModEntities.CITIZEN.get().create(sl);
            if (recruit == null) continue;
            recruit.moveTo(base.getX()+0.5,base.getY(),base.getZ()+0.5,0,0);
            if (!sl.noCollision(recruit)) continue;
            recruit.finalizeSpawn(sl,sl.getCurrentDifficultyAt(base),MobSpawnType.EVENT,null,null);
            recruit.setProfession(s == POLICE ? Professions.POLICE : s == GANG ? Professions.BANDIT : s == MEDIC ? Professions.MEDIC : Professions.FIREFIGHTER);
            recruit.setHome(base);
            recruit.setPersistenceRequired();
            if (!sl.addFreshEntity(recruit)) continue;
            g.vacancies[s]--; g.recruitAt[s] = now + RECRUIT_INTERVAL;
            gd.setDirty();
        }
        if (prof.lawless() || prof.policeState()) return;
        if (g.nextRaid == 0) { g.nextRaid = now + RECOVERY; gd.setDirty(); return; }
        if (now < g.nextRaid || count[POLICE] < 2 || count[GANG] < 2) return;
        List<CitizenEntity> cops = people.stream().filter(c -> side(c.getProfession()) == POLICE && available(c)).toList();
        if (cops.size() < 2) return;
        var targets = people.stream().filter(c -> side(c.getProfession()) == GANG && available(c)
            && cops.stream().filter(p -> p.distanceToSqr(c) > 28*28 && p.distanceToSqr(c) < 210*210).count() >= 2).toList();
        if (targets.isEmpty()) return;
        var target = targets.get(sl.random.nextInt(targets.size()));
        var result = Dispatcher.call(sl,DispatchType.POLICE,target.position(),null);
        if (result.created()) {
            cops.stream().filter(c -> c.distanceToSqr(target) > 28*28 && c.distanceToSqr(target) < 210*210)
                .sorted(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(target))).limit(2).forEach(c -> {
                    c.setRespond(target.position(),result.call().id);
                    result.call().responders.add(c.getUUID());
                });
        }
        g.nextRaid = now + 6000 + sl.random.nextInt(2400); gd.setDirty();
    }
    private static boolean clearBase(ServerLevel sl, BlockPos p) {
        return sl.getChunkSource().getChunkNow(p.getX() >> 4,p.getZ() >> 4) != null
            && sl.players().stream().noneMatch(pl -> pl.distanceToSqr(p.getX()+.5,p.getY(),p.getZ()+.5) <= 32*32)
            && !sl.getBlockState(p.below()).getCollisionShape(sl,p.below()).isEmpty()
            && sl.getBlockState(p).getCollisionShape(sl,p).isEmpty()
            && sl.getBlockState(p.above()).getCollisionShape(sl,p.above()).isEmpty();
    }
}

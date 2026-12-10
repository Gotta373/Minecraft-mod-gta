package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.transit.BusEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.RoadRouter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Right-hand traffic along active avenues, with a separate capacity for each city's profile.
 */
public class TrafficMechanic extends BaseMechanic {

    public TrafficMechanic() {
        super("traffic");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 14 != 5) return;
        CityData data = CityData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel sl = p.serverLevel();
            long t = sl.getDayTime() % 24000L;
            if (t >= 16000L && t < 22500L && sl.random.nextInt(3) != 0) continue; // lighter at deep night
            int idx = data.nearestCity(Levels.dimOf(sl), p.position(), 260.0D);
            if (idx < 0) continue;
            CityInfo info = data.cities.get(idx);
            AABB box = new AABB(info.ox(), info.gy() - 5, info.oz(), info.ox() + CityInfo.SIZE, info.gy() + 12, info.oz() + CityInfo.SIZE);
            var profile=com.maniaccity.world.CityProfile.of(info);
            int room=profile.trafficCapacity()-sl.getEntitiesOfClass(CarEntity.class,box,CarEntity::isAmbient).size();
            for(int i=0;i<7+2*profile.tier&&room>0;i++)if(spawn(sl,info,p))break;
        }
    }

    private static boolean spawn(ServerLevel sl, CityInfo info, ServerPlayer near) {
        CityLayout layout = CityLayout.of(info);
        double[] lanes = RoadRouter.lanes();
        // Pick an active lot near the player and spawn on its bordering road
        int col = sl.random.nextInt(CityLayout.GRID);
        int row = sl.random.nextInt(CityLayout.GRID);
        if (!layout.hasLot(col, row)) return false;
        int destCol = sl.random.nextInt(CityLayout.GRID);
        int destRow = sl.random.nextInt(CityLayout.GRID);
        if (!layout.hasLot(destCol, destRow) || (destCol == col && destRow == row)) return false;

        BlockPos dp = layout.abs((int) lanes[destCol] + 10, 0, (int) lanes[destRow]);
        var start=Vec3.atBottomCenterOf(layout.abs((int)lanes[col],0,(int)lanes[row]));
        if(start.distanceToSqr(near.position())>160*160)return false;
        var route=RoadRouter.route(info,start,Vec3.atBottomCenterOf(dp));
        if(route.size()<2)return false;
        var v=route.get(1).subtract(route.get(0)).normalize();
        var at=route.get(0).add(v.scale(5+sl.random.nextInt(21)));var sp=BlockPos.containing(at);
        if(!sl.isPositionEntityTicking(sp)||sl.hasNearbyAlivePlayer(at.x,at.y,at.z,22)
            ||!sl.getBlockState(sp.below()).blocksMotion()||!sl.getEntitiesOfClass(CarEntity.class,new AABB(sp).inflate(8)).isEmpty()
            ||!sl.getEntitiesOfClass(BusEntity.class,new AABB(sp).inflate(3,2,3)).isEmpty())return false;

        CarEntity car = ModEntities.CAR.get().create(sl);
        if (car == null) return false;
        car.setModel(com.maniaccity.car.Cars.randomFor(new java.util.Random(sl.random.nextLong()), com.maniaccity.world.CityProfile.of(info).tier));
        car.setColor(sl.random.nextInt(car.getModel().palette.length));
        car.moveTo(at.x,at.y,at.z,(float)Math.toDegrees(Math.atan2(-v.x,v.z)),0);
        if(!sl.noCollision(car,car.getBoundingBox()))return false;
        car.setAmbient(true);
        car.startCityTraffic(route.subList(1,route.size()),.32+.06*sl.random.nextDouble());
        if(!sl.addFreshEntity(car))return false;
        CitizenEntity driver = ModEntities.CITIZEN.get().create(sl);
        if (driver != null) {
            driver.moveTo(car.getX(), car.getY(), car.getZ(), car.getYRot(), 0.0F);
            driver.finalizeSpawn(sl, sl.getCurrentDifficultyAt(sp), MobSpawnType.EVENT, null, null);
            driver.setProfession(Professions.CIVILIAN);
            car.setTrafficDriver(driver);
            if(sl.addFreshEntity(driver)&&driver.startRiding(car,true))return true;
            driver.discard();
        }
        car.discard();return false;
    }
}

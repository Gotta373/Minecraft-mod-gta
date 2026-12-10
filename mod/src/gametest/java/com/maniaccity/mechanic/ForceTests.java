package com.maniaccity.mechanic;

import com.maniaccity.api.Profession;
import com.maniaccity.data.*;
import com.maniaccity.dispatch.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.*;
import java.util.Set;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class ForceTests {
    static CitizenEntity member(ServerLevel sl, BlockPos p, Profession job) {
        var c=ModEntities.CITIZEN.get().create(sl);
        c.setProfession(job); c.setHome(p); c.setNoAi(true);
        c.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0); sl.addFreshEntity(c); return c;
    }

    private static Runnable arrivalCleanup;
    @AfterBatch(batch="arrival15") public static void releaseArrival(ServerLevel sl){
        if(arrivalCleanup!=null){arrivalCleanup.run();arrivalCleanup=null;}
    }
    @GameTest(template="plot",batch="arrival15",timeoutTicks=650)
    public static void threeStarsBringAServiceCarToThePlayer(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(3,9,5));var goal=at.east(48);
        var city=new CityInfo(sl.dimension().location().toString(),at.getX()-195,at.getZ()-197,at.getY(),19);
        var cd=CityData.get(sl.getServer());cd.cities.add(0,city);
        var tiles=new java.util.ArrayList<ChunkPos>();
        for(int x=(at.getX()-4)>>4;x<=(goal.getX()+4)>>4;x++)for(int z=(at.getZ()-4)>>4;z<=(at.getZ()+4)>>4;z++)
            if(sl.setChunkForced(x,z,true))tiles.add(new ChunkPos(x,z));
        for(int x=-4;x<=52;x++)for(int z=-4;z<=4;z++)sl.setBlock(at.offset(x,-1,z),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
        var p=new com.maniaccity.TestVisitor(sl,"Pursuit",goal);EmergencyArrivalTests.registerVisitor(sl,p);
        var patrol=member(sl,at.west(2),Professions.POLICE);patrol.setNoAi(false);
        var car=ModEntities.CAR.get().create(sl);car.setModel(com.maniaccity.car.Cars.service("police"));
        car.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,-90,0);sl.addFreshEntity(car);
        arrivalCleanup=()->{
            cd.calls.removeIf(c->p.getUUID().equals(c.suspect));cd.suspicion.remove(p.getUUID());cd.cities.remove(city);
            GrowthData.get(sl.getServer()).cities.remove(GrowthData.key(city));car.discard();patrol.discard();
            EmergencyArrivalTests.unregisterVisitor(sl,p);for(var cp:tiles)sl.setChunkForced(cp.x,cp.z,false);
        };
        cd.setSuspicion(p.getUUID(),125);new DispatchMechanic().onServerTick(sl.getServer(),20);
        boolean[] boarded={false};
        t.succeedWhen(()->{
            boarded[0]|=patrol.getVehicle()==car;
            // Driver/passenger offset and the safe dismount leave the car centre slightly beyond 14 blocks.
            t.assertTrue(boarded[0]&&car.distanceToSqr(p)<16*16&&patrol.distanceToSqr(p)<10*10&&!patrol.isPassenger(),
                "three-star unit failed to arrive: boarded="+boarded[0]+" car="+car.position()+" officer="+patrol.position()+" target="+goal+" call="+patrol.getRespondPos());
            com.maniaccity.ManiacCity.LOGGER.info("Three-star arrival: patrol drove {} m; officer {} m from player",48-car.distanceTo(p),patrol.distanceTo(p));
            releaseArrival(sl);
        });
    }

    @GameTest(template="plot",batch="force13",timeoutTicks=2400)
    public static void dispatchRaidAndRecovery(GameTestHelper t) {
        var sl=t.getLevel(); var base=t.absolutePos(new BlockPos(4,4,5));
        long seed=19;
        CityInfo origin;
        do {origin=new CityInfo("minecraft:overworld",0,0,base.getY(),seed++);}
        while(CityProfile.of(origin).lawless() || CityProfile.of(origin).policeState());
        var spot=CityLayout.of(origin).serviceSpot(DispatchType.POLICE);
        var city=new CityInfo(origin.dim(),base.getX()-spot.getX(),base.getZ()-spot.getZ(),base.getY(),origin.seed());
        var exit=CityLayout.of(city).courtExit(); var cp=new ChunkPos(exit);
        var chunks=new java.util.LinkedHashSet<>(ChunkPos.rangeClosed(new ChunkPos(base),new ChunkPos(base.offset(29,0,18))).toList());
        chunks.add(cp);var tickets=chunks.stream().filter(q->sl.setChunkForced(q.x,q.z,true)).toList();
        // The courtroom is two lots outside this template. Loading its blocks alone doesn't expose its entities.
        t.startSequence().thenWaitUntil(()->t.assertTrue(chunks.stream().allMatch(q->sl.isPositionEntityTicking(q.getMiddleBlockPosition(base.getY())) && sl.areEntitiesLoaded(q.toLong())),"waiting for units and courthouse at "+exit)).thenExecute(()->{
            try { exercise(t,sl,base,city,exit); }
            finally { for(var q:tickets)sl.setChunkForced(q.x,q.z,false); }
        }).thenSucceed();
    }

    private static void exercise(GameTestHelper t,ServerLevel sl,BlockPos base,CityInfo city,BlockPos exit) {
        var cd=CityData.get(sl.getServer()); var gd=GrowthData.get(sl.getServer());
        cd.cities.add(0,city); var g=gd.of(city);
        try {
            sl.setBlock(base.below(),Blocks.STONE.defaultBlockState(),2);
            var a=member(sl,base.east(3),Professions.POLICE); var b=member(sl,base.east(5),Professions.POLICE);
            a.setNoAi(false); b.setNoAi(false);
            var gang=member(sl,base.offset(29,0,15),Professions.BANDIT);
            var partner=member(sl,base.offset(29,0,18),Professions.BANDIT);
            var ids=Set.of(a.getUUID(),b.getUUID()); var at=Vec3.atCenterOf(base);
            var call=Dispatcher.call(sl,DispatchType.POLICE,at,null).call();
            var queued=Dispatcher.call(sl,DispatchType.POLICE,at.add(0,0,18),null).call();
            var dispatch=new DispatchMechanic();
            for(int i=0;i<15;i++) {
                t.assertTrue(Dispatcher.call(sl,DispatchType.POLICE,at,null).call()==call,"duplicate call");
                queued.lastSpawnTry=0; dispatch.onServerTick(sl.getServer(),20);
            }
            t.assertTrue(call.responders.equals(ids) && queued.responders.isEmpty(),"busy patrol was duplicated or reassigned");
            t.assertTrue(sl.getEntitiesOfClass(CitizenEntity.class,CityForces.bounds(sl,city),c->c.getProfession()==Professions.POLICE).size()==2,"calls spawned officers");
            var visitor=new com.maniaccity.TestVisitor(sl,"Suspect",base.south(10));
            EmergencyArrivalTests.registerVisitor(sl,visitor);
            try {
                cd.setSuspicion(visitor.getUUID(),125); dispatch.onServerTick(sl.getServer(),20);
                var chase=cd.calls.stream().filter(r->visitor.getUUID().equals(r.suspect)).findFirst().orElseThrow();
                t.assertTrue(chase.responders.equals(ids) && call.responders.isEmpty(),"three stars did not redirect the busy patrol");
                visitor.stand(base.south(17)); dispatch.onServerTick(sl.getServer(),40);
                t.assertTrue(visitor.position().equals(a.getRespondPos()) && visitor.position().equals(b.getRespondPos())
                    && cd.calls.stream().filter(r->visitor.getUUID().equals(r.suspect)).count()==1,"patrol lost the moving player");
                cd.setSuspicion(visitor.getUUID(),0); dispatch.onServerTick(sl.getServer(),60);
                t.assertTrue(!cd.calls.contains(chase) && !chase.id.equals(a.getRespondCall()) && !chase.id.equals(b.getRespondCall()),"pursuit never ended");
            } finally { EmergencyArrivalTests.unregisterVisitor(sl,visitor); }
            cd.calls.remove(call); cd.calls.remove(queued); a.clearRespond(); b.clearRespond();
            g.nextRaid=sl.getGameTime()-1; CityForces.muster(sl,city);
            t.assertTrue(cd.calls.stream().anyMatch(r->r.responders.equals(ids) && (r.pos.equals(gang.position()) || r.pos.equals(partner.position()))),"raid did not send existing patrol to an existing gang");
            partner.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK); CityForces.muster(sl,city);
            t.assertTrue(g.vacancies[CityForces.GANG]==0,"unloading a resident opened a vacancy");
            a.hurt(sl.damageSources().genericKill(),1000);
            t.assertTrue(g.vacancies[0]==1 && g.recruitAt[0]>=sl.getGameTime()+CityForces.RECOVERY && CityForces.regrouping(b),"death did not trigger recovery");
            var waiting=Dispatcher.call(sl,DispatchType.POLICE,at,null).call();
            dispatch.onServerTick(sl.getServer(),20);
            t.assertTrue(!b.isResponding() && waiting.responders.isEmpty() && cd.calls.stream().noneMatch(r->r.responders.contains(b.getUUID())),"defeated patrol still took calls");
            cd.calls.removeIf(r->r.type==DispatchType.POLICE);
            CityForces.muster(sl,city);
            t.assertTrue(g.vacancies[0]==1,"reinforcement arrived during recovery");
            var saved=GrowthData.load(gd.save(new CompoundTag())).of(city);
            t.assertTrue(saved.vacancies[0]==1 && saved.recruitAt[0]==g.recruitAt[0] && saved.nextRaid==g.nextRaid,"lost recovery on reload");
            InvestigationMechanic.arrestCitizen(sl,gang,b);
            var trial=Trial.load(cd.trials.get(gang.getUUID()).save());
            t.assertTrue(g.vacancies[1]==0 && city.equals(trial.forceCity),"arrest double-counted before verdict");
            trial.stage=Trial.HEARING; trial.step=4; trial.plea=Trial.PLEA_GUILTY;
            cd.trials.put(trial.defendant,trial); new TrialMechanic().onServerTick(sl.getServer(),20);
            t.assertTrue(g.vacancies[1]==1 && g.nextRaid>sl.getGameTime()+CityForces.RECOVERY,"conviction did not delay next raid");
            InvestigationMechanic.arrestCitizen(sl,b,b);
            var cleared=cd.trials.get(b.getUUID());
            t.assertTrue(cleared.city>=0 && city.equals(cd.cities.get(cleared.city)),"trial assigned to another courthouse");
            cleared.stage=Trial.HEARING; cleared.step=4; cleared.bribed=true;
            var remote=new CityInfo(city.dim(),804000,806000,city.gy(),city.seed());
            // Deliver the verdict with an unloaded courthouse, then simulate reopening the saved case in a loaded one.
            int localCourt=cleared.city; cleared.city=cd.cities.size(); cd.cities.add(remote);
            try {
                new TrialMechanic().onServerTick(sl.getServer(),20);
                t.assertTrue(cd.trials.get(b.getUUID())==cleared && cleared.stage==Trial.DONE && g.vacancies[0]==1 &&
                    !sl.hasChunkAt(CityLayout.of(remote).courtExit()),"unloaded courthouse lost the defendant or loaded distant terrain");
                var pending=Trial.load(cleared.save()); pending.city=localCourt; cd.trials.put(b.getUUID(),pending);
            } finally { cd.cities.remove(remote); }
            new TrialMechanic().onServerTick(sl.getServer(),40);
            var returned=sl.getEntity(b.getUUID());
            t.assertTrue(!cd.trials.containsKey(b.getUUID()) && returned instanceof CitizenEntity && returned!=b && returned.isAlive(),"acquitted officer missing at loaded courthouse, vacancies="+g.vacancies[0]);
            var restored=(CitizenEntity)returned;
            t.assertTrue(restored.getProfession()==Professions.POLICE && base.east(5).equals(restored.getHome()) && restored.blockPosition().equals(exit)
                && g.vacancies[0]==1,"wrong profession, home, position or vacancy after acquittal");
            g.recruitAt[0]=sl.getGameTime(); CityForces.muster(sl,city); CityForces.muster(sl,city);
            var recruits=sl.getEntitiesOfClass(CitizenEntity.class,new net.minecraft.world.phys.AABB(base).inflate(1),c->c.getProfession()==Professions.POLICE);
            t.assertTrue(recruits.size()==1 && base.equals(recruits.get(0).getHome()) && g.vacancies[0]==0,"expected one new officer at station");
            recruits.get(0).discard(); returned.discard();
        } finally { cd.cities.remove(city); gd.cities.remove(GrowthData.key(city)); }
    }
}

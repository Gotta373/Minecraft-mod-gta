package com.maniaccity.transit;

import com.maniaccity.TestVisitor;
import com.maniaccity.data.*;
import com.maniaccity.dialog.DialogService;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.goal.*;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Economy;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class StreetLifeTests {
    static CitizenEntity resident(ServerLevel sl,Vec3 at,BlockPos home,BlockPos work){
        var c=ModEntities.CITIZEN.get().create(sl);c.setProfession(Professions.CIVILIAN);
        UUID id;do{id=UUID.randomUUID();}while((id.hashCode()&1)!=0);
        c.setUUID(id);c.moveTo(at.x,at.y,at.z,0,0);c.setHome(home);c.setWork(work);
        sl.addFreshEntity(c);return c;
    }
    @GameTest(template="plot",batch="pedestrians141")
    public static void residentsQueueForTheirOwnWorkAndShops(GameTestHelper t){
        var sl=t.getLevel();var cd=CityData.get(sl.getServer());var anchor=t.absolutePos(new BlockPos(8,2,8));
        var proto=new CityInfo(sl.dimension().location().toString(),0,0,anchor.getY(),1729);
        var origin=new CityLine(proto).local.stops.get(0).platform();
        var city=new CityInfo(proto.dim(),anchor.getX()-origin.getX(),anchor.getZ()-origin.getZ(),anchor.getY(),proto.seed());
        var path=TransitNetwork.get(sl).line(city).local;var s=path.stops.get(0);
        var home=CityLayout.of(city).abs(242,0,242);int dest=path.stops.size()/2;
        var a=resident(sl,LocalCommute.slot(s,0),home,path.stops.get(dest).platform());
        var b=resident(sl,LocalCommute.slot(s,1),home,path.stops.get(dest+1).platform());
        var ga=new LocalCommute(a);var gb=new LocalCommute(b);
        long time=sl.getDayTime();cd.cities.add(0,city);
        try{
            sl.setDayTime(2000);
            t.assertTrue(ga.canUse()&&gb.canUse(),"distant workers did not plan public transport");ga.start();gb.start();
            t.assertTrue(a.busTrip.to()==dest&&b.busTrip.to()==dest+1,"worker ignored their job address");
            var q=LocalCommute.waiting(sl,path,0);
            t.assertTrue(q.equals(List.of(a,b))&&a.distanceToSqr(b)>1,"queue overlaps or reversed the boarding order");
            ga.stop();gb.stop();
            var car=ModEntities.CAR.get().create(sl);car.moveTo(a.getX()+5,a.getY(),a.getZ(),0,0);car.setHomePos(home);sl.addFreshEntity(car);
            try{
                a.tickCount+=100;t.assertTrue(!ga.canUse(),"worker queued while their own car was available");
                car.setOwner(UUID.randomUUID());a.tickCount+=100;t.assertTrue(ga.canUse(),"player-owned car prevented a worker taking the bus");
            }finally{car.discard();}
            sl.setDayTime(9600);
            var shop=ScheduleGoal.anchorOf(a,ScheduleGoal.Phase.SHOPS);
            int market=LocalCommute.closest(path,Vec3.atCenterOf(shop));
            a.tickCount+=100;
            t.assertTrue(ga.canUse(),"no after-work bus to shops");ga.start();
            t.assertTrue(a.busTrip.phase()==ScheduleGoal.Phase.SHOPS&&a.busTrip.to()==market&&market!=0,
                "planned stop does not serve the storefront");ga.stop();
            a.getPersistentData().putLong("BusRest",sl.getGameTime()+900);a.tickCount+=100;
            t.assertTrue(!ga.canUse(),"alighting passenger immediately rejoined the queue");
        }finally{sl.setDayTime(time);a.discard();b.discard();cd.cities.remove(city);}
        t.succeed();
    }
    @GameTest(template="plot",batch="errands141",timeoutTicks=600)
    public static void dialogueDeliverySurvivesReloadAndPaysOnce(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(8,2,8));var cp=new ChunkPos(at);
        boolean held=sl.setChunkForced(cp.x,cp.z,true);sl.getChunkAt(at);
        t.startSequence().thenWaitUntil(()->t.assertTrue(sl.isPositionEntityTicking(at)&&sl.areEntitiesLoaded(cp.toLong()),"waiting for the resident's chunk"))
            .thenExecute(()->{try{exerciseDelivery(t,at);}finally{if(held)sl.setChunkForced(cp.x,cp.z,false);}}).thenSucceed();
    }
    private static void exerciseDelivery(GameTestHelper t,BlockPos at){
        var sl=t.getLevel();var cd=CityData.get(sl.getServer());
        var city=new CityInfo(sl.dimension().location().toString(),at.getX()-242,at.getZ()-242,at.getY(),882);
        cd.cities.add(0,city);var c=resident(sl,Vec3.atBottomCenterOf(at),at,at);var p=new TestVisitor(sl,"Courier",at.east(2));
        var data=PlayerData.get(sl.getServer());var profile=data.profile(p.getUUID());
        try{
            t.assertTrue(sl.getEntity(c.getUUID())==c&&city.equals(c.homeCity())&&!c.isYouth(),"missing adult resident in test city");
            var cmd=new CompoundTag();cmd.putString("id",c.getStringUUID());cmd.putString("opt","favors");DialogService.act(p,cmd);
            var dialog=p.prompts.get("dialog");
            t.assertTrue(dialog!=null&&dialog.getList("options",Tag.TAG_COMPOUND).stream()
                .anyMatch(o->"errand".equals(((CompoundTag)o).getString("id"))),"no errand in favors menu");
            cmd.putString("menu","favors");cmd.putString("opt","errand");DialogService.act(p,cmd);var order=profile.transitErrand.copy();
            var to=BlockPos.of(order.getLong("Post"));int pay=order.getInt("Pay");long cash=Economy.balance(p);
            t.assertTrue(pay>0&&to.distSqr(at)>96*96&&!TransitErrands.deliver(p,to),"bad address or remote redemption");
            var reloaded=PlayerData.load(data.save(new CompoundTag())).profile(p.getUUID());
            t.assertTrue(order.equals(reloaded.transitErrand),"lost the assignment on reload");
            profile.transitErrand=reloaded.transitErrand;DialogService.act(p,cmd);
            t.assertTrue(order.equals(profile.transitErrand)&&!TransitErrands.deliver(p,at),"duplicate assignment or wrong post");
            var s=TransitNetwork.get(sl).line(city).local.stops.stream().filter(stop->to.equals(stop.platform())).findFirst().orElseThrow();
            sl.getChunkAt(to);t.assertTrue(TransitStops.get(sl).local(sl,s),"delivery post not installed");p.stand(to.east());
            var st=sl.getBlockState(to);var hit=new BlockHitResult(to.getCenter(),Direction.UP,to,false);
            st.use(sl,p,InteractionHand.MAIN_HAND,hit);st.use(sl,p,InteractionHand.MAIN_HAND,hit);
            var done=PlayerData.load(data.save(new CompoundTag())).profile(p.getUUID());
            t.assertTrue(Economy.balance(p)==cash+pay&&done.transitErrand.isEmpty()&&done.nextTransitErrand>sl.getGameTime(),"duplicate payment or lost cooldown");
        }finally{c.discard();cd.cities.remove(city);}
    }
    @GameTest(template="plot",batch="conversation141",timeoutTicks=120)
    public static void pedestrianStepsOutOfAnActiveConversation(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(7,2,7));
        for(int dx=-2;dx<=6;dx++)for(int dz=-4;dz<=4;dz++)for(int dy=-1;dy<3;dy++)
            sl.setBlock(at.offset(dx,dy,dz),dy<0?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
        var p=new TestVisitor(sl,"Listener",at.east(4));sl.addNewPlayer(p);
        var speaker=resident(sl,Vec3.atBottomCenterOf(at),null,null);
        var passer=resident(sl,Vec3.atBottomCenterOf(at.east(2)),null,null);
        speaker.beginTalk(p,200);
        // Let the newly spawned walker land and the registered conversation goal request a real path.
        t.startSequence().thenWaitUntil(()->{
                var goal=passer.getNavigation().getTargetPos();
                t.assertTrue(goal!=null&&Math.abs(goal.getX()-at.east(2).getX())<=1&&Math.abs(goal.getZ()-at.getZ())>=1,"passer not directed to a clear side");
            }).thenWaitUntil(()->t.assertTrue(Math.abs(passer.getZ()-speaker.getZ())>1.2,"passer stayed between speakers: "+passer.position()+" vs "+speaker.position()+" target "+passer.getNavigation().getTargetPos()+" ground "+passer.onGround()))
            .thenExecute(()->{
                t.assertTrue(speaker.distanceToSqr(Vec3.atBottomCenterOf(at))<.3&&p.distanceToSqr(Vec3.atBottomCenterOf(at.east(4)))<.3,"moved a speaker");
                speaker.discard();passer.discard();sl.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            }).thenSucceed();
    }
}

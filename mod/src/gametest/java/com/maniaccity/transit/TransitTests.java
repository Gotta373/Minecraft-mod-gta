package com.maniaccity.transit;

import com.maniaccity.TestVisitor;
import com.maniaccity.civic.Civic;
import com.maniaccity.data.*;
import com.maniaccity.world.*;
import com.maniaccity.util.Economy;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class TransitTests {
    @GameTest(template="plot") public static void damagedBusPersistsAndExplodes(GameTestHelper t){
        var sl=t.getLevel();
        var type=com.maniaccity.registry.ModEntities.BUS.get();
        var bus=Objects.requireNonNull(type.create(sl));
        var at=t.absolutePos(new net.minecraft.core.BlockPos(3,4,3));
        bus.setPos(Vec3.atCenterOf(at));
        var source=sl.damageSources().generic();
        t.assertTrue(bus.hurt(source,74F)&&bus.isAlive(),"bus died before its hull ran out");
        var nbt=new CompoundTag();bus.addAdditionalSaveData(nbt);
        var loaded=Objects.requireNonNull(type.create(sl));loaded.readAdditionalSaveData(nbt);
        loaded.setPos(Vec3.atCenterOf(at));
        var marker=at.below();sl.setBlock(marker,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
        t.assertTrue(loaded.hurt(source,6F)&&loaded.isRemoved(),"lethal damage or hull persistence failed");
        t.assertTrue(!loaded.hurt(source,6F),"destroyed bus accepted another hit");
        t.assertTrue(sl.getBlockState(marker).is(net.minecraft.world.level.block.Blocks.STONE),"bus explosion broke a block");
        t.succeed();
    }
    @GameTest(template="plot") public static void allDistrictsHaveAPavedLoop(GameTestHelper t){
        Set<Integer> fares=new HashSet<>();var sl=t.getLevel();
        for(int i=0;i<160;i++){
            var c=new CityInfo("minecraft:overworld",-7000+i*16,3000-i*3,72,774417L*i+12345);
            int price=BusFleet.fare(c);fares.add(price);
            if(i>7)continue;
            var line=new CityLine(c);var l=CityLayout.of(c);var run=line.local;
            for(int z=0;z<11;z++)for(int x=0;x<11;x++)if(l.hasLot(x,z)){
                var mid=new Vec3(c.ox()+x*48+27.5,72,c.oz()+z*48+27.5);
                t.assertTrue(run.stops.stream().anyMatch(s->s.stand().distanceToSqr(mid)<82*82),"unserved lot "+x+","+z);
            }
            for(double d=0;d<run.length;d+=.9){
                Vec3 at=run.sample(d);int x=(int)Math.floor(at.x)-c.ox(),z=(int)Math.floor(at.z)-c.oz();
                boolean v=x%48<7 && (l.hasLot(x/48,z/48)||l.hasLot(x/48-1,z/48));
                boolean h=(z%48<7||z>=238&&z<=248) && (l.hasLot(x/48,(z+2)/48)||l.hasLot(x/48,(z+2)/48-1));
                boolean cross=x%48<7&&z%48<7&&l.containsBlock(x,z);
                t.assertTrue(v||h||cross,"route left the street at "+at+", seed "+c.seed());
            }
            t.assertTrue(run.sample(0).distanceTo(run.sample(run.length-.01))<.02,"disconnected loop");
            t.assertTrue(BusFleet.forCity(sl.getServer(),c).ordinal()==CityProfile.of(c).tier,"fleet ignored city condition");
            if(CityProfile.of(c).tier==1){
                var cv=com.maniaccity.civic.CivicData.get(sl.getServer()).city(Civic.key(c));
                cv.roads=24;t.assertTrue(BusFleet.forCity(sl.getServer(),c)==BusFleet.OLD,"poor roads did not downgrade the fleet");
                cv.roads=90;cv.economy=90;t.assertTrue(BusFleet.forCity(sl.getServer(),c)==BusFleet.ELECTRIC,"recovered city did not upgrade the fleet");
            }
        }
        t.assertTrue(fares.size()==10&&Collections.min(fares)==1&&Collections.max(fares)==10,"incomplete fare range: "+fares);
        t.succeed();
    }
    @GameTest(template="plot",batch="ticketdesk140",timeoutTicks=400)
    public static void routeTicketPaysOnlyOnce(GameTestHelper t){
        var sl=t.getLevel();var dim=sl.dimension().location().toString();
        var a=new CityInfo(dim,44000,51800,72,792);var b=new CityInfo(dim,45400,51805,71,1727);
        var c=new CityInfo(dim,46700,51790,72,8842);
        var h=HighwayPlanner.plan(sl,a,b);var onward=HighwayPlanner.plan(sl,b,c);var rural=HighwayPlanner.planCityToPoint(sl,a,43100,72,51660);
        var data=HighwayData.get(sl.getServer());data.add(h);data.add(rural);data.add(onward);
        var net=TransitNetwork.get(sl);var g=net.byRoad.get(h.key()).a();var dest=net.departures(g);
        var held=ChunkPos.rangeClosed(new ChunkPos(g.block(14,0,7)),2).filter(cp->sl.setChunkForced(cp.x,cp.z,true)).toList();
        t.startSequence().thenWaitUntil(()->t.assertTrue(TransitStops.get(sl).terminal(sl,g),"waiting for the shared coach bay"))
        .thenExecute(()->{try{
            t.assertTrue(dest.size()==2&&dest.get(0).to().same(b)&&net.gates.size()>=5,"wrong destinations or missing rural terminal");
            var far=dest.get(1);var express=net.express(g,far.legs());
            t.assertTrue(far.to().same(c)&&far.legs().size()==2&&express.stops.size()==2&&express.stops.get(1).city().same(c),"through ticket did not reach named city");
            t.assertTrue(express.nodes.stream().anyMatch(n->n.city()!=null&&n.city().same(b))&&express.sample(0).distanceTo(express.sample(express.length-.01))<.02,"missing intermediate city street or return leg");
            var saved=HighwayData.load(data.save(new CompoundTag()));var copy=saved.roads.stream().filter(r->r.key().equals(h.key())).findFirst().orElseThrow();
            t.assertTrue(copy.cityA.same(a)&&copy.cityB.same(b),"lost city endpoints on reload");
            var p=new TestVisitor(sl,"Commuter",g.stop().platform());var account=PlayerData.get(sl.getServer()).profile(p.getUUID());account.money=100;
            t.assertTrue(TicketDesk.buy(p,g,far)&&TicketDesk.buy(p,g,far)&&Economy.balance(p)==100-far.price(),"duplicate ticket charge");
            var bus=TransitService.request(sl,g,far);
            t.assertTrue(bus!=null&&bus.fleet()==BusFleet.STANDARD&&bus.path().stops.get(1).city().same(c),"dispatched express got wrong model or endpoint");
            t.assertTrue(TransitService.request(sl,g,dest.get(0))==null,"offered the waiting express for a different city at the same bay");
            var paper=TicketDesk.ticket(p,Civic.key(a),Civic.key(c));paper.getOrCreateTag().putString("To",Civic.key(b));
            t.assertTrue(!bus.board(p)&&!p.isPassenger(),"wrong destination ticket boarded");
            paper.getTag().putString("To",Civic.key(c));
            t.assertTrue(bus.board(p)&&p.getVehicle()==bus&&bus.seat(p)>0&&paper.isEmpty()&&Economy.balance(p)==100-far.price(),"ticket not redeemed exactly once");
            p.stopRiding();t.assertTrue(!bus.board(p),"spent ticket worked again");
            bus.discard();
            com.maniaccity.ManiacCity.LOGGER.info("Shared bay: named-city ticket redeemed once; dispatch refused the other destination.");
        }finally{
            for(var cp:held)sl.setChunkForced(cp.x,cp.z,false);
            for(var road:List.of(h,rural,onward)){data.roads.remove(road);data.release(road.key());}
        }}).thenSucceed();
    }
}

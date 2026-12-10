package com.maniaccity.mechanic;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.*;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.library.Mechanics;
import com.maniaccity.world.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import java.util.*;

/** Replay against terrain and road data COPIED from an older save. No city or road is injected by this test. */
@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class RoadTripTests {
    private static BlockPos at(Highway h,int i) {return new BlockPos(h.xs[i]>>4,h.ys[i],h.zs[i]>>4);}
    private static boolean paved(ServerLevel sl,BlockPos feet) {
        for(int dy=-1;dy<=1;dy++) {
            var p=feet.above(dy); var b=sl.getBlockState(p.below());
            if((b.is(Blocks.GRAY_CONCRETE)||b.is(Blocks.YELLOW_CONCRETE)||b.is(Blocks.WHITE_CONCRETE)) && sl.isEmptyBlock(p) && sl.isEmptyBlock(p.above())) return true;
        }
        return false;
    }
    private record Leg(Highway h,int start,int end) {}
    private static String column(ServerLevel sl,BlockPos p) {
        return " ("+sl.getBlockState(p.below()).getBlock()+", "+sl.getBlockState(p).getBlock()+", "+sl.getBlockState(p.above()).getBlock()+")";
    }

    @GameTest(template="plot",timeoutTicks=22000)
    public static void driveFromOldBypass(GameTestHelper t) {
        var sl=t.getLevel(); var roads=HighwayData.get(sl.getServer()); String dim=sl.dimension().location().toString();
        var v=roads.villages.stream().filter(w->roads.knows(HighwayPlanner.villageBypass(sl.getSeed(),w).key(dim))).findFirst().orElseThrow();
        var main=roads.roads.stream().filter(h->h.key().equals(HighwayPlanner.villageBypass(sl.getSeed(),v).key(dim))).findFirst().orElseThrow();
        var spur=roads.roads.stream().filter(h->h.bx==v.x && h.bz==v.z && h.segments()<120 && at(h,0).equals(at(main,main.segments()/2))).findFirst().orElseThrow();
        int unused=HighwayMechanic.occupied(roads,main,at(main,0))?main.segments():0;
        t.assertTrue(!HighwayMechanic.occupied(roads,main,at(main,unused)) && HighwayMechanic.occupied(roads,main,at(main,main.segments()-unused)),"fixture needs a one-ended 0.13.2 bypass");
        var driver=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"RoadTraveller"));
        driver.setNoGravity(true); driver.moveTo(v.x+.5,v.y+1,v.z+.5,0,0); sl.addNewPlayer(driver);
        var mechanic=(HighwayMechanic)Mechanics.REGISTRY.get(new ResourceLocation("maniaccity:highway"));
        mechanic.surveyAt(sl,driver.blockPosition());
        var legs=new ArrayList<Leg>(); var route=new Highway[1]; int[] state={0,0,0,0,0}; long[] stream={Long.MIN_VALUE};
        t.startSequence().thenWaitUntil(()->{
            for(var h:roads.roads) if(h.destination!=null && h.dim.equals(dim))
                for(int k:new int[]{0,main.segments(),main.segments()/4,3*main.segments()/4}) if(at(main,k).equals(at(h,h.segments()))) {
                    legs.add(new Leg(spur,spur.segments(),0)); legs.add(new Leg(main,main.segments()/2,k)); legs.add(new Leg(h,h.segments(),0));
                    route[0]=h; state[1]=spur.segments(); return;
                }
            t.assertTrue(false,"no confirmed city route from saved bypass");
        }).thenExecute(()->{
            var h=route[0];var c=h.destination;
            var cp=new ChunkPos(BlockPos.containing(c.center()));
            var structure=sl.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("maniaccity:city"));
            t.assertTrue(c.equals(HighwayMechanic.confirmedStart(sl,structure,cp)),"destination is not an actual generated city");
            var edge=at(spur,spur.segments()); var rural=sl.getBlockState(edge.offset(Integer.signum(v.x-edge.getX())*3,-1,Integer.signum(v.z-edge.getZ())*3));
            t.assertTrue(rural.is(Blocks.GRAVEL)||rural.is(Blocks.COARSE_DIRT)||rural.is(Blocks.DIRT_PATH),"no original rural street");
            ManiacCity.LOGGER.info("RoadTrip: verified actual city {} at {} from old village {},{}; {} trunk segments",
                com.maniaccity.civic.Civic.cityName(c),cp,v.x,v.z,h.segments());
        }).thenWaitUntil(()->{
            if(state[0]>=legs.size()) return;
            Leg leg=legs.get(state[0]); int dir=Integer.signum(leg.end-leg.start);
            for(int step=0;step<2;step++) {
                int i=state[1];var feet=at(leg.h,i); var cp=new ChunkPos(feet);
                if(stream[0]!=cp.toLong()) {
                    // Stream the driver's immediate view. The production budget alone lays pavement.
                    for(int x=cp.x-3;x<=cp.x+3;x++) for(int z=cp.z-3;z<=cp.z+3;z++) sl.getChunk(x,z);
                    stream[0]=cp.toLong();
                }
                driver.moveTo(feet.getX()+.5,feet.getY()+1,feet.getZ()+.5,0,0); sl.getChunkSource().move(driver);
                if(!leg.h.isDone(Math.min(leg.h.segments()-1,i))) {state[3]++;break;}
                if(!paved(sl,feet)) t.fail("pavement or clearance missing at "+feet+column(sl,feet)+" in leg "+state[0]+" section "+i);
                if(i>8 && i<leg.h.segments()-8) {
                    var lane=BlockPos.containing(HighwayMechanic.lanePoint(leg.h,i,dir));
                    if(!paved(sl,lane)) t.fail("travel lane blocked at "+lane+column(sl,lane)+" in leg "+state[0]+" section "+i);
                }
                state[2]++;
                if(i==leg.end) {
                    state[0]++;
                    if(state[0]<legs.size()) state[1]=legs.get(state[0]).start;
                    break;
                }
                state[1]+=dir;
            }
            t.assertTrue(state[0]>=legs.size(),"driving: leg "+state[0]+" section "+state[1]);
        }).thenWaitUntil(()->{
            var h=route[0]; var gate=at(h,0); var outer=at(h,8);
            BlockPos inner=gate.offset(-Integer.signum(outer.getX()-gate.getX())*4,0,-Integer.signum(outer.getZ()-gate.getZ())*4);
            t.assertTrue(CityData.get(sl.getServer()).cities.stream().anyMatch(h.destination::same) && paved(sl,inner),"city street never appeared at "+inner);
            int stops=h.stops.size();
            t.assertTrue(stops>0,"no ground-level service area on the city road");
            ManiacCity.LOGGER.info("RoadTrip PASS: {} consecutive sections, {} paving-wait ticks, {} stations, street {} in {}",
                state[2],state[3],stops,inner,com.maniaccity.civic.Civic.cityName(h.destination));
            sl.removePlayerImmediately(driver,Entity.RemovalReason.DISCARDED);
        }).thenSucceed();
    }
}

package com.maniaccity.mechanic;

import com.maniaccity.data.*;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.transit.TransitNetwork;
import com.maniaccity.world.HighwayBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class RoundaboutTests {
    private static Highway road(String dim,int x,int y,int z,int dx,int dz){
        var h=new Highway();h.dim=dim;h.ax=x-80*dx;h.az=z-80*dz;h.bx=x+80*dx;h.bz=z+80*dz;h.ay=h.by=y;
        h.xs=new int[161];h.zs=new int[161];h.ys=new int[161];h.done=new long[3];h.quality=3;
        for(int i=0;i<=160;i++){h.xs[i]=(h.ax+dx*i)*16;h.zs[i]=(h.az+dz*i)*16;h.ys[i]=y;if(i<160)h.markDone(i);}
        return h;
    }
    @GameTest(template="plot",batch="ring141")
    public static void fourApproachesKeepTrafficOnTheRingAfterReload(GameTestHelper t){
        var sl=t.getLevel();var dim=sl.dimension().location().toString();
        int x=-16408,z=-12808,y=87;var center=new BlockPos(x,y-1,z);
        var a=road(dim,x,y,z,1,0);var b=road(dim,x,y,z,0,1);
        var data=new HighwayData();data.add(a);data.add(b);
        t.assertTrue(data.roundabouts.all.size()==1,"expected exactly one through crossing");
        var ring=data.roundabouts.all.get(0);
        int cx=x>>4,cz=z>>4;sl.getChunk(cx,cz);
        var high=center.above(104);sl.setBlock(high,Blocks.STONE.defaultBlockState(),2);
        ring.build(sl,cx,cz);
        t.assertTrue(sl.isEmptyBlock(high),"mountain cap remained above the island");
        var legacy=data.save(new CompoundTag());legacy.getCompound("RoundaboutChunks").remove("Cut");
        var old=HighwayData.load(legacy).roundabouts.all.get(0);
        sl.setBlock(high,Blocks.STONE.defaultBlockState(),2);old.build(sl,cx,cz);
        t.assertTrue(sl.isEmptyBlock(high),"completed 0.14.1 ring retained its mountain on upgrade");
        var mid=HighwayData.load(data.save(new CompoundTag()));
        var copy=mid.roundabouts.all.get(0);
        t.assertTrue(copy.ready(cx,cz)&&!copy.ready(cx+1,cz),"partial construction lost on load");
        for(int i=(x-28)>>4;i<=(x+28)>>4;i++)for(int j=(z-28)>>4;j<=(z+28)>>4;j++){
            sl.getChunk(i,j);t.assertTrue(copy.build(sl,i,j),"missing approach chunk");
        }
        for(var h:mid.roads){
            for(int i=48;i<=112;i++)HighwayBuilder.build(sl,h,i);
            var start=new CityInfo(dim,h.ax,h.az,y,1);var end=new CityInfo(dim,h.bx,h.bz,y,2);
            var f=new Vec3(h.bx-h.ax,0,h.bz-h.az).normalize();
            var ga=new TransitNetwork.Gate(start,new Vec3(h.ax,y,h.az),f,h,false);
            var gb=new TransitNetwork.Gate(end,new Vec3(h.bx,y,h.bz),f.scale(-1),h,true);
            var run=new TransitNetwork().express(ga,List.of(new TransitNetwork.Leg(h,ga,gb,false)));
            int crossings=0;
            for(double d=0;d<run.length;d+=.5){
                Vec3 p=run.sample(d);double r=Math.hypot(p.x-x,p.z-z);
                if(r<=25){paved(t,p,x,z);if(r<14)crossings++;}
            }
            t.assertTrue(crossings>72,"express did not travel around the island in both directions");
            for(int dir:new int[]{1,-1}){
                // A faster coach must be able to pass outside-lane traffic between the throat and the junction.
                int section=dir>0?37:123;
                Vec3 car=HighwayMechanic.lanePoint(h,section,dir);
                Vec3 coach=run.nodes.stream().filter(n->n.road()==h&&n.section()==section)
                    .map(n->n.at()).min(Comparator.comparingDouble(p->p.distanceToSqr(car))).orElseThrow();
                t.assertTrue(coach.distanceTo(car)>3&&coach.distanceTo(car)<4,"coach and slower traffic share the same lane: "+coach+" / "+car);
                var path=HighwayMechanic.trafficPath(h,80-dir*35,dir);double arc=0;int inner=0;
                for(int j=1;j<path.size();j++){
                    var u=path.get(j-1);var v=path.get(j);
                    if(Math.hypot(u.x-x,u.z-z)<15&&Math.hypot(v.x-x,v.z-z)<15){
                        arc+=(u.x-x)*(v.z-z)-(u.z-z)*(v.x-x);inner++;
                    }
                    for(double s=0;s<=1;s+=.125){
                        var p=u.lerp(v,s);if(Math.hypot(p.x-x,p.z-z)<=26)paved(t,p,x,z);
                    }
                }
                t.assertTrue(inner>=10&&arc<0,"ambient car cut across or took the opposite direction");
            }
        }
        t.assertTrue(sl.getBlockState(center).is(Blocks.GRASS_BLOCK),"late road generation flattened the island");
        sl.setBlockAndUpdate(center,Blocks.GOLD_BLOCK.defaultBlockState());
        var loaded=HighwayData.load(mid.save(new CompoundTag())).roundabouts.all.get(0);
        loaded.build(sl,cx,cz);
        t.assertTrue(sl.getBlockState(center).is(Blocks.GOLD_BLOCK),"rebuilt a completed island after reload");
        t.succeed();
    }
    static void paved(GameTestHelper t,Vec3 p,int x,int z){
        var pos=BlockPos.containing(p).below();var state=t.getLevel().getBlockState(pos);
        t.assertTrue(Math.hypot(p.x-x,p.z-z)>10.5&&(state.is(Blocks.GRAY_CONCRETE)||state.is(Blocks.WHITE_CONCRETE))
            &&t.getLevel().isEmptyBlock(pos.above()),"vehicle off usable asphalt at "+p+" on "+state);
    }
    @GameTest(template="plot") public static void overpassesAndRoadEndsStaySeparate(GameTestHelper t){
        var roads=new HighwayData();String dim=t.getLevel().dimension().location().toString();
        roads.add(road(dim,0,78,0,1,0));roads.add(road(dim,0,90,0,0,1));
        roads.add(road(dim,0,78,80,0,1));roads.add(road(dim,0,78,15,1,0));
        roads.add(road("minecraft:the_nether",0,78,0,0,1));
        t.assertTrue(roads.roundabouts.all.isEmpty(),"roundabout at an overpass, T-junction, parallel road or in another dimension");
        t.succeed();
    }
    @GameTest(template="plot",batch="spawn15") public static void onlyNaturalSpawnsOnBuiltDecksAreBlocked(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(3,5,3));var dim=sl.dimension().location().toString();
        var h=road(dim,at.getX(),at.getY(),at.getZ(),1,0);var data=HighwayData.get(sl.getServer());data.add(h);
        var mob=net.minecraft.world.entity.EntityType.ZOMBIE.create(sl);
        var handler=new HighwayMechanic();
        for(var reason:List.of(net.minecraft.world.entity.MobSpawnType.NATURAL,net.minecraft.world.entity.MobSpawnType.SPAWN_EGG)){
            for(var pos:List.of(at.south(5),at.south(18),at.below(6))){
                mob.moveTo(Vec3.atBottomCenterOf(pos));var check=new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(mob,sl,reason,null);
                handler.naturalSpawn(check);
                t.assertTrue((check.getResult()==net.minecraftforge.eventbus.api.Event.Result.DENY)==(reason==net.minecraft.world.entity.MobSpawnType.NATURAL&&pos.equals(at.south(5))),"incorrect spawn decision "+pos+" "+reason);
            }
        }
        h.reset();t.assertTrue(!data.onBuiltRoad(dim,at),"unbuilt survey blocked mobs");t.succeed();
    }
}

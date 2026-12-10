package com.maniaccity.transit;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.goal.ScheduleGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.*;
import java.util.*;

/** First and last mile use normal pavement navigation. Only residents with an actual trip join a local bus. */
public final class LocalCommute extends Goal {
    public record Trip(RunPath line,int from,int to,ScheduleGoal.Phase phase,long since){}
    private final CitizenEntity c;
    private Trip plan;
    private int retry,nextMove;
    private Vec3 lastSlot;
    public LocalCommute(CitizenEntity c){this.c=c;setFlags(EnumSet.of(Flag.MOVE));}
    static int closest(RunPath line,Vec3 at){
        int best=0;double dist=Double.MAX_VALUE;
        for(int i=0;i<line.stops.size();i++){double d=line.stops.get(i).platform().distToCenterSqr(at);if(d<dist){dist=d;best=i;}}
        return best;
    }
    private boolean free(){return !c.isPassenger()&&!c.isResponding()&&!c.isTalking()&&!c.isBound()&&!c.isSleeping()
        &&c.getTarget()==null&&c.getBoss()==null&&c.getLureTarget()==null&&!c.getPersistentData().getBoolean("StationCommuter");}
    @Override public boolean canUse(){
        if(c.tickCount<retry||!free()||!(c.level() instanceof ServerLevel sl))return false;
        retry=c.tickCount+75;if(c.getPersistentData().getLong("BusRest")>sl.getGameTime())return false;
        var phase=ScheduleGoal.phaseOf(c,sl.getDayTime());
        if(phase!=ScheduleGoal.Phase.WORK&&phase!=ScheduleGoal.Phase.SHOPS)return false;
        var city=c.homeCity();if(city==null)return false;
        BlockPos goal=ScheduleGoal.anchorOf(c,phase);if(goal==null||goal.distToCenterSqr(c.position())<48*48)return false;
        var line=TransitNetwork.get(sl).line(city).local;int from=closest(line,c.position()),to=closest(line,Vec3.atCenterOf(goal));
        if(from==to||line.stops.get(from).stand().distanceToSqr(c.position())>100*100)return false;
        if(phase==ScheduleGoal.Phase.WORK&&!com.maniaccity.entity.goal.CommuteGoal.availableCars(c).isEmpty())return false;
        plan=new Trip(line,from,to,phase,sl.getGameTime());return true;
    }
    @Override public void start(){c.busTrip=plan;nextMove=0;lastSlot=null;tick();}
    @Override public boolean canContinueToUse(){return c.busTrip==plan&&free()&&plan.phase==ScheduleGoal.phaseOf(c,c.level().getDayTime())
        &&c.getPersistentData().getLong("BusRest")<=c.level().getGameTime()&&c.level().getGameTime()-plan.since<1500;}
    /** Queue runs back along the curb, with the sign, exit and through-pavement kept clear. */
    static Vec3 slot(RunPath.Stop s,int n){return s.stand().add(RunPath.right(s.forward()).scale(3.3)).add(s.forward().scale(-.6-n*1.35));}
    static List<CitizenEntity> waiting(ServerLevel sl,RunPath line,int i){
        var s=line.stops.get(i);
        var list=sl.getEntitiesOfClass(CitizenEntity.class,new AABB(s.platform()).inflate(18,4,18),
            e->e.isAlive()&&!e.isPassenger()&&e.busTrip!=null&&e.busTrip.line==line&&e.busTrip.from==i);
        list.sort(Comparator.<CitizenEntity>comparingLong(e->e.busTrip.since).thenComparingInt(CitizenEntity::getId));return list;
    }
    @Override public void tick(){
        if(c.tickCount<nextMove||plan==null)return;
        nextMove=c.tickCount+18;var sl=(ServerLevel)c.level();var s=plan.line.stops.get(plan.from);
        int rank=0;boolean near=c.distanceToSqr(s.stand())<18*18;
        if(near){rank=Math.max(0,waiting(sl,plan.line,plan.from).indexOf(c));
            if(rank==0&&sl.hasNearbyAlivePlayer(c.getX(),c.getY(),c.getZ(),120)&&TransitStops.get(sl).local(sl,s))
                TransitService.urban(sl,s.city(),plan.line,plan.from);
        }
        var dest=slot(s,Math.min(rank,12));
        if(c.distanceToSqr(dest)<.72){c.getNavigation().stop();return;}
        if(!dest.equals(lastSlot)||c.getNavigation().isDone()){
            c.getNavigation().moveTo(dest.x,dest.y,dest.z,near?1.08:1);lastSlot=dest;
        }
    }
    @Override public void stop(){
        if(plan!=null&&c.level().getGameTime()-plan.since>=1500)c.getPersistentData().putLong("BusRest",c.level().getGameTime()+1000);
        if(!c.isPassenger())c.getNavigation().stop();c.busTrip=null;plan=null;
    }
}

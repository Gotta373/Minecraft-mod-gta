package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Path;

import java.util.EnumSet;

/** While a player talks to a citizen (dialogue window open) the citizen stops and looks at them. */
public class TalkGoal extends Goal {
    private final CitizenEntity citizen;

    public TalkGoal(CitizenEntity citizen) {
        this.citizen = citizen;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return citizen.isTalking() && !citizen.isResponding();
    }

    @Override
    public boolean canContinueToUse() {
        return citizen.isTalking() && !citizen.isResponding();
    }

    @Override
    public void start() {
        citizen.getNavigation().stop();
    }

    @Override
    public void tick() {
        Player p = citizen.getTalkTarget();
        if (p == null) return;
        citizen.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if(citizen.tickCount>=nextYield){nextYield=citizen.tickCount+10;makeRoom(p);}
    }
    private int nextYield;
    /** Only the active conversation inspects its small stretch of pavement. Never displace either speaker. */
    private void makeRoom(Player p){
        var a=citizen.position();var d=p.position().subtract(a).multiply(1,0,1);double len=d.length();
        if(len<.25||len>7)return;
        var f=d.scale(1/len);var side=new Vec3(-f.z,0,f.x);
        for(var e:citizen.level().getEntitiesOfClass(CitizenEntity.class,new AABB(a,p.position()).inflate(1,1.5,1),other->
            other!=citizen&&!other.isPassenger()&&!other.isSleeping()&&!other.isNoAi()&&!other.isBound()&&!other.isResponding()
            &&!other.isTalking()&&other.getBoss()==null&&other.getLureTarget()==null&&other.getTarget()==null)){
            var delta=e.position().subtract(a);double u=delta.dot(f),v=delta.dot(side);
            if(u<-.15||u>len+.15||Math.abs(v)>.95)continue;
            int sign=v==0?((e.getId()&1)==0?1:-1):v>0?1:-1;
            for(int k:new int[]{sign,-sign}){
                var to=a.add(f.scale(u)).add(side.scale(k*1.85));var foot=BlockPos.containing(to);
                if(!e.level().getBlockState(foot.below()).isFaceSturdy(e.level(),foot.below(),net.minecraft.core.Direction.UP)
                    ||!e.level().noCollision(e,e.getBoundingBox().move(to.subtract(e.position()))))continue;
                if(e.giveWayAt(foot))break;
            }
        }
    }
    /** The passer owns MOVE until clear; their normal work or shop goal may then resume. */
    public static final class StepAside extends Goal {
        private final CitizenEntity walker;
        private Path path;
        private Vec3 curb;
        private int until;
        public StepAside(CitizenEntity walker){this.walker=walker;setFlags(EnumSet.of(Flag.MOVE));}
        public boolean request(BlockPos dest){
            if(path!=null&&dest.equals(path.getTarget())&&!path.isDone()){
                until=walker.tickCount+45;return true;
            }
            var next=walker.getNavigation().createPath(dest,0);
            if(next==null||!next.canReach())return false;
            curb=null;path=next;until=walker.tickCount+45;return true;
        }
        public void curb(Vec3 dest){path=null;curb=dest;until=walker.tickCount+55;}
        @Override public boolean canUse(){return walker.tickCount<until&&(curb!=null||path!=null&&!path.isDone())&&!walker.isTalking()
            &&!walker.isResponding()&&!walker.isSleeping()&&!walker.isBound()&&!walker.isPassenger()&&walker.getTarget()==null;}
        @Override public boolean canContinueToUse(){return canUse();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void start(){if(curb!=null)walker.getNavigation().stop();else walker.getNavigation().moveTo(path,1.1);}
        @Override public void tick(){
            if(curb!=null){
                if(!walker.getNavigation().isDone())walker.getNavigation().stop();
                if(walker.distanceToSqr(curb)>.12)walker.getMoveControl().setWantedPosition(curb.x,curb.y,curb.z,1.1);
            }else if(path!=null&&!path.isDone()&&walker.getNavigation().getPath()!=path)walker.getNavigation().moveTo(path,1.1);
        }
        @Override public void stop(){walker.getNavigation().stop();path=null;curb=null;}
    }
}

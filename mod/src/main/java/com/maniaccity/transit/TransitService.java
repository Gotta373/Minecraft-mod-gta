package com.maniaccity.transit;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.civic.Civic;
import com.maniaccity.data.*;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.*;
import static com.maniaccity.transit.TransitNetwork.*;

public final class TransitService extends BaseMechanic {
    public TransitService(){super("public_transit");}
    private record Dispatch(ServerLevel level,BlockPos post){}
    private static final Map<Dispatch,Long> last=new HashMap<>();
    @SubscribeEvent public void end(ServerStoppedEvent e){last.clear();TransitNetwork.LEVELS.clear();}
    @SubscribeEvent public void leave(EntityMountEvent e){
        if(e.isDismounting()&&e.getEntityBeingMounted() instanceof BusEntity b&&e.getEntityMounting() instanceof Player p
            &&p.isAlive()&&b.isAlive()&&!p.isSpectator()&&p.isShiftKeyDown()&&!b.doorsOpen()){
            e.setCanceled(true);if(p instanceof ServerPlayer sp&&p.tickCount%15==0)sp.displayClientMessage(Component.translatable("transit.closed"),true);
        }
    }
    @Override public void onServerTick(MinecraftServer server,long now){
        if(now%20!=11)return;
        for(var sl:server.getAllLevels())for(var p:sl.players()){
            if(p.isSpectator()||p.getVehicle() instanceof BusEntity)continue;
            visit(sl,p);
        }
    }
    static void visit(ServerLevel sl,ServerPlayer p){
        var n=TransitNetwork.get(sl);var built=TransitStops.get(sl);
        for(var c:CityData.get(sl.getServer()).cities)if(c.dim().equals(sl.dimension().location().toString())&&c.center().distanceToSqr(p.position())<470*470){
            var path=n.line(c).local;double best=56*56;int nearest=-1;
            for(int i=0;i<path.stops.size();i++){var s=path.stops.get(i);double d=s.stand().distanceToSqr(p.position());
                if(d<82*82&&built.local(sl,s)){if(d<best){best=d;nearest=i;}if(d<48*48)boardAt(sl,s,false);}}
            if(nearest>=0)urban(sl,c,path,nearest);
        }
        for(var g:n.gates.values())if(g.stop().stand().distanceToSqr(p.position())<100*100&&built.terminal(sl,g)){
            boardAt(sl,g.stop(),true);
            if(g.stop().stand().distanceToSqr(p.position())>55*55)continue;
            var dep=n.departures(g);if(dep.isEmpty())continue;
            var ticket=dep.stream().filter(o->!TicketDesk.ticket(p,Civic.key(g.city()),Civic.key(o.to())).isEmpty()).findFirst();
            if(ticket.isPresent())request(sl,g,ticket.get());
            else if(sl.getGameTime()-last.getOrDefault(new Dispatch(sl,g.stop().platform()),-1800L)>=1400){
                int which=Math.floorMod(sl.getGameTime()/1400,dep.size());request(sl,g,dep.get(which));
            }
        }
    }
    private static List<BusEntity> near(ServerLevel sl,BlockPos p,int radius){return sl.getEntitiesOfClass(BusEntity.class,new AABB(p).inflate(radius,12,radius));}
    static void boardAt(ServerLevel sl,RunPath.Stop s,boolean coach){
        BusEntity chosen=null;int idx=-1;double best=Double.MAX_VALUE;
        for(var b:near(sl,s.platform(),145)){
            if(b.path==null||b.coach()!=coach)continue;
            int i=b.target;if(!b.path.stops.get(i).platform().equals(s.platform()))continue;
            double d=b.wait>0?0:b.path.remaining(b.distance,i);
            if(d<best){best=d;chosen=b;idx=i;}
        }
        var label=coach?Component.translatable("transit.platform"):s.name();
        var fare=coach?Component.translatable("transit.coach"):Component.literal("$"+BusFleet.fare(s.city()));
        var direction=chosen==null?Component.translatable("transit.board.none"):chosen.outboundName(idx);
        var time=chosen==null?Component.empty():chosen.wait>0?Component.translatable("transit.board.seconds",(chosen.wait+19)/20):
            Component.translatable("transit.board.approach");
        TransitStops.text(sl,s.platform().above(),label,direction,time,fare);
    }
    static void urban(ServerLevel sl,CityInfo c,RunPath path,int i){
        var s=path.stops.get(i);var k=new Dispatch(sl,s.platform());long now=sl.getGameTime();
        if(now-last.getOrDefault(k,-900L)<850)return;
        var buses=near(sl,s.platform(),165);
        if(buses.stream().anyMatch(b->!b.coach()&&b.home!=null&&b.home.same(c)&&b.path!=null&&
            (b.distanceToSqr(s.stand())<45*45||b.path.remaining(b.distance,i)<105)))return;
        Vec3 at=path.sample(path.atStop.get(i)-26);if(!TransitStops.loaded(sl,BlockPos.containing(at)))return;
        var bus=ModEntities.BUS.get().create(sl);bus.configure(sl,c,null,List.of(),i,26);
        if(sl.addFreshEntity(bus))last.put(k,now);
    }
    public static BusEntity request(ServerLevel sl,Gate g,Offer o){
        var s=g.stop();var k=new Dispatch(sl,s.platform());long now=sl.getGameTime();
        for(var bus:near(sl,s.platform(),48))if(bus.coach()&&bus.path!=null&&bus.distanceToSqr(s.stand())<38*38){
            if(bus.doorsOpen()&&bus.path.stops.get(bus.target).platform().equals(s.platform())&&
                bus.path.stops.get(1-bus.target).city().same(o.to()))return bus;
            // The same bay serves several destinations. Retry the ticket after the previous vehicle clears it.
            return null;
        }
        if(now-last.getOrDefault(k,-1500L)<320||!TransitStops.get(sl).terminal(sl,g))return null;
        var bus=ModEntities.BUS.get().create(sl);bus.configure(sl,g.city(),g,o.legs(),0,0);
        if(!sl.addFreshEntity(bus))return null;
        last.put(k,now);
        boardAt(sl,s,true);
        return bus;
    }
    static void commuters(ServerLevel sl,RunPath.Stop s){
        if(!TransitStops.get(sl).seedCommuters(s.counter()))return;
        for(int i=0;i<3;i++){
            CitizenEntity c=ModEntities.CITIZEN.get().create(sl);if(c==null)continue;
            Vec3 at=LocalCommute.slot(s,i);
            c.moveTo(at.x,at.y,at.z,0,0);c.setHome(BlockPos.containing(at));c.setWork(c.getHome());c.setSkin(2+i);
            c.setBaseName(new String[]{"Anna","Pavel","Marta"}[i]);c.getPersistentData().putBoolean("StationCommuter",true);
            c.setPersistenceRequired();sl.addFreshEntity(c);
        }
    }
    public static void atPost(ServerPlayer p,BlockPos pos){
        var sl=p.serverLevel();
        if(TransitErrands.deliver(p,pos))return;
        for(var b:near(sl,pos,10))if(b.path!=null&&b.doorsOpen()&&b.path.stops.get(b.target).platform().equals(pos)){b.board(p);return;}
        visit(sl,p);
        var n=TransitNetwork.get(sl);
        for(var g:n.gates.values())if(g.stop().platform().equals(pos)){p.displayClientMessage(Component.translatable("transit.wait_coach"),true);return;}
        for(var line:n.lines.values())for(var s:line.local.stops)if(s.platform().equals(pos)){
            p.displayClientMessage(Component.translatable("transit.wait_city",s.name(),BusFleet.fare(s.city())),true);return;}
    }
}

package com.maniaccity.transit;

import com.maniaccity.ManiacCity;
import com.maniaccity.civic.Civic;
import com.maniaccity.client.*;
import com.maniaccity.data.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.OriginService;
import com.maniaccity.registry.*;
import com.maniaccity.util.Economy;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** End-to-end integrated client: actual use/menu/movement packets, public services and framebuffer. */
@Mod.EventBusSubscriber(modid=ManiacCity.MODID,value=Dist.CLIENT)
public final class TransitRideCheck {
    static volatile int stage,busID,clientStage=-1;
    static volatile String capture,failed;
    static volatile boolean boardingFrame,localWindow,deskFrame,coachWindow,probed,highwayView;
    static volatile BlockPos desk;
    static int ticks,first,skipped,leave,cityFare,coachFare,frame,cruise,highTicks,npcMax,passedStops;
    static double metres,measured,slowest=Double.POSITIVE_INFINITY;
    static long lastSample,highNanos,worstNanos;
    static int worstSection;
    static final Set<UUID> carsAhead=new HashSet<>();
    static final Set<Integer> visibleCars=java.util.concurrent.ConcurrentHashMap.newKeySet();
    static int trafficSamples,occupiedSamples;
    static final List<String> roadSamples=new ArrayList<>();
    static volatile int clientViews;
    static final Set<CitizenEntity> companions=new HashSet<>();
    static Vec3 lastPos;
    static BusEntity bus;
    static CitizenEntity urbanRider,curbWalker,crossing;
    static boolean npcBoarded,npcExited,braked,yielded;
    static double progress;
    static int paused;
    static CityInfo a,b;
    static RunPath loop;
    static TransitNetwork.Gate gate;
    static long deadline;
    static final int BANK=150;
    static void check(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
    static void next(int n,String m){ManiacCity.LOGGER.info("TransitRideCheck {}: {}",n,m);stage=n;}
    static void stand(ServerPlayer p,Vec3 at,float yaw){p.teleportTo(p.serverLevel(),at.x,at.y+.02,at.z,yaw,2);}
    static Vec3 curb(RunPath.Stop s){return s.stand().add(RunPath.right(s.forward()).scale(3.25));}
    static BusEntity open(ServerLevel sl,RunPath.Stop s,boolean coach){
        for(var e:sl.getEntitiesOfClass(BusEntity.class,new AABB(s.platform()).inflate(14)))if(e.coach()==coach&&e.doorsOpen()&&e.path().stops.get(e.stopIndex()).platform().equals(s.platform()))return e;
        return null;
    }
    static void sampleTraffic(ServerLevel sl){
        trafficSamples++;
        var cars=sl.getEntitiesOfClass(com.maniaccity.entity.CarEntity.class,bus.getBoundingBox().inflate(108,12,108),
            c->c.isAmbient()&&c.isDriving()&&c.getFirstPassenger() instanceof CitizenEntity);
        boolean found=false;
        for(double d=16;d<=100;d+=6){
            var ahead=bus.path.sample(bus.distance+d);
            for(var car:cars)if(car.distanceToSqr(ahead)<11*11){carsAhead.add(car.getUUID());found=true;}
        }
        if(found)occupiedSamples++;
    }
    static void fixture(ServerPlayer p){
        var sl=p.serverLevel();OriginService.apply(p,2);Economy.add(p,BANK);sl.setDayTime(6000);
        var gen=sl.getChunkSource().getGenerator();var rs=sl.getChunkSource().randomState();String dim=sl.dimension().location().toString();
        int y=gen.getBaseHeight(1227,907,Heightmap.Types.WORLD_SURFACE_WG,sl,rs),by=gen.getBaseHeight(2331,955,Heightmap.Types.WORLD_SURFACE_WG,sl,rs);
        a=new CityInfo(dim,960,640,y,1729);b=new CityInfo(dim,2064,688,by,83886);
        var cities=CityData.get(sl.getServer());cities.addCity(a);cities.addCity(b);
        var n=TransitNetwork.get(sl);loop=n.line(a).local;cityFare=BusFleet.fare(a);
        double best=Double.MAX_VALUE;for(int i=0;i<loop.stops.size();i++){
            double d=loop.remaining(loop.atStop.get(i),(i+2)%loop.stops.size());if(d<best){best=d;first=i;}
        }
        skipped=(first+1)%loop.stops.size();leave=(first+2)%loop.stops.size();
        var s=loop.stops.get(first);var at=BlockPos.containing(curb(s));sl.getChunkAt(at);
        com.maniaccity.mechanic.CityRegistryMechanic.buildLoadedSlice(sl,CityData.get(sl.getServer()),a,at.getX()>>4,at.getZ()>>4);
        stand(p,curb(s),0);
        next(2,"waiting at "+s.name().getString()+" for a dispatched bus, next two stops "+Math.round(best)+" m");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void server(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||stage<2||stage>=11||failed!=null)return;
        var server=e.getServer();if(server.getPlayerList().getPlayers().isEmpty())return;
        var p=server.getPlayerList().getPlayers().get(0);var sl=p.serverLevel();
        try{
            if(stage==2){
                var s=loop.stops.get(first);bus=open(sl,s,false);if(bus==null)return;
                var c=ModEntities.CITIZEN.get().create(sl);var pos=curb(s).add(s.forward().scale(-1.2));
                c.moveTo(pos.x,pos.y,pos.z,bus.getYRot(),0);c.setProfession(com.maniaccity.library.Professions.CIVILIAN);
                c.setHome(s.platform());c.setWork(loop.stops.get(skipped).platform());c.setBaseName("Rita");sl.addFreshEntity(c);urbanRider=c;
                busID=bus.getId();next(3,"doors open, board from the pavement");
            }else if(stage==3&&p.getVehicle()==bus){
                check(Economy.balance(p)==BANK-cityFare&&bus.seat(p)>0,"urban boarding/charge");
                next(4,"urban fare $"+cityFare+"; seat "+bus.seat(p));
            }else if(stage==4||stage==5){
                check(p.getVehicle()==bus,"lost player during city ride");
                npcMax=Math.max(npcMax,(int)bus.getPassengers().stream().filter(r->r instanceof CitizenEntity&&bus.seat(r)>0).count());
                npcBoarded|=urbanRider.getVehicle()==bus;
                if(npcBoarded&&!urbanRider.isPassenger()&&urbanRider.distanceToSqr(loop.stops.get(skipped).stand())<100)npcExited=true;
                if(stage==5&&!bus.doorsOpen()&&bus.wait==0){
                    var stop=loop.stops.get(skipped);
                    if(Math.abs(bus.distance-progress)>.35){progress=bus.distance;paused=0;}
                    else if(++paused==500){
                        var obs=new ArrayList<String>();
                        for(var mob:sl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,bus.getBoundingBox().inflate(7),m->m.isAlive()&&!m.isPassenger()&&!m.isSpectator())){
                            for(double d=0;d<=4;d+=.5){
                                var at=loop.sample(bus.distance+d);var f=RunPath.flat(loop.sample(bus.distance+d+2).subtract(loop.sample(bus.distance+d-2)));
                                if(!bus.intersectsWalker(mob.getBoundingBox(),at,f,.09))continue;
                                obs.add(mob.getType()+" "+mob.position()+" at +"+d+(mob instanceof CitizenEntity c?" path="+c.getNavigation().getTargetPos()+" done="+c.getNavigation().isDone()+" noAI="+c.isNoAi():""));break;
                            }
                        }
                        throw new IllegalStateException("local service stationary at "+bus.position()+" remaining="+loop.remaining(bus.distance,bus.target)+" prepared="+(bus.prepared-bus.distance)
                            +" clearance="+bus.laneClearance(sl,bus.speed+.028)+" braked/yielded="+braked+"/"+yielded+" obstacles="+obs);
                    }
                    if(crossing==null){
                        crossing=ModEntities.CITIZEN.get().create(sl);crossing.setNoAi(true);
                        var at=stop.stand().add(stop.forward().scale(9));crossing.moveTo(at.x,at.y,at.z,0,0);sl.addFreshEntity(crossing);
                    }else if(!braked&&bus.kmh()<.05&&bus.distanceToSqr(stop.stand())>2){
                        braked=true;crossing.setNoAi(false);
                    }else if(braked&&Math.abs(crossing.position().subtract(stop.stand()).dot(RunPath.right(stop.forward())))>bus.fleet().halfWidth+.4){
                        yielded=true;
                    }
                }
                if(stage==4&&bus.doorsOpen()&&bus.stopIndex()==skipped){
                    passedStops++;var stop=loop.stops.get(skipped);
                    curbWalker=ModEntities.CITIZEN.get().create(sl);curbWalker.setNoAi(true);
                    // Reproduce the saved stalemate: a resident remains flush against the outside of a closed side panel.
                    var at=stop.stand().add(stop.forward()).add(RunPath.right(stop.forward()).scale(bus.fleet().halfWidth+curbWalker.getBbWidth()*.5));
                    curbWalker.moveTo(at.x,at.y,at.z,0,0);sl.addFreshEntity(curbWalker);
                    next(5,"staying aboard at "+stop.name().getString()+"; pedestrian against the outside wall");
                }
                else if(stage==5&&bus.doorsOpen()&&bus.stopIndex()==leave){
                    check(npcMax>0&&npcExited&&localWindow&&probed,"city passengers, window or mid-road dismount check missing: "+npcMax+"/"+npcExited+"/"+localWindow+"/"+probed);
                    check(curbWalker.isAlive()&&curbWalker.distanceToSqr(loop.stops.get(skipped).stand())<12,"curb pedestrian displaced or harmed");curbWalker.discard();
                    check(braked&&yielded&&crossing.getHealth()==crossing.getMaxHealth(),"did not brake and let a pedestrian walk clear");crossing.discard();
                    next(6,"manual exit at second stop");
                }
            }else if(stage==6&&!p.isPassenger()){
                var s=loop.stops.get(leave);check(p.distanceToSqr(s.stand())<36&&p.position().subtract(s.stand()).dot(RunPath.right(s.forward()))>1.5,"urban exit not on pavement: "+p.position());
                var n=TransitNetwork.get(sl);var leg=n.byRoad.get(HighwayData.Highway.key(a.dim(),a.ox(),a.oz(),b.ox(),b.oz()));
                if(leg==null)return;gate=(leg.a().city().same(a)?leg.a():leg.b());coachFare=n.departures(gate).stream().filter(o->o.to().same(b)).findFirst().orElseThrow().price();
                desk=gate.stop().counter();Vec3 approach=gate.at(-12,1.7);var at=BlockPos.containing(approach);sl.getChunkAt(at);
                com.maniaccity.mechanic.CityRegistryMechanic.buildLoadedSlice(sl,CityData.get(server),a,at.getX()>>4,at.getZ()>>4);
                stand(p,approach,0);
                next(7,"station at "+desk+"; auto-highway "+leg.road().segments()+" sections to "+Civic.cityName(b));
            }else if(stage==7&&sl.getBlockState(desk).is(ModBlocks.TICKET_DESK.get())&&desk.distToCenterSqr(p.position())>16){
                stand(p,gate.at(6,20),0);
            }else if(stage==7&&!TicketDesk.ticket(p,Civic.key(a),Civic.key(b)).isEmpty()){
                check(sl.getBlockState(gate.block(18,0,23)).is(ModBlocks.CANTEEN_COUNTER.get()),"snack counter absent");
                check(!sl.getBlockState(gate.block(10,0,26)).isAir(),"waiting room absent");
                check(Economy.balance(p)==BANK-cityFare-coachFare,"ticket desk charge");
                stand(p,curb(gate.stop()),0);next(8,"ticket bought through menu for $"+coachFare);
            }else if(stage==8){
                bus=open(sl,gate.stop(),true);if(bus==null)return;busID=bus.getId();
                if(p.getVehicle()==bus){
                    check(bus.fleet()==BusFleet.STANDARD&&TicketDesk.ticket(p,Civic.key(a),Civic.key(b)).isEmpty(),"coach fleet/ticket");
                    lastPos=bus.position();lastSample=System.nanoTime();npcMax=0;next(9,"intercity boarding complete");
                }
            }else if(stage==9){
                check(p.getVehicle()==bus&&Economy.balance(p)==BANK-cityFare-coachFare,"lost coach rider or charged twice");
                long now=System.nanoTime(),dt=now-lastSample;lastSample=now;
                var at=bus.position();double moved=lastPos.distanceTo(at),horizontal=Math.hypot(at.x-lastPos.x,at.z-lastPos.z)*72;lastPos=at;metres+=moved;
                check(moved<2,"coach jumped "+moved+" m in one tick");
                if(!bus.doorsOpen()){
                    var other=bus.getPassengers().stream().filter(r->r instanceof CitizenEntity&&bus.seat(r)>0).toList();
                    npcMax=Math.max(npcMax,other.size());other.forEach(r->companions.add((CitizenEntity)r));
                }
                boolean highway=false;
                if(bus.stopIndex()==1&&at.distanceTo(gate.stop().stand())>55&&at.distanceTo(bus.path().stops.get(1).stand())>55){
                    var node=bus.path.node(bus.distance);if(node.road()!=null){
                        int i=node.section();check(node.road().isDone(i),"drove on unlaid section "+i);
                        var cp=new ChunkPos(BlockPos.containing(bus.path.sample(bus.distance+32)));
                        check(sl.getChunkSource().getChunkNow(cp.x,cp.z)!=null,"missing server chunk 32 m ahead");
                        var ground=bus.blockPosition();boolean paved=false;
                        for(int dy=-2;dy<=1;dy++){var st=sl.getBlockState(ground.above(dy));paved|=st.is(Blocks.GRAY_CONCRETE)||st.is(Blocks.YELLOW_CONCRETE)||st.is(Blocks.WHITE_CONCRETE)||st.is(Blocks.BLACK_CONCRETE);}
                        check(paved,"coach left physical asphalt at "+ground+" section "+i);
                          slowest=Math.min(slowest,horizontal);if(horizontal>=80){cruise++;if(cruise%8==1)sampleTraffic(sl);}
                         if(horizontal<80&&(highTicks%12==0||roadSamples.isEmpty())){
                             var people=sl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,bus.getBoundingBox().inflate(22),
                                 v->!v.isPassenger()&&v.isAlive()&&!v.isSpectator()).stream().limit(6).map(v->v.getType()+" "+v.blockPosition()).toList();
                              roadSamples.add(String.format(Locale.ROOT,"section=%d actual=%.2f bus=%.2f prepared=%.2f clearance=%.2f at=%s nearby=%s",
                                  i,horizontal,bus.kmh(),bus.prepared-bus.distance,bus.laneClearance(sl,bus.speed+.028),at,people));
                         }
                         if(dt>worstNanos){worstNanos=dt;worstSection=i;}
                         measured+=horizontal;highNanos+=dt;highTicks++;highway=highTicks>=45;
                    }
                }
                highwayView=highway;
                if(bus.doorsOpen()&&bus.stopIndex()==1){
                     check(bus.path.stops.get(1).city().same(b)&&bus.position().distanceTo(bus.path.stops.get(1).stand())<.1,"wrong terminal");
                     if(!roadSamples.isEmpty())Files.write(Path.of("cruise-diagnostics.txt"),roadSamples);
                     check(highTicks>120&&cruise==highTicks&&npcMax>0&&coachWindow&&clientViews>30,"cruise/people/window: "+cruise+"/"+highTicks+" slowest="+slowest+" NPC="+npcMax+" client="+clientViews);
                     check(carsAhead.size()>=4&&occupiedSamples*2>=trafficSamples&&visibleCars.size()>=2,
                         "insufficient forward traffic at speed: "+carsAhead.size()+" distinct, "+occupiedSamples+"/"+trafficSamples+" samples, "+visibleCars.size()+" tracked by client");
                    var elapsed=measured/20/(highNanos*1e-9);
                    ManiacCity.LOGGER.info("Cruise: {} ticks, {} elapsed seconds, {} km/h wall, {} km/h game, longest tick {} ms at highway section {}",highTicks,highNanos*1e-9,elapsed,measured/highTicks,worstNanos/1_000_000,worstSection);
                    check(elapsed>=80,"coach below 80 km/h by elapsed wall time: "+elapsed);
                    check(companions.stream().anyMatch(c->!c.isPassenger()&&c.distanceToSqr(bus.position())<100),"no coach passenger alighted at the terminal");
                    next(10,"arrived at "+Civic.cityName(b)+"; "+cruise+"/"+highTicks+" motorway ticks >=80 km/h");
                }
            }else if(stage==10&&!p.isPassenger()){
                check(p.distanceToSqr(bus.path.stops.get(1).platform().getCenter())<36&&sl.getBlockState(bus.path.stops.get(1).counter()).is(ModBlocks.TICKET_DESK.get()),"missing destination platform or incorrect exit");
                 String report="PASS: city fare $"+cityFare+", NPC boarded and got off, skipped "+passedStops+" stop, manual exits; departed with a pedestrian touching the outer wall, braked for another pedestrian who walked clear unharmed; intercity "+Civic.cityName(a)+" -> "+Civic.cityName(b)+", ticket $"+coachFare+", "+Math.round(metres)+" m, "+String.format(Locale.ROOT,"%.1f km/h average, %.1f minimum, %.1f by elapsed wall time",measured/highTicks,slowest,measured/20/(highNanos*1e-9))+" on cruise, "+cruise+"/"+highTicks+" highway ticks >=80 km/h; client scenery 32 m ahead loaded on "+clientViews+" samples; "+npcMax+" other passenger(s), NPC alighted at destination; ticket office and both first-person views captured.";
                 report+=" At >=80 km/h: "+carsAhead.size()+" distinct occupied cars ahead, on "+occupiedSamples+"/"+trafficSamples+" samples; client tracked "+visibleCars.size()+" cars ahead.";
                 Files.writeString(Path.of("ride-result.txt"),report);next(11,report);
            }
        }catch(Throwable x){failed=x.toString();ManiacCity.LOGGER.error("TransitRideCheck: server failure",x);}
    }
    static void mesh(){
        int[] expected={144,150,151};
        for(var f:BusFleet.values()){
            var m=BbCarMesh.get(f.model);int n=m.body.quads.size()+m.glass.quads.size();
            check(m.routePanels.stream().anyMatch(p->p.yaw()==0&&p.width()>1&&p.at()[2]>2)
                &&m.routePanels.stream().anyMatch(p->p.yaw()==-90&&p.width()>.5&&p.at()[0]<-.9),"missing authored route panels "+f);
            check(!m.glass.quads.isEmpty(),"missing windows "+f);
            for(int i=0;i<4;i++){
                check(!m.doors[i].quads.isEmpty()&&!m.doorGlass[i].quads.isEmpty()&&!m.wheels[i].quads.isEmpty(),"incomplete animated parts "+f);
                n+=m.doors[i].quads.size()+m.doorGlass[i].quads.size()+m.wheels[i].quads.size();
            }
            check(n==expected[f.ordinal()]*6,"mesh cube count "+f+" "+n);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
        if(stage==0&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
            stage=1;mc.options.pauseOnLostFocus=false;var rules=new GameRules();rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            var settings=new LevelSettings("Bus ride",GameType.SURVIVAL,false,Difficulty.PEACEFUL,true,rules,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("transit-"+System.currentTimeMillis(),settings,new WorldOptions(5719,false,false),reg->reg.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions());return;
        }
        if(mc.player==null||mc.level==null||mc.getSingleplayerServer()==null)return;
        if(mc.screen instanceof OriginScreen||mc.screen instanceof PauseScreen)mc.setScreen(null);
        if(failed!=null)throw new IllegalStateException(failed);
        int s=stage;var p=mc.player;var sl=mc.getSingleplayerServer();
        if(s!=clientStage){clientStage=s;ticks=0;deadline=System.nanoTime()+240_000_000_000L;mc.options.keyShift.setDown(false);}
        if(System.nanoTime()>deadline)throw new IllegalStateException("transit fixture stalled at "+s+" screen="+mc.screen+" pos="+p.position()+" bus="+busID+" vehicle="+p.getVehicle());
        ticks++;
        if(s==1&&p.tickCount>=5&&frame++==0){
            mesh();mc.options.setCameraType(CameraType.FIRST_PERSON);var id=p.getUUID();
            sl.execute(()->{try{fixture(sl.getPlayerList().getPlayer(id));}catch(Throwable x){failed=x.toString();}});return;
        }
        var vehicle=mc.level.getEntity(busID) instanceof BusEntity b?b:null;
        if((s==3||s==8)&&vehicle!=null&&vehicle.doorsOpen()&&!p.isPassenger()&&vehicle.distanceToSqr(p)<36){
            Vec3 d=vehicle.position().subtract(p.position());p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot(0);
            if(s==3&&!boardingFrame){if(ticks>=4){capture="city-boarding";boardingFrame=true;}return;}
            if(ticks>8&&ticks%5==0)mc.gameMode.interact(p,vehicle,InteractionHand.MAIN_HAND);
        }else if((s==4||s==5||s==9)&&p.getVehicle() instanceof BusEntity v){
            int seat=v.seat(p);check(seat>0,"local player in driver slot");
            float side=v.fleet().seats[seat].x>0?-1:1;p.setYRot(v.getYRot()+side*(s==9?72:50));p.setXRot(0);
            double moving=Math.hypot(v.getX()-v.xo,v.getZ()-v.zo);
            if(s==4&&!localWindow&&moving>.1&&!v.doorsOpen()){
                check(p.getEyeY()-v.getY()>1.33&&p.getEyeY()-v.getY()<2.54,"eye outside authored windows");
                capture="city-seat";localWindow=true;mc.options.keyShift.setDown(true);frame=ticks;
            }
            if(s==4&&localWindow&&ticks>frame+3){mc.options.keyShift.setDown(false);probed=true;}
            if(s==9&&highwayView&&moving>.1){
                var ahead=p.blockPosition().offset((int)Math.round(-32*Math.sin(Math.toRadians(v.getYRot()))),0,(int)Math.round(32*Math.cos(Math.toRadians(v.getYRot()))));
                check(mc.level.hasChunkAt(ahead),"view from the window runs into an unloaded client chunk");
                 if(clientViews%8==0){
                     var heading=Vec3.directionFromRotation(0,v.getYRot());
                     for(var c:mc.level.getEntitiesOfClass(com.maniaccity.entity.CarEntity.class,v.getBoundingBox().inflate(100,12,100))){
                         var rel=c.position().subtract(v.position());
                         if(rel.dot(heading)>15&&Math.abs(rel.dot(RunPath.right(heading)))<14&&c.getFirstPassenger() instanceof CitizenEntity)visibleCars.add(c.getId());
                     }
                 }
                 clientViews++;if(!coachWindow&&clientViews>=30){capture="coach-window";coachWindow=true;}
            }
        }else if((s==6||s==10)&&p.isPassenger())mc.options.keyShift.setDown(true);
        else if(s==7&&desk!=null&&ticks%7==0){
            if(mc.screen instanceof ContainerScreen gui){
                if(!deskFrame){capture="ticket-office";deskFrame=true;return;}
                for(int i=0;i<9;i++)if(gui.getMenu().getSlot(i).getItem().getHoverName().getString().contains(Civic.cityName(b))){
                    mc.gameMode.handleInventoryMouseClick(gui.getMenu().containerId,i,0,ClickType.PICKUP,p);break;
                }
            }else if(desk.distToCenterSqr(p.position())<16&&mc.level.getBlockState(desk).is(ModBlocks.TICKET_DESK.get())){
                var d=desk.getCenter().subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot(20);
                mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(desk.getCenter(),Direction.UP,desk,false));
            }
        }else if(s==11&&capture==null)mc.stop();
    }
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e)throws Exception{
        if(e.phase!=TickEvent.Phase.END||capture==null)return;
        var name=capture;try(var image=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){image.writeToFile(Path.of(name+".png").toAbsolutePath());}capture=null;
    }
}

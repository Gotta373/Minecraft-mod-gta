package com.maniaccity.transit;

import com.maniaccity.civic.Civic;
import com.maniaccity.data.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.mechanic.CityRegistryMechanic;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Economy;
import com.maniaccity.world.HighwayBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;
import java.util.*;
import static com.maniaccity.transit.TransitNetwork.*;

/** Server-driven public vehicle. Neither players nor client interpolation can advance the service clock. */
public final class BusEntity extends Entity {
    private static final EntityDataAccessor<Integer> MODEL=SynchedEntityData.defineId(BusEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OPEN=SynchedEntityData.defineId(BusEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> SEATS=SynchedEntityData.defineId(BusEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Component> HEADSIGN=SynchedEntityData.defineId(BusEntity.class,EntityDataSerializers.COMPONENT);
    private static final TicketType<ChunkPos> VIEW=TicketType.create("maniaccity_bus_view",Comparator.comparingLong(ChunkPos::toLong),60);
    private static final int LOCAL_WAIT=200, COACH_WAIT=360;
    private static final float MAX_HULL=80F;
    private float hullHealth=MAX_HULL;
    private boolean detonated;
    public static final double CRUISE=1.36; // 97.92 km/h at 20 TPS
    private static final double MAX_ROAD_STEP=1.96;
    CityInfo home;
    BlockPos origin;
    List<String> roads=List.of();
    RunPath path;
    int target,wait,idle;
    double distance,speed,prepared;
    private long paceClock;
    private double dueDistance;
    private int junctionVersion;
    int lerps;
    double lx,ly,lz;float lyaw;
    public float wheels,oldWheels,door,oldDoor;
    private final BusHull[] hull;
    public BusEntity(EntityType<? extends BusEntity> t,Level l){
        super(t,l);noPhysics=true;setNoGravity(true);hull=BusHull.create(this);
        setId(ENTITY_COUNTER.getAndAdd(hull.length+1)+1);fitHull();
    }
    @Override public boolean isMultipartEntity(){return true;}
    @Override public BusHull[] getParts(){return hull;}
    @Override public void setId(int id){super.setId(id);if(hull!=null)for(int i=0;i<hull.length;i++)hull[i].setId(id+i+1);}
    private void fitHull(){if(hull!=null){setBoundingBox(makeBoundingBox());BusHull.fit(this,hull);}}
    @Override public void setPos(double x,double y,double z){super.setPos(x,y,z);fitHull();}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);if(key==OPEN||key==MODEL)fitHull();
    }
    @Override protected void defineSynchedData(){
        entityData.define(MODEL,1);entityData.define(OPEN,false);entityData.define(SEATS,new CompoundTag());entityData.define(HEADSIGN,Component.empty());
    }
    public BusFleet fleet(){return BusFleet.values()[entityData.get(MODEL)];}
    public boolean doorsOpen(){return entityData.get(OPEN);}
    public Component headsign(){return entityData.get(HEADSIGN);}
    public boolean coach(){return origin!=null;}
    public double kmh(){return speed*72;}
    public int seat(Entity e){return entityData.get(SEATS).getInt(e.getStringUUID());}
    public RunPath path(){return path;}
    public int stopIndex(){return target;}
    public void configure(ServerLevel sl,CityInfo c,Gate g,List<Leg> legs,int stop,double approach){
        home=c;origin=g==null?null:g.stop().counter();roads=legs.stream().map(l->l.road().key()).toList();
        junctionVersion=HighwayData.get(sl.getServer()).roundabouts.all.size();
        var n=TransitNetwork.get(sl);path=g==null?n.line(c).local:n.express(g,legs);
        entityData.set(MODEL,(g==null?BusFleet.forCity(sl.getServer(),c):BusFleet.STANDARD).ordinal());
        target=stop;distance=path.wrap(path.atStop.get(stop)-approach);prepared=distance;
        pose();if(approach==0)arrive(sl);else boardName();
    }
    private boolean restore(ServerLevel sl){
        if(home==null)return false;
        var n=TransitNetwork.get(sl);
        if(origin==null)path=n.line(home).local;
        else{
            var g=n.counter(origin);if(g==null||roads.isEmpty())return false;
            var c=g.city();var legs=new ArrayList<Leg>();
            for(String key:roads){var l=n.byRoad.get(key);if(l==null)return false;
                if(!l.a().city().same(c))l=l.back();if(!l.a().city().same(c))return false;legs.add(l);c=l.b().city();}
            path=n.express(g,legs);
        }
        target=Math.floorMod(target,path.stops.size());
        if(coach()){
            junctionVersion=HighwayData.get(sl.getServer()).roundabouts.all.size();
            distance=wait>0?path.atStop.get(target):path.projectLeg(position(),target);
        }
        prepared=distance;boardName();return true;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            if(lerps>0){double k=1./lerps--;setYRot(Mth.rotLerp((float)k,getYRot(),lyaw));setPos(Mth.lerp(k,getX(),lx),Mth.lerp(k,getY(),ly),Mth.lerp(k,getZ(),lz));}
            oldDoor=door;door=Mth.approach(door,doorsOpen()?1:0,.09f);
            oldWheels=wheels;wheels+=(float)Math.hypot(getX()-xo,getZ()-zo)*2.6f;return;
        }
        var sl=(ServerLevel)level();
        if(coach()&&path!=null&&tickCount%20==1&&junctionVersion!=HighwayData.get(sl.getServer()).roundabouts.all.size())path=null;
        if(path==null&&!restore(sl)){if(++idle>100)retire();return;}
        boolean occupied=getPassengers().stream().anyMatch(p->p instanceof Player);
        boolean watched=occupied||sl.hasNearbyAlivePlayer(getX(),getY(),getZ(),180);
        if(watched||getPassengers().stream().anyMatch(p->p instanceof CitizenEntity&&seat(p)>0))idle=0;
        else if(++idle>120){retire();return;}
        if(tickCount%10==1){
            int lead=coach()&&occupied?(wait>0?Math.min(448,192+2*(COACH_WAIT-wait)):288):112;
            for(int d=0;d<=lead;d+=16){
                var cp=new ChunkPos(BlockPos.containing(path.sample(distance+d)));
                sl.getChunkSource().addRegionTicket(VIEW,cp,d<=112?2:1,cp);
            }
            if(coach()&&occupied)warmArrival(sl);
            ensureDriver(sl);
        }
        prepare(sl,occupied);
        if(wait>0){
            paceClock=0;
            if(wait%12==0)exchange(sl,watched);
            if(wait==21&&pedestrianInside(sl))return;
            if(wait==20){entityData.set(OPEN,false);chime(sl,.85f);}
            if(wait%20==0){notice(true);if(watched)TransitService.boardAt(sl,path.stops.get(target),coach());}
            if(--wait==0){target=(target+1)%path.stops.size();boardName();}
            return;
        }
        double left=path.remaining(distance,target);
        if(coach()&&left<32&&!platformReady(sl)){speed=0;paceClock=0;return;}
        boolean highway=coach()&&path.node(distance+4).road()!=null;
        var ahead=path.node(distance+8);
        boolean turning=highway&&ahead.road()!=null&&com.maniaccity.world.Roundabouts.near(ahead.road(),ahead.section(),32)!=null;
        double cruise=turning?.52:highway?CRUISE:.46;
        // A real bus brakes before its marked stand. Never drive into unloaded terrain even when worldgen is slow.
        double available=Math.max(0,prepared-distance-4);
        if(highway&&!turning&&speed>=CRUISE-.03&&left>42&&available>=MAX_ROAD_STEP)cruise=pacedCruise();
        else paceClock=0;
        double clear=laneClearance(sl,speed+.028);
        if(clear<2.5&&speed<.22&&tickCount%12==0)inviteToCurb(sl);
        if(Double.isFinite(clear))paceClock=0;
        double safe=Double.isFinite(clear)?Math.max(0,Math.sqrt(.09*.09+2*.09*clear)-.09):clear;
        speed=Math.min(safe,Math.min(available,Math.min(left,Math.min(speed+.028,Math.min(cruise,Math.sqrt(2*.045*left))))));
        if(left<=speed+.001){
            if(!platformReady(sl)){speed=0;return;}
            distance+=left;pose();arrive(sl);
        }else{distance+=speed;pose();if(tickCount%35==0)notice(false);}
    }
    /** A fresh stretch of terrain may stretch server ticks. Recover distance gradually on a ready lane;
     * never carry a timetable through a stop, unloaded road, long pause or braking manoeuvre. */
    private double pacedCruise(){
        long now=System.nanoTime();
        if(paceClock==0||now-paceClock>5_000_000_000L)dueDistance=distance+CRUISE;
        else dueDistance=Mth.clamp(dueDistance+(now-paceClock)*(CRUISE/50_000_000.),distance,distance+56);
        paceClock=now;
        return Mth.clamp(dueDistance-distance,CRUISE,MAX_ROAD_STEP);
    }
    private boolean platformReady(ServerLevel sl){
        var s=path.stops.get(target);var sites=TransitStops.get(sl);
        if(!coach())return sites.local(sl,s);
        var gate=TransitNetwork.get(sl).counter(s.counter());return gate!=null&&sites.terminal(sl,gate);
    }
    /** While people board, start laying the receiving platform. A few FULL chunks suffice;
     * no distant entity-ticking area and no synchronous chunk generation on the motorway. */
    private void warmArrival(ServerLevel sl){
        var s=path.stops.get(wait>0?(target+1)%path.stops.size():target);
        var sites=TransitStops.get(sl);
        if(sites.finished(s.counter()))return;
        var g=TransitNetwork.get(sl).counter(s.counter());if(g==null)return;
        var a=new ChunkPos(g.block(-17,0,-17));var b=new ChunkPos(g.block(43,0,30));
        for(int x=Math.min(a.x,b.x);x<=Math.max(a.x,b.x);x++)
            for(int z=Math.min(a.z,b.z);z<=Math.max(a.z,b.z);z++){
                var cp=new ChunkPos(x,z);sl.getChunkSource().addRegionTicket(VIEW,cp,0,cp);
            }
        sites.terminal(sl,g);
    }
    private void prepare(ServerLevel sl,boolean occupied){
        if(prepared<distance)prepared=distance;
        double cap=distance+(coach()?(occupied?(wait>0?432:208):100):26);int built=0,steps=0;
        long deadline=System.nanoTime()+3_000_000L;
        while(prepared<cap&&steps++<90){
            double next=Math.min(cap,prepared+.8);
            var node=path.node(next);var cp=new ChunkPos(BlockPos.containing(path.sample(next)));
            if(sl.getChunkSource().getChunkNow(cp.x,cp.z)==null)break;
            if(node.road()!=null){
                var h=node.road();int i=node.section();
                var ring=com.maniaccity.world.Roundabouts.near(h,i,30);
                if(ring!=null&&!ring.ready(cp.x,cp.z)){
                    if(!ring.build(sl,cp.x,cp.z))return;
                    return; // share the chunk-construction budget with the next tick
                }
                // The projection onto an offset lane can skip samples inside a tight bend.
                for(int k=Math.max(0,i-2);k<=Math.min(i+2,h.segments()-1);k++)if(!h.isDone(k)){
                    if(built>=5||(built>0&&prepared-distance>40&&System.nanoTime()>=deadline)||!HighwayBuilder.loaded(sl,h,k))return;
                    HighwayBuilder.build(sl,h,k);h.markDone(k);HighwayData.get(sl.getServer()).setDirty();built++;
                }
            }else if(node.city()!=null)CityRegistryMechanic.buildLoadedSlice(sl,CityData.get(sl.getServer()),node.city(),cp.x,cp.z);
            prepared=next;
        }
    }
    private void pose(){
        Vec3 at=path.sample(distance),f=path.sample(distance+2).subtract(path.sample(distance-2));
        setYRot((float)Math.toDegrees(Math.atan2(-f.x,f.z)));setPos(at);
    }
    private boolean walker(LivingEntity e){return e.isAlive()&&!e.isSpectator()&&!e.isPassenger()&&!e.noPhysics
        &&!(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
        &&!(e instanceof com.maniaccity.entity.CarEntity);}
    boolean intersectsWalker(AABB box,Vec3 at,Vec3 f,double frontPad){
        if(box.maxY<=at.y+.08||box.minY>=at.y+2.78)return false;
        // Reserve space ahead, not beside the pavement or behind a departing bus with traffic at its rear bumper.
        double rearPad=-.001,shift=(frontPad-rearPad)*.5;
        double x=(box.minX+box.maxX)*.5-at.x-f.x*shift,z=(box.minZ+box.maxZ)*.5-at.z-f.z*shift;
        double hx=box.getXsize()*.5,hz=box.getZsize()*.5,l=fleet().halfLength+(frontPad+rearPad)*.5;
        // At a panel the collision solver can leave a few centimetres of overlap, especially on a bend.
        // Keep the full width of the approaching bumper.
        double w=fleet().halfWidth-(x*f.x+z*f.z>l-.4?.001:.065);
        return Math.abs(x)<=Math.abs(f.x)*l+Math.abs(f.z)*w+hx && Math.abs(z)<=Math.abs(f.z)*l+Math.abs(f.x)*w+hz
            &&Math.abs(x*f.x+z*f.z)<=l+hx*Math.abs(f.x)+hz*Math.abs(f.z)
            &&Math.abs(z*f.x-x*f.z)<=w+hx*Math.abs(f.z)+hz*Math.abs(f.x);
    }
    private boolean pedestrianInside(ServerLevel sl){
        var f=Vec3.directionFromRotation(0,getYRot());
        return !sl.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(.25),e->{
            if(!walker(e))return false;
            var box=e.getBoundingBox();
            if(intersectsWalker(box,position(),f,-.001))return true;
            if(box.maxY<=getY()+.08||box.minY>=getY()+2.78)return false;
            var rel=box.getCenter().subtract(position());
            double u=rel.dot(f),v=rel.z*f.x-rel.x*f.z;
            double du=(box.getXsize()*Math.abs(f.x)+box.getZsize()*Math.abs(f.z))*.5;
            double dv=(box.getXsize()*Math.abs(f.z)+box.getZsize()*Math.abs(f.x))*.5;
            return Math.abs(v-fleet().halfWidth)<dv+.12 && BusHull.inDoor(u,du,fleet().frontDoor);
        }).isEmpty();
    }
    /** Sweep the actual bend, not a ray along the bumper. A pedestrian beside the lane must not hold a bus. */
    double laneClearance(ServerLevel sl,double nextSpeed){
        double look=Math.min(32,2+nextSpeed+nextSpeed*nextSpeed/.18);
        double clear=Double.POSITIVE_INFINITY;
        // Services sharing a route queue behind the first one's bumper, including coaches.
        var buses=sl.getEntitiesOfClass(BusEntity.class,getBoundingBox().inflate(look+7,4,look+7),b->b!=this&&b.isAlive());
        for(var lead:buses)if(lead.path==path){
            double along=path.wrap(lead.distance-distance);
            if(along==0&&getId()<lead.getId())continue;
            double gap=along-fleet().halfLength-lead.fleet().halfLength-.65;
            if(gap<=look)clear=Math.min(clear,Math.max(0,gap));
        }
        var people=sl.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(look+4,4,look+4),
            e->walker(e)||e instanceof com.maniaccity.entity.CarEntity&&e.isAlive());
        record Probe(double d,Vec3 at,Vec3 forward,AABB bounds){}
        var probes=new ArrayList<Probe>();AABB corridor=null;
        double l=fleet().halfLength+.09,w=fleet().halfWidth;
        // Collect the same sampled hulls first, then read each part of the corridor only once.
        for(double d=0;d<=Math.min(look+.5,clear+.65);d+=.5){
            var at=path.sample(distance+d);var f=RunPath.flat(path.sample(distance+d+2).subtract(path.sample(distance+d-2)));
            double dx=Math.abs(f.x)*l+Math.abs(f.z)*w,dz=Math.abs(f.z)*l+Math.abs(f.x)*w;
            double backY=path.sample(distance+d-l).y,frontY=path.sample(distance+d+l).y;
            var bounds=new AABB(at.x-dx,Math.min(at.y,Math.min(backY,frontY))-.5,at.z-dz,
                at.x+dx,Math.max(at.y,Math.max(backY,frontY))+3.28,at.z+dz);
            probes.add(new Probe(d,at,f,bounds));corridor=corridor==null?bounds:corridor.minmax(bounds);
        }
        // setPos/noPhysics carries passengers but cannot stop at a wall. Cache collision
        // boxes for this sweep; never cache them across ticks, when blocks can change.
        var blocks=new ArrayList<AABB>();
        if(corridor!=null)for(var shape:sl.getBlockCollisions(this,corridor))blocks.addAll(shape.toAabbs());
        for(var probe:probes){
            double d=probe.d();var at=probe.at();var f=probe.forward();
            for(var e:people)if(intersectsWalker(e.getBoundingBox(),at,f,.09))return Math.min(clear,Math.max(0,d-.65));
            for(var b:buses)if(b.path!=path&&intersectsWalker(b.getBoundingBox(),at,f,.09))return Math.min(clear,Math.max(0,d-.65));
            for(var box:blocks)if(probe.bounds().intersects(box)){
                // The road rises under a long bus on a grade. Compare each shape with
                // the route height at that part of the hull, not the centre's height.
                double along=Mth.clamp(box.getCenter().subtract(at).dot(f),-l,l);
                double roadY=roadHeight(distance+d+along,box.getCenter());
                if(intersectsWalker(box.move(0,at.y-roadY,0),at,f,.09))
                    return Math.min(clear,Math.max(0,d-.65));
            }
        }
        return clear;
    }
    /** Coaches smooth their Y over seven sections; the asphalt itself is laid at rounded segment Y. */
    private double roadHeight(double d,Vec3 at){
        var n=path.node(d);var h=n.road();
        if(h==null)return path.sample(d).y;
        double best=Double.POSITIVE_INFINITY,y=path.sample(d).y;
        for(int i=Math.max(0,n.section()-3);i<=Math.min(h.segments()-1,n.section()+3);i++){
            double x=h.xs[i]/16.,z=h.zs[i]/16.,dx=(h.xs[i+1]-h.xs[i])/16.,dz=(h.zs[i+1]-h.zs[i])/16.;
            double len=dx*dx+dz*dz;if(len<1e-9)continue;
            double u=Mth.clamp(((at.x-x)*dx+(at.z-z)*dz)/len,0,1);
            double ex=at.x-x-u*dx,ez=at.z-z-u*dz,dist=ex*ex+ez*ez;
            if(dist<best){best=dist;y=Math.round(Mth.lerp(u,(double)h.ys[i],(double)h.ys[i+1]));}
        }
        return y;
    }
    /** A crowd crossing the road can wait on the pavement for the bus to pass. The driver still brakes
     * for everyone, even if no pedestrian can find a safe path or if a player stays in the lane. */
    private void inviteToCurb(ServerLevel sl){
        var people=sl.getEntitiesOfClass(CitizenEntity.class,getBoundingBox().inflate(6,1,6),c->
            walker(c)&&!c.isNoAi()&&!c.isBound()&&!c.isTalking()&&!c.isSleeping()&&!c.isResponding()
            &&c.getBoss()==null&&c.getLureTarget()==null&&c.getTarget()==null);
        for(var c:people)for(int d=0;d<=4;d+=2){
            var centre=path.sample(distance+d);var f=RunPath.flat(path.sample(distance+d+2).subtract(path.sample(distance+d-2)));
            if(!intersectsWalker(c.getBoundingBox(),centre,f,.75))continue;
            var right=RunPath.right(f);var rel=c.position().subtract(centre);
            var base=centre.add(f.scale(rel.dot(f)));double side=rel.dot(right)<0?-1:1;
            search:for(double sign:new double[]{side,-side})for(double along:new double[]{0,1.5,3,-1.5,-3,5})for(double width:new double[]{3.4,4.6,6.2,8.2,10.2}){
                var foot=BlockPos.containing(base.add(right.scale(sign*width)).add(f.scale(along)));
                if(!sl.hasChunkAt(foot))continue;
                if(!coach()&&(com.maniaccity.world.SidewalkRouter.onRoad(foot.getX()-home.ox())||com.maniaccity.world.SidewalkRouter.onRoad(foot.getZ()-home.oz())))continue;
                var ground=foot.below();var st=sl.getBlockState(ground);
                if(st.is(net.minecraft.world.level.block.Blocks.GRAY_CONCRETE)||st.is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE)
                    ||st.is(net.minecraft.world.level.block.Blocks.YELLOW_CONCRETE)||st.is(net.minecraft.world.level.block.Blocks.WHITE_CONCRETE)
                    ||!st.isFaceSturdy(sl,ground,net.minecraft.core.Direction.UP)||!sl.getFluidState(foot).isEmpty())continue;
                var dest=Vec3.atBottomCenterOf(foot);
                if(clearFootpath(sl,c,dest)){c.waitAtCurb(dest);break search;}
            }
            break;
        }
    }
    // Vanilla path nodes know about bollards but not about the moving bus hull. Check the actual short walk.
    private static boolean clearFootpath(ServerLevel sl,CitizenEntity c,Vec3 dest){
        var delta=dest.subtract(c.position());int n=Math.max(1,Mth.ceil(delta.length()/.35));
        var box=c.getBoundingBox().deflate(.001);
        for(int i=1;i<=n;i++){
            var shift=delta.scale((double)i/n);var ground=BlockPos.containing(c.position().add(shift)).below();
            if(!sl.getBlockState(ground).isFaceSturdy(sl,ground,net.minecraft.core.Direction.UP)||!sl.noCollision(c,box.move(shift)))return false;
        }
        return true;
    }
    private void boardName(){
        var s=path.stops.get(wait>0?(target+1)%path.stops.size():target);
        entityData.set(HEADSIGN,coach()?Component.translatable("transit.to_city",Civic.cityName(s.city())):Component.translatable("transit.next",s.name()));
    }
    Component outboundName(int stop){
        var next=path.stops.get((stop+1)%path.stops.size());
        return coach()?Component.literal(Civic.cityName(next.city())):next.name();
    }
    private void arrive(ServerLevel sl){
        speed=0;wait=coach()?COACH_WAIT:LOCAL_WAIT;entityData.set(OPEN,true);boardName();
        var f=path.stops.get(target).forward();setYRot((float)Math.toDegrees(Math.atan2(-f.x,f.z)));fitHull();
        chime(sl,1.25f);
        exchange(sl,false);notice(true);
    }
    private void notice(boolean stopped){
        for(var rider:getPassengers())if(rider instanceof ServerPlayer p){
            p.displayClientMessage(stopped?Component.translatable("transit.dwell",path.stops.get(target).name(),(wait+19)/20):
                Component.translatable("transit.riding",headsign(),Math.round(kmh()),Math.round(path.remaining(distance,target))),true);
        }
    }
    private void chime(ServerLevel sl,float pitch){sl.playSound(null,blockPosition(),SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.NEUTRAL,.65f,pitch);}
    private void ensureDriver(ServerLevel sl){
        if(getPassengers().stream().anyMatch(p->seat(p)==0))return;
        var c=ModEntities.CITIZEN.get().create(sl);if(c==null)return;
        c.moveTo(getX(),getY(),getZ(),getYRot(),0);c.setBaseName("Driver");c.setNoAi(true);c.setPersistenceRequired();
        if(sl.addFreshEntity(c)&&!mount(c,0))c.discard();
    }
    private void retire(){
        for(var p:List.copyOf(getPassengers())){int s=seat(p);p.stopRiding();if(s==0&&p instanceof CitizenEntity)p.discard();}
        discard();
    }
    private int freeSeat(){
        var occupied=new BitSet();for(var p:getPassengers())occupied.set(seat(p));
        int n=occupied.nextClearBit(1);return n<fleet().seats.length?n:-1;
    }
    private boolean mount(Entity p,int seat){
        var data=entityData.get(SEATS).copy();data.putInt(p.getStringUUID(),seat);entityData.set(SEATS,data);
        if(p.startRiding(this,true)){
            p.setYRot(getYRot());p.setYHeadRot(getYRot());if(p instanceof LivingEntity l)l.yBodyRot=getYRot();
            positionRider(p);return true;
        }
        data=data.copy();data.remove(p.getStringUUID());entityData.set(SEATS,data);return false;
    }
    @Override protected void removePassenger(Entity p){
        super.removePassenger(p);
        if(!level().isClientSide){var t=entityData.get(SEATS).copy();t.remove(p.getStringUUID());entityData.set(SEATS,t);}
    }
    public boolean board(ServerPlayer p){
        if(!doorsOpen()||wait<=20||p.isPassenger()||p.isSpectator()||path==null)return false;
        var here=path.stops.get(target);Vec3 d=p.position().subtract(here.stand());
        if(Math.abs(d.y)>3||Math.abs(d.dot(here.forward()))>7||d.dot(RunPath.right(here.forward())) < -fleet().halfWidth||d.dot(RunPath.right(here.forward()))>6)return false;
        int slot=freeSeat();if(slot<0){p.displayClientMessage(Component.translatable("transit.full"),true);return false;}
        ItemStack paper=ItemStack.EMPTY;int price=BusFleet.fare(home);
        if(coach()){
            paper=TicketDesk.ticket(p,Civic.key(here.city()),Civic.key(path.stops.get(1-target).city()));
            if(paper.isEmpty()){p.displayClientMessage(Component.translatable("transit.need_ticket",Civic.cityName(path.stops.get(1-target).city())),true);return false;}
        }else if(!Economy.has(p,price)){p.displayClientMessage(Component.translatable("transit.need_fare",price),true);return false;}
        if(!mount(p,slot))return false;
        if(coach())paper.shrink(1);else Economy.take(p,price);
        p.displayClientMessage(Component.translatable("transit.seated",slot,headsign()),true);return true;
    }
    @Override public InteractionResult interact(Player p,InteractionHand hand){
        if(p instanceof ServerPlayer sp&&hand==InteractionHand.MAIN_HAND){if(!board(sp)&&!doorsOpen())sp.displayClientMessage(Component.translatable("transit.closed"),true);}
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private void exchange(ServerLevel sl,boolean watched){
        if(!doorsOpen())return;
        var s=path.stops.get(target);
        for(var e:List.copyOf(getPassengers()))if(e instanceof CitizenEntity c&&seat(c)>0&&c.getPersistentData().getInt("BusAlight")==target){
            c.stopRiding();c.getPersistentData().putLong("BusRest",sl.getGameTime()+900);
            var exit=s.platform().getCenter().add(s.forward().scale(5));
            if(c.getPersistentData().getBoolean("StationCommuter")){c.setHome(BlockPos.containing(exit));c.setWork(c.getHome());}
            c.getNavigation().moveTo(exit.x,s.stand().y,exit.z,1);
        }
        if(!watched||freeSeat()<0||getPassengers().size()>=fleet().seats.length-3)return;
        List<CitizenEntity> queue;
        var curb=LocalCommute.slot(s,0);
        if(coach()){
            TransitService.commuters(sl,s);
            queue=sl.getEntitiesOfClass(CitizenEntity.class,new AABB(s.platform()).inflate(18,4,18),e->
                e.isAlive()&&!e.isPassenger()&&e.getPersistentData().getBoolean("StationCommuter"));
            queue.sort(Comparator.comparingDouble(e->e.distanceToSqr(curb)));
        }else queue=LocalCommute.waiting(sl,path,target);
        for(var c:queue){
            if(c.isNoAi()||c.isBound()||c.isTalking()||c.isResponding()||c.getTarget()!=null||c.getBoss()!=null||c.getLureTarget()!=null
                ||c.getPersistentData().getLong("BusRest")>sl.getGameTime())continue;
            if(c.distanceToSqr(curb)>5.5){
                if(coach())c.getNavigation().moveTo(curb.x,curb.y,curb.z,1.1);continue;
            }
            int other=coach()?1-target:c.busTrip.to();
            if(mount(c,freeSeat())){c.getNavigation().stop();c.getPersistentData().putInt("BusAlight",other);}
            break;
        }
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity p){
        if(path==null||!doorsOpen())return super.getDismountLocationForPassenger(p);
        var s=path.stops.get(target);Vec3 right=RunPath.right(s.forward());
        for(double side:new double[]{3,3.6,2.7,4.5})for(double u:new double[]{0,-1,1,-3,3}){
            var to=s.stand().add(right.scale(side)).add(s.forward().scale(u));
            if(level().noCollision(p,p.getDimensions(Pose.STANDING).makeBoundingBox(to))&&!level().getBlockState(BlockPos.containing(to).below()).getCollisionShape(level(),BlockPos.containing(to).below()).isEmpty())return to;
        }
        return super.getDismountLocationForPassenger(p);
    }
    @Override protected void positionRider(Entity p,MoveFunction cb){
        int i=Mth.clamp(seat(p),0,fleet().seats.length-1);Vec3 seat=fleet().seats[i].yRot((float)-Math.toRadians(getYRot()));
        cb.accept(p,getX()+seat.x,getY()+seat.y-.69,getZ()+seat.z);
        if(p instanceof LivingEntity l&&!(p instanceof Player)){l.setYRot(getYRot());l.yBodyRot=getYRot();l.setYHeadRot(getYRot());}
    }
    @Override public boolean hurt(DamageSource source,float amount){
        if(!(level() instanceof ServerLevel sl)||!isAlive()||detonated||!Float.isFinite(amount)
            ||amount<=0||isInvulnerableTo(source))return false;
        hullHealth=Math.max(0,hullHealth-amount);
        if(hullHealth<=0){
            detonated=true;
            var at=position();
            retire();
            sl.explode(null,at.x,at.y+1,at.z,3.6F,Level.ExplosionInteraction.NONE);
        }else{
            sl.sendParticles(hullHealth<=20?ParticleTypes.LARGE_SMOKE:ParticleTypes.CRIT,
                getX(),getY()+1,getZ(),8,.7,.35,.7,.02);
        }
        return true;
    }
    @Override public boolean isPickable(){return true;}
    @Override public double getPassengersRidingOffset(){return 0;}
    @Override protected boolean canAddPassenger(Entity p){return entityData.get(SEATS).contains(p.getStringUUID());}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(5,.5,5);}
    @Override protected AABB makeBoundingBox(){
        double r=Math.toRadians(getYRot()),w=hull==null?1.28:fleet().halfWidth,l=hull==null?5.12:fleet().halfLength,dx=Math.abs(Math.cos(r))*w+Math.abs(Math.sin(r))*l,dz=Math.abs(Math.sin(r))*w+Math.abs(Math.cos(r))*l;
        return new AABB(getX()-dx,getY(),getZ()-dz,getX()+dx,getY()+2.85,getZ()+dz);
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport){lx=x;ly=y;lz=z;lyaw=yaw;lerps=3;}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override protected void addAdditionalSaveData(CompoundTag t){
        t.putFloat("HullHealth",hullHealth);
        if(home!=null)t.put("City",home.save());if(origin!=null)t.putLong("Gate",origin.asLong());
        var keys=new ListTag();for(var k:roads)keys.add(StringTag.valueOf(k));t.put("Links",keys);
        t.putDouble("Travelled",distance);t.putInt("Target",target);t.putInt("Dwell",wait);t.putInt("Fleet",fleet().ordinal());t.put("Slots",entityData.get(SEATS).copy());
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        if(t.contains("HullHealth",Tag.TAG_FLOAT))hullHealth=Mth.clamp(t.getFloat("HullHealth"),1F,MAX_HULL);
        home=t.contains("City")?CityInfo.load(t.getCompound("City")):null;origin=t.contains("Gate")?BlockPos.of(t.getLong("Gate")):null;
        roads=t.getList("Links",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();distance=t.getDouble("Travelled");target=t.getInt("Target");wait=t.getInt("Dwell");
        entityData.set(MODEL,Mth.clamp(t.getInt("Fleet"),0,2));entityData.set(SEATS,t.getCompound("Slots").copy());entityData.set(OPEN,wait>20);
    }
}

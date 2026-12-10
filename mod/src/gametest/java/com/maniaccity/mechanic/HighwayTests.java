package com.maniaccity.mechanic;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.*;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.world.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class HighwayTests {
    @GameTest(template="plot", timeoutTicks=1800)
    public static void cityStreetToGeneratedVillage(GameTestHelper t) {
        BlockPos predicted=generatedVillage(t,-3,4,false);
        var roads=HighwayData.get(t.getLevel().getServer());
        t.startSequence().thenWaitUntil(()->t.assertTrue(roads.villages.stream().anyMatch(v->v.x==predicted.getX() && v.z==predicted.getZ()),
            "generated village not registered")).thenExecute(()->checkRoad(t,predicted));
    }

    private static BlockPos generatedVillage(GameTestHelper t,int rx,int rz,boolean allArms) {
        var sl=t.getLevel(); var gen=sl.getChunkSource().getGenerator();
        var reg=sl.registryAccess();
        var structure=reg.registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("maniaccity:village"));
        var set=reg.registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("minecraft:villages"));
        var spread=(RandomSpreadStructurePlacement)set.placement();
        // Random-spread chunks are only candidates: real terrain and biomes reject many of them.
        BlockPos found=null;
        for(int dx=0;dx<16 && found==null;dx++) for(int dz=0;dz<16 && found==null;dz++) {
            var candidate=spread.getPotentialStructureChunk(sl.getChunkSource().getGeneratorState().getLevelSeed(),
                (rx-dx)*spread.spacing(),(rz+dz)*spread.spacing());
            found=HighwayMechanic.predict(sl,structure,spread,candidate);
        }
        t.assertTrue(found!=null,"no valid village among 256 candidate chunks");
        BlockPos predicted=found; var cp=new ChunkPos(predicted);
        t.assertTrue(HighwayMechanic.predict(sl,structure,spread,new ChunkPos(cp.x+1,cp.z))==null,"predicted a non-placement chunk");
        if(sl.structureManager().shouldGenerateStructures()) {
            var chunk=sl.getChunk(cp.x,cp.z);
            var start=sl.structureManager().getStartForStructure(net.minecraft.core.SectionPos.bottomOf(chunk),structure,chunk);
            t.assertTrue(start!=null && start.isValid(),"actual worldgen has no village at "+cp);
        } else {
            var start=structure.generate(reg,gen,gen.getBiomeSource(),sl.getChunkSource().randomState(),sl.getStructureManager(),
                sl.getSeed(),cp,0,sl,structure.biomes()::contains);
            t.assertTrue(start.isValid(),"village worldgen rejected predicted site");
            var chunk=sl.getChunk(cp.x,cp.z);
            sl.structureManager().setStartForStructure(net.minecraft.core.SectionPos.bottomOf(chunk),structure,start,chunk);
            int extent=allArms ? 44 : 0;
            for(int x=(predicted.getX()-44)>>4;x<=(predicted.getX()+extent)>>4;x++)
            for(int z=(predicted.getZ()-extent)>>4;z<=(predicted.getZ()+extent)>>4;z++) {
                var at=new ChunkPos(x,z);
                start.placeInChunk(sl,sl.structureManager(),gen,sl.random,new BoundingBox(at.getMinBlockX(),sl.getMinBuildHeight(),
                    at.getMinBlockZ(),at.getMaxBlockX(),sl.getMaxBuildHeight()-1,at.getMaxBlockZ()),at);
            }
        }
        sl.getChunk((predicted.getX()-42)>>4,cp.z);
        return predicted;
    }

    @GameTest(template="plot",batch="village132",timeoutTicks=2200)
    public static void visitedVillageGetsAsphalt(GameTestHelper t) {
        var sl=t.getLevel(); var server=sl.getServer(); var dim=sl.dimension().location().toString();
        BlockPos center=generatedVillage(t,-205,173,true);
        var roads=HighwayData.get(server); var towns=CityData.get(server);
        t.startSequence().thenWaitUntil(()->t.assertTrue(roads.villages.stream().anyMatch(v->v.x==center.getX() && v.z==center.getZ()),
            "generated village missing from save")).thenExecute(()->{
            var v=roads.villages.stream().filter(s->s.x==center.getX() && s.z==center.getZ()).findFirst().orElseThrow();
            var axis=HighwayPlanner.villageBypass(sl.getSeed(),v);
            var mid=new BlockPos((axis.a().getX()+axis.b().getX())/2,v.y,(axis.a().getZ()+axis.b().getZ())/2);
            int nx=Integer.signum(mid.getX()-v.x), nz=Integer.signum(mid.getZ()-v.z);
            var street=center.offset(39*nx,-1,39*nz); var original=sl.getBlockState(street);
            t.assertTrue(original.is(Blocks.GRAVEL)||original.is(Blocks.DIRT_PATH)||original.is(Blocks.COARSE_DIRT),"not a generated village street: "+street);
            var visitor=new com.maniaccity.TestVisitor(sl,"RoadTest",center.above(2)); visitor.setNoGravity(true);
            sl.addNewPlayer(visitor);
            var cp=new ChunkPos(mid);
            // Stream the visible strip for a stationary visitor. Only the production mechanic may lay road blocks.
            int minX=Math.min(Math.min(axis.a().getX(),axis.b().getX()),street.getX())-16, maxX=Math.max(Math.max(axis.a().getX(),axis.b().getX()),street.getX())+16;
            int minZ=Math.min(Math.min(axis.a().getZ(),axis.b().getZ()),street.getZ())-16, maxZ=Math.max(Math.max(axis.a().getZ(),axis.b().getZ()),street.getZ())+16;
            var held=ChunkPos.rangeClosed(new ChunkPos(minX>>4,minZ>>4),new ChunkPos(maxX>>4,maxZ>>4))
                .filter(c->sl.setChunkForced(c.x,c.z,true)).toList();
            String mainKey=axis.key(dim), spurKey=Highway.key(dim,mid.getX(),mid.getZ(),v.x,v.z);
            var town=new CityInfo(dim,axis.a().getX()-CityInfo.SIZE/2-600*nz,axis.a().getZ()-CityInfo.SIZE/2+600*nx,v.y,713);
            java.util.function.Function<String,Highway> find=k->roads.roads.stream().filter(h->k.equals(h.key())).findFirst().orElse(null);
            var sequence=t.startSequence().thenWaitUntil(()->{
                var main=find.apply(mainKey); var spur=find.apply(spurKey);
                t.assertTrue(main!=null && main.finished() && spur!=null && spur.finished(),"stationary visitor never got a complete road and exit");
            }).thenExecute(()->{
                var main=find.apply(mainKey); var spur=find.apply(spurKey);
                t.assertTrue(!main.forced && !spur.forced && main.segments()==192,"local highway required a construction order");
                verifyLanes(t,main);
                t.assertTrue(verifyLanes(t,spur)==v.y && sl.getBlockState(street).equals(original),"ramp failed to meet village street at grade");
                var restored=HighwayData.load(roads.save(new CompoundTag()));
                for(String key:new String[]{mainKey,spurKey}) {
                    var h=restored.roads.stream().filter(r->key.equals(r.key())).findFirst().orElseThrow();
                    t.assertTrue(h.finished() && h.firstUnbuilt()==h.segments(),"lost completed sections after reload");
                    roads.roads.set(roads.roads.indexOf(find.apply(key)),h);
                }
                towns.cities.add(town); // a single regional destination now comes online
            }).thenWaitUntil(()->t.assertTrue(roads.roads.stream().anyMatch(h->town.equals(h.destination) &&
                java.util.stream.IntStream.of(0,48,144,192).anyMatch(i->point(h,h.segments()).equals(point(find.apply(mainKey),i)))),
                "no automatic continuation to the only city")).thenExecute(()->{
                sl.removePlayerImmediately(visitor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                for(var c:held) sl.setChunkForced(c.x,c.z,false);
            }).thenWaitUntil(()->t.assertTrue(sl.getChunkSource().getChunkNow(cp.x,cp.z)==null,"junction chunk did not unload"));
            sequence.thenExecute(()->{
                sl.getChunk(cp.x,cp.z);
                var main=find.apply(mainKey); var spur=find.apply(spurKey);
                t.assertTrue(surfaceY(sl,mid.getX(),spur.ay,mid.getZ())==spur.ay && verifyLanes(t,spur)==v.y &&
                    sl.getBlockState(street).equals(original),"junction or village street missing on disk");
                ManiacCity.LOGGER.info("CityLife: verified {} automatic bypass + {} exit segments at {} after chunk reload",main.segments(),spur.segments(),center);
                towns.cities.remove(town);
                for(var h:java.util.List.copyOf(roads.roads)) if(h==main || h==spur || (h.ax==town.ox() && h.az==town.oz())) {
                    roads.roads.remove(h); roads.release(h.key());
                }
                roads.villages.remove(v);
            }).thenSucceed();
        });
    }

    private static void checkRoad(GameTestHelper t,BlockPos predicted) {
        var sl=t.getLevel(); var server=sl.getServer(); var dim=sl.dimension().location().toString(); var roads=HighwayData.get(server);
        var v=roads.villages.stream().filter(o->o.x==predicted.getX() && o.z==predicted.getZ()).findFirst().orElseThrow();
        t.assertTrue(v.y==predicted.getY(),"registered settlement height differs from prediction");
        var newcomer=new com.maniaccity.TestVisitor(sl,"Newcomer",predicted.east(84));
        var profile=PlayerData.get(server).profile(newcomer.getUUID());
        sl.addNewPlayer(newcomer);
        try {
            OriginService.apply(newcomer,1); OriginService.apply(newcomer,2);
            t.assertTrue(!profile.originChosen && newcomer.prompts.containsKey("city_loading"),"origin committed before landing");
            for(int n=0;n<14;n++) OriginService.tickLoading(server);
            var feet=newcomer.blockPosition();
            t.assertTrue(profile.originChosen && profile.origin==1 && feet.equals(newcomer.getRespawnPosition()) &&
                feet.equals(OriginService.villageLanding(sl,predicted)) && feet.closerThan(predicted,33),"did not land inside the village: "+feet);
            OriginService.apply(newcomer,1);
            t.assertTrue(profile.money==50 && newcomer.getInventory().countItem(com.maniaccity.registry.ModItems.PHONE_BUTTON.get())==1,"duplicated village kit");
        } finally { sl.removePlayerImmediately(newcomer,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
        var city=new CityInfo(dim,v.x-720,v.z-173,v.y+12,713);
        var cityData=CityData.get(server); cityData.cities.add(city);
        Highway plan=HighwayPlanner.planCityToPoint(sl,city,v.x,v.y,v.z);
        var first=point(plan,0); int last=plan.length()-1;
        t.assertTrue(point(plan,last).getX()==v.x-42 && point(plan,last).getZ()==v.z,"missed west village street");
        var cityEdge=new Canvas(sl,new BoundingBox(first.getX()-12,first.getY()-1,first.getZ()-7,first.getX(),first.getY()+7,first.getZ()+7),city);
        CityBuilder.terrain(cityEdge); Streets.build(cityEdge); cityEdge.flush();
        t.assertTrue(!sl.getBlockState(first.west().below()).isAir(),"city exit did not touch the actual paved street");
        var arm=point(plan,last).east(2).below(); var rural=sl.getBlockState(arm);
        t.assertTrue(rural.is(Blocks.GRAVEL)||rural.is(Blocks.DIRT_PATH)||rural.is(Blocks.COARSE_DIRT),"village street missing "+arm);
        t.assertTrue(!HighwayBuilder.loaded(sl,plan,last/2),"middle of remote order was already loaded");
        long price=HighwayMechanic.estimateVillage(city,v,2); var budget=GrowthData.get(server).of(city);
        budget.lastDay=GrowthMechanic.day(server); budget.treasury=4*price;
        var mayor=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"Mayor")); // deliberately not in the server's player list
        t.assertTrue(HighwayMechanic.order(mayor,city,null,v,2),"initial order rejected");
        t.assertTrue(budget.treasury==4*price,"charged before the background plan was accepted");
        String key=Highway.key(dim,city.ox(),city.oz(),v.x,v.z);
        java.util.function.Supplier<Highway> live=()->roads.roads.stream().filter(r->r.key().equals(key)).findFirst().orElse(null);
        t.startSequence().thenWaitUntil(()->{
            var h=live.get(); t.assertTrue(h!=null && h.doneCount>0 && !h.finished(),"remote crew did not start");
        }).thenExecute(()->{
            var h=live.get();
            t.assertTrue(budget.treasury==3*price,"first debit: expected balance "+3*price+", got "+budget.treasury);
            t.assertTrue(!HighwayMechanic.order(mayor,city,null,v,2),"duplicate active order accepted");
            t.assertTrue(budget.treasury==3*price,"duplicate order changed the treasury");
            var copy=HighwayData.load(roads.save(new CompoundTag())).roads.stream().filter(r->r.key().equals(key)).findFirst().orElseThrow();
            t.assertTrue(copy.forced && copy.firstUnbuilt()==h.firstUnbuilt() && copy.doneCount==h.doneCount,"lost partial progress after reload");
            roads.roads.set(roads.roads.indexOf(h),copy);
        }).thenWaitUntil(()->t.assertTrue(live.get().finished(),"remote order stopped at "+live.get().doneCount+"/"+live.get().segments()))
        .thenExecute(()->{
            var h=live.get();
            // Load a completed 0.12 contract: its old shoulder lamp now stands in a driving lane.
            var oldLamp=BlockPos.containing(HighwayMechanic.lanePoint(h,h.segments()/2,1));
            sl.setBlock(oldLamp,Blocks.COBBLESTONE_WALL.defaultBlockState(),2);
            var nbt=roads.save(new CompoundTag());
            for(var entry:nbt.getList("Roads",net.minecraft.nbt.Tag.TAG_COMPOUND)) ((CompoundTag)entry).remove("SurfaceVersion");
            var migrated=HighwayData.load(nbt).roads.stream().filter(r->key.equals(r.key())).findFirst().orElseThrow();
            t.assertTrue(migrated.firstUnbuilt()==0 && migrated.doneCount==0 && migrated.quality==h.quality && migrated.forced
                && java.util.Arrays.equals(h.xs,migrated.xs) && java.util.Arrays.equals(h.ys,migrated.ys) && java.util.Arrays.equals(h.zs,migrated.zs),
                "legacy contract, route or road class lost");
            roads.roads.set(roads.roads.indexOf(h),migrated);
        }).thenWaitUntil(()->t.assertTrue(live.get().finished(),"legacy widening stalled")).thenExecute(()->{
            var h=live.get(); int height=verifyLanes(t,h);
            t.assertTrue(sl.isEmptyBlock(BlockPos.containing(HighwayMechanic.lanePoint(h,h.segments()/2,1)))
                && budget.treasury==3*price,"widening left an obstacle or charged a second time");
            t.assertTrue(sl.getBlockState(arm).equals(rural) && height==v.y,"spur cut into village or ended at wrong height");
            budget.treasury=price-1;
            t.assertTrue(!HighwayMechanic.order(mayor,city,null,v,2) && h.finished() && budget.treasury==price-1,"unfunded rebuild");
            budget.treasury=price;
            t.assertTrue(HighwayMechanic.order(mayor,city,null,v,2) && h.firstUnbuilt()==0 && budget.treasury==0,"paid rebuild did not restart");
            ManiacCity.LOGGER.info("CityLife: checked {} widened segments, migrated paid order, street {} to village {}",h.segments(),first,predicted);
            cityData.cities.remove(city); roads.roads.remove(h); roads.release(key);
        }).thenSucceed();
    }

    @GameTest(template="plot",batch="intercity",timeoutTicks=2400)
    public static void automaticCityLink(GameTestHelper t) {
        var sl=t.getLevel(); var server=sl.getServer(); var dim=sl.dimension().location().toString();
        var a=new CityInfo(dim,52000,51000,78,713); var b=new CityInfo(dim,52133,50080,83,1843);
        var towns=CityData.get(server); towns.cities.add(a); towns.cities.add(b);
        var roads=HighwayData.get(server); String key=Highway.key(dim,a.ox(),a.oz(),b.ox(),b.oz());
        java.util.function.Supplier<Highway> live=()->roads.roads.stream().filter(h->key.equals(h.key())).findFirst().orElse(null);
        var visitor=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"Traveller"));
        t.startSequence().thenWaitUntil(()->t.assertTrue(live.get()!=null,"automatic city link not planned")).thenExecute(()->{
            var h=live.get(); var first=point(h,0); var last=point(h,h.segments());
            t.assertTrue(!h.forced && h.doneCount==0,"automatic road built without a visitor");
            makeEdge(sl,a,first); makeEdge(sl,b,last);
            t.assertTrue(CityLayout.of(a).containsBlock(first.getX()-a.ox(),first.getZ()+1-a.oz())
                && CityLayout.of(b).containsBlock(last.getX()-b.ox(),last.getZ()-1-b.oz()),"intercity route misses a street");
            visitor.moveTo(first.getX()+0.5,first.getY()+2,first.getZ()+0.5,0,0);
            visitor.setNoGravity(true); sl.addNewPlayer(visitor);
        }).thenWaitUntil(()->{
            var h=live.get();
            if(!h.finished()) {
                int next=h.firstUnbuilt(); var p=point(h,next);
                if(Math.hypot(p.getX()-visitor.getX(),p.getZ()-visitor.getZ())>24) {
                    visitor.moveTo(p.getX()+0.5,p.getY()+2,p.getZ()+0.5,0,0); sl.getChunkSource().move(visitor);
                }
                // A headless GameTest ticks without the client's 20 TPS limit. Stream only the
                // traveller's immediate surroundings so the chunk workers do not race its tick timeout.
                if (!HighwayBuilder.loaded(sl,h,next)) {
                    var cp=new ChunkPos(p); int radius=HighwayBuilder.crewRadius(h,next);
                    for(int x=cp.x-radius;x<=cp.x+radius;x++)
                        for(int z=cp.z-radius;z<=cp.z+radius;z++) sl.getChunk(x,z);
                }
                t.assertTrue(false,"automatic paving stopped at "+h.doneCount+"/"+h.segments()+" near "+p);
            }
        }).thenExecute(()->{
            var h=live.get();
            try {
                t.assertTrue(verifyLanes(t,h)==b.gy() && !sl.getBlockState(point(h,0).south().below()).isAir()
                    && !sl.getBlockState(point(h,h.segments()).north().below()).isAir(),"intercity street seam");
                ManiacCity.LOGGER.info("CityLife: automatic city-to-city link built {} segments while the visitor followed it",h.segments());
            } finally {
                sl.removePlayerImmediately(visitor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                towns.cities.remove(a); towns.cities.remove(b); roads.roads.remove(h); roads.release(key);
            }
        }).thenSucceed();
    }

    private static void makeEdge(ServerLevel sl,CityInfo city,BlockPos p) {
        var canvas=new Canvas(sl,new BoundingBox(p.getX()-7,p.getY()-2,p.getZ()-7,p.getX()+7,p.getY()+7,p.getZ()+7),city);
        CityBuilder.terrain(canvas); Streets.build(canvas); canvas.flush();
    }

    @GameTest(template="plot",batch="network131")
    public static void componentsAndVillageBypass(GameTestHelper t) {
        var sl=t.getLevel(); String dim=sl.dimension().location().toString();
        var a=new CityInfo(dim,62000,72000,82,713); var b=new CityInfo(dim,63200,72000,82,713);
        var c=new CityInfo(dim,71200,72000,82,713); var d=new CityInfo(dim,72400,72000,82,713);
        var network=new HighwayData();
        for(var pair:java.util.List.of(new CityInfo[]{a,b},new CityInfo[]{c,d})) {
            var h=new Highway(); h.dim=dim; h.ax=pair[0].ox(); h.az=pair[0].oz(); h.bx=pair[1].ox(); h.bz=pair[1].oz(); network.add(h);
        }
        var gap=HighwayMechanic.nextBridge(java.util.List.of(d,a,c,b),network,java.util.Set.of());
        t.assertTrue(gap!=null && java.util.Set.of(gap).equals(java.util.Set.of(b,c)),"nearby loops isolated two existing networks");
        var raw=HighwayPlanner.plan(sl,a,b); var inWay=point(raw,raw.segments()/2);
        var v=network.registerVillage(dim,inWay.getX(),inWay.getY(),inWay.getZ(),0,"Crossroads");
        var main=HighwayPlanner.plan(sl,a,b,java.util.List.of(v)); int nearest=0;
        for(int i=0;i<main.length();i++) {
            var p=point(main,i);
            t.assertTrue(Math.max(Math.abs(p.getX()-v.x),Math.abs(p.getZ()-v.z))>=59,"carriageway or slope cut through village");
            if (p.distSqr(inWay)<point(main,nearest).distSqr(inWay)) nearest=i;
        }
        var j=point(main,nearest); var spur=HighwayPlanner.planBranch(sl,dim,j.getX(),j.getY(),j.getZ(),v.x,v.y,v.z);
        var tip=point(spur,spur.segments()); int dx=Math.abs(tip.getX()-v.x),dz=Math.abs(tip.getZ()-v.z);
        t.assertTrue(point(main,0).equals(point(raw,0)) && point(main,main.segments()).equals(point(raw,raw.segments()))
            && spur.length()<140 && ((dx==0 && dz>=41 && dz<=42)||(dz==0 && dx>=41 && dx<=42)),"bypass lost city street or short village junction");
        t.succeed();
    }

    @GameTest(template="plot",batch="frontage")
    public static void remoteHallStreamsWithTerrain(GameTestHelper t) {
        var sl=t.getLevel(); var server=sl.getServer();
        // East side: exercising coordinates beyond +400 also catches a clipped road at the city boundary.
        var city=new CityInfo(sl.dimension().location().toString(),-45200,28000,88,1213);
        var cities=CityData.get(server); var data=GrowthData.get(server); var g=data.of(city); var growth=new GrowthMechanic();
        // Load the in-progress perimeter development written by 0.13-beta.
        var old=new GrowthData.Plot(); old.type=PlotBuilder.TOWN_HALL; old.ring=1; old.side=1;
        old.k=PlotBuilder.positions(1,old.side).length/2; g.plots.add(old);
        var bounds=PlotBuilder.roadBounds(city,1,old.side);
        g.roadMask |= 1<<old.side;
        for (int x=bounds.minX()>>4;x<=bounds.maxX()>>4;x++)
            for(int z=bounds.minZ()>>4;z<=bounds.maxZ()>>4;z++) g.hallFrontage.add(ChunkPos.asLong(x,z));
        cities.cities.add(city);
        try {
            var p=new BlockPos(city.ox()+CityInfo.SIZE+2,city.gy()-1,city.oz()+120); var cp=new ChunkPos(p);
            growth.onServerTick(server,17);
            var hall=g.townHall();
            t.assertTrue(hall!=null && hall.stage==0 && g.hallFrontage.contains(cp.toLong())
                && sl.getChunkSource().getChunkNow(cp.x,cp.z)==null,"discovery generated the remote hall or its road");
            var copy=GrowthData.load(data.save(new CompoundTag())).of(city);
            t.assertTrue(copy.hallFrontage.equals(g.hallFrontage) && copy.townHall().stage==0,"lost queued frontage on reload");
            sl.getChunk(cp.x,cp.z);
            for(int n=0;n<80 && g.hallFrontage.contains(cp.toLong());n++) growth.onServerTick(server,19+4L*n);
            t.assertTrue(!g.hallFrontage.contains(cp.toLong()) && (sl.getBlockState(p).is(Blocks.GRAY_CONCRETE)
                || sl.getBlockState(p).is(Blocks.YELLOW_CONCRETE)),"loaded town-hall frontage not paved");
            int[] o=PlotBuilder.plotOrigin(city,hall);
            for (int x=(o[0]-1)>>4;x<=(o[0]+PlotBuilder.PLOT)>>4;x++)
                for(int z=(o[1]-1)>>4;z<=(o[1]+PlotBuilder.PLOT)>>4;z++) sl.getChunk(x,z);
            for (int stage=1;stage<=4;stage++) {
                growth.onServerTick(server,17+100L*stage);
                t.assertTrue(hall.stage==stage,"expected one loaded hall stage at a time");
            }
            t.assertTrue(g.ruler!=null && sl.getEntity(g.ruler)!=null,"finished town hall has no ruler");
        } finally {
            if(g.ruler!=null && sl.getEntity(g.ruler)!=null) sl.getEntity(g.ruler).discard();
            cities.cities.remove(city); data.cities.remove(GrowthData.key(city));
        }
        t.succeed();
    }

    private static int verifyLanes(GameTestHelper t,Highway h) {
        int[] prev={h.ay,h.ay,h.ay,h.ay,h.ay};
        for(int i=0;i<h.segments();i++) {
            t.assertTrue(h.isDone(i),"unbuilt segment "+i);
            double dx=h.xs[i+1]-h.xs[i], dz=h.zs[i+1]-h.zs[i], len=Math.hypot(dx,dz);
            if(len==0) continue;
            for(double f:new double[]{0.25,0.75}) for(int lane=-2;lane<=2;lane++) {
                double offset=lane*HighwayBuilder.trafficOffset(h,i)/2;
                int x=(int)Math.floor((h.xs[i]+f*dx)/16.0 - offset*dz/len), z=(int)Math.floor((h.zs[i]+f*dz)/16.0 + offset*dx/len);
                int y=surfaceY(t.getLevel(),x,h.ys[i],z);
                t.assertTrue(y!=Integer.MIN_VALUE && Math.abs(y-prev[lane+2])<=1,"gap or cliff at segment "+i+" lane "+lane+" ("+x+","+z+")");
                prev[lane+2]=y;
            }
        }
        return prev[2];
    }

    private static BlockPos point(Highway h,int i){return new BlockPos(Math.floorDiv(h.xs[i],16),h.ys[i],Math.floorDiv(h.zs[i],16));}

    @GameTest(template="plot",batch="roadgrade")
    public static void hillsAndSavedJunctions(GameTestHelper t) {
        var old=new HighwayData(); var h=new Highway(); h.dim="minecraft:overworld";
        h.xs=new int[241];h.zs=new int[241];h.ys=new int[241];h.done=new long[4];
        h.ax=0;h.ay=70;h.bx=240;h.by=76;
        for(int i=0;i<h.length();i++) {
            h.xs[i]=i*16+8;h.zs[i]=8;
            h.ys[i]=i<120?70+Math.max(0,15-Math.abs(i-50)):76;
            if(i<h.segments()) h.markDone(i);
        }
        old.add(h);
        var ramp=new Highway();ramp.dim=h.dim;ramp.ax=120;ramp.ay=ramp.by=76;ramp.bx=120;ramp.bz=49;
        ramp.xs=new int[]{1928,1928};ramp.zs=new int[]{8,24};ramp.ys=new int[]{76,76};ramp.done=new long[1];
        old.add(ramp);
        var nbt=old.save(new CompoundTag());
        for(var e:nbt.getList("Roads",net.minecraft.nbt.Tag.TAG_COMPOUND)) ((CompoundTag)e).remove("GradeVersion");
        var graded=HighwayData.load(nbt).roads.get(0);
        t.assertTrue(graded.ys[50]<78 && graded.ys[120]==76 && graded.ys[0]==70 && graded.ys[240]==76 &&
            graded.doneCount==0,"old bump retained, saved junction moved or old grade never repaved");
        int last=-100;
        for(int i=1;i<graded.length();i++) if(graded.ys[i]!=graded.ys[i-1]) {
            t.assertTrue(Math.abs(graded.ys[i]-graded.ys[i-1])==1 && i-last>=9,"steep or chattering grade at "+i);
            last=i;
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="roadstop",timeoutTicks=1600)
    public static void fuelOnDryLand(GameTestHelper t) {
        var sl=t.getLevel(); var roads=HighwayData.get(sl.getServer());
        int x0=81600,z0=-55800,y=169;
        var h=new Highway();h.dim=sl.dimension().location().toString();h.ax=x0;h.bx=x0+160;h.az=h.bz=z0;h.ay=h.by=y;h.wideA=h.wideB=true;
        h.xs=new int[161];h.zs=new int[161];h.ys=new int[161];h.done=new long[3];
        for(int i=0;i<h.length();i++) {h.xs[i]=(x0+i)*16+8;h.zs[i]=z0*16+8;h.ys[i]=y;}
        for(int x=x0-16;x<=x0+176;x+=16) for(int z=z0-48;z<=z0+48;z+=16) sl.getChunk(x>>4,z>>4);
        for(int i=0;i<h.segments();i++) {HighwayBuilder.build(sl,h,i);h.markDone(i);}
        var pos=new BlockPos.MutableBlockPos();
        for(int x=x0+10;x<x0+152;x++) for(int z=z0-46;z<=z0+46;z++) if(Math.abs(z-z0)>9) {
            sl.setBlock(pos.set(x,y-3,z),Blocks.STONE.defaultBlockState(),Canvas.WRITE_FLAGS);
            sl.setBlock(pos.set(x,y-2,z),Blocks.DIRT.defaultBlockState(),Canvas.WRITE_FLAGS);
            sl.setBlock(pos.set(x,y-1,z),Blocks.WATER.defaultBlockState(),Canvas.WRITE_FLAGS);
        }
        var driver=new com.maniaccity.TestVisitor(sl,"Petrol",new BlockPos(x0+48,y,z0));driver.setNoGravity(true);
        sl.addNewPlayer(driver); roads.add(h);
        BlockPos pad;
        try {
            for(int n=0;n<5;n++) RoadsideStation.visit(sl.getServer(),roads);
            t.assertTrue(h.stops.isEmpty(),"station built above water");
            for(int x=x0+10;x<x0+152;x++) for(int z=z0;z<=z0+46;z++) {
                sl.setBlock(pos.set(x,y-3,z),Blocks.STONE.defaultBlockState(),Canvas.WRITE_FLAGS);
                sl.setBlock(pos.set(x,y-2,z),Blocks.DIRT.defaultBlockState(),Canvas.WRITE_FLAGS);
                if(z>=z0+9) sl.setBlock(pos.set(x,y-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),Canvas.WRITE_FLAGS);
            }
            h.triedStops.clear();
            RoadsideStation.visit(sl.getServer(),roads);
            t.assertTrue(h.stops.size()==1,"no forecourt on dry bank");
            pad=h.stops.get(0);
            t.assertTrue(pad.getZ()==z0+24 && pad.getY()==y,"station above/below the bank");
            t.assertTrue(sl.getBlockState(pad.south(12)).is(Blocks.OAK_DOOR),"cafe door missing");
            t.assertTrue(sl.getBlockState(pad.south(14).east(2)).is(com.maniaccity.registry.ModBlocks.CANTEEN_COUNTER.get()),"cafe counter missing");
            for(int side:new int[]{-1,1}) for(int v=4;v<=20;v++) for(int lane=-2;lane<=2;lane++) {
                var p=new BlockPos(pad.getX()+side*(31-v)+lane,y,z0+v);
                var b=sl.getBlockState(p.below());
                t.assertTrue((b.is(Blocks.GRAY_CONCRETE)||b.is(Blocks.LIGHT_GRAY_CONCRETE)||b.is(Blocks.WHITE_CONCRETE)) &&
                    sl.isEmptyBlock(p) && sl.isEmptyBlock(p.above()) && !sl.isEmptyBlock(p.below(2)),"blocked or unsupported driveway at "+p);
            }
            var pump=pad.east(3); var car=com.maniaccity.registry.ModEntities.CAR.get().create(sl);
            try {
                car.moveTo(pump.getX()+.5,y,pump.getZ()-3,0,0);car.setEngine(false);car.addFuel(-car.getTank());sl.addFreshEntity(car);
                driver.stand(pump.north(2));var profile=PlayerData.get(sl.getServer()).profile(driver.getUUID());profile.money=10000;
                var b=sl.getBlockState(pump);t.assertTrue(b.is(com.maniaccity.registry.ModBlocks.FUEL_PUMP.get()),"decorative pump");
                b.use(sl,driver,net.minecraft.world.InteractionHand.MAIN_HAND,driver.click(pump).getHitVec());
                t.assertTrue(car.getFuel()>0 && profile.money<10000,"pump did not dispense paid fuel");
            } finally {car.discard();}
            var saved=HighwayData.load(roads.save(new CompoundTag())).roads.stream().filter(r->r.key().equals(h.key())).findFirst().orElseThrow();
            t.assertTrue(saved.stops.equals(h.stops),"forecourt lost after reload");
        } finally {sl.removePlayerImmediately(driver,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);roads.roads.remove(h);roads.release(h.key());}
        var cp=new ChunkPos(pad);
        t.startSequence().thenWaitUntil(()->t.assertTrue(sl.getChunkSource().getChunkNow(cp.x,cp.z)==null,"station chunk did not unload"))
            .thenExecute(()->{
                sl.getChunk(cp.x,cp.z);
                for(int u:new int[]{-3,3}) t.assertTrue(sl.getBlockState(pad.offset(u,0,0)).is(com.maniaccity.registry.ModBlocks.FUEL_PUMP.get()),"pump missing from disk");
                for(int s:new int[]{-1,1}) {
                    var mouth=new BlockPos(pad.getX()+s*22,y,z0+9);
                    t.assertTrue(sl.getBlockState(mouth.below()).is(Blocks.GRAY_CONCRETE) && sl.isEmptyBlock(mouth) && sl.isEmptyBlock(mouth.above()),"exit lost after reload");
                }
            }).thenSucceed();
    }

    @GameTest(template="plot",batch="frontier",timeoutTicks=1800)
    public static void extendWhileApproaching(GameTestHelper t) {
        var sl=t.getLevel();var data=HighwayData.get(sl.getServer());String dim=sl.dimension().location().toString();
        var old=HighwayPlanner.planForward(sl,dim,new BlockPos(-161200,75,-173120),1,0,java.util.List.of());
        var seam=point(old,old.segments());data.add(old);
        var cp=new ChunkPos(seam);
        var held=ChunkPos.rangeClosed(new ChunkPos(cp.x-6,cp.z-2),new ChunkPos(cp.x+6,cp.z+2))
            .filter(c->sl.setChunkForced(c.x,c.z,true)).toList();
        var driver=new com.maniaccity.TestVisitor(sl,"Traveller",seam.west(65));driver.setNoGravity(true);sl.addNewPlayer(driver);
        var next=new Highway[1];
        t.startSequence().thenWaitUntil(()->{
            next[0]=data.roads.stream().filter(h->h!=old && h.frontier && point(h,0).equals(seam)).findFirst().orElse(null);
            t.assertTrue(next[0]!=null,"open carriageway did not extend before arrival");
            t.assertTrue(next[0].wideA && next[0].ys[0]==old.ys[old.segments()] && next[0].segments()>=600,"extension is tapered, short or at the wrong height");
            for(int i=-32;i<=32;i++) {
                int k=i<0?old.segments()+i:i;
                var h=i<0?old:next[0];
                t.assertTrue(h.isDone(k) && surfaceY(sl,seam.getX()+i,h.ys[k],seam.getZ())==h.ys[k],"gap ahead of driver at "+i);
            }
        }).thenExecute(()->{
            sl.removePlayerImmediately(driver,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            for(var c:held) sl.setChunkForced(c.x,c.z,false);
            for(var h:java.util.List.of(old,next[0])) {data.roads.remove(h);data.release(h.key());}
        }).thenSucceed();
    }
    private static int surfaceY(ServerLevel sl,int x,int feet,int z){
        for(int y=feet+1;y>=feet-1;y--){
            var p=new BlockPos(x,y-1,z); var b=sl.getBlockState(p);
            if((b.is(Blocks.GRAY_CONCRETE)||b.is(Blocks.YELLOW_CONCRETE)||b.is(Blocks.WHITE_CONCRETE)) && sl.isEmptyBlock(p.above()) && sl.isEmptyBlock(p.above(2))) return y;
        }
        return Integer.MIN_VALUE;
    }

    @GameTest(template="plot")
    public static void gravelBridge(GameTestHelper t) {
        var sl=t.getLevel(); var base=t.absolutePos(new BlockPos(3,17,15)); var h=new Highway();
        h.xs=new int[33]; h.zs=new int[33]; h.ys=new int[33]; h.quality=1;
        for(int i=0;i<33;i++){h.xs[i]=(base.getX()+i)*16+8; h.zs[i]=base.getZ()*16+8; h.ys[i]=base.getY();}
        for(int z:new int[]{-6,6}) {
            var p=base.offset(19,0,z);
            sl.setBlock(p.below(16),Blocks.STONE.defaultBlockState(),2);
            for(int y=2;y<16;y++) sl.removeBlock(p.below(y),false);
        }
        for(int i=0;i<h.segments();i++) HighwayBuilder.build(sl,h,i);
        t.runAfterDelay(12,()->{
            for(int i=0;i<33;i++) for(int j=-1;j<=1;j++) {
                var p=base.offset(i,-1,j); var b=sl.getBlockState(p);
                t.assertTrue((b.is(Blocks.GRAVEL)||b.is(Blocks.COARSE_DIRT)) && sl.getBlockState(p.below()).is(Blocks.STONE_BRICKS),"missing bridge deck at "+p);
            }
            for(int z:new int[]{-6,6}) for(int y=2;y<16;y++) t.assertTrue(sl.getBlockState(base.offset(19,-y,z)).is(Blocks.STONE_BRICKS),"unsupported bridge edge");
            t.succeed();
        });
    }

    @GameTest(template="plot",batch="traffic")
    public static void wideTraffic(GameTestHelper t) {
        var sl=t.getLevel(); var base=t.absolutePos(new BlockPos(-12,9,20)); var h=new Highway();
        h.xs=new int[65]; h.zs=new int[65]; h.ys=new int[65];
        for(int i=0;i<65;i++) { h.xs[i]=16*(base.getX()+i)+8; h.zs[i]=16*base.getZ(); h.ys[i]=base.getY(); }
        for(int i=0;i<64;i++) HighwayBuilder.build(sl,h,i);
        for(int i:new int[]{0,8,24,32,40,56,64}) {
            int count=0;
            for(int z=-10;z<=10;z++) if(surfaceY(sl,base.getX()+i,base.getY(),base.getZ()+z)==base.getY()) count++;
            t.assertTrue(i==0||i==64?count==6:i==8||i==56?count>6 && count<15:count==15,"unexpected pavement width "+count+" at "+i);
        }
        var cars=new com.maniaccity.entity.CarEntity[2];
        var chunks=ChunkPos.rangeClosed(new ChunkPos(base.offset(12,0,-7)),new ChunkPos(base.offset(52,0,7))).toList();
        var tickets=chunks.stream().filter(cp->sl.setChunkForced(cp.x,cp.z,true)).toList();
        // Launch together, after the entire test strip can tick entities. Otherwise one car may
        // reach its destination and correctly start braking while its opponent's chunk is loading.
        double[] previous={0,0}; int[] cruising={0,0};
        t.startSequence().thenWaitUntil(()->t.assertTrue(chunks.stream().allMatch(cp->sl.isPositionEntityTicking(cp.getMiddleBlockPosition(base.getY()))),
            "waiting for traffic strip to tick")).thenExecute(()->{
            for(int n=0;n<2;n++) {
                int dir=n==0?1:-1, begin=n==0?18:46;
                var pts=new java.util.ArrayList<net.minecraft.world.phys.Vec3>();
                for(int i=0;i<=32;i+=4) pts.add(HighwayMechanic.lanePoint(h,begin+i*dir,dir));
                var p=pts.get(0); var car=com.maniaccity.registry.ModEntities.CAR.get().create(sl); cars[n]=car;
                car.moveTo(p.x,p.y,p.z,-90*dir,0); sl.addFreshEntity(car);
                var driver=com.maniaccity.registry.ModEntities.CITIZEN.get().create(sl);
                driver.setNoAi(true); driver.moveTo(p.x,p.y,p.z,0,0); sl.addFreshEntity(driver); driver.startRiding(car,true);
                car.startHighwayRoute(pts,.78);
            }
        }).thenWaitUntil(()->t.assertTrue(cars[0].tickCount>=1 && cars[1].tickCount>=1,"waiting for both cars to move")).thenExecuteFor(36,()->{
            for(int n=0;n<2;n++) {
                double speed=(n==0?1:-1)*(cars[n].getX()-cars[n].xo);
                t.assertTrue(speed>0 && speed<.85 && speed>=previous[n]-.005 && speed-previous[n]<.08,
                    "straight autopilot paused or jumped at vehicle tick "+cars[n].tickCount+": "+previous[n]+" -> "+speed);
                previous[n]=speed;if(speed>.70)cruising[n]++;
            }
            t.assertTrue(Math.abs(cars[0].getZ()-cars[1].getZ())>10 && !cars[0].getBoundingBox().intersects(cars[1].getBoundingBox()),"oncoming traffic overlapped");
        }).thenExecute(()->{
            t.assertTrue(cars[0].getX()>cars[1].getX()&&cruising[0]>=12&&cruising[1]>=12,"vehicles never passed at a sustained cruise");
            for(var car:cars) { car.getFirstPassenger().discard(); car.discard(); }
            for(var chunk:tickets) sl.setChunkForced(chunk.x,chunk.z,false);
        }).thenSucceed();
    }
}

package com.maniaccity.world;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class CityLifeTests {
    @GameTest(template="plot")
    public static void boulevardSignals(GameTestHelper t) {
        var sl=t.getLevel(); int bp=5*CityLayout.PITCH;
        var base=t.absolutePos(new BlockPos(12,3,13));
        var city=new CityInfo(sl.dimension().location().toString(),base.getX()-bp,base.getZ()-bp,base.getY(),713);
        CityPiece.buildChunkSlice(sl,BoundingBox.fromCorners(base.offset(-4,-2,-5),base.offset(12,10,12)),city);
        var north=base.offset(CityLayout.ROAD,0,-3); var south=base.offset(-1,0,9);
        var oldNorth=north.south(2); var oldSouth=south.north(2);
        for (BlockPos foot:new BlockPos[]{north,south}) {
            t.assertTrue(sl.getBlockState(foot.below()).isFaceSturdy(sl,foot.below(),net.minecraft.core.Direction.UP),"signal has no ground");
            for (int y=0;y<=4;y++) t.assertTrue(sl.getBlockState(foot.above(y)).is(Blocks.IRON_BARS),"incomplete pole at "+foot);
            t.assertTrue(!sl.isEmptyBlock(foot.above(5)) && sl.getBlockState(foot.above(6)).is(Blocks.LIME_CONCRETE)
                && sl.getBlockState(foot.above(7)).is(Blocks.RED_CONCRETE),"incomplete signal head");
            for(int y=0;y<=7;y++) sl.removeBlock(foot.above(y),false);
        }
        for(BlockPos old:new BlockPos[]{oldNorth,oldSouth}) {
            for(int y=0;y<=7;y++) t.assertTrue(sl.isEmptyBlock(old.above(y)),"floating block or obstruction on new boulevard");
            sl.setBlock(old.above(7),Blocks.RED_CONCRETE.defaultBlockState(),2);
        }
        sl.setBlock(south,Blocks.GOLD_BLOCK.defaultBlockState(),2);
        Streets.repairSignals(sl,city,base);
        t.assertTrue(sl.isEmptyBlock(oldNorth.above(7)) && sl.getBlockState(north).is(Blocks.IRON_BARS)
            && sl.getBlockState(north.above(7)).is(Blocks.RED_CONCRETE),"legacy north signal not relocated");
        t.assertTrue(sl.getBlockState(south).is(Blocks.GOLD_BLOCK) && sl.getBlockState(oldSouth.above(7)).is(Blocks.RED_CONCRETE),
            "repair overwrote a custom corner");
        sl.removeBlock(south,false);
        sl.setBlock(oldSouth.above(5),Blocks.GOLD_BLOCK.defaultBlockState(),2);
        Streets.repairSignals(sl,city,base);
        t.assertTrue(sl.isEmptyBlock(south) && sl.getBlockState(oldSouth.above(5)).is(Blocks.GOLD_BLOCK),"repair touched a custom signal");
        sl.removeBlock(oldSouth.above(5),false);
        Streets.repairSignals(sl,city,base);
        t.assertTrue(sl.isEmptyBlock(oldSouth.above(7)) && sl.getBlockState(south).is(Blocks.IRON_BARS)
            && sl.getBlockState(south.above(6)).is(Blocks.LIME_CONCRETE),"legacy south signal not relocated");
        t.succeed();
    }

    static Canvas plot(GameTestHelper t, int lx, int lz) {
        var base = t.absolutePos(new BlockPos(2, 3, 2));
        var info = new CityInfo("minecraft:overworld", base.getX()-lx, base.getZ()-lz, base.getY(), 19);
        return new Canvas(t.getLevel(), new BoundingBox(base.getX()-1, base.getY()-2, base.getZ()-1,
            base.getX()+35, base.getY()+18, base.getZ()+35), info);
    }

    @GameTest(template="plot")
    public static void selectiveServices(GameTestHelper t) {
        int schools=0, nurseries=0, hospitals=0, streetKids=0;
        int[] traffic=new int[3],cities=new int[3];
        var random = new java.util.Random(12);
        for (int i=0; i<96; i++) {
            CityInfo city = new CityInfo("minecraft:overworld", 0, 0, 70, random.nextLong());
            var layout=CityLayout.of(city); var profile=CityProfile.of(city);
            cities[profile.tier]++;traffic[profile.tier]+=profile.trafficCapacity();
            var s=layout.lotsOf(CityLayout.LotKind.SCHOOL); var n=layout.lotsOf(CityLayout.LotKind.NURSERY);
            t.assertTrue(s.size()<=1 && n.size()<=1 && !(profile.lawless() && (!s.isEmpty() || !n.isEmpty())), "unexpected campus");
            var spawns=layout.spawns();
            long staff=spawns.stream().filter(p->p.professionId().equals(Professions.EDUCATOR.id().toString())).count();
            t.assertTrue(staff==s.size()+n.size(), "teacher without a campus");
            long medics=spawns.stream().filter(p->p.professionId().equals(Professions.MEDIC.id().toString())).count();
            t.assertTrue(medics==(profile.hasHospital()?2:0), "missing/misplaced medical staff");
            t.assertTrue(spawns.stream().filter(p->p.kind()==CityLayout.SpawnKind.SHOWROOM_CAR).map(CityLayout.Spawn::variant).distinct().count()==4, "dealer needs four distinct models");
            for(var p:spawns) if(p.professionId().equals(Professions.STREET_CHILD.id().toString())) {
                t.assertTrue(p.home()!=null && !p.home().equals(p.work()), "street child lacks a shelter"); streetKids++;
            }
            schools+=s.size(); nurseries+=n.size(); if(profile.hasHospital()) hospitals++;
        }
        t.assertTrue(schools>0 && schools<96 && nurseries>0 && nurseries<96 && hospitals>0 && hospitals<96 && streetKids>0,"services must vary by city");
        for(int i=0;i<3;i++)traffic[i]/=cities[i];
        t.assertTrue(traffic[0]<traffic[1]&&traffic[1]<traffic[2],"poor, ordinary and rich cities have indistinguishable traffic");
        ManiacCity.LOGGER.info("CityLife: mean traffic caps by wealth: {}, {}, {}",traffic[0],traffic[1],traffic[2]);
        ManiacCity.LOGGER.info("CityLife: 96 city seeds, {} schools, {} nurseries, {} hospitals",schools,nurseries,hospitals);
        t.succeed();
    }

    @GameTest(template="plot", timeoutTicks=900)
    public static void schoolCommute(GameTestHelper t) {
        var c=plot(t,0,0); var layout=CityLayout.of(c.info); ServerLevel sl=t.getLevel();
        c.fill(0,-1,-1,34,-1,34,Blocks.SMOOTH_STONE);
        Campus.build(c,0,0,false); c.flush();
        BlockPos desk=layout.abs(14,0,10), home=layout.abs(10,0,0), stair=layout.abs(4,0,8);
        for(int i=0;i<5;i++) {
            var p=stair.offset(0,i,i);
            t.assertTrue(sl.getBlockState(p).getBlock() instanceof StairBlock && sl.isEmptyBlock(p.above()) && sl.isEmptyBlock(p.above(2)), "school stairs obstructed at "+p);
        }
        t.assertTrue(sl.getBlockState(layout.abs(26,5,11)).is(Blocks.BOOKSHELF), "school library missing");
        t.assertTrue(sl.getBlockState(layout.abs(17,0,4)).getBlock() instanceof DoorBlock, "front door missing");
        sl.setDayTime(1500);
        // Consecutive spawn ticks cover both phases of vanilla's staggered mob goal selector.
        var pupils=new CitizenEntity[2]; boolean[] attended=new boolean[2], returned=new boolean[2];
        pupils[0]=spawnPupil(sl,home,desk);
        t.runAfterDelay(1,()->pupils[1]=spawnPupil(sl,home.east(14),desk.east(7)));
        t.startSequence().thenWaitUntil(()->{
            for(int i=0;i<2;i++) {
                var p=pupils[i];
                if(p!=null && p.blockPosition().closerThan(p.getWork(),3.5) && p.getZ()>c.info.oz()+4) attended[i]=true;
            }
            t.assertTrue(attended[0] && attended[1],"pupils did not both reach class: "+pupils[0].blockPosition()+" / "+(pupils[1]==null?"pending":pupils[1].blockPosition()));
        }).thenExecute(()->{
            for(var p:pupils) t.assertTrue(p.isYouth() && p.getBbHeight()<1.6 && !p.isPassenger(),"pupil size or commute");
        }).thenIdle(180).thenExecute(()->{
            for(var p:pupils) t.assertTrue(p.blockPosition().closerThan(p.getWork(),3.5), "pupil left the classroom before dismissal");
            sl.setDayTime(13000);
        }).thenWaitUntil(()->{
            for(int i=0;i<2;i++) {
                var p=pupils[i];
                if(p.blockPosition().closerThan(p.getHome(),3.5) && p.getZ()<c.info.oz()+4) returned[i]=true;
            }
            t.assertTrue(returned[0] && returned[1],"pupils did not both return home: "+pupils[0].blockPosition()+" / "+pupils[1].blockPosition());
        }).thenExecute(()->{ t.assertTrue(sl.getBrightness(LightLayer.BLOCK,desk)>=7,"classroom is dark"); for(var p:pupils) p.discard(); }).thenSucceed();
    }

    @GameTest(template="plot")
    public static void fuelCafeLayout(GameTestHelper t) {
        var edits = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        FuelCafe.build((x,y,z,state) -> edits.put(new BlockPos(x,y,z),state), net.minecraft.core.Direction.NORTH, 6, 7);
        t.assertTrue(edits.get(new BlockPos(0,0,0)).is(Blocks.OAK_DOOR) && edits.get(new BlockPos(0,1,0)).is(Blocks.OAK_DOOR), "cafe has no walk-in entrance");
        t.assertTrue(edits.get(new BlockPos(2,0,2)).is(com.maniaccity.registry.ModBlocks.CANTEEN_COUNTER.get()), "cafe food counter missing");
        t.assertTrue(edits.get(new BlockPos(5,0,1)).is(Blocks.SMOKER) && edits.get(new BlockPos(5,0,6)).is(Blocks.BARREL), "cafe kitchen missing");
        t.assertTrue(edits.get(new BlockPos(-4,0,3)).is(Blocks.OAK_FENCE), "cafe dining booths missing");
        for(int z=1;z<=5;z++) t.assertTrue(edits.get(new BlockPos(0,0,z)).isAir() && edits.get(new BlockPos(0,1,z)).isAir(), "cafe entrance is blocked");
        t.succeed();
    }

    private static CitizenEntity spawnPupil(ServerLevel sl,BlockPos home,BlockPos desk) {
        CitizenEntity child=ModEntities.CITIZEN.get().create(sl);
        child.setProfession(Professions.PUPIL); child.setHome(home); child.setWork(desk); child.setPersistenceRequired();
        child.moveTo(home.getX()+0.5,home.getY(),home.getZ()+0.5,0,0); sl.addFreshEntity(child); return child;
    }

    @GameTest(template="plot")
    public static void daycareAndWards(GameTestHelper t) {
        var c=plot(t,0,0); var l=CityLayout.of(c.info); var sl=t.getLevel();
        Campus.build(c,0,0,true); c.flush();
        t.assertTrue(sl.getBlockState(l.abs(28,0,15)).getBlock() instanceof BedBlock && sl.getBlockState(l.abs(24,2,28)).is(Blocks.CHAIN), "nursery beds or swings missing");
        int x=CityLayout.lotX(2), z=CityLayout.lotZ(1);
        var ward=plot(t,x,z); var w=CityLayout.of(ward.info);
        ServiceBuilder.hospital(ward); ward.flush();
        for(int y:new int[]{5,9})
            t.assertTrue(sl.getBlockState(w.abs(x+6,y,z+7)).getBlock() instanceof BedBlock && sl.getBlockState(w.abs(x+5,y,z+8)).is(Blocks.BARREL), "empty ward at "+y);
        for(int floor=0;floor<2;floor++) {
            int y=floor==0?0:5;
            for(int i=0;i<5-floor;i++) {
                var p=w.abs(x+23-floor*3,y+i,z+23+i);
                t.assertTrue(sl.getBlockState(p).getBlock() instanceof StairBlock && sl.isEmptyBlock(p.above()) && sl.isEmptyBlock(p.above(2)), "hospital staircase obstructed at "+p);
            }
        }
        t.succeedWhen(()->t.assertTrue(sl.getBrightness(LightLayer.BLOCK,w.abs(x+11,10,z+7))>=7,"top ward is dark"));
    }
}
